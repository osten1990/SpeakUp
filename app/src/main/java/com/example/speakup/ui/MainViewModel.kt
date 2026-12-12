package com.example.speakup.ui

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.speakup.data.model.AppInfo
import com.example.speakup.data.model.AppSettings
import com.example.speakup.data.model.BluetoothDeviceData
import com.example.speakup.data.repository.AppRepository
import com.example.speakup.data.repository.SettingsRepository
import com.example.speakup.service.SpeakUpNotificationService
import com.example.speakup.service.TTSManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val appRepository = AppRepository(application)
    private val ttsManager = TTSManager(application)

    val settings: StateFlow<AppSettings> = settingsRepository.appSettingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _rawInstalledApps = MutableStateFlow<List<AppInfo>>(emptyList())
    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _availableEngines = MutableStateFlow<List<TextToSpeech.EngineInfo>>(emptyList())
    val availableEngines: StateFlow<List<TextToSpeech.EngineInfo>> = _availableEngines.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<Voice>>(emptyList())
    val availableVoices: StateFlow<List<Voice>> = _availableVoices.asStateFlow()

    private val _pairedBluetoothDevices = MutableStateFlow<List<BluetoothDeviceData>>(emptyList())
    val pairedBluetoothDevices: StateFlow<List<BluetoothDeviceData>> = _pairedBluetoothDevices.asStateFlow()

    val filteredApps: StateFlow<List<AppInfo>> = combine(
        _rawInstalledApps,
        settings,
        _searchQuery
    ) { rawApps, currentSettings, query ->
        val mappedApps = rawApps.map { app ->
            app.copy(isSelected = currentSettings.selectedPackages.contains(app.packageName))
        }.sortedWith(compareByDescending<AppInfo> { it.isSelected }.thenBy { it.appName.lowercase() })

        if (query.isBlank()) {
            mappedApps
        } else {
            mappedApps.filter {
                it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        loadInstalledApps()
        loadTtsEngineInfo()
        loadBluetoothDevices()
    }

    fun loadBluetoothDevices() {
        viewModelScope.launch {
            val list = mutableListOf<BluetoothDeviceData>()
            try {
                @Suppress("DEPRECATION")
                val btAdapter = BluetoothAdapter.getDefaultAdapter()
                if (btAdapter != null && btAdapter.isEnabled) {
                    @Suppress("DEPRECATION", "MissingPermission")
                    val bonded = btAdapter.bondedDevices
                    bonded?.forEach { dev ->
                        @Suppress("MissingPermission")
                        val name = dev.name ?: dev.address
                        list.add(BluetoothDeviceData(name = name, address = dev.address))
                    }
                }
            } catch (e: SecurityException) {
                // Permission not granted or Bluetooth unavailable
            }
            _pairedBluetoothDevices.value = list
        }
    }

    fun toggleBluetoothDevice(address: String) {
        viewModelScope.launch {
            settingsRepository.toggleBluetoothDeviceSelection(address)
        }
    }

    fun loadTtsEngineInfo() {
        viewModelScope.launch {
            _availableEngines.value = ttsManager.getAvailableEngines()
            _availableVoices.value = ttsManager.getAvailableVoices()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            val apps = appRepository.getInstalledApps(emptySet())
            _rawInstalledApps.value = apps
            _isLoadingApps.value = false
        }
    }

    fun toggleAppSelection(packageName: String) {
        viewModelScope.launch {
            settingsRepository.toggleAppSelection(packageName)
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setServiceEnabled(enabled) }
    }

    fun setReadNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReadNotifications(enabled) }
    }

    fun setReadCallerId(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReadCallerId(enabled) }
    }

    fun setReadOnlyHeadphones(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReadOnlyHeadphones(enabled) }
    }

    fun setAllowBluetoothHeadphones(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAllowBluetoothHeadphones(enabled) }
    }

    fun setAllowWiredHeadphones(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAllowWiredHeadphones(enabled) }
    }

    fun setReadOnlyScreenOff(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReadOnlyScreenOff(enabled) }
    }

    fun setReadSenderOnly(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReadSenderOnly(enabled) }
    }

    fun setCleanTextEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCleanTextEnabled(enabled) }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepository.setTtsSpeechRate(rate) }
    }

    fun setTtsPitch(pitch: Float) {
        viewModelScope.launch { settingsRepository.setTtsPitch(pitch) }
    }

    fun setTtsEngine(enginePackage: String?) {
        viewModelScope.launch {
            settingsRepository.setTtsEngine(enginePackage)
            ttsManager.switchEngine(enginePackage)
            _availableVoices.value = ttsManager.getAvailableVoices()
        }
    }

    fun setTtsVoice(voiceName: String?) {
        viewModelScope.launch {
            settingsRepository.setTtsVoice(voiceName)
        }
    }

    fun testTtsSpeech(message: String) {
        val s = settings.value
        ttsManager.speak(
            rawText = message,
            rate = s.ttsSpeechRate,
            pitch = s.ttsPitch,
            cleanText = s.cleanTextEnabled,
            voiceName = s.selectedVoiceName
        )
    }

    fun isNotificationServicePermissionGranted(context: Context): Boolean {
        val packageName = context.packageName
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        if (flat.isNullOrEmpty()) return false

        val names = flat.split(":")
        val cn = ComponentName(context, SpeakUpNotificationService::class.java).flattenToString()
        return names.any { it == cn || it == "$packageName/${SpeakUpNotificationService::class.java.canonicalName}" }
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
    }
}
