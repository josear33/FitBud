package com.fitbud.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.fitbud.core.wearable.WearOsMessageCodec
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * Keeps Wear OS Health Services active in background during workouts.
 */
class WearTelemetryForegroundService : Service() {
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
        val notification =
            Notification
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("FitBud Wear")
                .setContentText("Midendo frecuencia cardíaca")
                .setOngoing(true)
                .build()

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH,
            )
        } catch (_: SecurityException) {
            stopSelf()
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "FitBud Wear Telemetry",
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "fitbud_wear_telemetry"
        private const val NOTIFICATION_ID = 5001
        private const val ACTION_START = "com.fitbud.wear.ACTION_START"
        private const val ACTION_STOP = "com.fitbud.wear.ACTION_STOP"
        private const val EXTRA_SESSION_ID = "extra_session_id"

        fun start(
            context: Context,
            sessionId: String,
        ) {
            val intent =
                Intent(context, WearTelemetryForegroundService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_SESSION_ID, sessionId)
                }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent =
                Intent(context, WearTelemetryForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
            context.startService(intent)
        }
    }
}

/**
 * Listens for phone workout lifecycle commands (`START`, `PAUSE`, `RESUME`, `STOP`, `PING`).
 */
class WearControlListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        val payload = messageEvent.data.toString(Charsets.UTF_8)
        runCatching { WearOsMessageCodec.decodeCommand(payload) }.onSuccess { cmd ->
            WearTelemetryEngine.getInstance(applicationContext).handleControlCommand(cmd)
        }
    }
}
