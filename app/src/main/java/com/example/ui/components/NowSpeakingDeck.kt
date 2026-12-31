package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.ReaderSettings
import com.example.speech.SpeechEngineState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonitorDeckAccent
import com.example.ui.theme.MonitorDeckAmber
import com.example.ui.theme.MonitorDeckBg
import com.example.ui.theme.MonitorDeckMuted
import com.example.ui.theme.MonitorDeckSurface
import com.example.ui.theme.MonitorDeckTeal
import com.example.ui.theme.MonitorDeckText
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun NowSpeakingDeck(
    speechState: SpeechEngineState,
    settings: ReaderSettings,
    onStop: () -> Unit,
    onSkip: () -> Unit,
    onToggleQuietMode: () -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpeaking = speechState.isSpeaking && speechState.currentItem != null
    val statusColor = when {
        !speechState.isAvailable -> MonitorDeckAmber
        settings.quietMode -> MonitorDeckAmber
        isSpeaking -> MonitorDeckAccent
        else -> MonitorDeckTeal
    }

    val statusText = when {
        !speechState.isInitialized -> stringResource(R.string.status_tts_loading)
        !speechState.isAvailable -> stringResource(R.string.status_tts_unavailable)
        isSpeaking -> stringResource(R.string.status_speaking)
        settings.quietMode -> stringResource(R.string.status_quiet)
        else -> stringResource(R.string.status_ready)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MonitorDeckBg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            statusColor.copy(alpha = if (isSpeaking) 0.28f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.15f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.88f, size.height * 0.15f)
                )
            }
            .border(
                width = 1.dp,
                color = statusColor.copy(alpha = if (isSpeaking) 0.45f else 0.20f),
                shape = MaterialTheme.shapes.large
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("now_speaking_deck")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Top telemetry bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPulseDot(color = statusColor, pulsing = isSpeaking)
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MonitorDeckText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (speechState.pendingQueue.isNotEmpty()) {
                        Surface(
                            color = MonitorDeckAccent.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.queue_count_format,
                                    speechState.pendingQueue.size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MonitorDeckAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onCycleSpeed,
                        color = MonitorDeckSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("deck_speed_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", settings.speechRate),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MonitorDeckText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onToggleQuietMode,
                        modifier = Modifier.testTag("deck_quiet_toggle")
                    ) {
                        Icon(
                            imageVector = if (settings.quietMode) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = stringResource(R.string.cd_toggle_quiet),
                            tint = if (settings.quietMode) MonitorDeckAmber else MonitorDeckText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Live acoustic waveform visualizer
            AcousticWaveformBar(
                isSpeaking = isSpeaking,
                activeColor = statusColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )

            // Active message preview or idle action bar
            AnimatedContent(
                targetState = speechState.currentItem,
                label = "deck_content"
            ) { current ->
                if (current != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = current.sourceApp.uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MonitorDeckAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = current.title.ifEmpty { current.bodyPreview },
                                style = MaterialTheme.typography.titleMedium,
                                color = MonitorDeckText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (current.title.isNotEmpty() && current.bodyPreview != current.title) {
                                Text(
                                    text = current.bodyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonitorDeckMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onStop,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MonitorDeckAccent,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("deck_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_speaking),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.cd_stop_speaking),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            AnimatedVisibility(visible = speechState.pendingQueue.isNotEmpty()) {
                                Button(
                                    onClick = onSkip,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MonitorDeckSurface,
                                        contentColor = MonitorDeckText
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("deck_skip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = stringResource(R.string.cd_skip_next),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.deck_skip_label),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = speechState.statusNote
                                    ?: stringResource(R.string.deck_idle_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MonitorDeckMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MonitorDeckTeal.copy(alpha = 0.65f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPulseDot(
    color: Color,
    pulsing: Boolean
) {
    val transition = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (pulsing) color.copy(alpha = pulseAlpha) else color)
    )
}

@Composable
private fun AcousticWaveformBar(
    isSpeaking: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier) {
        val barCount = 24
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val normalizedPos = i.toFloat() / (barCount - 1).toFloat()
            val envelope = sin(normalizedPos * PI).toFloat().coerceIn(0.25f, 1f)
            val amplitude = if (isSpeaking) {
                val wave = 0.5f + 0.5f * sin(phase + i * 0.65f)
                (0.22f + 0.78f * wave * envelope)
            } else {
                0.16f + 0.08f * envelope
            }

            val barHeight = (size.height * amplitude).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            val top = centerY - barHeight / 2f
            val color = if (isSpeaking) {
                activeColor.copy(alpha = 0.45f + 0.55f * amplitude)
            } else {
                MonitorDeckMuted.copy(alpha = 0.28f)
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(x, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
