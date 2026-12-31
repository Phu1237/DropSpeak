package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ReceivedMessageEntity
import com.example.data.repository.ReaderSettings
import com.example.speech.SpeechFormatter
import com.example.ui.components.formatRelativeTime
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.VoiceSettingsScreen

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        tab = AppTab.FEED,
        labelRes = R.string.nav_feed,
        selectedIcon = Icons.Filled.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsNone,
        testTag = "nav_tab_feed"
    ),
    NavDestination(
        tab = AppTab.CONNECT,
        labelRes = R.string.nav_connect,
        selectedIcon = Icons.Filled.Hub,
        unselectedIcon = Icons.Outlined.Hub,
        testTag = "nav_tab_connect"
    ),
    NavDestination(
        tab = AppTab.VOICE,
        labelRes = R.string.nav_voice,
        selectedIcon = Icons.Filled.RecordVoiceOver,
        unselectedIcon = Icons.Outlined.RecordVoiceOver,
        testTag = "nav_tab_voice"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropSpeakApp(
    viewModel: ReaderViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.FEED) }
    var showQuickComposeSheet by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = currentTab != AppTab.FEED) {
        currentTab = AppTab.FEED
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val copyToClipboard: (String) -> Unit = remember(context) {
        { text ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
            viewModel.notifyMessage(context.getString(R.string.snackbar_copied))
        }
    }

    val readClipboard: () -> Unit = remember(context) {
        {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(context)
                ?.toString()
            viewModel.ingestFromClipboard(clipText)
        }
    }

    val launchDeepLinkTest: (String) -> Unit = remember(context) {
        { uriString ->
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                    `package` = context.packageName
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                viewModel.notifyMessage(context.getString(R.string.snackbar_deeplink_failed))
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    NavTabIcon(
                                        dest = dest,
                                        selected = selected
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    NavTabIcon(
                                        dest = dest,
                                        selected = selected
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.FEED -> {
                            FeedScreen(
                                uiState = uiState,
                                onPasteClipboard = readClipboard,
                                onOpenQuickCompose = { showQuickComposeSheet = true },
                                onStopSpeaking = viewModel::stopSpeaking,
                                onSkipCurrent = viewModel::skipCurrent,
                                onToggleQuietMode = {
                                    viewModel.updateQuietMode(!uiState.settings.quietMode)
                                },
                                onCycleSpeed = viewModel::cycleQuickSpeed,
                                onSearchChange = viewModel::setSearchQuery,
                                onFilterSelect = viewModel::setFilter,
                                onSelectMessage = { viewModel.openMessageDetail(it.id) },
                                onPlayOrStopMessage = { msg ->
                                    val isCurrent = uiState.speechState.isSpeaking &&
                                        uiState.speechState.currentItem?.messageId == msg.id
                                    if (isCurrent) {
                                        viewModel.stopSpeaking()
                                    } else {
                                        viewModel.playMessage(msg)
                                    }
                                },
                                onTogglePin = viewModel::togglePin,
                                onCopyMessage = { msg ->
                                    val combined = listOf(msg.title, msg.body)
                                        .filter { it.isNotBlank() }
                                        .joinToString("\n")
                                    copyToClipboard(combined)
                                },
                                onDeleteMessage = viewModel::deleteMessage,
                                onClearHistory = viewModel::clearHistory
                            )
                        }

                        AppTab.CONNECT -> {
                            ConnectScreen(
                                onSubmitQuickDispatch = { source, title, body, urgent ->
                                    viewModel.submitQuickDispatch(source, title, body, urgent)
                                    currentTab = AppTab.FEED
                                },
                                onCopyText = copyToClipboard,
                                onTestDeepLink = { uri ->
                                    launchDeepLinkTest(uri)
                                    currentTab = AppTab.FEED
                                }
                            )
                        }

                        AppTab.VOICE -> {
                            VoiceSettingsScreen(
                                settings = uiState.settings,
                                speechState = uiState.speechState,
                                onSpeechRateChange = viewModel::updateSpeechRate,
                                onPitchChange = viewModel::updatePitch,
                                onSelectLocale = viewModel::updateSelectedLocale,
                                onAutoSpeakChange = viewModel::updateAutoSpeak,
                                onAnnouncePrefixChange = viewModel::updateAnnouncePrefix,
                                onShortenLinksChange = viewModel::updateShortenLinks,
                                onQuietModeChange = viewModel::updateQuietMode,
                                onMaxCharsChange = viewModel::updateMaxSpokenChars,
                                onTestVoice = viewModel::testVoiceSample
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Detail Modal Bottom Sheet
    val detailMessage = uiState.selectedDetailMessage
    if (detailMessage != null) {
        val isSpeakingThis = uiState.speechState.isSpeaking &&
            uiState.speechState.currentItem?.messageId == detailMessage.id

        ModalBottomSheet(
            onDismissRequest = viewModel::closeMessageDetail,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            MessageDetailSheetContent(
                message = detailMessage,
                settings = uiState.settings,
                isSpeaking = isSpeakingThis,
                onPlayOrStop = {
                    if (isSpeakingThis) {
                        viewModel.stopSpeaking()
                    } else {
                        viewModel.playMessage(detailMessage)
                    }
                },
                onTogglePin = { viewModel.togglePin(detailMessage.id) },
                onCopy = {
                    val combined = listOf(detailMessage.title, detailMessage.body)
                        .filter { it.isNotBlank() }
                        .joinToString("\n")
                    copyToClipboard(combined)
                },
                onDelete = { viewModel.deleteMessage(detailMessage.id) }
            )
        }
    }

    // Quick Compose Modal Bottom Sheet
    if (showQuickComposeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickComposeSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            QuickComposeSheetContent(
                onSubmit = { source, title, body, urgent ->
                    viewModel.submitQuickDispatch(source, title, body, urgent)
                    showQuickComposeSheet = false
                }
            )
        }
    }
}

@Composable
private fun NavTabIcon(
    dest: NavDestination,
    selected: Boolean
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    Icon(imageVector = icon, contentDescription = null)
}

@Composable
private fun MessageDetailSheetContent(
    message: ReceivedMessageEntity,
    settings: ReaderSettings,
    isSpeaking: Boolean,
    onPlayOrStop: () -> Unit,
    onTogglePin: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val spokenPreview = remember(message, settings) {
        SpeechFormatter.formatForNotificationSpeech(message, settings)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.sourceApp,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = formatRelativeTime(message.receivedAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("detail_pin_button")
                ) {
                    Icon(
                        imageVector = if (message.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (message.isPinned) {
                            stringResource(R.string.cd_unpin_message)
                        } else {
                            stringResource(R.string.cd_pin_message)
                        },
                        tint = if (message.isPinned) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("detail_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_message)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("detail_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_message)
                    )
                }
            }
        }

        if (message.title.isNotEmpty()) {
            Text(
                text = message.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Text(
            text = message.body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.detail_spoken_preview_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = spokenPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onPlayOrStop,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("detail_play_button")
        ) {
            Icon(
                imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isSpeaking) {
                    stringResource(R.string.cd_stop_speaking)
                } else {
                    stringResource(R.string.cd_replay_message)
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun QuickComposeSheetContent(
    onSubmit: (source: String, title: String, body: String, urgent: Boolean) -> Unit
) {
    val defaultSource = stringResource(R.string.source_quick_default)
    var source by rememberSaveable { mutableStateOf(defaultSource) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var urgent by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.tester_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = source,
            onValueChange = { source = it },
            label = { Text(stringResource(R.string.tester_source_label)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_source_input")
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(stringResource(R.string.tester_title_label)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_title_input")
        )

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text(stringResource(R.string.tester_body_label)) },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_body_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.tester_urgent_label),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = urgent,
                onCheckedChange = { urgent = it },
                modifier = Modifier.testTag("sheet_urgent_switch")
            )
        }

        FilledTonalButton(
            onClick = { onSubmit(source, title, body, urgent) },
            enabled = body.isNotBlank() || title.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_submit_button")
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tester_submit),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
