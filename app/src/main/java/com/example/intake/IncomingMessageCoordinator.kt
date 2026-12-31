package com.example.intake

import android.content.Context
import com.example.data.local.ReceivedMessageEntity
import com.example.data.model.MessagePriority
import com.example.data.repository.MessageRepository
import com.example.data.repository.ReaderSettings
import com.example.data.repository.SettingsRepository
import com.example.speech.SpeechEngineManager
import com.example.speech.SpeechFormatter
import com.example.speech.SpeechPlaybackService
import com.example.speech.SpeechQueueItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application-scoped coordinator that persists incoming messages, keeps speech settings
 * synchronized with [SpeechEngineManager], and triggers TTS playback even when MainActivity
 * is never opened.
 */
class IncomingMessageCoordinator(
    private val appContext: Context,
    private val messageRepository: MessageRepository,
    private val settingsRepository: SettingsRepository,
    private val speechEngine: SpeechEngineManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                speechEngine.applySettings(settings)
            }
        }
    }

    suspend fun ingestMessage(
        incoming: ReceivedMessageEntity,
        forceSpeak: Boolean = false,
        startPlaybackService: Boolean = false
    ): IngestResult {
        val savedId = messageRepository.insertMessage(incoming)
        val saved = incoming.copy(id = savedId)
        val settings = settingsRepository.settingsFlow.first()

        // Ensure the latest persisted voice settings are applied before speaking on cold start.
        speechEngine.applySettings(settings)

        val shouldSpeak = forceSpeak || (settings.autoSpeakOnReceive && !settings.quietMode)
        if (shouldSpeak) {
            if (startPlaybackService) {
                SpeechPlaybackService.startForIncoming(appContext)
            }
            speakMessage(
                message = saved,
                settings = settings,
                interruptCurrent = saved.priority == MessagePriority.URGENT
            )
        } else {
            SpeechPlaybackService.stopIfIdle(appContext)
        }

        return IngestResult(
            savedMessage = saved,
            spoken = shouldSpeak
        )
    }

    fun ingestMessageAsync(
        incoming: ReceivedMessageEntity,
        forceSpeak: Boolean = false,
        startPlaybackService: Boolean = false,
        onComplete: ((IngestResult) -> Unit)? = null
    ) {
        scope.launch {
            val result = ingestMessage(
                incoming = incoming,
                forceSpeak = forceSpeak,
                startPlaybackService = startPlaybackService
            )
            onComplete?.invoke(result)
        }
    }

    fun speakMessage(
        message: ReceivedMessageEntity,
        settings: ReaderSettings,
        interruptCurrent: Boolean
    ) {
        val spokenText = SpeechFormatter.formatForNotificationSpeech(message, settings)
        speechEngine.enqueue(
            SpeechQueueItem(
                messageId = message.id,
                sourceApp = message.sourceApp,
                title = message.title,
                bodyPreview = message.body,
                spokenText = spokenText,
                priority = message.priority
            ),
            interruptCurrent = interruptCurrent
        )
    }
}

data class IngestResult(
    val savedMessage: ReceivedMessageEntity,
    val spoken: Boolean
)
