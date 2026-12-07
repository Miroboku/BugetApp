package com.budget.app.notifications

import android.app.Notification
import android.content.ComponentName
import android.os.Parcelable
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

    override fun onListenerConnected() {
        super.onListenerConnected()
        // Зчитуємо всі активні сповіщення у шторці, які вже висіли на момент підключення служби
        runCatching { activeNotifications }
            .getOrNull()
            ?.forEach { sbn -> processStatusBarNotification(sbn) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // Просимо систему перепідключити службу, якщо оболонка (MIUI/OneUI тощо) тимчасово її зупинила
        runCatching {
            requestRebind(ComponentName(this, BankNotificationListener::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        processStatusBarNotification(sbn)
    }

    private fun processStatusBarNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (!NotificationParser.SOURCES.containsKey(pkg)) return

        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = n.extras ?: return
        val title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString().orEmpty()

        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString().orEmpty()
        val tickerText = n.tickerText?.toString().orEmpty()

        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        // MessagingStyle (деякі банки передають пуші як повідомлення в EXTRA_MESSAGES)
        val messageLines = extractMessagingStyleLines(extras.getParcelableArray(Notification.EXTRA_MESSAGES))

        val primaryBody = when {
            bigText.isNotBlank() -> bigText
            messageLines.isNotEmpty() -> messageLines.joinToString("\n")
            lines.isNotEmpty() -> lines.joinToString("\n")
            normalText.isNotBlank() -> normalText
            else -> tickerText
        }

        val combinedParts = buildList {
            if (primaryBody.isNotBlank()) add(primaryBody)
            if (normalText.isNotBlank() && !primaryBody.contains(normalText)) add(normalText)
            if (subText.isNotBlank() && !primaryBody.contains(subText)) add(subText)
            if (infoText.isNotBlank() && !primaryBody.contains(infoText)) add(infoText)
        }
        val text = combinedParts.joinToString("\n")

        if (title.isBlank() && text.isBlank()) return

        val timestamp = if (n.`when` > 0L) n.`when` else sbn.postTime
        // Стабільний ключ системного слота сповіщення + час події (захищає від перестворення)
        val key = "${sbn.key}|$timestamp|${(title + text).hashCode()}"
        val app = application as BudgetApp
        scope.launch {
            app.repository.handleNotification(
                pkg = pkg,
                title = title,
                text = text,
                dedupKey = key,
                notificationSlotKey = "${sbn.key}|${n.`when`}",
                timestamp = sbn.postTime
            )
        }
    }

    private fun extractMessagingStyleLines(parcelables: Array<Parcelable>?): List<String> {
        if (parcelables.isNullOrEmpty()) return emptyList()
        return parcelables.mapNotNull { item ->
            (item as? android.os.Bundle)?.getCharSequence("text")?.toString()?.trim()
        }.filter { it.isNotEmpty() }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
