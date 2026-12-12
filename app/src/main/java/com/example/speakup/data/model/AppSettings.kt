package com.example.speakup.data.model

data class AppSettings(
    val isServiceEnabled: Boolean = true,
    val readNotifications: Boolean = true,
    val readCallerId: Boolean = true,
    val readOnlyHeadphones: Boolean = true,
    val allowBluetoothHeadphones: Boolean = true,
    val allowWiredHeadphones: Boolean = true,
    val readOnlyScreenOff: Boolean = false,
    val readSenderOnly: Boolean = false,
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val selectedEnginePackage: String? = null,
    val selectedVoiceName: String? = null,
    val cleanTextEnabled: Boolean = true,
    val selectedBluetoothAddresses: Set<String> = emptySet(),
    val selectedPackages: Set<String> = emptySet()
)
