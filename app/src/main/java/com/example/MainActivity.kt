package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.AppDestination
import com.example.domain.ThemeMode
import com.example.ui.MainViewModel
import com.example.ui.components.AssistantActionDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoryAndToolsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HanaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase AI calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            HanaTheme(darkTheme = preferences.themeMode == ThemeMode.DARK) {
                HanaAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun HanaAppRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val avatarState by viewModel.avatarState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val streamingStatus by viewModel.streamingStatus.collectAsStateWithLifecycle()
    val deviceSnapshot by viewModel.deviceSnapshot.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val notifAccessGranted by viewModel.notifAccessGranted.collectAsStateWithLifecycle()
    val authorizedNotifications by viewModel.authorizedNotifications.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceListening()
        } else {
            viewModel.sendMessage("I skipped microphone access for now, so let's keep chatting with text!")
        }
    }

    val triggerMicFlow: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        when {
            isListening -> viewModel.stopVoiceListening()
            granted -> viewModel.startVoiceListening()
            else -> viewModel.requestMicrophoneStart()
        }
    }

    // Refresh device & notification access status when returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 8.dp
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = navIconFor(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = navIconFor(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(260),
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            AppDestination.HOME -> HomeScreen(
                                avatarState = avatarState,
                                preferences = preferences,
                                deviceSnapshot = deviceSnapshot,
                                messages = messages,
                                streamingStatus = streamingStatus,
                                audioLevel = audioLevel,
                                partialTranscript = partialTranscript,
                                isListening = isListening,
                                isSpeaking = isSpeaking,
                                onAvatarTap = viewModel::onAvatarTapped,
                                onSendMessage = viewModel::sendMessage,
                                onMicClick = triggerMicFlow,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onSpeakMessage = viewModel::speakMessage,
                                onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                                onCycleSleep = viewModel::cycleSleepOrWake,
                                onQuickAction = viewModel::triggerQuickAction,
                                onOpenSettings = { currentTab = AppDestination.SETTINGS },
                                onDismissError = viewModel::dismissError
                            )

                            AppDestination.HISTORY -> HistoryScreen(
                                messages = messages,
                                onSpeakMessage = viewModel::speakMessage,
                                onDeleteMessage = viewModel::deleteMessage,
                                onClearAllHistory = viewModel::requestClearAllHistory
                            )

                            AppDestination.MEMORY -> MemoryAndToolsScreen(
                                deviceSnapshot = deviceSnapshot,
                                notifAccessGranted = notifAccessGranted,
                                notifications = authorizedNotifications,
                                memories = memories,
                                reminders = reminders,
                                memoryConsentEnabled = preferences.memoryConsentEnabled,
                                onRefreshDevice = viewModel::refreshDeviceStatus,
                                onQuickAction = viewModel::triggerQuickAction,
                                onRequestNotificationAccess = viewModel::requestNotificationAccess,
                                onAddMemory = viewModel::addMemory,
                                onToggleMemoryApproved = viewModel::toggleMemoryApproved,
                                onDeleteMemory = viewModel::deleteMemory,
                                onClearAllMemories = viewModel::requestClearAllMemories,
                                onAddReminder = viewModel::addReminder,
                                onToggleReminder = viewModel::toggleReminder,
                                onDeleteReminder = viewModel::deleteReminder
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                availableVoices = availableVoices,
                                notifAccessGranted = notifAccessGranted,
                                onUpdateUserName = viewModel::updateUserName,
                                onUpdateWakeGreeting = viewModel::updateWakeGreeting,
                                onUpdateWakeGreetingEnabled = viewModel::updateWakeGreetingEnabled,
                                onUpdateLanguage = viewModel::updateLanguage,
                                onUpdateVoiceName = viewModel::updateVoiceName,
                                onUpdateSpeechRate = viewModel::updateSpeechRate,
                                onUpdateSpeechPitch = viewModel::updateSpeechPitch,
                                onUpdateAutoSpeak = viewModel::updateAutoSpeak,
                                onTestVoice = viewModel::testVoice,
                                onUpdateAiModelMode = viewModel::updateAiModelMode,
                                onUpdatePersonality = viewModel::updatePersonality,
                                onUpdateAnimationIntensity = viewModel::updateAnimationIntensity,
                                onUpdateThemeMode = viewModel::updateThemeMode,
                                onUpdateMemoryConsent = viewModel::updateMemoryConsent,
                                onUpdateNotificationsEnabled = viewModel::updateNotificationsEnabled,
                                onRequestNotificationAccess = viewModel::requestNotificationAccess,
                                onClearAllHistory = viewModel::requestClearAllHistory,
                                onClearAllMemories = viewModel::requestClearAllMemories
                            )
                        }
                    }
                }
            }
        }
    }

    pendingConfirmation?.let { confirmation ->
        AssistantActionDialog(
            confirmation = confirmation,
            onConfirm = { confirmed ->
                viewModel.confirmAction(
                    confirmation = confirmed,
                    onRequestMicRuntime = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                )
            },
            onDismiss = viewModel::dismissConfirmation
        )
    }
}

private fun navIconFor(destination: AppDestination, selected: Boolean) = when (destination) {
    AppDestination.HOME -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    AppDestination.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
    AppDestination.MEMORY -> if (selected) Icons.Filled.Memory else Icons.Outlined.Memory
    AppDestination.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
