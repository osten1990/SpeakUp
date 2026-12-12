package com.example.speakup.service

import android.app.Notification
import android.app.Person
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.Log

data class ExtractedNotification(
    val appName: String,
    val senderName: String?,
    val messageText: String?
)

object NotificationContentExtractor {

    private const val TAG = "NotifExtractor"

    fun extract(context: Context, sbn: StatusBarNotification): ExtractedNotification? {
        val packageName = sbn.packageName
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: return null

        val appName = getAppName(context, packageName)

        var senderName: String? = null
        var messageText: String? = null

        // 1. Try MessagingStyle extras (Android 7.0+)
        val (messagingSender, messagingText) = extractFromMessagingStyle(extras)
        if (!messagingText.isNullOrBlank()) {
            messageText = messagingText
        }
        if (!messagingSender.isNullOrBlank()) {
            senderName = messagingSender
        }

        // 2. Try Conversation Title
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()

        // 3. Fallback to EXTRA_TITLE if sender isn't resolved
        val extraTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        if (senderName.isNullOrBlank() && !extraTitle.isNullOrBlank()) {
            senderName = extraTitle
        } else if (!conversationTitle.isNullOrBlank() && conversationTitle != senderName) {
            senderName = if (senderName.isNullOrBlank()) conversationTitle else "$senderName в чате $conversationTitle"
        }

        // 4. Fallback to EXTRA_BIG_TEXT / EXTRA_TEXT / EXTRA_SUMMARY_TEXT if messageText is empty
        if (messageText.isNullOrBlank()) {
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.trim()

            messageText = when {
                !bigText.isNullOrBlank() && !isGenericSummary(bigText) -> bigText
                !text.isNullOrBlank() && !isGenericSummary(text) -> text
                !summaryText.isNullOrBlank() && !isGenericSummary(summaryText) -> summaryText
                else -> bigText ?: text ?: summaryText
            }
        }

        // 5. Fallback to EXTRA_TEXT_LINES (InboxStyle)
        if (messageText.isNullOrBlank()) {
            val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (!textLines.isNullOrEmpty()) {
                val lastLine = textLines.lastOrNull()?.toString()?.trim()
                if (!lastLine.isNullOrBlank() && !isGenericSummary(lastLine)) {
                    messageText = lastLine
                }
            }
        }

        // 6. Fallback to tickerText
        if (messageText.isNullOrBlank() && notification.tickerText != null) {
            val ticker = notification.tickerText.toString().trim()
            if (!isGenericSummary(ticker)) {
                messageText = ticker
            }
        }

        // Clean up redundant sender prefix inside text (e.g., "Иван: Привет" -> "Привет")
        if (!senderName.isNullOrBlank() && !messageText.isNullOrBlank()) {
            val prefix = "$senderName: "
            if (messageText.startsWith(prefix, ignoreCase = true)) {
                messageText = messageText.substring(prefix.length).trim()
            }
        }

        // If title and sender are the same as App Name (e.g. "Telegram" / "Telegram"), nullify sender to avoid "Telegram. Сообщение от Telegram"
        if (senderName.equals(appName, ignoreCase = true)) {
            senderName = null
        }

        Log.d(TAG, "Extracted notification from $packageName: app=$appName, sender=$senderName, text=$messageText")

        if (senderName.isNullOrBlank() && messageText.isNullOrBlank()) {
            return null
        }

        return ExtractedNotification(
            appName = appName,
            senderName = senderName,
            messageText = messageText
        )
    }

    private fun extractFromMessagingStyle(extras: Bundle): Pair<String?, String?> {
        val rawMessages = extras.get(Notification.EXTRA_MESSAGES) ?: return Pair(null, null)

        var lastText: String? = null
        var lastSender: String? = null

        val items: List<*> = when (rawMessages) {
            is Array<*> -> rawMessages.toList()
            is List<*> -> rawMessages
            else -> emptyList<Any>()
        }

        val lastItem = items.lastOrNull()
        if (lastItem is Bundle) {
            lastText = lastItem.getCharSequence("text")?.toString()?.trim()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val person = lastItem.getParcelable<Person>("sender_person")
                lastSender = person?.name?.toString()?.trim()
            }
            if (lastSender.isNullOrBlank()) {
                lastSender = lastItem.getCharSequence("sender")?.toString()?.trim()
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && lastItem is Notification.MessagingStyle.Message) {
            lastText = lastItem.text?.toString()?.trim()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lastSender = lastItem.senderPerson?.name?.toString()?.trim()
            }
        }

        return Pair(lastSender, lastText)
    }

    private fun isGenericSummary(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("новых сообщения") ||
                lower.contains("новое сообщение") ||
                lower.contains("новых уведомления") ||
                lower.contains("сообщений от") ||
                lower.matches(Regex("\\d+\\s+сообщен.*"))
    }

    private fun getAppName(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
