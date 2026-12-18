package com.example.voxora.assistant

object CommandCatalog {

    val commands = listOf(

        AssistantCommand(
            intent = AssistantIntent.ASK_TIME,
            phrases = listOf(
                "what time is it",
                "tell me the time",
                "current time",
                "time now"
            )
        ),
        AssistantCommand(
            intent = AssistantIntent.ASK_DATE,
            phrases = listOf(
                "what is the date",
                "what is today s date",
                "what date is today",
                "what day is it",
                "what day is today",
                "tell me the date",
                "today's date"
            )
        ),
        AssistantCommand(
            intent = AssistantIntent.ASK_BATTERY,
            phrases = listOf(
                "what is my battery",
                "battery percentage",
                "battery level",
                "how much battery"
            )
        ),

        // OPEN CAMERA
        AssistantCommand(
            intent = AssistantIntent.OPEN_CAMERA,
            phrases = listOf(
                "open camera",
                "start camera",
                "launch camera",
                "camera open",
                "camera open pannu",
                "camera start pannu",
                "camera launch pannu",
                "camera thirakku",
                "camera open sei"
            )
        ),

        // OPEN SETTINGS
        AssistantCommand(
            intent = AssistantIntent.OPEN_SETTINGS,
            phrases = listOf(
                "open settings",
                "settings open",
                "launch settings",
                "settings open pannu",
                "settings start pannu",
                "settings thirakku",
                "settings open sei"
            )
        ),

        // OPEN TRANSLATOR
        AssistantCommand(
            intent = AssistantIntent.OPEN_TRANSLATOR,
            phrases = listOf(
                "open translator",
                "translator open",
                "translate open",
                "translator open pannu",
                "translator thirakku"
            )
        ),

        AssistantCommand(
            intent = AssistantIntent.OPEN_HELP,
            phrases = listOf(
                "open help",
                "show help",
                "open help screen",
                "voxora help"
            )
        ),

        // FLASHLIGHT ON
        AssistantCommand(
            intent = AssistantIntent.FLASHLIGHT_ON,
            phrases = listOf(
                "flashlight on",
                "torch on",
                "light on",
                "turn on flashlight",
                "turn on torch",
                "torch on pannu",
                "flashlight on pannu",
                "torch start pannu"
            )
        ),

        // FLASHLIGHT OFF
        AssistantCommand(
            intent = AssistantIntent.FLASHLIGHT_OFF,
            phrases = listOf(
                "flashlight off",
                "torch off",
                "light off",
                "turn off flashlight",
                "turn off torch",
                "torch off pannu",
                "flashlight off pannu"
            )
        ),

        // EMERGENCY SOS
        AssistantCommand(
            intent = AssistantIntent.EMERGENCY_SOS,
            phrases = listOf(
                "help me",
                "emergency help",
                "i need help",
                "save me",
                "sos",
                "help pannu",
                "emergency help pannu",
                "uthavi sei","udhavi sei",
                "uthavi say","udhavi say",
                "uthavi se","udhavi se",
                "uthavi sey","uthavi sey",
                "uthavi","udhavi",
                "uthavi venum","udhavi venum",
                "kaapathu","kaapaathu",
                "kapathu"
            ),
            requiresLocation = true
        ),

        // CALL POLICE
        AssistantCommand(
            intent = AssistantIntent.CALL_POLICE,
            phrases = listOf(
                "call police",
                "police call",
                "contact police",
                "police ku call pannu",
                "police call pannu",
                "police ah koopidu",
                "police ku phone pannu",
                "police number call pannu"
            ),
            requiresPhoneCall = true
        ),

        // CALL AMBULANCE
        AssistantCommand(
            intent = AssistantIntent.CALL_AMBULANCE,
            phrases = listOf(
                "call ambulance",
                "ambulance call",
                "need ambulance",
                "ambulance ku call pannu",
                "ambulance call pannu",
                "ambulance ah koopidu",
                "ambulance ku phone pannu",
                "medical emergency",
                "doctor emergency"
            ),
            requiresPhoneCall = true
        ),

        // CALL FIRE ENGINE
        AssistantCommand(
            intent = AssistantIntent.CALL_FIRE_ENGINE,
            phrases = listOf(
                "call fire engine",
                "call fire force",
                "fire service call",
                "fire engine ku call pannu",
                "fire service ku call pannu",
                "thee anaippu ku call pannu",
                "fire ah koopidu",
                "fire emergency"
            ),
            requiresPhoneCall = true
        ),

        // SHARE LOCATION
        AssistantCommand(
            intent = AssistantIntent.SHARE_LOCATION,
            phrases = listOf(
                "share my location",
                "send my location",
                "share location",
                "location share pannu",
                "my location share pannu",
                "ennoda location anuppu",
                "location anuppu",
                "current location send pannu"
            ),
            requiresLocation = true
        ),

        // WIFI ON
        AssistantCommand(
            intent = AssistantIntent.WIFI_ON,
            phrases = listOf(
                "wifi on",
                "turn on wifi",
                "enable wifi",
                "start wifi",
                "wifi on pannu",
                "wifi enable pannu",
                "wifi start pannu",
                "wifi open pannu"
            )
        ),

        // WIFI OFF
        AssistantCommand(
            intent = AssistantIntent.WIFI_OFF,
            phrases = listOf(
                "wifi off",
                "turn off wifi",
                "disable wifi",
                "stop wifi",
                "wifi off pannu",
                "wifi disable pannu",
                "wifi stop pannu"
            )
        ),

        // MOBILE DATA ON
        AssistantCommand(
            intent = AssistantIntent.MOBILE_DATA_ON,
            phrases = listOf(
                "mobile data on",
                "turn on mobile data",
                "enable mobile data",
                "data on",
                "internet on",
                "mobile data on pannu",
                "data on pannu",
                "internet on pannu"
            )
        ),

        // MOBILE DATA OFF
        AssistantCommand(
            intent = AssistantIntent.MOBILE_DATA_OFF,
            phrases = listOf(
                "mobile data off",
                "turn off mobile data",
                "disable mobile data",
                "data off",
                "internet off",
                "mobile data off pannu",
                "data off pannu",
                "internet off pannu"
            )
        ),

        // BLUETOOTH ON
        AssistantCommand(
            intent = AssistantIntent.BLUETOOTH_ON,
            phrases = listOf(
                "bluetooth on",
                "turn on bluetooth",
                "enable bluetooth",
                "bluetooth on pannu",
                "bluetooth enable pannu",
                "start bluetooth"
            )
        ),

        // BLUETOOTH OFF
        AssistantCommand(
            intent = AssistantIntent.BLUETOOTH_OFF,
            phrases = listOf(
                "bluetooth off",
                "turn off bluetooth",
                "disable bluetooth",
                "bluetooth off pannu",
                "bluetooth disable pannu",
                "stop bluetooth"
            )
        ),

        // AIRPLANE MODE ON
        AssistantCommand(
            intent = AssistantIntent.AIRPLANE_MODE_ON,
            phrases = listOf(
                "airplane mode on",
                "flight mode on",
                "turn on airplane mode",
                "turn on flight mode",
                "airplane mode on pannu",
                "flight mode on pannu"
            )
        ),

        // AIRPLANE MODE OFF
        AssistantCommand(
            intent = AssistantIntent.AIRPLANE_MODE_OFF,
            phrases = listOf(
                "airplane mode off",
                "flight mode off",
                "turn off airplane mode",
                "turn off flight mode",
                "airplane mode off pannu",
                "flight mode off pannu"
            )
        ),

        // BATTERY SAVER ON
        AssistantCommand(
            intent = AssistantIntent.BATTERY_SAVER_ON,
            phrases = listOf(
                "battery saver on",
                "turn on battery saver",
                "enable battery saver",
                "power saving mode on",
                "battery saver on pannu",
                "power saver on pannu"
            )
        ),

        // BATTERY SAVER OFF
        AssistantCommand(
            intent = AssistantIntent.BATTERY_SAVER_OFF,
            phrases = listOf(
                "battery saver off",
                "turn off battery saver",
                "disable battery saver",
                "power saving mode off",
                "battery saver off pannu",
                "power saver off pannu"
            )
        ),

        // OPEN WIFI SETTINGS
        AssistantCommand(
            intent = AssistantIntent.OPEN_WIFI_SETTINGS,
            phrases = listOf(
                "open wifi settings",
                "wifi settings open",
                "wifi management open",
                "open wifi management",
                "wifi settings open pannu",
                "wifi page open pannu"
            )
        ),

        // OPEN NETWORK SETTINGS
        AssistantCommand(
            intent = AssistantIntent.OPEN_NETWORK_SETTINGS,
            phrases = listOf(
                "open network settings",
                "network settings open",
                "open network management",
                "network management open",
                "network settings open pannu",
                "network page open pannu"
            )
        ),

        // OPEN DEVELOPER OPTIONS
        AssistantCommand(
            intent = AssistantIntent.OPEN_DEVELOPER_OPTIONS,
            phrases = listOf(
                "open developer options",
                "developer options open",
                "developer settings open",
                "open developer settings",
                "developer options open pannu"
            )
        ),

        // OPEN WIRELESS DEBUGGING
        AssistantCommand(
            intent = AssistantIntent.OPEN_WIRELESS_DEBUGGING,
            phrases = listOf(
                "open wireless debugging",
                "wireless debugging open",
                "wireless debug open",
                "open wireless debug",
                "wireless debugging open pannu"
            )
        ),

        // VOXORA LANGUAGE ENGLISH ON
        AssistantCommand(
            intent = AssistantIntent.VOXORA_LANGUAGE_ENGLISH_ON,
            phrases = listOf(
                "english on",
                "turn on english",
                "enable english",
                "voxora english on",
                "english on pannu",
                "english language on"
            )
        ),

        // VOXORA LANGUAGE ENGLISH OFF
        AssistantCommand(
            intent = AssistantIntent.VOXORA_LANGUAGE_ENGLISH_OFF,
            phrases = listOf(
                "english off",
                "turn off english",
                "disable english",
                "voxora english off",
                "english off pannu",
                "english language off"
            )
        ),

        // VOXORA LANGUAGE TAMIL ON
        AssistantCommand(
            intent = AssistantIntent.VOXORA_LANGUAGE_TAMIL_ON,
            phrases = listOf(
                "tamil on",
                "turn on tamil",
                "enable tamil",
                "voxora tamil on",
                "tamil on pannu",
                "tamil language on"
            )
        ),

        // VOXORA LANGUAGE TAMIL OFF
        AssistantCommand(
            intent = AssistantIntent.VOXORA_LANGUAGE_TAMIL_OFF,
            phrases = listOf(
                "tamil off",
                "turn off tamil",
                "disable tamil",
                "voxora tamil off",
                "tamil off pannu",
                "tamil language off"
            )
        ),

        // VOXORA TTS ON
        AssistantCommand(
            intent = AssistantIntent.VOXORA_TTS_ON,
            phrases = listOf(
                "text to speech on",
                "tts on",
                "voice output on",
                "turn on text to speech",
                "turn on tts",
                "tts on pannu"
            )
        ),

        // VOXORA TTS OFF
        AssistantCommand(
            intent = AssistantIntent.VOXORA_TTS_OFF,
            phrases = listOf(
                "text to speech off",
                "tts off",
                "voice output off",
                "turn off text to speech",
                "turn off tts",
                "tts off pannu"
            )
        ),

        // VOXORA TALKBACK ON
        AssistantCommand(
            intent = AssistantIntent.VOXORA_TALKBACK_ON,
            phrases = listOf(
                "talkback on",
                "turn on talkback",
                "enable talkback",
                "voxora talkback on",
                "talkback on pannu"
            )
        ),

        // VOXORA TALKBACK OFF
        AssistantCommand(
            intent = AssistantIntent.VOXORA_TALKBACK_OFF,
            phrases = listOf(
                "talkback off",
                "turn off talkback",
                "disable talkback",
                "voxora talkback off",
                "talkback off pannu"
            )
        ),

        // VOXORA NOTIFICATION READER ON
        AssistantCommand(
            intent = AssistantIntent.VOXORA_NOTIFICATION_READER_ON,
            phrases = listOf(
                "notification reader on",
                "turn on notification reader",
                "enable notification reader",
                "read notifications on",
                "notification reader on pannu"
            )
        ),

        // VOXORA NOTIFICATION READER OFF
        AssistantCommand(
            intent = AssistantIntent.VOXORA_NOTIFICATION_READER_OFF,
            phrases = listOf(
                "notification reader off",
                "turn off notification reader",
                "disable notification reader",
                "read notifications off",
                "notification reader off pannu"
            )
        ),

        // VOXORA THEME ON
        AssistantCommand(
            intent = AssistantIntent.VOXORA_THEME_ON,
            phrases = listOf(
                "theme on",
                "turn on theme",
                "enable theme",
                "voxora theme on",
                "theme on pannu"
            )
        ),

        // VOXORA THEME OFF
        AssistantCommand(
            intent = AssistantIntent.VOXORA_THEME_OFF,
            phrases = listOf(
                "theme off",
                "turn off theme",
                "disable theme",
                "voxora theme off",
                "theme off pannu"
            )
        )
    )
}