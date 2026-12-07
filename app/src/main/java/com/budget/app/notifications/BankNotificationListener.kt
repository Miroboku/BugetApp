package com.budget.app.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.budget.app.BudgetApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (!NotificationParser.SOURCES.containsKey(pkg)) return

        val n = sbn.notification
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = n.extras
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString().orEmpty()

        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val primaryBody = when {
            bigText.isNotBlank() -> bigText
            lines.isNotEmpty() -> lines.joinToString("\n")
            else -> normalText
        }
        val text = if (subText.isNotBlank() && !primaryBody.contains(subText)) {
            listOf(primaryBody, subText).filter { it.isNotBlank() }.joinToString("\n")
        } else {
            primaryBody
        }

        if (title.isBlank() && text.isBlank()) return

        // Один і той самий пуш, оновлений банком, має той самий ключ
        val key = "$pkg|${n.`when`}|${(title + text).hashCode()}"
        val app = application as BudgetApp
        scope.launch {
            app.repository.handleNotification(pkg, title, text, key, sbn.postTime)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
