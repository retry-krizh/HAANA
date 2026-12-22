package com.example.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.assistant.HanaNotificationListenerService
import com.example.assistant.PhoneAssistantManager
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.HanaAiRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.HanaDataRepository
import com.example.data.local.HanaDatabase
import com.example.data.local.HanaPreferencesRepository
import com.example.data.local.MemoryItemEntity
import com.example.data.local.ReminderEntity
import com.example.domain.AiModelMode
import com.example.domain.AnimationIntensity
import com.example.domain.AuthorizedNotification
import com.example.domain.DeviceSnapshot
import com.example.domain.HanaAvatarState
import com.example.domain.HanaLanguage
import com.example.domain.HanaPreferences
import com.example.domain.PendingConfirmation
import com.example.domain.PersonalityStyle
import com.example.domain.StreamingStatus
import com.example.domain.ThemeMode
import com.example.voice.HanaSpeechManager
import com.example.voice.VoiceOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = HanaDatabase.getInstance(application)
    private val dataRepo = HanaDataRepository(database.hanaDao())
    private val prefsRepo = HanaPreferencesRepository(application)
    private val aiRepo = HanaAiRepository(application)
    val assistantManager = PhoneAssistantManager(application)

    private val _avatarState = MutableStateFlow(HanaAvatarState.IDLE)
    val avatarState: StateFlow<HanaAvatarState> = _avatarState.asStateFlow()

    private val _streamingStatus = MutableStateFlow<StreamingStatus>(StreamingStatus.Idle)
    val streamingStatus: StateFlow<StreamingStatus> = _streamingStatus.asStateFlow()

    private val _deviceSnapshot = MutableStateFlow(assistantManager.getDeviceSnapshot())
    val deviceSnapshot: StateFlow<DeviceSnapshot> = _deviceSnapshot.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _notifAccessGranted = MutableStateFlow(
        HanaNotificationListenerService.isPermissionGranted(application)
    )
    val notifAccessGranted: StateFlow<Boolean> = _notifAccessGranted.asStateFlow()

    val authorizedNotifications: StateFlow<List<AuthorizedNotification>> =
        HanaNotificationListenerService.recentNotifications

    val preferences: StateFlow<HanaPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HanaPreferences())

    val messages: StateFlow<List<ChatMessageEntity>> = dataRepo.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = dataRepo.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = dataRepo.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeStreamJob: Job? = null
    private var moodResetJob: Job? = null
    private var greetedThisSession = false

    val speechManager = HanaSpeechManager(
        context = application,
        onTranscriptReady = { transcript ->
            sendMessage(transcript)
        },
        onListeningStateChanged = { listening ->
            if (listening) {
                moodResetJob?.cancel()
                _avatarState.value = HanaAvatarState.LISTENING
            } else if (_avatarState.value == HanaAvatarState.LISTENING) {
                _avatarState.value = HanaAvatarState.IDLE
            }
        },
        onSpeakingStateChanged = { speaking ->
            if (speaking) {
                moodResetJob?.cancel()
                _avatarState.value = HanaAvatarState.SPEAKING
            } else if (_avatarState.value == HanaAvatarState.SPEAKING) {
                _avatarState.value = HanaAvatarState.IDLE
            }
        },
        onSpeechError = { err ->
            _toastMessage.value = err
            setTransientMood(HanaAvatarState.ERROR, 2500L)
        }
    )

    val audioLevel: StateFlow<Float> = speechManager.audioLevel
    val partialTranscript: StateFlow<String> = speechManager.partialTranscript
    val isListening: StateFlow<Boolean> = speechManager.isListening
    val isSpeaking: StateFlow<Boolean> = speechManager.isSpeaking
    val availableVoices: StateFlow<List<VoiceOption>> = speechManager.availableVoices

    init {
        refreshDeviceStatus()
        viewModelScope.launch {
            delay(550)
            if (!greetedThisSession) {
                greetedThisSession = true
                val recent = dataRepo.getRecentMessages(1)
                if (recent.isEmpty()) {
                    val currentPrefs = preferences.value
                    val greeting = if (currentPrefs.customWakeGreetingEnabled && currentPrefs.customWakeGreeting.isNotBlank()) {
                        currentPrefs.customWakeGreeting
                    } else {
                        "Hey! I'm HANA — your animated AI companion. Chat with me in English or தமிழ், tap the mic to talk, or ask me to open camera, check battery, or set a reminder!"
                    }
                    dataRepo.addMessage(
                        ChatMessageEntity(
                            role = "hana",
                            content = greeting,
                            mood = HanaAvatarState.HAPPY.name,
                            sourceModel = "HANA Welcome",
                            languageCode = if (currentPrefs.language == HanaLanguage.TAMIL) "ta" else "en"
                        )
                    )
                    setTransientMood(HanaAvatarState.HAPPY, 3600L)
                }
            }
        }
    }

    fun refreshDeviceStatus() {
        _deviceSnapshot.value = assistantManager.getDeviceSnapshot()
        _notifAccessGranted.value = HanaNotificationListenerService.isPermissionGranted(getApplication())
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun cycleSleepOrWake() {
        if (_avatarState.value == HanaAvatarState.SLEEPING) {
            setTransientMood(HanaAvatarState.EXCITED, 2000L)
            _toastMessage.value = "HANA is awake and ready!"
        } else {
            speechManager.stopSpeaking()
            speechManager.stopListening()
            _avatarState.value = HanaAvatarState.SLEEPING
            _toastMessage.value = "HANA entered low-power rest mode. Tap avatar to wake."
        }
    }

    fun onAvatarTapped() {
        when (_avatarState.value) {
            HanaAvatarState.SPEAKING -> {
                speechManager.stopSpeaking()
                _avatarState.value = HanaAvatarState.IDLE
            }
            HanaAvatarState.LISTENING -> {
                speechManager.stopListening()
            }
            HanaAvatarState.SLEEPING -> {
                setTransientMood(HanaAvatarState.HAPPY, 2500L)
                _toastMessage.value = "I'm awake! How can I help?"
            }
            else -> {
                setTransientMood(HanaAvatarState.EXCITED, 1800L)
            }
        }
    }

    fun toggleAutoSpeak() {
        viewModelScope.launch {
            val next = !preferences.value.autoSpeakResponses
            prefsRepo.updateAutoSpeak(next)
            _toastMessage.value = if (next) {
                "Auto voice replies ON"
            } else {
                speechManager.stopSpeaking()
                "Auto voice replies OFF"
            }
        }
    }

    fun requestMicrophoneStart() {
        _pendingConfirmation.value = PendingConfirmation.MicrophonePermission
    }

    fun startVoiceListening() {
        speechManager.startListening(preferences.value.language)
    }

    fun stopVoiceListening() {
        speechManager.stopListening()
    }

    fun stopSpeaking() {
        speechManager.stopSpeaking()
        if (_avatarState.value == HanaAvatarState.SPEAKING) {
            _avatarState.value = HanaAvatarState.IDLE
        }
    }

    fun speakMessage(text: String) {
        val p = preferences.value
        speechManager.speak(
            rawText = text,
            language = p.language,
            preferredVoiceName = p.voiceName,
            speechRate = p.speechRate,
            speechPitch = p.speechPitch
        )
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return

        activeStreamJob?.cancel()
        speechManager.stopSpeaking()
        refreshDeviceStatus()

        val prefs = preferences.value
        val isTamil = text.any { it in '\u0B80'..'\u0BFF' }
        val langCode = if (isTamil) "ta" else "en"

        viewModelScope.launch {
            dataRepo.addMessage(
                ChatMessageEntity(
                    role = "user",
                    content = text,
                    mood = HanaAvatarState.IDLE.name,
                    sourceModel = "User",
                    languageCode = langCode
                )
            )

            // 1. Check direct Android Phone Assistant commands first
            val assistantResult = assistantManager.tryHandleCommand(text)
            if (assistantResult.handled) {
                dataRepo.addMessage(
                    ChatMessageEntity(
                        role = "hana",
                        content = assistantResult.replyText,
                        mood = assistantResult.mood.name,
                        sourceModel = assistantResult.sourceLabel,
                        languageCode = langCode
                    )
                )
                refreshDeviceStatus()
                assistantResult.pendingConfirmation?.let {
                    _pendingConfirmation.value = it
                }
                setTransientMood(assistantResult.mood, 3200L)
                if (prefs.autoSpeakResponses) {
                    speakMessage(assistantResult.replyText)
                }
                return@launch
            }

            // 2. Otherwise stream from Hybrid AI Engine (Firebase AI Logic + Offline Fallback)
            _avatarState.value = HanaAvatarState.THINKING
            _streamingStatus.value = StreamingStatus.Loading

            val recentHistory = dataRepo.getRecentMessages(14).dropLast(1)
            val approvedMemories = if (prefs.memoryConsentEnabled) {
                dataRepo.getApprovedMemories()
            } else {
                emptyList()
            }

            activeStreamJob = viewModelScope.launch {
                aiRepo.streamReply(
                    userMessage = text,
                    history = recentHistory,
                    prefs = prefs,
                    memories = approvedMemories
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Chunk -> {
                            _streamingStatus.value = StreamingStatus.Streaming(
                                partialText = event.displayText,
                                sourceLabel = event.sourceLabel
                            )
                            _avatarState.value = event.mood
                        }
                        is AiStreamEvent.Completed -> {
                            _streamingStatus.value = StreamingStatus.Idle
                            dataRepo.addMessage(
                                ChatMessageEntity(
                                    role = "hana",
                                    content = event.displayText,
                                    mood = event.mood.name,
                                    sourceModel = event.sourceLabel,
                                    languageCode = event.languageCode
                                )
                            )
                            if (event.suggestedMemory != null && prefs.memoryConsentEnabled) {
                                val (k, v) = event.suggestedMemory
                                _pendingConfirmation.value = PendingConfirmation.SaveMemory(
                                    key = k,
                                    value = v,
                                    category = "Preference"
                                )
                            }
                            if (prefs.autoSpeakResponses) {
                                speakMessage(event.displayText)
                            } else {
                                setTransientMood(event.mood, 3600L)
                            }
                        }
                        is AiStreamEvent.Error -> {
                            _streamingStatus.value = StreamingStatus.Error(event.message)
                            _avatarState.value = HanaAvatarState.ERROR
                            _toastMessage.value = event.message
                        }
                    }
                }
            }
        }
    }

    fun dismissError() {
        if (_streamingStatus.value is StreamingStatus.Error) {
            _streamingStatus.value = StreamingStatus.Idle
            _avatarState.value = HanaAvatarState.IDLE
        }
    }

    fun triggerQuickAction(actionId: String) {
        when (actionId) {
            "camera" -> handleDirectAction(assistantManager.openCamera())
            "battery" -> sendMessage("Check my battery and device status")
            "flashlight" -> handleDirectAction(
                assistantManager.toggleFlashlight(!_deviceSnapshot.value.isFlashlightOn)
            )
            "settings" -> handleDirectAction(
                assistantManager.launchSettings(Settings.ACTION_SETTINGS, "Opening Android Settings.")
            )
            "notifications" -> handleDirectAction(assistantManager.readNotifications())
            "alarm" -> handleDirectAction(assistantManager.setAlarm(7, 30, "HANA Morning Wake-Up"))
            "play_pause" -> handleDirectAction(
                assistantManager.sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Toggled media playback.")
            )
            "tamil_hi" -> sendMessage("வணக்கம் HANA! இன்னைக்கு எப்படி இருக்கீங்க?")
            "joke" -> sendMessage("Tell me a short playful tech joke!")
        }
    }

    private fun handleDirectAction(result: com.example.domain.AssistantActionResult) {
        refreshDeviceStatus()
        viewModelScope.launch {
            dataRepo.addMessage(
                ChatMessageEntity(
                    role = "hana",
                    content = result.replyText,
                    mood = result.mood.name,
                    sourceModel = result.sourceLabel
                )
            )
        }
        result.pendingConfirmation?.let { _pendingConfirmation.value = it }
        setTransientMood(result.mood, 2800L)
        if (preferences.value.autoSpeakResponses) {
            speakMessage(result.replyText)
        }
    }

    fun confirmAction(confirmation: PendingConfirmation, onRequestMicRuntime: () -> Unit = {}) {
        _pendingConfirmation.value = null
        when (confirmation) {
            is PendingConfirmation.SendSms -> {
                handleDirectAction(assistantManager.launchSmsComposer(confirmation.recipient, confirmation.body))
            }
            is PendingConfirmation.SaveMemory -> {
                viewModelScope.launch {
                    dataRepo.addMemory(
                        MemoryItemEntity(
                            key = confirmation.key,
                            value = confirmation.value,
                            category = confirmation.category,
                            isApproved = true
                        )
                    )
                    _toastMessage.value = "Saved memory: ${confirmation.key}"
                    setTransientMood(HanaAvatarState.HAPPY, 2200L)
                }
            }
            PendingConfirmation.MicrophonePermission -> onRequestMicRuntime()
            PendingConfirmation.NotificationAccess -> {
                assistantManager.openNotificationListenerSettings()
            }
            PendingConfirmation.ClearAllHistory -> {
                viewModelScope.launch {
                    dataRepo.clearHistory()
                    _toastMessage.value = "Conversation history deleted."
                }
            }
            PendingConfirmation.ClearAllMemories -> {
                viewModelScope.launch {
                    dataRepo.clearMemories()
                    _toastMessage.value = "All saved memories cleared."
                }
            }
        }
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun requestClearAllHistory() {
        _pendingConfirmation.value = PendingConfirmation.ClearAllHistory
    }

    fun requestClearAllMemories() {
        _pendingConfirmation.value = PendingConfirmation.ClearAllMemories
    }

    fun requestNotificationAccess() {
        _pendingConfirmation.value = PendingConfirmation.NotificationAccess
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch { dataRepo.deleteMessage(id) }
    }

    fun addMemory(key: String, value: String, category: String) {
        if (key.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            dataRepo.addMemory(
                MemoryItemEntity(
                    key = key.trim(),
                    value = value.trim(),
                    category = category.ifBlank { "Preference" },
                    isApproved = true
                )
            )
            _toastMessage.value = "Memory saved locally"
        }
    }

    fun toggleMemoryApproved(item: MemoryItemEntity) {
        viewModelScope.launch {
            dataRepo.updateMemory(item.copy(isApproved = !item.isApproved))
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { dataRepo.deleteMemory(id) }
    }

    fun addReminder(title: String, hour: Int, minute: Int) {
        if (title.isBlank()) return
        viewModelScope.launch {
            dataRepo.addReminder(
                ReminderEntity(
                    title = title.trim(),
                    hour = hour.coerceIn(0, 23),
                    minute = minute.coerceIn(0, 59),
                    isEnabled = true
                )
            )
            assistantManager.setAlarm(hour, minute, title.trim())
            _toastMessage.value = "Reminder added & sent to Clock app"
        }
    }

    fun toggleReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            dataRepo.updateReminder(reminder.copy(isEnabled = !reminder.isEnabled))
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { dataRepo.deleteReminder(id) }
    }

    // Settings mutations
    fun updateUserName(name: String) = viewModelScope.launch { prefsRepo.updateUserName(name) }
    fun updateLanguage(language: HanaLanguage) = viewModelScope.launch { prefsRepo.updateLanguage(language) }
    fun updateVoiceName(voiceId: String) = viewModelScope.launch { prefsRepo.updateVoiceName(voiceId) }
    fun updateSpeechRate(rate: Float) = viewModelScope.launch { prefsRepo.updateSpeechRate(rate) }
    fun updateSpeechPitch(pitch: Float) = viewModelScope.launch { prefsRepo.updateSpeechPitch(pitch) }
    fun updateAutoSpeak(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateAutoSpeak(enabled) }
    fun updateWakeGreeting(text: String) = viewModelScope.launch { prefsRepo.updateWakeGreeting(text) }
    fun updateWakeGreetingEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateWakeGreetingEnabled(enabled) }
    fun updateAiModelMode(mode: AiModelMode) = viewModelScope.launch { prefsRepo.updateAiModelMode(mode) }
    fun updatePersonality(style: PersonalityStyle) = viewModelScope.launch { prefsRepo.updatePersonality(style) }
    fun updateAnimationIntensity(intensity: AnimationIntensity) = viewModelScope.launch { prefsRepo.updateAnimationIntensity(intensity) }
    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.updateThemeMode(mode) }
    fun updateMemoryConsent(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateMemoryConsent(enabled) }
    fun updateNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateNotificationsEnabled(enabled) }

    fun testVoice() {
        val p = preferences.value
        val sample = if (p.language == HanaLanguage.TAMIL || Locale.getDefault().language == "ta") {
            "வணக்கம்! நான் ஹானா. என் குரல் உங்களுக்கு பிடிச்சிருக்கா?"
        } else {
            "Hey! I'm HANA, your personal AI companion. Ready when you are!"
        }
        speakMessage(sample)
    }

    private fun setTransientMood(mood: HanaAvatarState, durationMs: Long) {
        moodResetJob?.cancel()
        _avatarState.value = mood
        if (mood != HanaAvatarState.IDLE && mood != HanaAvatarState.SLEEPING) {
            moodResetJob = viewModelScope.launch {
                delay(durationMs)
                if (_avatarState.value == mood && !isListening.value && !isSpeaking.value) {
                    _avatarState.value = HanaAvatarState.IDLE
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.release()
    }
}
