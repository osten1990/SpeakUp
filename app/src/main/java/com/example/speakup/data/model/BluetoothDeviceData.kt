package com.example.speakup.data.model

data class BluetoothDeviceData(
    val name: String,
    val address: String,
    val isConnected: Boolean = false
)
