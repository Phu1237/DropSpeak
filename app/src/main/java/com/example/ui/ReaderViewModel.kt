package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.ReceivedMessageEntity
import com.example.data.model.MessageChannel
import com.example.data.model.MessagePriority
import com.example.data.repository.MessageRepository
import com.example.data.repository.ReaderSettings
import com.example.data.repository.SettingsRepository
import com.example.intake.IncomingMessageCoordinator
import com.example.speech.SpeechEngineManager
import com.example.speech.SpeechEngineState
import com.example.speech.SpeechFormatter
import com.example.speech.SpeechQueueItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeedFilter {
    ALL,
    PINNED
}

enum class AppTab {
    FEED,
    CONNECT,
    VOICE
}

data class ReaderUiState(
    val messages: List<ReceivedMessageEntity> = emptyList(),
    val filteredMessages: List<ReceivedMessageEntity> = emptyList(),
    val selectedFilter: FeedFilter = FeedFilter.ALL,
    val searchQuery: String = "",
    val settings: ReaderSettings = ReaderSettings(),
    val speechState: SpeechEngineState = SpeechEngineState(),
    val selectedDetailMessage: ReceivedMessageEntity? = null
)

class ReaderViewModel(
    private val appContext: Context,
    private val messageRepository: MessageRepository,
    private val settingsRepository: SettingsRepository,
    private val speechEngine: SpeechEngineManager,
    private val incomingCoordinator: IncomingMessageCoordinator
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(FeedFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val selectedDetailId = MutableStateFlow<Long?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val filterAndQueryFlow = combine(
        selectedFilter,
        searchQuery,
        selectedDetailId
    ) { filter, query, detailId ->
        Triple(filter, query, detailId)
    }

    val uiState: StateFlow<ReaderUiState> = combine(
        messageRepository.allMessages,
        settingsRepository.settingsFlow,
        speechEngine.state,
        filterAndQueryFlow
    ) { messages, settings, speechState, filterState ->
        val (filter, query, detailId) = filterState
        val trimmedQuery = query.trim()

        val filtered = messages.filter { msg ->
            val matchesFilter = when (filter) {
                FeedFilter.ALL -> true
                FeedFilter.PINNED -> msg.isPinned
            }
            val matchesQuery = if (trimmedQuery.isEmpty()) {
                true
            } else {
                msg.sourceApp.contains(trimmedQuery, ignoreCase = true) ||
                    msg.title.contains(trimmedQuery, ignoreCase = true) ||
                    msg.body.contains(trimmedQuery, ignoreCase = true)
            }
            matchesFilter && matchesQuery
        }

        ReaderUiState(
            messages = messages,
            filteredMessages = filtered,
            selectedFilter = filter,
            searchQuery = query,
            settings = settings,
            speechState = speechState,
            selectedDetailMessage = detailId?.let { id -> messages.firstOrNull { it.id == id } }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReaderUiState()
    )

    fun onIncomingMessage(
        incoming: ReceivedMessageEntity,
        forceSpeak: Boolean = false
    ) {
        viewModelScope.launch {
            val result = incomingCoordinator.ingestMessage(
                incoming = incoming,
                forceSpeak = forceSpeak,
                startPlaybackService = false
            )
            _snackbarEvents.tryEmit(
                appContext.getString(R.string.snackbar_received_format, result.savedMessage.sourceApp)
            )
        }
    }

    fun ingestFromClipboard(clipboardText: String?) {
        val cleaned = clipboardText?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            _snackbarEvents.tryEmit(appContext.getString(R.string.snackbar_clipboard_empty))
            return
        }
        val firstLine = cleaned.lineSequence().firstOrNull()?.trim().orEmpty()
        val hasSeparateTitle = cleaned.contains('\n') && firstLine.length in 3..80
        val entity = ReceivedMessageEntity(
            sourceApp = appContext.getString(R.string.source_clipboard),
            title = if (hasSeparateTitle) firstLine else "",
            body = if (hasSeparateTitle) cleaned.substringAfter('\n').trim().ifEmpty { cleaned } else cleaned,
            channelKey = MessageChannel.CLIPBOARD.storageKey,
            priorityKey = MessagePriority.NORMAL.storageKey
        )
        onIncomingMessage(entity, forceSpeak = !uiState.value.settings.quietMode)
    }

    fun submitQuickDispatch(
        source: String,
        title: String,
        body: String,
        isUrgent: Boolean
    ) {
        val trimmedBody = body.trim()
        val trimmedTitle = title.trim()
        if (trimmedBody.isEmpty() && trimmedTitle.isEmpty()) return

        val entity = ReceivedMessageEntity(
            sourceApp = source.trim().ifEmpty { appContext.getString(R.string.source_quick_test) },
            title = trimmedTitle,
            body = trimmedBody.ifEmpty { trimmedTitle },
            channelKey = MessageChannel.MANUAL.storageKey,
            priorityKey = if (isUrgent) MessagePriority.URGENT.storageKey else MessagePriority.NORMAL.storageKey
        )
        onIncomingMessage(entity, forceSpeak = true)
    }

    fun playMessage(message: ReceivedMessageEntity) {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            speakMessageEntity(
                message = message,
                settings = settings,
                interruptCurrent = true
            )
        }
    }

    fun stopSpeaking() {
        speechEngine.stopAll()
    }

    fun skipCurrent() {
        speechEngine.skipCurrent()
    }

    fun cycleQuickSpeed() {
        val presets = listOf(0.85f, 1.0f, 1.25f, 1.5f)
        val current = uiState.value.settings.speechRate
        val next = presets.firstOrNull { it > current + 0.05f } ?: presets.first()
        updateSpeechRate(next)
    }

    fun testVoiceSample() {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val isVietnamese = settings.selectedLocaleTag.startsWith("vi", ignoreCase = true)
            val sample = ReceivedMessageEntity(
                id = -1L,
                sourceApp = "DropSpeak",
                title = if (isVietnamese) "Kiểm tra giọng đọc" else "Voice check",
                body = if (isVietnamese) {
                    "Xin chào! Đây là giọng đọc thông báo tự động ở tốc độ hiện tại. Bạn có thể chia sẻ nội dung từ bất kỳ ứng dụng nào để nghe ngay."
                } else {
                    "Hello! This is your spoken alert voice at the current speed. Share text from any app to hear it read aloud automatically."
                },
                channelKey = MessageChannel.MANUAL.storageKey
            )
            val spoken = SpeechFormatter.formatForNotificationSpeech(sample, settings)
            speechEngine.enqueue(
                SpeechQueueItem(
                    messageId = null,
                    sourceApp = sample.sourceApp,
                    title = sample.title,
                    bodyPreview = sample.body,
                    spokenText = spoken,
                    priority = MessagePriority.NORMAL
                ),
                interruptCurrent = true
            )
        }
    }

    fun setFilter(filter: FeedFilter) {
        selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openMessageDetail(messageId: Long) {
        selectedDetailId.value = messageId
    }

    fun closeMessageDetail() {
        selectedDetailId.value = null
    }

    fun togglePin(messageId: Long) {
        viewModelScope.launch {
            messageRepository.togglePin(messageId)
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch {
            if (uiState.value.speechState.currentItem?.messageId == messageId) {
                speechEngine.skipCurrent()
            }
            if (selectedDetailId.value == messageId) {
                selectedDetailId.value = null
            }
            messageRepository.deleteMessage(messageId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            messageRepository.clearUnpinnedHistory()
            _snackbarEvents.tryEmit(appContext.getString(R.string.snackbar_cleared_history))
        }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepository.updateSpeechRate(rate) }
    }

    fun updatePitch(pitch: Float) {
        viewModelScope.launch { settingsRepository.updatePitch(pitch) }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAutoSpeak(enabled) }
    }

    fun updateAnnouncePrefix(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAnnouncePrefix(enabled) }
    }

    fun updateShortenLinks(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateShortenLinks(enabled) }
    }

    fun updateQuietMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateQuietMode(enabled)
            if (enabled) {
                speechEngine.stopAll()
            }
        }
    }

    fun updateSelectedLocale(tag: String) {
        viewModelScope.launch { settingsRepository.updateSelectedLocale(tag) }
    }

    fun updateMaxSpokenChars(maxChars: Int) {
        viewModelScope.launch { settingsRepository.updateMaxSpokenChars(maxChars) }
    }

    fun notifyMessage(text: String) {
        _snackbarEvents.tryEmit(text)
    }

    private fun speakMessageEntity(
        message: ReceivedMessageEntity,
        settings: ReaderSettings,
        interruptCurrent: Boolean
    ) {
        incomingCoordinator.speakMessage(
            message = message,
            settings = settings,
            interruptCurrent = interruptCurrent
        )
    }

    class Factory(
        private val appContext: Context,
        private val messageRepository: MessageRepository,
        private val settingsRepository: SettingsRepository,
        private val speechEngine: SpeechEngineManager,
        private val incomingCoordinator: IncomingMessageCoordinator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ReaderViewModel::class.java)) {
                return ReaderViewModel(
                    appContext,
                    messageRepository,
                    settingsRepository,
                    speechEngine,
                    incomingCoordinator
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
