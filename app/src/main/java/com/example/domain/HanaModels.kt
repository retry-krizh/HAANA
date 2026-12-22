package com.example.domain

enum class HanaAvatarState(val label: String, val subtitle: String) {
    IDLE("IDLE", "Standing by"),
    LISTENING("LISTENING", "Listening to you…"),
    THINKING("THINKING", "Processing neural path…"),
    SPEAKING("SPEAKING", "Speaking…"),
    HAPPY("HAPPY", "Feeling upbeat!"),
    EXCITED("EXCITED", "Energized!"),
    SLEEPING("SLEEPING", "Low-power rest"),
    ERROR("ALERT", "Connection issue")
}

enum class HanaLanguage(val code: String, val displayName: String, val localeTag: String) {
    AUTO("auto", "Auto (EN + தமிழ்)", "en-IN"),
    ENGLISH("en", "English", "en-IN"),
    TAMIL("ta", "தமிழ் (Tamil)", "ta-IN");

    companion object {
        fun fromCode(code: String): HanaLanguage =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class PersonalityStyle(val code: String, val label: String, val description: String) {
    FRIENDLY("friendly", "Warm Friend", "Caring, natural, easygoing best-friend vibe"),
    PLAYFUL("playful", "Playful", "Light jokes, cheeky wit, lively energy"),
    CALM("calm", "Calm Guide", "Gentle, grounded, concise and soothing"),
    TECH_BUDDY("tech", "Tech Buddy", "Curious about science, games, coding & sci-fi");

    companion object {
        fun fromCode(code: String): PersonalityStyle =
            entries.firstOrNull { it.code == code } ?: FRIENDLY
    }
}

enum class AiModelMode(val code: String, val label: String, val badge: String, val description: String) {
    AUTO("auto", "Auto Hybrid", "AUTO", "Smart cloud Hydrogen with Flash-Lite & offline fallback"),
    HYDROGEN("cloud_hydrogen", "Cloud Hydrogen", "PRO", "Best conversational depth & bilingual Tamil fluency"),
    FLASH_LITE("cloud_flash_lite", "Cloud Flash-Lite", "FAST", "Ultra-fast low-latency cloud responses"),
    OFFLINE_LOCAL("offline_local", "Offline Local", "LOCAL", "On-device command & quick-reply engine only");

    companion object {
        fun fromCode(code: String): AiModelMode =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class AnimationIntensity(val code: String, val label: String, val multiplier: Float) {
    HIGH("high", "Full HUD", 1.0f),
    BALANCED("balanced", "Balanced", 0.65f),
    REDUCED("reduced", "Reduced", 0.25f);

    companion object {
        fun fromCode(code: String): AnimationIntensity =
            entries.firstOrNull { it.code == code } ?: HIGH
    }
}

enum class ThemeMode(val code: String, val label: String) {
    DARK("dark", "Cyber Dark"),
    LIGHT("light", "Arctic Light");

    companion object {
        fun fromCode(code: String): ThemeMode =
            entries.firstOrNull { it.code == code } ?: DARK
    }
}

data class HanaPreferences(
    val userName: String = "",
    val language: HanaLanguage = HanaLanguage.AUTO,
    val voiceName: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.08f,
    val autoSpeakResponses: Boolean = false,
    val customWakeGreeting: String = "Hey! HANA is online and ready to hang out.",
    val customWakeGreetingEnabled: Boolean = true,
    val aiModelMode: AiModelMode = AiModelMode.AUTO,
    val personalityStyle: PersonalityStyle = PersonalityStyle.FRIENDLY,
    val animationIntensity: AnimationIntensity = AnimationIntensity.HIGH,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val memoryConsentEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true
)

sealed interface PendingConfirmation {
    data class SendSms(val recipient: String, val body: String) : PendingConfirmation
    data class SaveMemory(val key: String, val value: String, val category: String) : PendingConfirmation
    data object MicrophonePermission : PendingConfirmation
    data object NotificationAccess : PendingConfirmation
    data object ClearAllHistory : PendingConfirmation
    data object ClearAllMemories : PendingConfirmation
}

data class DeviceSnapshot(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val modelName: String = "",
    val androidVersion: String = "",
    val availableMemoryMb: Long = 0L,
    val totalMemoryMb: Long = 0L,
    val isOnline: Boolean = true,
    val networkLabel: String = "Connected",
    val isFlashlightOn: Boolean = false
)

data class AuthorizedNotification(
    val key: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestamp: Long
)

data class AssistantActionResult(
    val handled: Boolean,
    val replyText: String = "",
    val mood: HanaAvatarState = HanaAvatarState.HAPPY,
    val pendingConfirmation: PendingConfirmation? = null,
    val sourceLabel: String = "Phone Assistant"
)

enum class AppDestination(val route: String, val label: String) {
    HOME("home", "HANA"),
    HISTORY("history", "History"),
    MEMORY("memory", "Hub"),
    SETTINGS("settings", "Settings")
}

sealed interface StreamingStatus {
    data object Idle : StreamingStatus
    data object Loading : StreamingStatus
    data class Streaming(val partialText: String, val sourceLabel: String) : StreamingStatus
    data class Error(val message: String) : StreamingStatus
}
