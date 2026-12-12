package com.example.speakup.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

class TTSManager(
    private val context: Context,
    private var enginePackage: String? = null
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "TTSManager"
        private const val UTTERANCE_ID_NOTIFICATION = "speakup_notification_utterance"
    }

    private data class PendingSpeech(
        val text: String,
        val rate: Float,
        val pitch: Float,
        val voiceName: String?
    )

    private var tts: TextToSpeech? = null
    @Volatile private var isInitialized = false
    private val pendingQueue = mutableListOf<PendingSpeech>()

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    init {
        initEngine(enginePackage)
    }

    private fun initEngine(pkg: String?) {
        shutdownEngineOnly()
        enginePackage = pkg
        tts = if (!pkg.isNullOrBlank()) {
            TextToSpeech(context.applicationContext, this, pkg)
        } else {
            TextToSpeech(context.applicationContext, this)
        }
    }

    fun switchEngine(pkg: String?) {
        if (pkg != enginePackage) {
            initEngine(pkg)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.getDefault())
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
            isInitialized = true
            setupUtteranceListener()
            Log.d(TAG, "TextToSpeech initialized successfully with engine: ${enginePackage ?: "default"}")

            synchronized(pendingQueue) {
                pendingQueue.forEach { pending ->
                    speakInternal(pending.text, pending.rate, pending.pitch, pending.voiceName)
                }
                pendingQueue.clear()
            }
        } else {
            Log.e(TAG, "Failed to initialize TextToSpeech, status: $status")
        }
    }

    fun getAvailableEngines(): List<TextToSpeech.EngineInfo> {
        return tts?.engines ?: emptyList()
    }

    fun getAvailableVoices(): List<Voice> {
        return try {
            tts?.voices?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun setVoiceByName(voiceName: String?) {
        if (!isInitialized || voiceName.isNullOrBlank()) return
        val voice = tts?.voices?.firstOrNull { it.name == voiceName }
        if (voice != null) {
            tts?.voice = voice
            Log.d(TAG, "Voice changed to: $voiceName")
        }
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Log.d(TAG, "Utterance started: $utteranceId")
            }

            override fun onDone(utteranceId: String?) {
                Log.d(TAG, "Utterance finished: $utteranceId")
                abandonAudioFocus()
            }

            override fun onError(utteranceId: String?) {
                Log.e(TAG, "Utterance error: $utteranceId")
                abandonAudioFocus()
            }
        })
    }

    fun isBluetoothHeadsetConnected(selectedAddresses: Set<String> = emptySet()): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val btDevices = devices.filter { device ->
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && device.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            if (btDevices.isEmpty()) return false
            if (selectedAddresses.isEmpty()) return true

            return btDevices.any { device ->
                val name = device.productName?.toString() ?: ""
                val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) device.address else ""
                selectedAddresses.contains(addr) || selectedAddresses.any { selected ->
                    name.equals(selected, ignoreCase = true) || name.contains(selected, ignoreCase = true)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            return audioManager.isBluetoothA2dpOn || audioManager.isBluetoothScoOn
        }
    }

    fun isWiredHeadsetConnected(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            return devices.any { device ->
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && device.type == AudioDeviceInfo.TYPE_USB_HEADSET)
            }
        } else {
            @Suppress("DEPRECATION")
            return audioManager.isWiredHeadsetOn
        }
    }

    fun isHeadsetConnected(
        allowBluetooth: Boolean = true,
        allowWired: Boolean = true,
        selectedBluetoothAddresses: Set<String> = emptySet()
    ): Boolean {
        val btConnected = allowBluetooth && isBluetoothHeadsetConnected(selectedBluetoothAddresses)
        val wiredConnected = allowWired && isWiredHeadsetConnected()
        return btConnected || wiredConnected
    }

    fun speak(
        rawText: String,
        rate: Float = 1.0f,
        pitch: Float = 1.0f,
        cleanText: Boolean = true,
        voiceName: String? = null
    ) {
        if (rawText.isBlank()) return

        val textToSpeak = if (cleanText) TextNormalizer.normalize(rawText) else rawText
        if (textToSpeak.isBlank()) return

        if (!isInitialized) {
            Log.d(TAG, "TTS not initialized yet, queueing pending speech: $textToSpeak")
            synchronized(pendingQueue) {
                pendingQueue.add(PendingSpeech(textToSpeak, rate, pitch, voiceName))
            }
            return
        }

        speakInternal(textToSpeak, rate, pitch, voiceName)
    }

    private fun speakInternal(text: String, rate: Float, pitch: Float, voiceName: String?) {
        setVoiceByName(voiceName)
        tts?.setSpeechRate(rate)
        tts?.setPitch(pitch)

        requestAudioFocus()

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }

        Log.d(TAG, "Executing TTS speak: $text")
        tts?.speak(text, TextToSpeech.QUEUE_ADD, params, "${UTTERANCE_ID_NOTIFICATION}_${System.currentTimeMillis()}")
    }

    private fun requestAudioFocus() {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setAcceptsDelayedFocusGain(false)
                .build()
            audioFocusRequest?.let { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    fun stop() {
        tts?.stop()
        synchronized(pendingQueue) { pendingQueue.clear() }
        abandonAudioFocus()
    }

    private fun shutdownEngineOnly() {
        tts?.stop()
        tts?.shutdown()
        isInitialized = false
    }

    fun shutdown() {
        stop()
        shutdownEngineOnly()
    }
}
