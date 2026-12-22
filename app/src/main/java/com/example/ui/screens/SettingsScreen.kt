package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AiModelMode
import com.example.domain.AnimationIntensity
import com.example.domain.HanaLanguage
import com.example.domain.HanaPreferences
import com.example.domain.PersonalityStyle
import com.example.domain.ThemeMode
import com.example.ui.theme.HanaEmerald
import com.example.voice.VoiceOption

@Composable
fun SettingsScreen(
    preferences: HanaPreferences,
    availableVoices: List<VoiceOption>,
    notifAccessGranted: Boolean,
    onUpdateUserName: (String) -> Unit,
    onUpdateWakeGreeting: (String) -> Unit,
    onUpdateWakeGreetingEnabled: (Boolean) -> Unit,
    onUpdateLanguage: (HanaLanguage) -> Unit,
    onUpdateVoiceName: (String) -> Unit,
    onUpdateSpeechRate: (Float) -> Unit,
    onUpdateSpeechPitch: (Float) -> Unit,
    onUpdateAutoSpeak: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onUpdateAiModelMode: (AiModelMode) -> Unit,
    onUpdatePersonality: (PersonalityStyle) -> Unit,
    onUpdateAnimationIntensity: (AnimationIntensity) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onUpdateMemoryConsent: (Boolean) -> Unit,
    onUpdateNotificationsEnabled: (Boolean) -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onClearAllHistory: () -> Unit,
    onClearAllMemories: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nameDraft by remember(preferences.userName) { mutableStateOf(preferences.userName) }
    var greetingDraft by remember(preferences.customWakeGreeting) { mutableStateOf(preferences.customWakeGreeting) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "SETTINGS",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Customize HANA's voice, personality, AI brain & privacy",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Companion Identity & Custom Wake Greeting
            item {
                SettingsCard(title = "Identity & Greeting", icon = Icons.Outlined.Person) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = {
                            nameDraft = it
                            onUpdateUserName(it)
                        },
                        label = { Text("What should HANA call you?") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Custom wake-up greeting", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = preferences.customWakeGreetingEnabled,
                            onCheckedChange = onUpdateWakeGreetingEnabled
                        )
                    }
                    if (preferences.customWakeGreetingEnabled) {
                        OutlinedTextField(
                            value = greetingDraft,
                            onValueChange = {
                                greetingDraft = it
                                onUpdateWakeGreeting(it)
                            },
                            label = { Text("Greeting message") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 2. Voice & Speech
            item {
                SettingsCard(title = "Voice & Speech (TTS)", icon = Icons.Outlined.RecordVoiceOver) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto voice response", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Speak HANA's replies aloud automatically",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.autoSpeakResponses,
                            onCheckedChange = onUpdateAutoSpeak,
                            modifier = Modifier.testTag("settings_auto_speak_switch")
                        )
                    }

                    Text(
                        text = "Speaking Speed: ${"%.2f".format(preferences.speechRate)}x",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = preferences.speechRate,
                        onValueChange = onUpdateSpeechRate,
                        valueRange = 0.6f..1.8f
                    )

                    Text(
                        text = "Voice Pitch: ${"%.2f".format(preferences.speechPitch)}x",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = preferences.speechPitch,
                        onValueChange = onUpdateSpeechPitch,
                        valueRange = 0.7f..1.6f
                    )

                    if (availableVoices.isNotEmpty()) {
                        Text("Available Voices", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableVoices.take(8).forEach { voice ->
                                FilterChip(
                                    selected = preferences.voiceName == voice.id,
                                    onClick = { onUpdateVoiceName(voice.id) },
                                    label = { Text(voice.label) }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onTestVoice,
                        modifier = Modifier.testTag("settings_test_voice_button")
                    ) {
                        Text("Test HANA's Voice")
                    }
                }
            }

            // 3. Language & Personality
            item {
                SettingsCard(title = "Language & Personality", icon = Icons.Outlined.Translate) {
                    Text("Conversation Language", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HanaLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.language == lang,
                                onClick = { onUpdateLanguage(lang) },
                                label = { Text(lang.displayName) },
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }

                    Text("Personality Style", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PersonalityStyle.entries.forEach { style ->
                            FilterChip(
                                selected = preferences.personalityStyle == style,
                                onClick = { onUpdatePersonality(style) },
                                label = { Text(style.label) }
                            )
                        }
                    }
                    Text(
                        text = preferences.personalityStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. AI Model Selection
            item {
                SettingsCard(title = "Hybrid AI Brain", icon = Icons.Outlined.AutoAwesome) {
                    AiModelMode.entries.forEach { mode ->
                        val selected = preferences.aiModelMode == mode
                        Surface(
                            onClick = { onUpdateAiModelMode(mode) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("model_mode_${mode.code}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 5. Visuals & Performance
            item {
                SettingsCard(title = "Visuals & Theme", icon = Icons.Outlined.Palette) {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.code}")
                            )
                        }
                    }

                    Text("Animation Intensity", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimationIntensity.entries.forEach { intensity ->
                            FilterChip(
                                selected = preferences.animationIntensity == intensity,
                                onClick = { onUpdateAnimationIntensity(intensity) },
                                label = { Text(intensity.label) }
                            )
                        }
                    }
                }
            }

            // 6. Privacy, Permissions & Transparency
            item {
                SettingsCard(title = "Privacy & Permissions", icon = Icons.Outlined.Security) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Long-term memory consent", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Ask before remembering personal preferences",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.memoryConsentEnabled,
                            onCheckedChange = onUpdateMemoryConsent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("In-app companion alerts", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Show helpful reminder & status prompts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.notificationsEnabled,
                            onCheckedChange = onUpdateNotificationsEnabled
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Text(
                                text = if (notifAccessGranted) "Notification Reader: ON" else "Notification Reader: OFF",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (notifAccessGranted) HanaEmerald else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(onClick = onRequestNotificationAccess) {
                            Text(if (notifAccessGranted) "Manage" else "Enable")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.privacy_ai_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClearAllHistory,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_history_button")
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                            Spacer(Modifier.height(0.dp))
                            Text("Clear Chat")
                        }
                        OutlinedButton(
                            onClick = onClearAllMemories,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_memories_button")
                        ) {
                            Text("Clear Memory")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            content()
        }
    }
}
