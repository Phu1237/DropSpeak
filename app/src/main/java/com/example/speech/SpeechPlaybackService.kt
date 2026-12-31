package com.example.speech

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
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.DropSpeakApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Short-lived foreground mediaPlayback service that prevents Android from freezing the
 * app process while TTS initializes and speaks content received silently from other apps.
 * Stops itself automatically as soon as the speech queue finishes.
 */
class SpeechPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var lastActivityTimestampMs: Long = 0L

    private val speechEngine: SpeechEngineManager
        get() = (application as DropSpeakApplication).container.speechEngine

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                speechEngine.stopAll()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }

            ACTION_SKIP -> {
                speechEngine.skipCurrent()
                return START_NOT_STICKY
            }

            ACTION_STOP_IF_IDLE -> {
                val state = speechEngine.state.value
                if (!state.isSpeaking && state.pendingQueue.isEmpty()) {
                    stopForegroundAndSelf()
                }
                return START_NOT_STICKY
            }
        }

        lastActivityTimestampMs = System.currentTimeMillis()
        ensureNotificationChannel()
        val notification = buildNotification(speechEngine.state.value)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        startMonitoringSpeechState()
        return START_NOT_STICKY
    }

    private fun startMonitoringSpeechState() {
        if (monitorJob?.isActive == true) return

        monitorJob = serviceScope.launch {
            var hasObservedSpeech = false
            launch {
                speechEngine.state.collect { state ->
                    val hasWork = state.isSpeaking || state.pendingQueue.isNotEmpty()
                    if (hasWork) {
                        hasObservedSpeech = true
                        lastActivityTimestampMs = System.currentTimeMillis()
                        updateNotification(state)
                    } else if (state.isInitialized && (!state.isAvailable || hasObservedSpeech)) {
                        stopForegroundAndSelf()
                    }
                }
            }

            // Safety watcher: if TTS never receives any item (e.g., quiet mode or empty text),
            // stop cleanly after a brief grace window.
            while (true) {
                delay(IDLE_POLL_INTERVAL_MS)
                val state = speechEngine.state.value
                val hasWork = state.isSpeaking || state.pendingQueue.isNotEmpty()
                if (hasWork) {
                    lastActivityTimestampMs = System.currentTimeMillis()
                    continue
                }
                val elapsedMs = System.currentTimeMillis() - lastActivityTimestampMs
                val shouldTimeout = if (state.isInitialized) {
                    elapsedMs >= IDLE_GRACE_MS
                } else {
                    elapsedMs >= INIT_TIMEOUT_MS
                }
                if (shouldTimeout) {
                    stopForegroundAndSelf()
                    break
                }
            }
        }
    }

    private fun stopForegroundAndSelf() {
        monitorJob?.cancel()
        monitorJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_playback_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_playback_desc)
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(state: SpeechEngineState) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: SpeechEngineState): Notification {
        val current = state.currentItem ?: state.pendingQueue.firstOrNull()
        val title = if (current != null) {
            getString(R.string.notification_speaking_title, current.sourceApp)
        } else {
            getString(R.string.notification_preparing_title)
        }
        val contentText = current?.let { item ->
            if (item.title.isNotBlank()) "${item.title}: ${item.bodyPreview}" else item.bodyPreview
        } ?: getString(R.string.status_speaking)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SpeechPlaybackService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_speaker)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                0,
                getString(R.string.notification_action_stop),
                stopPendingIntent
            )

        if (state.pendingQueue.isNotEmpty()) {
            val skipIntent = Intent(this, SpeechPlaybackService::class.java).apply {
                action = ACTION_SKIP
            }
            val skipPendingIntent = PendingIntent.getService(
                this,
                2,
                skipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                getString(R.string.notification_action_skip),
                skipPendingIntent
            )
        }

        return builder.build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "dropspeak_background_playback"
        private const val NOTIFICATION_ID = 4102
        private const val IDLE_POLL_INTERVAL_MS = 400L
        private const val IDLE_GRACE_MS = 1200L
        private const val INIT_TIMEOUT_MS = 8000L

        const val ACTION_KEEP_ALIVE = "com.phu1237.dropspeak.action.KEEP_ALIVE"
        const val ACTION_STOP = "com.phu1237.dropspeak.action.STOP"
        const val ACTION_SKIP = "com.phu1237.dropspeak.action.SKIP"
        const val ACTION_STOP_IF_IDLE = "com.phu1237.dropspeak.action.STOP_IF_IDLE"

        fun startForIncoming(context: Context): Boolean {
            return try {
                val intent = Intent(context, SpeechPlaybackService::class.java).apply {
                    action = ACTION_KEEP_ALIVE
                }
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stopIfIdle(context: Context) {
            try {
                val intent = Intent(context, SpeechPlaybackService::class.java).apply {
                    action = ACTION_STOP_IF_IDLE
                }
                context.startService(intent)
            } catch (_: Exception) {
                // Service is not running or cannot be started in background; nothing to stop.
            }
        }
    }
}
