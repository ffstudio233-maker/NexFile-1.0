package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NexFileOApp
import com.example.R

class AudioPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "nexfileo_audio_playback"
        const val NOTIFICATION_ID = 4109
        const val ACTION_PLAY_PAUSE = "com.example.nexfileo.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.nexfileo.ACTION_NEXT"
        const val ACTION_PREV = "com.example.nexfileo.ACTION_PREV"
        const val ACTION_STOP = "com.example.nexfileo.ACTION_STOP"
        const val ACTION_UPDATE = "com.example.nexfileo.ACTION_UPDATE"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, AudioPlaybackService::class.java).apply { action = ACTION_UPDATE }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, AudioPlaybackService::class.java)) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = (applicationContext as? NexFileOApp)?.audioManager ?: return START_NOT_STICKY
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> manager.togglePlayPause()
            ACTION_NEXT -> manager.skipNext()
            ACTION_PREV -> manager.skipPrevious()
            ACTION_STOP -> {
                manager.stopPlayback()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        val state = manager.state.value
        val notification = buildNotification(
            title = state.currentTrack?.title ?: "NexFileO Audio",
            subtitle = if (state.isPlaying) "Playing · SAYEM_6T9 Player" else "Paused",
            isPlaying = state.isPlaying
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_playback),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for NexFileO background audio playback"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, subtitle: String, isPlaying: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prevPi = servicePi(ACTION_PREV, 1)
        val togglePi = servicePi(ACTION_PLAY_PAUSE, 2)
        val nextPi = servicePi(ACTION_NEXT, 3)
        val stopPi = servicePi(ACTION_STOP, 4)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPi)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                togglePi
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPi)
            .build()
    }

    private fun servicePi(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this,
        code,
        Intent(this, AudioPlaybackService::class.java).apply { this.action = action },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
