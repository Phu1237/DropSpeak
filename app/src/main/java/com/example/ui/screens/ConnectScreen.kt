package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.intake.IncomingIntentParser
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectScreen(
    onSubmitQuickDispatch: (source: String, title: String, body: String, urgent: Boolean) -> Unit,
    onCopyText: (String) -> Unit,
    onTestDeepLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultDeliverySource = stringResource(R.string.preset_delivery_source)
    val defaultDeliveryTitle = stringResource(R.string.preset_delivery_title)
    val defaultDeliveryBody = stringResource(R.string.preset_delivery_body)

    val chatSource = stringResource(R.string.preset_chat_source)
    val chatTitle = stringResource(R.string.preset_chat_title)
    val chatBody = stringResource(R.string.preset_chat_body)

    val urgentSource = stringResource(R.string.preset_urgent_source)
    val urgentTitle = stringResource(R.string.preset_urgent_title)
    val urgentBody = stringResource(R.string.preset_urgent_body)

    val deepLinkPreview = stringResource(R.string.connect_deeplink_preview)
    val deepLinkTestUri = stringResource(R.string.connect_deeplink_test_uri)

    var sourceInput by rememberSaveable { mutableStateOf(defaultDeliverySource) }
    var titleInput by rememberSaveable { mutableStateOf(defaultDeliveryTitle) }
    var bodyInput by rememberSaveable { mutableStateOf(defaultDeliveryBody) }
    var isUrgent by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("connect_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "connect_header") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.connect_header_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.connect_header_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Interactive Quick Dispatch Tester
            item(key = "dispatch_tester") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dispatch_tester_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tester_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    sourceInput = defaultDeliverySource
                                    titleInput = defaultDeliveryTitle
                                    bodyInput = defaultDeliveryBody
                                    isUrgent = false
                                },
                                label = { Text(stringResource(R.string.preset_delivery_chip)) },
                                modifier = Modifier.testTag("preset_delivery_chip")
                            )
                            AssistChip(
                                onClick = {
                                    sourceInput = chatSource
                                    titleInput = chatTitle
                                    bodyInput = chatBody
                                    isUrgent = false
                                },
                                label = { Text(stringResource(R.string.preset_chat_chip)) },
                                modifier = Modifier.testTag("preset_chat_chip")
                            )
                            AssistChip(
                                onClick = {
                                    sourceInput = urgentSource
                                    titleInput = urgentTitle
                                    bodyInput = urgentBody
                                    isUrgent = true
                                },
                                label = { Text(stringResource(R.string.preset_urgent_chip)) },
                                modifier = Modifier.testTag("preset_urgent_chip")
                            )
                        }

                        OutlinedTextField(
                            value = sourceInput,
                            onValueChange = { sourceInput = it },
                            label = { Text(stringResource(R.string.tester_source_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tester_source_input")
                        )

                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text(stringResource(R.string.tester_title_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tester_title_input")
                        )

                        OutlinedTextField(
                            value = bodyInput,
                            onValueChange = { bodyInput = it },
                            label = { Text(stringResource(R.string.tester_body_label)) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tester_body_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.tester_urgent_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isUrgent,
                                onCheckedChange = { isUrgent = it },
                                modifier = Modifier.testTag("tester_urgent_switch")
                            )
                        }

                        Button(
                            onClick = {
                                onSubmitQuickDispatch(sourceInput, titleInput, bodyInput, isUrgent)
                            },
                            enabled = bodyInput.isNotBlank() || titleInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tester_submit_button")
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
            }

            item(key = "method_share") {
                IntegrationGuideCard(
                    icon = Icons.Filled.Share,
                    title = stringResource(R.string.connect_method_share_title),
                    description = stringResource(R.string.connect_method_share_desc)
                )
            }

            item(key = "method_process_text") {
                IntegrationGuideCard(
                    icon = Icons.Filled.TextFields,
                    title = stringResource(R.string.connect_method_select_title),
                    description = stringResource(R.string.connect_method_select_desc)
                )
            }

            item(key = "method_deeplink") {
                IntegrationGuideCard(
                    icon = Icons.Filled.Link,
                    title = stringResource(R.string.connect_method_deeplink_title),
                    description = stringResource(R.string.connect_method_deeplink_desc),
                    codeSnippet = deepLinkPreview,
                    actions = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { onCopyText(deepLinkTestUri) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_deeplink_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_copy_template))
                            }

                            OutlinedButton(
                                onClick = { onTestDeepLink(deepLinkTestUri) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("test_deeplink_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_test_deeplink))
                            }
                        }
                    }
                )
            }

            item(key = "method_intent") {
                IntegrationGuideCard(
                    icon = Icons.Filled.Bolt,
                    title = stringResource(R.string.connect_method_intent_title),
                    description = stringResource(R.string.connect_method_intent_desc),
                    codeSnippet = "Action: ${IncomingIntentParser.ACTION_SPEAK}\nExtras: extra_source, extra_title, extra_text, extra_priority",
                    actions = {
                        FilledTonalButton(
                            onClick = { onCopyText(IncomingIntentParser.ACTION_SPEAK) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("copy_intent_action_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_copy_intent))
                        }
                    }
                )
            }

            item(key = "connect_bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun IntegrationGuideCard(
    icon: ImageVector,
    title: String,
    description: String,
    codeSnippet: String? = null,
    actions: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (codeSnippet != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = codeSnippet,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            actions?.invoke()
        }
    }
}
