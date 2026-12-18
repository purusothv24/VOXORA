package com.example.voxora

data class IntentData(
    val intent: VoxoraIntent,
    val appName: String? = null,
    val contactName: String? = null
)