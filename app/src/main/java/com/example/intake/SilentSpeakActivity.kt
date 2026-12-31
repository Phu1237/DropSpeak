package com.example.intake

import android.app.Activity
import android.os.Build
import android.os.Bundle
import com.example.DropSpeakApplication
import com.example.speech.SpeechPlaybackService

/**
 * Invisible, no-UI intake activity that receives Share, Process Text, Deep Link, and
 * ACTION_SPEAK intents from other apps, triggers immediate background TTS playback,
 * and finishes right away so the user never leaves their current app.
 */
class SilentSpeakActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        disableTransitions()
        super.onCreate(savedInstanceState)

        val parsed = IncomingIntentParser.parse(
            context = this,
            intent = intent,
            referrer = referrer
        )

        if (parsed != null) {
            // Start the playback keep-alive service while this activity is in the foreground
            // so Android does not freeze the process after finish().
            SpeechPlaybackService.startForIncoming(this)
            val coordinator = (application as DropSpeakApplication).container.incomingCoordinator
            coordinator.ingestMessageAsync(
                incoming = parsed,
                forceSpeak = false,
                startPlaybackService = false
            )
        }

        finish()
        disableTransitions()
    }

    private fun disableTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
