package com.rainclass.pro.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.rainclass.pro.core.model.LessonEvent
import com.rainclass.pro.core.model.ProblemTiming

/**
 * Manages RainClass Pro's two notification channels:
 * 1) Silent low-priority ongoing foreground monitor notification (`rainclass_live_monitor`)
 * 2) High-priority heads-up & lock-screen visible quiz alert notification (`rainclass_quiz_alert_v2`)
 */
object LessonNotificationHelper {

    const val CHANNEL_MONITOR_ID = "rainclass_live_monitor"
    const val CHANNEL_QUIZ_ALERT_ID = "rainclass_quiz_alert_v2"

    const val MONITOR_NOTIFICATION_ID = 3001
    private const val QUIZ_NOTIFICATION_BASE_ID = 3100

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR_ID,
            "实时课堂后台保活",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "保持雨课堂原生 WebSocket 长连接与自动开课检测在后台稳定运行"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val quizChannel = NotificationChannel(
            CHANNEL_QUIZ_ALERT_ID,
            "课堂推题强提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "老师推送随堂测验时在后台与锁屏界面立即强提醒"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableLights(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 120, 240, 120, 320)
            // Custom audio is driven by ClassroomSoundPlayer so volume & tone changes take effect immediately
            setSound(null, null)
        }

        nm.createNotificationChannel(monitorChannel)
        nm.createNotificationChannel(quizChannel)
    }

    fun buildMonitorNotification(
        context: Context,
        smallIconRes: Int,
        title: String,
        subtitle: String,
        openAppIntent: PendingIntent?,
        stopIntent: PendingIntent,
    ): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_MONITOR_ID)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .apply {
                if (openAppIntent != null) setContentIntent(openAppIntent)
            }
            .addAction(
                0,
                "停止监听",
                stopIntent,
            )
            .build()
    }

    fun postQuizAlert(
        context: Context,
        smallIconRes: Int,
        event: LessonEvent.ProblemUnlocked,
        openClassroomIntent: PendingIntent?,
    ) {
        ensureChannels(context)
        val prob = event.problem
        val limitText = if (prob.limitSeconds > 0) {
            "限时 ${ProblemTiming.formatCountdown(prob.limitSeconds)}"
        } else {
            "不限时"
        }
        val scoreText = if (prob.score > 0) {
            if (prob.score % 1.0 == 0.0) "${prob.score.toInt()}分" else "${prob.score}分"
        } else {
            "随堂题"
        }
        val title = "新随堂测验 · ${event.courseName}"
        val summary = "[${prob.type.label} · $scoreText · $limitText] ${prob.body}"

        val notification = NotificationCompat.Builder(context, CHANNEL_QUIZ_ALERT_ID)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
            .apply {
                if (openClassroomIntent != null) {
                    setContentIntent(openClassroomIntent)
                    addAction(0, "立即作答", openClassroomIntent)
                }
            }
            .build()

        val notifId = QUIZ_NOTIFICATION_BASE_ID + (prob.problemId.hashCode() and 0x7FFF) % 500
        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    fun postLessonFinishedNotice(
        context: Context,
        smallIconRes: Int,
        courseName: String,
        openAppIntent: PendingIntent?,
    ) {
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_MONITOR_ID)
            .setSmallIcon(smallIconRes)
            .setContentTitle("课堂已结束 · $courseName")
            .setContentText("本节实时 PPT 已自动缓存至本地课件库，可随时回顾")
            .setAutoCancel(true)
            .apply {
                if (openAppIntent != null) setContentIntent(openAppIntent)
            }
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(MONITOR_NOTIFICATION_ID + 1, notification)
        }
    }
}
