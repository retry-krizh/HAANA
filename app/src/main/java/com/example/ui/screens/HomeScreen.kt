package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.domain.DeviceSnapshot
import com.example.domain.HanaAvatarState
import com.example.domain.HanaPreferences
import com.example.domain.StreamingStatus
import com.example.ui.components.HanaAvatarHud
import com.example.ui.components.VoiceWaveVisualizer
import com.example.ui.theme.HanaCyan
import com.example.ui.theme.HanaEmerald
import com.example.ui.theme.HanaRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QuickActionChip(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accentCyan: Boolean = true
)

@Composable
fun HomeScreen(
    avatarState: HanaAvatarState,
    preferences: HanaPreferences,
    deviceSnapshot: DeviceSnapshot,
    messages: List<ChatMessageEntity>,
    streamingStatus: StreamingStatus,
    audioLevel: Float,
    partialTranscript: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    onAvatarTap: () -> Unit,
    onSendMessage: (String) -> Unit,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onCycleSleep: () -> Unit,
    onQuickAction: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val recentMessages = remember(messages) { messages.takeLast(30) }

    LaunchedEffect(recentMessages.size, streamingStatus) {
        val total = recentMessages.size + if (streamingStatus is StreamingStatus.Streaming || streamingStatus is StreamingStatus.Loading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val quickActions = remember(deviceSnapshot.isFlashlightOn) {
        listOf(
            QuickActionChip("tamil_hi", "தமிழ் Hi", Icons.Outlined.Translate, true),
            QuickActionChip("battery", "${deviceSnapshot.batteryPercent}%", Icons.Outlined.BatteryChargingFull, true),
            QuickActionChip("camera", "Camera", Icons.Outlined.CameraAlt, false),
            QuickActionChip("flashlight", if (deviceSnapshot.isFlashlightOn) "Torch ON" else "Torch", Icons.Outlined.FlashlightOn, true),
            QuickActionChip("alarm", "Alarm", Icons.Outlined.Alarm, false),
            QuickActionChip("play_pause", "Media", Icons.Outlined.PlayArrow, true),
            QuickActionChip("notifications", "Notifs", Icons.Outlined.NotificationsActive, false),
            QuickActionChip("joke", "Joke", Icons.Outlined.Mood, true),
            QuickActionChip("settings", "Settings", Icons.Outlined.Settings, false)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        val compactHeight = maxHeight < 680.dp
        val avatarSize = when {
            compactHeight -> 156.dp
            maxWidth >= 600.dp -> 220.dp
            else -> 196.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Futuristic HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "HANA",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (deviceSnapshot.isOnline) {
                                HanaEmerald.copy(alpha = 0.14f)
                            } else {
                                HanaRed.copy(alpha = 0.16f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (deviceSnapshot.isOnline) HanaEmerald.copy(alpha = 0.6f)
                                else HanaRed.copy(alpha = 0.6f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (deviceSnapshot.isOnline) HanaEmerald else HanaRed)
                                )
                                Text(
                                    text = if (deviceSnapshot.isOnline) "ONLINE" else "OFFLINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (deviceSnapshot.isOnline) HanaEmerald else HanaRed
                                )
                            }
                        }
                    }
                    Text(
                        text = "${preferences.aiModelMode.label} · ${avatarState.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCycleSleep,
                        modifier = Modifier.testTag("sleep_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (avatarState == HanaAvatarState.SLEEPING) Icons.Outlined.WbSunny else Icons.Outlined.Bedtime,
                            contentDescription = "Toggle sleep mode",
                            tint = if (avatarState == HanaAvatarState.SLEEPING) HanaCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleAutoSpeak,
                        modifier = Modifier.testTag("voice_mode_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (preferences.autoSpeakResponses) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                            contentDescription = stringResource(R.string.cd_voice_mode),
                            tint = if (preferences.autoSpeakResponses) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Large Animated Holographic Avatar Showcase
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                HanaAvatarHud(
                    state = avatarState,
                    audioLevel = audioLevel,
                    animationIntensity = preferences.animationIntensity,
                    onAvatarTap = onAvatarTap,
                    avatarSize = avatarSize
                )
            }

            // Audio Wave Visualizer & Partial Voice Transcript
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VoiceWaveVisualizer(
                    isActive = isListening || isSpeaking || avatarState == HanaAvatarState.THINKING,
                    audioLevel = audioLevel,
                    isSpeaking = isSpeaking
                )
                AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            // Error Alert Banner
            AnimatedVisibility(visible = streamingStatus is StreamingStatus.Error) {
                val err = (streamingStatus as? StreamingStatus.Error)?.message.orEmpty()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = HanaRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, HanaRed.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = HanaRed
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live Conversation Stream
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recentMessages, key = { it.id }) { message ->
                    ConversationBubble(
                        message = message,
                        isSpeaking = isSpeaking,
                        onSpeak = { onSpeakMessage(message.content) },
                        onStopSpeaking = onStopSpeaking
                    )
                }

                if (streamingStatus is StreamingStatus.Loading) {
                    item(key = "streaming_loading") {
                        HanaTypingBubble(sourceLabel = "Linking to neural core…")
                    }
                } else if (streamingStatus is StreamingStatus.Streaming) {
                    item(key = "streaming_live") {
                        ConversationBubble(
                            message = ChatMessageEntity(
                                id = -1L,
                                role = "hana",
                                content = streamingStatus.partialText,
                                sourceModel = streamingStatus.sourceLabel
                            ),
                            isSpeaking = false,
                            onSpeak = {},
                            onStopSpeaking = {}
                        )
                    }
                }
            }

            // Quick Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickActions.forEach { chip ->
                    val accent = if (chip.accentCyan) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .testTag("quick_action_${chip.id}")
                            .clickable { onQuickAction(chip.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = chip.icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Command Input Dock
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        )
                    )
                ),
                tonalElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = {
                            if (isSpeaking) onStopSpeaking() else onMicClick()
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = when {
                                isListening -> HanaRed
                                isSpeaking -> HanaRed.copy(alpha = 0.85f)
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = when {
                                isListening || isSpeaking -> Color.White
                                else -> MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier.testTag("mic_button")
                    ) {
                        Icon(
                            imageVector = when {
                                isListening -> Icons.Filled.Stop
                                isSpeaking -> Icons.Filled.Stop
                                else -> Icons.Filled.Mic
                            },
                            contentDescription = if (isSpeaking) stringResource(R.string.cd_stop_speaking)
                            else stringResource(R.string.cd_mic_button)
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.msg_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSendMessage(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_input")
                    )

                    FilledIconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendMessage(inputText)
                                inputText = ""
                            } else {
                                onMicClick()
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (inputText.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (inputText.isNotBlank()) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier.testTag("send_button")
                    ) {
                        Icon(
                            imageVector = if (inputText.isNotBlank()) {
                                Icons.AutoMirrored.Filled.Send
                            } else {
                                Icons.Outlined.GraphicEq
                            },
                            contentDescription = stringResource(R.string.cd_send_message)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationBubble(
    message: ChatMessageEntity,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    val isUser = message.role == "user"
    val timeStr = remember(message.timestamp) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.timestamp))
    }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 310.dp),
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isUser) 18.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 18.dp
                ),
                color = if (isUser) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    1.dp,
                    if (isUser) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = 14.dp,
                        end = if (isUser) 14.dp else 6.dp,
                        top = 10.dp,
                        bottom = if (isUser) 8.dp else 4.dp
                    )
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isUser) "YOU · $timeStr" else "${message.sourceModel} · $timeStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isUser && message.id >= 0) {
                            IconButton(
                                onClick = { if (isSpeaking) onStopSpeaking() else onSpeak() },
                                modifier = Modifier.testTag("speak_message_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = "Read aloud",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HanaTypingBubble(sourceLabel: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(HanaCyan)
            )
            Text(
                text = sourceLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
