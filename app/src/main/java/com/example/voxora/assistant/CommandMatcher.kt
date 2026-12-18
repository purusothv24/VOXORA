package com.example.voxora.assistant

import java.util.Locale

object CommandMatcher {

    fun matchCommand(spokenText: String): AssistantIntent {
        val normalizedText = spokenText.lowercase(Locale.ROOT).trim()

        for (command in CommandCatalog.commands) {
            for (phrase in command.phrases) {
                val phrasePattern = Regex(
                    "(?<![\\p{L}\\p{M}\\p{N}])${Regex.escape(phrase)}(?![\\p{L}\\p{M}\\p{N}])"
                )
                if (phrasePattern.containsMatchIn(normalizedText)) {
                    return command.intent
                }
            }
        }

        return AssistantIntent.UNKNOWN
    }
}