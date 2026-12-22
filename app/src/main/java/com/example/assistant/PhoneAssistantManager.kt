package com.example.assistant

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import com.example.domain.AssistantActionResult
import com.example.domain.DeviceSnapshot
import com.example.domain.HanaAvatarState
import com.example.domain.PendingConfirmation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PhoneAssistantManager(private val context: Context) {

    private var flashlightOn = false

    fun getDeviceSnapshot(): DeviceSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager?.getMemoryInfo(memInfo)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(network)
        val isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val networkLabel = when {
            !isOnline -> "Offline"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile Data"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "Connected"
        }

        val modelName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

        return DeviceSnapshot(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            modelName = modelName,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            availableMemoryMb = memInfo.availMem / (1024L * 1024L),
            totalMemoryMb = memInfo.totalMem / (1024L * 1024L),
            isOnline = isOnline,
            networkLabel = networkLabel,
            isFlashlightOn = flashlightOn
        )
    }

    /**
     * Parses direct Android phone assistant commands in English or Tamil.
     * Returns AssistantActionResult(handled = false) if the message should go to the AI brain.
     */
    fun tryHandleCommand(rawInput: String): AssistantActionResult {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.ROOT)
        val isTamil = text.any { it in '\u0B80'..'\u0BFF' }

        // 1. Battery / device status
        if (lower.contains("battery") || lower.contains("பேட்டரி") || lower.contains("device info") || lower.contains("phone status")) {
            val snap = getDeviceSnapshot()
            val chargingNote = if (snap.isCharging) "and charging" else "on battery"
            val reply = if (isTamil) {
                "உங்க பேட்டரி ${snap.batteryPercent}% இருக்கு (${if (snap.isCharging) "சார்ஜ் ஆகுது" else "சார்ஜில் இல்லை"}). ${snap.modelName}, ${snap.androidVersion}, ${snap.availableMemoryMb} MB RAM காலியாக இருக்கு."
            } else {
                "Battery is at ${snap.batteryPercent}% $chargingNote. Device: ${snap.modelName} (${snap.androidVersion}), with ${snap.availableMemoryMb} MB of ${snap.totalMemoryMb} MB RAM free. Network: ${snap.networkLabel}."
            }
            return AssistantActionResult(handled = true, replyText = reply, mood = HanaAvatarState.HAPPY)
        }

        // 2. Flashlight toggle
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("டார்ச்")) {
            val turnOn = !lower.contains("off") && !lower.contains("ஆஃப்")
            return toggleFlashlight(if (lower.contains("toggle")) !flashlightOn else turnOn, isTamil)
        }

        // 3. Camera
        if ((lower.contains("open") && lower.contains("camera")) || lower == "camera" || lower.contains("கேமரா")) {
            return openCamera(isTamil)
        }

        // 4. Settings shortcuts
        if (lower.contains("wifi settings") || lower.contains("wi-fi settings")) {
            return launchSettings(Settings.ACTION_WIFI_SETTINGS, "Opening Wi-Fi settings.", HanaAvatarState.HAPPY)
        }
        if (lower.contains("bluetooth settings")) {
            return launchSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening Bluetooth settings.", HanaAvatarState.HAPPY)
        }
        if ((lower.contains("open") && lower.contains("settings")) || lower == "settings" || lower.contains("செட்டிங்ஸ்")) {
            return launchSettings(
                Settings.ACTION_SETTINGS,
                if (isTamil) "செட்டிங்ஸ் திறக்குறேன்!" else "Opening Android Settings for you.",
                HanaAvatarState.HAPPY
            )
        }

        // 5. Alarm
        val alarmMatch = Regex("(?:set\\s+(?:an\\s+)?alarm\\s+(?:for|at)\\s+)(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(text)
        if (alarmMatch != null) {
            var hour = alarmMatch.groupValues[1].toIntOrNull() ?: 7
            val minute = alarmMatch.groupValues[2].toIntOrNull() ?: 0
            val amPm = alarmMatch.groupValues[3].lowercase(Locale.ROOT)
            if (amPm == "pm" && hour < 12) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            return setAlarm(hour.coerceIn(0, 23), minute.coerceIn(0, 59), "HANA Alarm")
        }

        // 6. Timer
        val timerMatch = Regex("(?:set\\s+(?:a\\s+)?timer\\s+(?:for\\s+)?)(\\d+)\\s*(min|minute|minutes|sec|second|seconds|hour|hours)?", RegexOption.IGNORE_CASE).find(text)
        if (timerMatch != null) {
            val amount = timerMatch.groupValues[1].toIntOrNull() ?: 5
            val unit = timerMatch.groupValues[2].lowercase(Locale.ROOT)
            val seconds = when {
                unit.startsWith("hour") -> amount * 3600
                unit.startsWith("sec") -> amount
                else -> amount * 60
            }
            return setTimer(seconds, "HANA Timer")
        }

        // 7. Media playback
        if (lower.contains("play music") || lower.contains("resume music") || lower == "play") {
            return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY, "Resuming media playback.")
        }
        if (lower.contains("pause music") || lower.contains("stop music") || lower == "pause") {
            return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE, "Pausing media playback.")
        }
        if (lower.contains("next song") || lower.contains("next track") || lower.contains("skip song")) {
            return sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Skipping to the next track.")
        }
        if (lower.contains("previous song") || lower.contains("previous track")) {
            return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Jumping back to the previous track.")
        }

        // 8. Web Search
        val searchMatch = Regex("^(?:search(?:\\s+the\\s+web)?\\s+(?:for\\s+)?|google\\s+)(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (searchMatch != null) {
            return searchWeb(searchMatch.groupValues[1].trim())
        }

        // 9. Navigation
        val navMatch = Regex("^(?:navigate\\s+to|directions\\s+to|open\\s+maps?\\s+(?:for|to)?)\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (navMatch != null) {
            return launchNavigation(navMatch.groupValues[1].trim())
        }

        // 10. System Dialer (never places call silently — opens dialer)
        val callMatch = Regex("^call\\s+([+\\d\\s()-]{3,})$", RegexOption.IGNORE_CASE).find(text)
        if (callMatch != null) {
            return openDialer(callMatch.groupValues[1].trim())
        }

        // 11. Compose SMS (ALWAYS asks user confirmation first!)
        val smsMatch = Regex("^(?:text|message|sms)\\s+([+\\d\\s()-]{3,}|[A-Za-z]+)\\s+(?:saying\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (smsMatch != null) {
            val recipient = smsMatch.groupValues[1].trim()
            val body = smsMatch.groupValues[2].trim()
            return AssistantActionResult(
                handled = true,
                replyText = "I drafted a message to $recipient. Please review and confirm before I open your messaging app.",
                mood = HanaAvatarState.IDLE,
                pendingConfirmation = PendingConfirmation.SendSms(recipient, body)
            )
        }

        // 12. Read authorized notifications
        if (lower.contains("read notifications") || lower.contains("my notifications") || lower.contains("நோட்டிஃபிகேஷன்")) {
            return readNotifications(isTamil)
        }

        // 13. Open installed app by name
        val openAppMatch = Regex("^open\\s+([A-Za-z0-9\\s]{2,24})$", RegexOption.IGNORE_CASE).find(text)
        if (openAppMatch != null) {
            val appName = openAppMatch.groupValues[1].trim()
            if (appName.lowercase(Locale.ROOT) !in setOf("a", "the", "chat", "menu", "settings", "camera", "maps")) {
                val res = openAppByName(appName)
                if (res.handled) return res
            }
        }

        // 14. Current time / date exact shortcut
        if (lower == "what time is it" || lower == "what's the time" || lower == "time" || lower == "நேரம் என்ன") {
            val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            return AssistantActionResult(
                handled = true,
                replyText = if (isTamil) "இப்போ நேரம் $now." else "It's $now right now.",
                mood = HanaAvatarState.IDLE
            )
        }

        return AssistantActionResult(handled = false)
    }

    fun openCamera(isTamil: Boolean = false): AssistantActionResult {
        return tryLaunch(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            successText = if (isTamil) "கேமரா திறக்குறேன்!" else "Opening the camera now!",
            fallbackText = "I couldn't find a camera app to launch on this device."
        )
    }

    fun launchSettings(action: String, message: String, mood: HanaAvatarState = HanaAvatarState.HAPPY): AssistantActionResult {
        return tryLaunch(
            Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            successText = message,
            fallbackText = "Couldn't open that settings screen on this device.",
            mood = mood
        )
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun setAlarm(hour: Int, minute: Int, label: String): AssistantActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val formatted = "%02d:%02d".format(hour, minute)
        return tryLaunch(
            intent,
            successText = "Opening your Clock app to confirm an alarm for $formatted.",
            fallbackText = "I couldn't find a clock app supporting alarms on this device."
        )
    }

    fun setTimer(seconds: Int, label: String): AssistantActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val mins = seconds / 60
        val desc = if (mins >= 1) "$mins min" else "$seconds sec"
        return tryLaunch(
            intent,
            successText = "Setting a $desc timer in your Clock app.",
            fallbackText = "I couldn't find a clock app supporting timers on this device."
        )
    }

    fun searchWeb(query: String): AssistantActionResult {
        val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        return tryLaunch(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            successText = "Searching the web for \"$query\".",
            fallbackText = "No browser app is available to open the search."
        )
    }

    fun launchNavigation(destination: String): AssistantActionResult {
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(destination)}")
        return tryLaunch(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            successText = "Launching maps navigation to $destination.",
            fallbackText = "No maps application was found on this device."
        )
    }

    fun openDialer(number: String): AssistantActionResult {
        val clean = number.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryLaunch(
            intent,
            successText = "Opening your dialer with $clean ready. Tap call when you're ready.",
            fallbackText = "No phone dialer app is available on this device."
        )
    }

    fun launchSmsComposer(recipient: String, body: String): AssistantActionResult {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(recipient)}")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryLaunch(
            intent,
            successText = "Opening your messaging app with your draft ready to send.",
            fallbackText = "No SMS app is available on this device."
        )
    }

    fun sendMediaKey(keyCode: Int, message: String): AssistantActionResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AssistantActionResult(true, "Audio control isn't available right now.", HanaAvatarState.ERROR)
        val now = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        return AssistantActionResult(true, message, HanaAvatarState.HAPPY)
    }

    fun toggleFlashlight(turnOn: Boolean, isTamil: Boolean = false): AssistantActionResult {
        return try {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return AssistantActionResult(
                true,
                "This device doesn't have a controllable flashlight.",
                HanaAvatarState.IDLE
            )
            camManager.setTorchMode(cameraId, turnOn)
            flashlightOn = turnOn
            val reply = when {
                isTamil && turnOn -> "ஃபிளாஷ்லைட் ஆன் பண்ணிட்டேன்!"
                isTamil -> "ஃபிளாஷ்லைட் ஆஃப் பண்ணிட்டேன்!"
                turnOn -> "Flashlight switched ON."
                else -> "Flashlight switched OFF."
            }
            AssistantActionResult(true, reply, if (turnOn) HanaAvatarState.EXCITED else HanaAvatarState.IDLE)
        } catch (_: Exception) {
            AssistantActionResult(true, "Couldn't toggle flashlight on this device.", HanaAvatarState.ERROR)
        }
    }

    fun readNotifications(isTamil: Boolean = false): AssistantActionResult {
        if (!HanaNotificationListenerService.isPermissionGranted(context)) {
            return AssistantActionResult(
                handled = true,
                replyText = if (isTamil) {
                    "நோட்டிஃபிகேஷன் படிக்க உங்க அனுமதி தேவை. செட்டிங்ஸில் Notification Access ஆன் பண்ணலாமா?"
                } else {
                    "To read notifications safely, Android requires your explicit Notification Access permission. Tap below to review and enable it."
                },
                mood = HanaAvatarState.IDLE,
                pendingConfirmation = PendingConfirmation.NotificationAccess
            )
        }
        val items = HanaNotificationListenerService.recentNotifications.value
        if (items.isEmpty()) {
            return AssistantActionResult(
                true,
                if (isTamil) "இப்போ படிக்க புதிய நோட்டிஃபிகேஷன் எதுவும் இல்லை." else "You have no active notifications right now. All quiet!",
                HanaAvatarState.HAPPY
            )
        }
        val summary = items.take(5).joinToString("\n") { "• ${it.appName}: ${it.title}${if (it.text.isNotBlank()) " — ${it.text}" else ""}" }
        return AssistantActionResult(
            true,
            "Here are your latest ${items.take(5).size} notifications:\n$summary",
            HanaAvatarState.IDLE
        )
    }

    fun openAppByName(nameQuery: String): AssistantActionResult {
        val query = nameQuery.lowercase(Locale.ROOT)
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(query)
        } ?: return AssistantActionResult(handled = false)

        val pkg = match.activityInfo.packageName
        val label = match.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return AssistantActionResult(handled = false)
        return tryLaunch(launchIntent, "Launching $label.", "Couldn't open $label.")
    }

    private fun tryLaunch(
        intent: Intent,
        successText: String,
        fallbackText: String,
        mood: HanaAvatarState = HanaAvatarState.HAPPY
    ): AssistantActionResult {
        return try {
            context.startActivity(intent)
            AssistantActionResult(handled = true, replyText = successText, mood = mood)
        } catch (_: Exception) {
            AssistantActionResult(handled = true, replyText = fallbackText, mood = HanaAvatarState.ERROR)
        }
    }
}
