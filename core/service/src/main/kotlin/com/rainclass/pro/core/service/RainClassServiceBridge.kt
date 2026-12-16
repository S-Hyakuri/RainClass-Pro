package com.rainclass.pro.core.service

import android.app.PendingIntent
import android.content.Context
import com.rainclass.pro.core.model.ClassroomAlertTone
import com.rainclass.pro.core.network.live.LessonSessionManager

/**
 * Decouples `:core:service` from `:app` so [LessonMonitorService] can observe live sessions,
 * trigger periodic `on-lesson` polling, and build deep-link intents without circular module deps.
 */
interface RainClassServiceHost {
    val lessonSessionManager: LessonSessionManager
    fun isNotifyEnabled(): Boolean
    fun getNotifyVolume(): Float
    fun getAlertTone(): ClassroomAlertTone
    fun getSmallIconResId(): Int
    fun createOpenClassroomPendingIntent(context: Context, sessionId: String?): PendingIntent
    suspend fun pollOnLessonAndSync()
}

object RainClassServiceRegistry {
    @Volatile
    var host: RainClassServiceHost? = null
}
