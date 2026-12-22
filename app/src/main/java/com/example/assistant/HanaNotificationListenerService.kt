package com.example.assistant

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.domain.AuthorizedNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional NotificationListenerService that only receives notifications
 * when the user explicitly grants Notification Access in Android Settings.
 * Keeps a small in-memory ring buffer of recent notifications and never uploads silently.
 */
class HanaNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveNotifications()
    }

    private fun refreshActiveNotifications() {
        val current = try {
            activeNotifications
                ?.filter { it.packageName != packageName }
                ?.sortedByDescending { it.postTime }
                ?.take(8)
                ?.mapNotNull { sbn ->
                    val extras = sbn.notification.extras
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                    if (title.isBlank() && text.isBlank()) return@mapNotNull null
                    val appLabel = try {
                        val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
                        packageManager.getApplicationLabel(ai).toString()
                    } catch (_: Exception) {
                        sbn.packageName
                    }
                    AuthorizedNotification(
                        key = sbn.key,
                        appName = appLabel,
                        title = title.ifBlank { appLabel },
                        text = text,
                        timestamp = sbn.postTime
                    )
                }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        _recentNotifications.value = current
    }

    companion object {
        private val _recentNotifications = MutableStateFlow<List<AuthorizedNotification>>(emptyList())
        val recentNotifications: StateFlow<List<AuthorizedNotification>> = _recentNotifications.asStateFlow()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(context, HanaNotificationListenerService::class.java).flattenToString()
            return enabledListeners.split(":").any { it.equals(expected, ignoreCase = true) }
        }
    }
}
