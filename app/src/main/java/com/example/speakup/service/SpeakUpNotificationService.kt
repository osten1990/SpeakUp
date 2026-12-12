package com.example.speakup.service

import android.app.Notification
import android.content.Context
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.speakup.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class SpeakUpNotificationService : NotificationListenerService() {

    companion object {
        private const val TAG = "SpeakUpNotifService"
        private const val DEDUP_WINDOW_MS = 4000L
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var ttsManager: TTSManager
    private val recentSpeechMap = ConcurrentHashMap<String, Long>()

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        ttsManager = TTSManager(applicationContext)
        Log.d(TAG, "SpeakUpNotificationService created")
    }

    override fun onDestroy() {
        super.onDestroy()
        ttsManager.shutdown()
        serviceScope.cancel()
        Log.d(TAG, "SpeakUpNotificationService destroyed")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val notif = sbn.notification ?: return

        if (sbn.isOngoing || (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val packageName = sbn.packageName
        if (packageName == applicationContext.packageName) return

        serviceScope.launch {
            try {
                val settings = settingsRepository.appSettingsFlow.first()

                if (!settings.isServiceEnabled || !settings.readNotifications) return@launch
                if (!settings.selectedPackages.contains(packageName)) return@launch

                if (settings.readOnlyScreenOff) {
                    val powerManager = getSystemService(POWER_SERVICE) as PowerManager
                    if (powerManager.isInteractive) {
                        Log.d(TAG, "Skipping notification: Screen is turned ON and readOnlyScreenOff is enabled")
                        return@launch
                    }
                }

                ttsManager.switchEngine(settings.selectedEnginePackage)

                if (settings.readOnlyHeadphones && !ttsManager.isHeadsetConnected(
                        allowBluetooth = settings.allowBluetoothHeadphones,
                        allowWired = settings.allowWiredHeadphones,
                        selectedBluetoothAddresses = settings.selectedBluetoothAddresses
                    )
                ) {
                    Log.d(TAG, "Skipping notification: Headset not connected")
                    return@launch
                }

                val extracted = NotificationContentExtractor.extract(applicationContext, sbn) ?: return@launch

                val speechText = buildString {
                    append(extracted.appName)

                    if (!extracted.senderName.isNullOrBlank()) {
                        append(". Сообщение от ")
                        append(extracted.senderName)
                    }

                    if (!settings.readSenderOnly && !extracted.messageText.isNullOrBlank()) {
                        append(": ")
                        append(extracted.messageText)
                    }
                }

                val dedupKey = "$packageName:${extracted.senderName}:${extracted.messageText}"
                val now = System.currentTimeMillis()
                val lastSpoken = recentSpeechMap[dedupKey] ?: 0L
                if (now - lastSpoken < DEDUP_WINDOW_MS) {
                    return@launch
                }
                recentSpeechMap[dedupKey] = now
                recentSpeechMap.entries.removeIf { now - it.value > DEDUP_WINDOW_MS * 2 }

                Log.d(TAG, "Speaking notification from $packageName: $speechText")
                ttsManager.speak(
                    rawText = speechText,
                    rate = settings.ttsSpeechRate,
                    pitch = settings.ttsPitch,
                    cleanText = settings.cleanTextEnabled,
                    voiceName = settings.selectedVoiceName
                )

            } catch (e: Exception) {
                Log.e(TAG, "Error processing notification", e)
            }
        }
    }
}
