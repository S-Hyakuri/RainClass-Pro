package com.rainclass.pro

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.rainclass.pro.core.ai.AnswerEngineV2
import com.rainclass.pro.core.ai.OpenAiStreamClient
import com.rainclass.pro.core.database.RainClassDatabase
import com.rainclass.pro.core.database.vault.EncryptedAccountVault
import com.rainclass.pro.core.model.ClassroomAlertTone
import com.rainclass.pro.core.model.SimulatorConfig
import com.rainclass.pro.core.network.client.ChangjiangClient
import com.rainclass.pro.core.network.debug.ProtocolLogStore
import com.rainclass.pro.core.network.live.LessonSessionManager
import com.rainclass.pro.core.pdf.NativePdfExporter
import com.rainclass.pro.core.service.LessonMonitorService
import com.rainclass.pro.core.service.RainClassServiceHost
import com.rainclass.pro.core.service.RainClassServiceRegistry
import com.rainclass.pro.data.RainClassRepository
import com.rainclass.pro.pdf.HeadlessHistorySlideCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toOkioPath
import java.util.concurrent.atomic.AtomicReference

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: RainClassDatabase = RainClassDatabase.create(application)
    val accountVault: EncryptedAccountVault = EncryptedAccountVault(application)

    private val simulatorConfigRef = AtomicReference(
        if (BuildConfig.DEBUG) accountVault.loadSimulatorConfig() else SimulatorConfig(enabled = false),
    )

    val protocolLogStore: ProtocolLogStore = ProtocolLogStore(
        initialEnabled = accountVault.loadProtocolDebugLogEnabled(),
    )

    val changjiangClient: ChangjiangClient = ChangjiangClient(
        authStore = accountVault,
        endpointOverrideProvider = {
            if (!BuildConfig.DEBUG) {
                null
            } else {
                val cfg = simulatorConfigRef.get()
                if (cfg.enabled) cfg.baseUrl else null
            }
        },
        protocolLogStore = protocolLogStore,
    )

    val openAiStreamClient: OpenAiStreamClient = OpenAiStreamClient()
    val answerEngineV2: AnswerEngineV2 = AnswerEngineV2(openAiStreamClient)

    val nativePdfExporter: NativePdfExporter = NativePdfExporter(
        appContext = application.applicationContext,
        imageOkHttpClient = changjiangClient.imageOkHttpClient,
    )

    val headlessHistoryCollector: HeadlessHistorySlideCollector = HeadlessHistorySlideCollector(
        appContext = application.applicationContext,
        authStore = accountVault,
        endpointOverrideProvider = {
            if (!BuildConfig.DEBUG) {
                null
            } else {
                val cfg = simulatorConfigRef.get()
                if (cfg.enabled) cfg.baseUrl else null
            }
        },
    )

    lateinit var repository: RainClassRepository
        private set

    val lessonSessionManager: LessonSessionManager = LessonSessionManager(
        client = changjiangClient,
        scope = appScope,
        onPresentationFetched = { snapshot ->
            if (::repository.isInitialized) {
                repository.persistLivePresentation(snapshot)
            }
        },
    )

    init {
        repository = RainClassRepository(
            appContext = application.applicationContext,
            database = database,
            vault = accountVault,
            client = changjiangClient,
            lessonSessionManager = lessonSessionManager,
            openAiStreamClient = openAiStreamClient,
            answerEngineV2 = answerEngineV2,
            nativePdfExporter = nativePdfExporter,
            headlessHistoryCollector = headlessHistoryCollector,
            onSimulatorConfigChanged = { cfg ->
                simulatorConfigRef.set(if (BuildConfig.DEBUG) cfg else SimulatorConfig(enabled = false))
            },
        )

        RainClassServiceRegistry.host = object : RainClassServiceHost {
            override val lessonSessionManager: LessonSessionManager
                get() = this@AppContainer.lessonSessionManager

            override fun isNotifyEnabled(): Boolean = accountVault.loadNotifyEnabled()
            override fun getNotifyVolume(): Float = accountVault.loadNotifyVolume()
            override fun getAlertTone(): ClassroomAlertTone = accountVault.loadAlertTone()
            override fun getSmallIconResId(): Int = R.mipmap.ic_launcher

            override fun createOpenClassroomPendingIntent(
                context: Context,
                sessionId: String?,
            ): PendingIntent {
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_OPEN_CLASSROOM, true)
                    if (!sessionId.isNullOrBlank()) {
                        putExtra(MainActivity.EXTRA_CLASSROOM_SESSION_ID, sessionId)
                    }
                }
                val reqCode = (sessionId?.hashCode() ?: 0) and 0x7FFF
                return PendingIntent.getActivity(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

            override suspend fun pollOnLessonAndSync() {
                repository.pollOnLessonAndSync()
            }
        }

        if (accountVault.loadBackgroundMonitorEnabled()) {
            LessonMonitorService.startMonitoring(application)
        }
    }
}

class RainClassApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /**
     * Global Coil 3 ImageLoader wired directly to [ChangjiangClient.imageOkHttpClient] so
     * authenticated Rain Classroom slide images share cookies, headers, and generous
     * memory + 256 MB disk cache.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val cacheDir = context.cacheDir.resolve("rain_slide_cache").toOkioPath()
        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { container.changjiangClient.imageOkHttpClient },
                    ),
                )
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir)
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
