package com.example.voxora

import java.util.Locale

object VoxoraCommandDetector {

    fun detectIntent(command: String): IntentData {
        val text = normalize(command)

        return when {
            isHelpCommand(text) -> IntentData(VoxoraIntent.OPEN_HELP)

            isTranslateCommand(text) -> IntentData(VoxoraIntent.OPEN_TRANSLATOR)

            isDeveloperOptionsCommand(text) -> IntentData(VoxoraIntent.OPEN_DEVELOPER_OPTIONS)

            isWifiCommand(text) -> IntentData(VoxoraIntent.OPEN_WIFI)

            isBluetoothCommand(text) -> IntentData(VoxoraIntent.OPEN_BLUETOOTH)

            isNetworkCommand(text) -> IntentData(VoxoraIntent.OPEN_NETWORK)

            isSettingsCommand(text) -> IntentData(VoxoraIntent.OPEN_SETTINGS)

            isTorchOnCommand(text) -> IntentData(VoxoraIntent.FLASHLIGHT_ON)

            isTorchOffCommand(text) -> IntentData(VoxoraIntent.FLASHLIGHT_OFF)

            isHomeCommand(text) -> IntentData(VoxoraIntent.GO_HOME)

            isBackCommand(text) -> IntentData(VoxoraIntent.GO_BACK)

            isCallCommand(text) -> {
                val name = extractNameAfterCall(text)
                IntentData(VoxoraIntent.CALL_CONTACT, contactName = name)
            }

            isOpenCommand(text) -> {
                val appName = extractAppName(text)
                IntentData(VoxoraIntent.OPEN_APP, appName = appName)
            }

            else -> IntentData(VoxoraIntent.UNKNOWN)
        }
    }

    private fun normalize(text: String): String {
        return text
            .lowercase(Locale.getDefault())
            .trim()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), "")
            .replace(Regex("\\s+"), " ")
    }

    private fun isOpenCommand(text: String): Boolean {
        return text.startsWith("open ") ||
                text.contains(" open ") ||
                text.startsWith("launch ") ||
                text.startsWith("start ")
    }

    private fun isCallCommand(text: String): Boolean {
        return text.startsWith("call ") ||
                text.startsWith("dial ") ||
                text.contains(" call ")
    }

    private fun extractAppName(text: String): String {
        return when {
            text.startsWith("open ") -> text.removePrefix("open ").trim()
            text.startsWith("launch ") -> text.removePrefix("launch ").trim()
            text.startsWith("start ") -> text.removePrefix("start ").trim()
            else -> text
        }
    }

    private fun extractNameAfterCall(text: String): String {
        return when {
            text.startsWith("call ") -> text.removePrefix("call ").trim()
            text.startsWith("dial ") -> text.removePrefix("dial ").trim()
            else -> ""
        }
    }

    private fun isHelpCommand(text: String): Boolean {
        return text == "help" ||
                text.contains("open help") ||
                text.contains("show help") ||
                text.contains("voxora help")
    }

    private fun isTranslateCommand(text: String): Boolean {
        return text == "translate" ||
                text.contains("open translator") ||
                text.contains("translator") ||
                text.contains("translation") ||
                text.contains("do translate")
    }

    private fun isDeveloperOptionsCommand(text: String): Boolean {
        return text.contains("developer options") ||
                text.contains("open developer settings") ||
                text.contains("developer settings")
    }

    private fun isWifiCommand(text: String): Boolean {
        return text == "wifi" ||
                text.contains("open wifi") ||
                text.contains("wifi settings")
    }

    private fun isBluetoothCommand(text: String): Boolean {
        return text == "bluetooth" ||
                text.contains("open bluetooth") ||
                text.contains("bluetooth settings")
    }

    private fun isNetworkCommand(text: String): Boolean {
        return text.contains("network settings") ||
                text.contains("mobile network") ||
                text.contains("internet settings")
    }

    private fun isSettingsCommand(text: String): Boolean {
        return text == "settings" ||
                text.contains("open settings")
    }

    private fun isTorchOnCommand(text: String): Boolean {
        return text.contains("torch on") ||
                text.contains("flashlight on") ||
                text.contains("turn on torch") ||
                text.contains("turn on flashlight") ||
                text.contains("light on")
    }

    private fun isTorchOffCommand(text: String): Boolean {
        return text.contains("torch off") ||
                text.contains("flashlight off") ||
                text.contains("turn off torch") ||
                text.contains("turn off flashlight") ||
                text.contains("light off")
    }

    private fun isHomeCommand(text: String): Boolean {
        return text == "home" || text.contains("go home")
    }

    private fun isBackCommand(text: String): Boolean {
        return text == "back" || text.contains("go back")
    }
}