package com.example.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.R
import com.example.data.model.MessagePriority
import com.example.data.repository.ReaderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class SpeechQueueItem(
    val utteranceId: String = UUID.randomUUID().toString(),
    val messageId: Long?,
    val sourceApp: String,
    val title: String,
    val bodyPreview: String,
    val spokenText: String,
    val priority: MessagePriority = MessagePriority.NORMAL
)

data class LocaleOption(
    val tag: String,
    val displayLabel: String
)

data class SpeechEngineState(
    val isInitialized: Boolean = false,
    val isAvailable: Boolean = true,
    val isSpeaking: Boolean = false,
    val currentItem: SpeechQueueItem? = null,
    val pendingQueue: List<SpeechQueueItem> = emptyList(),
    val activeLocaleTag: String = "vi-VN",
    val availableLocales: List<LocaleOption> = defaultLocaleOptions(),
    val statusNote: String? = null
) {
    companion object {
        fun defaultLocaleOptions(): List<LocaleOption> = listOf(
            LocaleOption("vi-VN", "Tiếng Việt (VN)"),
            LocaleOption("en-US", "English (US)")
        )
    }
}

class SpeechEngineManager(
    context: Context
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val lock = Any()

    private var tts: TextToSpeech? = null
    private var currentSettings: ReaderSettings = ReaderSettings()
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false

    private val queue = ArrayDeque<SpeechQueueItem>()
    private var activeItem: SpeechQueueItem? = null

    private var onMessageSpokenCallback: ((Long) -> Unit)? = null

    private val _state = MutableStateFlow(SpeechEngineState())
    val state: StateFlow<SpeechEngineState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(appContext, this)
    }

    fun setOnMessageSpokenListener(listener: (Long) -> Unit) {
        onMessageSpokenCallback = listener
    }

    fun applySettings(settings: ReaderSettings) {
        synchronized(lock) {
            val localeChanged = currentSettings.selectedLocaleTag != settings.selectedLocaleTag
            currentSettings = settings
            val engine = tts
            if (_state.value.isInitialized && engine != null) {
                engine.setSpeechRate(settings.speechRate)
                engine.setPitch(settings.pitch)
                if (localeChanged) {
                    configureLocaleLocked(engine, settings.selectedLocaleTag)
                }
            }
        }
    }

    override fun onInit(status: Int) {
        synchronized(lock) {
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                activeItem = null
                queue.clear()
                _state.update {
                    it.copy(
                        isInitialized = true,
                        isAvailable = false,
                        isSpeaking = false,
                        currentItem = null,
                        pendingQueue = emptyList(),
                        statusNote = appContext.getString(R.string.tts_error_init)
                    )
                }
                return
            }

            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine.setSpeechRate(currentSettings.speechRate)
            engine.setPitch(currentSettings.pitch)

            val discoveredLocales = discoverLocalesLocked(engine)
            val resolvedTag = configureLocaleLocked(engine, currentSettings.selectedLocaleTag)

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    synchronized(lock) {
                        if (activeItem?.utteranceId == utteranceId) {
                            _state.update { it.copy(isSpeaking = true) }
                        }
                    }
                }

                override fun onDone(utteranceId: String?) {
                    handleUtteranceFinished(utteranceId, markAsRead = true)
                }

                @Deprecated("Deprecated in Android API")
                override fun onError(utteranceId: String?) {
                    handleUtteranceFinished(utteranceId, markAsRead = false)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    handleUtteranceFinished(utteranceId, markAsRead = false)
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    // Handled explicitly in stopAll() or skipCurrent()
                }
            })

            _state.update {
                it.copy(
                    isInitialized = true,
                    isAvailable = true,
                    activeLocaleTag = resolvedTag,
                    availableLocales = discoveredLocales,
                    statusNote = if (!resolvedTag.equals(currentSettings.selectedLocaleTag, ignoreCase = true)) {
                        appContext.getString(R.string.tts_fallback_locale_note)
                    } else {
                        null
                    }
                )
            }

            // If messages were enqueued while TTS was still initializing (e.g. cold-start Share), speak now!
            if (activeItem == null && queue.isNotEmpty()) {
                speakNextLocked()
            }
        }
    }

    fun enqueue(item: SpeechQueueItem, interruptCurrent: Boolean = false) {
        if (item.spokenText.isBlank()) return
        synchronized(lock) {
            if (interruptCurrent || item.priority == MessagePriority.URGENT) {
                if (activeItem != null) {
                    tts?.stop()
                    activeItem = null
                }
                queue.addFirst(item)
            } else {
                queue.addLast(item)
            }

            publishQueueLocked()

            if (_state.value.isInitialized && _state.value.isAvailable && activeItem == null) {
                speakNextLocked()
            }
        }
    }

    fun skipCurrent() {
        synchronized(lock) {
            val finishedId = activeItem?.messageId
            tts?.stop()
            activeItem = null
            if (finishedId != null) {
                onMessageSpokenCallback?.invoke(finishedId)
            }
            if (queue.isNotEmpty()) {
                speakNextLocked()
            } else {
                abandonAudioFocusLocked()
                publishQueueLocked()
            }
        }
    }

    fun stopAll() {
        synchronized(lock) {
            tts?.stop()
            activeItem = null
            queue.clear()
            abandonAudioFocusLocked()
            publishQueueLocked()
        }
    }

    fun shutdown() {
        synchronized(lock) {
            tts?.stop()
            tts?.shutdown()
            tts = null
            activeItem = null
            queue.clear()
            abandonAudioFocusLocked()
        }
    }

    private fun handleUtteranceFinished(utteranceId: String?, markAsRead: Boolean) {
        var completedMessageId: Long? = null
        synchronized(lock) {
            if (activeItem?.utteranceId != utteranceId) return
            if (markAsRead) {
                completedMessageId = activeItem?.messageId
            }
            activeItem = null
            if (queue.isNotEmpty()) {
                speakNextLocked()
            } else {
                abandonAudioFocusLocked()
                publishQueueLocked()
            }
        }
        completedMessageId?.let { id ->
            onMessageSpokenCallback?.invoke(id)
        }
    }

    private fun speakNextLocked() {
        val engine = tts ?: return
        if (!_state.value.isAvailable) return
        val next = queue.removeFirstOrNull()
        if (next == null) {
            activeItem = null
            abandonAudioFocusLocked()
            publishQueueLocked()
            return
        }

        requestAudioFocusLocked()
        activeItem = next
        engine.setSpeechRate(currentSettings.speechRate)
        engine.setPitch(currentSettings.pitch)

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, next.utteranceId)
        }

        val result = engine.speak(
            next.spokenText,
            TextToSpeech.QUEUE_FLUSH,
            params,
            next.utteranceId
        )

        if (result == TextToSpeech.ERROR) {
            activeItem = null
            abandonAudioFocusLocked()
        }
        publishQueueLocked()
    }

    private fun publishQueueLocked() {
        _state.update {
            it.copy(
                isSpeaking = activeItem != null,
                currentItem = activeItem,
                pendingQueue = queue.toList()
            )
        }
    }

    private fun configureLocaleLocked(engine: TextToSpeech, desiredTag: String): String {
        val desiredLocale = Locale.forLanguageTag(desiredTag)
        val res = engine.setLanguage(desiredLocale)
        if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
            return desiredLocale.toLanguageTag()
        }

        val fallbackLocale = Locale.getDefault()
        val fallbackRes = engine.setLanguage(fallbackLocale)
        if (fallbackRes != TextToSpeech.LANG_MISSING_DATA && fallbackRes != TextToSpeech.LANG_NOT_SUPPORTED) {
            return fallbackLocale.toLanguageTag()
        }

        engine.setLanguage(Locale.US)
        return "en-US"
    }

    private fun discoverLocalesLocked(engine: TextToSpeech): List<LocaleOption> {
        val candidates = listOf(
            "vi-VN" to "Tiếng Việt (VN)",
            "en-US" to "English (US)",
            "en-GB" to "English (UK)",
            "ja-JP" to "日本語 (JP)",
            "ko-KR" to "한국어 (KR)",
            "zh-CN" to "中文 (CN)"
        )
        val supported = mutableListOf<LocaleOption>()
        for ((tag, label) in candidates) {
            val availability = engine.isLanguageAvailable(Locale.forLanguageTag(tag))
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                supported += LocaleOption(tag, label)
            }
        }
        if (supported.none { it.tag == "vi-VN" }) {
            supported.add(0, LocaleOption("vi-VN", "Tiếng Việt (VN)"))
        }
        return supported.ifEmpty { SpeechEngineState.defaultLocaleOptions() }
    }

    private fun requestAudioFocusLocked() {
        if (hasAudioFocus || audioManager == null) return
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { /* transient speech */ }
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        hasAudioFocus = granted
    }

    private fun abandonAudioFocusLocked() {
        if (!hasAudioFocus || audioManager == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
        hasAudioFocus = false
    }
}
