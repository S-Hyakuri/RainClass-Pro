package com.rainclass.pro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.rainclass.pro.ui.MainViewModel
import com.rainclass.pro.ui.RainClassApp

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.provideFactory((application as RainClassApplication).container.repository)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            mainViewModel.showSnackbar("未授予通知权限，后台/锁屏推题弹窗可能无法显示")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)
        setContent {
            RainClassApp(
                viewModel = mainViewModel,
                onEnsureNotificationPermission = ::ensureNotificationPermission,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_CLASSROOM, false) == true) {
            val sessionId = intent.getStringExtra(EXTRA_CLASSROOM_SESSION_ID)
            mainViewModel.handleNotificationOpenClassroom(sessionId)
            intent.removeExtra(EXTRA_OPEN_CLASSROOM)
        }
        if (BuildConfig.DEBUG) {
            val debugAiMode = intent?.getStringExtra(EXTRA_DEBUG_AI_PREVIEW)
            if (!debugAiMode.isNullOrBlank()) {
                mainViewModel.applyDebugAiPreviewState(debugAiMode)
                intent.removeExtra(EXTRA_DEBUG_AI_PREVIEW)
            }
        }
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_OPEN_CLASSROOM = "extra_open_classroom"
        const val EXTRA_CLASSROOM_SESSION_ID = "extra_classroom_session_id"
        const val EXTRA_DEBUG_AI_PREVIEW = "extra_debug_ai_preview"
    }
}
