package com.fitbud.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.fitbud.app.MainActivity

/**
 * Keeps BLE machine polling, Wear OS telemetry ingestion, and Room batch persistence alive
 * while the workout is running in background or with screen locked.
 */
class WorkoutForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: DEFAULT_TITLE
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: DEFAULT_SUBTITLE
        val notification = buildNotification(title, subtitle)

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH,
            )
        } catch (_: SecurityException) {
            try {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                )
            } catch (_: SecurityException) {
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "FitBud Entrenamiento Activo",
                    NotificationManager.IMPORTANCE_LOW,
                )
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
    ): Notification {
        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        return Notification
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "fitbud_active_workout"
        private const val NOTIFICATION_ID = 4001
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val ACTION_START_OR_UPDATE = "com.fitbud.app.ACTION_WORKOUT_UPDATE"
        private const val ACTION_STOP = "com.fitbud.app.ACTION_WORKOUT_STOP"
        private const val DEFAULT_TITLE = "FitBud · Entrenamiento en curso"
        private const val DEFAULT_SUBTITLE = "Sensores activos en segundo plano"

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
        ) {
            val intent =
                Intent(context, WorkoutForegroundService::class.java).apply {
                    action = ACTION_START_OR_UPDATE
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_SUBTITLE, subtitle)
                }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent =
                Intent(context, WorkoutForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
            context.startService(intent)
        }
    }
}
