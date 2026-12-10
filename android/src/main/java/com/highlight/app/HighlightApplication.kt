package com.highlight.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.highlight.app.data.ProjectRepository

class HighlightApplication : Application() {
    val repository: ProjectRepository by lazy { ProjectRepository(this) }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "On-device transcription",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shows progress while Highlight transcribes a selected video on this phone." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object { const val CHANNEL_ID = "highlight_transcription" }
}

