package com.example.voxora.assistant

data class AssistantCommand(

    val intent: AssistantIntent,

    val phrases: List<String>,

    val requiresConfirmation: Boolean = false,

    val requiresLocation: Boolean = false,

    val requiresContact: Boolean = false,

    val requiresPhoneCall: Boolean = false
)