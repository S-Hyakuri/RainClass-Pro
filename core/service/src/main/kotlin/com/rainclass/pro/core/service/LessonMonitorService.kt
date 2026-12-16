package com.rainclass.pro.core.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.ConnectionState
import com.rainclass.pro.core.model.LessonEvent
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.ProblemOption
import com.rainclass.pro.core.model.QuestionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Native Android Foreground Service (`dataSync`) keeping RainClass Pro's OkHttp WebSocket
 * and on-lesson monitor alive in the background / lock screen with minimal memory footprint.
 */
class LessonMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var eventJob: Job? = null
    private var pollJob: Job? = null
    private var delayedTestJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        LessonNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfAndReset()
                return START_NOT_STICKY
            }
            ACTION_TEST_ALERT -> {
                val delaySec = intent.getIntExtra(EXTRA_DELAY_SECONDS, 5).coerceIn(0, 60)
                ensureForegroundStarted()
                scheduleDelayedTestAlertInternal(delaySec)
                return START_STICKY
            }
            else -> {
                ensureForegroundStarted()
                attachToHost()
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        delayedTestJob?.cancel()
        pollJob?.cancel()
        eventJob?.cancel()
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureForegroundStarted() {
        val host = RainClassServiceRegistry.host
        val iconRes = host?.getSmallIconResId() ?: android.R.drawable.ic_dialog_info
        val openIntent = host?.createOpenClassroomPendingIntent(this, null)
        val notification = LessonNotificationHelper.buildMonitorNotification(
            context = this,
            smallIconRes = iconRes,
            title = "RainClass Pro · 实时课堂监听中",
            subtitle = "原生 WebSocket 保活就绪，推题将即时强提醒",
            openAppIntent = openIntent,
            stopIntent = buildStopPendingIntent(),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                LessonNotificationHelper.MONITOR_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(LessonNotificationHelper.MONITOR_NOTIFICATION_ID, notification)
        }
        _isRunning.value = true
    }

    private fun attachToHost() {
        val host = RainClassServiceRegistry.host ?: return
        val manager = host.lessonSessionManager

        if (monitorJob?.isActive != true) {
            monitorJob = serviceScope.launch {
                combine(manager.sessions, manager.connectionState) { sessions, conn ->
                    sessions to conn
                }.collect { (sessions, conn) ->
                    updateOngoingNotification(host, sessions, conn)
                }
            }
        }

        if (eventJob?.isActive != true) {
            eventJob = serviceScope.launch {
                manager.events.collect { event ->
                    handleLessonEvent(host, event)
                }
            }
        }

        if (pollJob?.isActive != true) {
            pollJob = serviceScope.launch {
                while (isActive) {
                    runCatching { host.pollOnLessonAndSync() }
                    delay(POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun handleLessonEvent(host: RainClassServiceHost, event: LessonEvent) {
        when (event) {
            is LessonEvent.ProblemUnlocked -> {
                if (!host.isNotifyEnabled()) return
                acquireBriefWakeLock()
                val openIntent = host.createOpenClassroomPendingIntent(this, event.sessionId)
                LessonNotificationHelper.postQuizAlert(
                    context = this,
                    smallIconRes = host.getSmallIconResId(),
                    event = event,
                    openClassroomIntent = openIntent,
                )
                ClassroomSoundPlayer.playAlert(
                    context = this,
                    tone = host.getAlertTone(),
                    volume = host.getNotifyVolume(),
                    vibrate = true,
                )
            }
            is LessonEvent.LessonFinished -> {
                if (!host.isNotifyEnabled()) return
                val openIntent = host.createOpenClassroomPendingIntent(this, null)
                LessonNotificationHelper.postLessonFinishedNotice(
                    context = this,
                    smallIconRes = host.getSmallIconResId(),
                    courseName = event.courseName,
                    openAppIntent = openIntent,
                )
            }
            else -> Unit
        }
    }

    private fun updateOngoingNotification(
        host: RainClassServiceHost,
        sessions: List<LiveClassSession>,
        connState: ConnectionState,
    ) {
        val primary = sessions.firstOrNull()
        val title = when {
            primary == null -> "RainClass Pro · 后台开课监听中"
            sessions.size == 1 -> "${primary.courseName} · ${connState.label}"
            else -> "${primary.courseName} 等 ${sessions.size} 门课 · ${connState.label}"
        }
        val subtitle = when {
            primary == null -> "每 25 秒自动检测开课信号，开课后秒连 WebSocket"
            primary.hasUnansweredActiveProblem ->
                "有待答新题！第 ${primary.teacherSlidePage}/${primary.totalSlideCount} 页 · 点击立即作答"
            else ->
                "老师第 ${primary.teacherSlidePage}/${primary.totalSlideCount} 页 · ${primary.wsStatusText.ifBlank { "长连接稳定" }}"
        }
        val openIntent = host.createOpenClassroomPendingIntent(this, primary?.sessionId)
        val notification = LessonNotificationHelper.buildMonitorNotification(
            context = this,
            smallIconRes = host.getSmallIconResId(),
            title = title,
            subtitle = subtitle,
            openAppIntent = openIntent,
            stopIntent = buildStopPendingIntent(),
        )
        runCatching {
            NotificationManagerCompat.from(this)
                .notify(LessonNotificationHelper.MONITOR_NOTIFICATION_ID, notification)
        }
    }

    private fun scheduleDelayedTestAlertInternal(delaySeconds: Int) {
        delayedTestJob?.cancel()
        delayedTestJob = serviceScope.launch {
            if (delaySeconds > 0) {
                delay(delaySeconds * 1000L)
            }
            val host = RainClassServiceRegistry.host
            val iconRes = host?.getSmallIconResId() ?: android.R.drawable.ic_dialog_info
            val openIntent = host?.createOpenClassroomPendingIntent(this@LessonMonitorService, null)
            val testEvent = LessonEvent.ProblemUnlocked(
                sessionId = "test_alert",
                lessonId = "test_alert",
                courseName = "模拟锁屏推题演练",
                problem = ClassroomProblem(
                    problemId = "sim_test_${System.currentTimeMillis()}",
                    slideIndex = 14,
                    type = QuestionType.SINGLE,
                    score = 2.0,
                    body = "【锁屏/后台通知自检】如果此刻您听到了提示音并看到了横幅通知，说明前台服务与强提醒通路完全正常！",
                    options = listOf(ProblemOption("A", "正常")),
                    unlockedAtMs = System.currentTimeMillis(),
                    limitSeconds = 60,
                ),
                slideTitle = "锁屏强提醒验证",
            )
            acquireBriefWakeLock()
            LessonNotificationHelper.postQuizAlert(
                context = this@LessonMonitorService,
                smallIconRes = iconRes,
                event = testEvent,
                openClassroomIntent = openIntent,
            )
            ClassroomSoundPlayer.playAlert(
                context = this@LessonMonitorService,
                tone = host?.getAlertTone() ?: com.rainclass.pro.core.model.ClassroomAlertTone.CRYSTAL_CHIME,
                volume = host?.getNotifyVolume() ?: 0.8f,
                vibrate = true,
            )
        }
    }

    private fun acquireBriefWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "RainClassPro:QuizAlertWakeLock",
            )
            wl.acquire(4_000L)
        }
    }

    private fun buildStopPendingIntent(): PendingIntent {
        val stopIntent = Intent(this, LessonMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            this,
            9001,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopSelfAndReset() {
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val ACTION_START = "com.rainclass.pro.action.START_MONITOR"
        private const val ACTION_STOP = "com.rainclass.pro.action.STOP_MONITOR"
        private const val ACTION_TEST_ALERT = "com.rainclass.pro.action.TEST_ALERT"
        private const val EXTRA_DELAY_SECONDS = "extra_delay_seconds"
        private const val POLL_INTERVAL_MS = 25_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startMonitoring(context: Context) {
            val intent = Intent(context.applicationContext, LessonMonitorService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stopMonitoring(context: Context) {
            val intent = Intent(context.applicationContext, LessonMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.applicationContext.startService(intent)
            }
        }

        fun scheduleDelayedTestAlert(context: Context, delaySeconds: Int = 5) {
            val intent = Intent(context.applicationContext, LessonMonitorService::class.java).apply {
                action = ACTION_TEST_ALERT
                putExtra(EXTRA_DELAY_SECONDS, delaySeconds)
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }
    }
}
