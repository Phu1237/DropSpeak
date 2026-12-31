package com.example.intake

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DropSpeakApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * BroadcastReceiver allowing automation tools (Tasker, MacroDroid, ADB, or other apps)
 * to send [IncomingIntentParser.ACTION_SPEAK] broadcasts directly without launching any UI.
 */
class SilentSpeakReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val parsed = IncomingIntentParser.parse(
            context = context,
            intent = intent,
            referrer = null
        ) ?: return

        val app = context.applicationContext as? DropSpeakApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.incomingCoordinator.ingestMessage(
                    incoming = parsed,
                    forceSpeak = false,
                    startPlaybackService = true
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
