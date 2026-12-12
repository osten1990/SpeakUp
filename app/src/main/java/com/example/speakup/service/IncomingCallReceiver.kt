package com.example.speakup.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.util.Log
import com.example.speakup.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class IncomingCallReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "IncomingCallReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state == TelephonyManager.EXTRA_STATE_RINGING) {
            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settingsRepository = SettingsRepository(context.applicationContext)
                    val settings = settingsRepository.appSettingsFlow.first()

                    if (!settings.isServiceEnabled || !settings.readCallerId) return@launch

                    val ttsManager = TTSManager(context.applicationContext, settings.selectedEnginePackage)
                    if (settings.readOnlyHeadphones && !ttsManager.isHeadsetConnected(
                            allowBluetooth = settings.allowBluetoothHeadphones,
                            allowWired = settings.allowWiredHeadphones,
                            selectedBluetoothAddresses = settings.selectedBluetoothAddresses
                        )
                    ) {
                        Log.d(TAG, "Skipping caller readout: Headset not connected")
                        return@launch
                    }

                    val callerName = getCallerName(context, incomingNumber)
                    val textToSpeak = if (!callerName.isNullOrBlank()) {
                        "Звонок от $callerName"
                    } else if (!incomingNumber.isNullOrBlank()) {
                        "Звонок от $incomingNumber"
                    } else {
                        "Входящий вызов"
                    }

                    Log.d(TAG, "Speaking caller: $textToSpeak")
                    ttsManager.speak(
                        rawText = textToSpeak,
                        rate = settings.ttsSpeechRate,
                        pitch = settings.ttsPitch,
                        cleanText = settings.cleanTextEnabled,
                        voiceName = settings.selectedVoiceName
                    )

                } catch (e: Exception) {
                    Log.e(TAG, "Error handling incoming call", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun getCallerName(context: Context, phoneNumber: String?): String? {
        if (phoneNumber.isNullOrBlank()) return null

        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phoneNumber))
            val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        return cursor.getString(nameIndex)
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve contact name", e)
            null
        }
    }
}
