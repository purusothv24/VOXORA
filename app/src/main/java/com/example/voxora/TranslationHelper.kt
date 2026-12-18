package com.example.voxora

import android.content.Context
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

object TranslationHelper {

    fun translateToEnglish(
        context: Context,
        inputText: String,
        onSuccess: (String) -> Unit,
        onFailure: () -> Unit
    ) {
        val sourceLang = detectSourceLanguage(inputText)

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(TranslateLanguage.ENGLISH)
            .build()

        val translator = Translation.getClient(options)

        translator.downloadModelIfNeeded()
            .addOnSuccessListener {
                translator.translate(inputText)
                    .addOnSuccessListener { translatedText ->
                        try {
                            onSuccess(translatedText)
                        } finally {
                            translator.close()
                        }
                    }
                    .addOnFailureListener {
                        try {
                            onFailure()
                        } finally {
                            translator.close()
                        }
                    }
            }
            .addOnFailureListener {
                onFailure()
                translator.close()
            }
    }

    private fun detectSourceLanguage(text: String): String {
        return when {
            containsTamil(text) -> TranslateLanguage.TAMIL
            containsHindi(text) -> TranslateLanguage.HINDI
            containsJapanese(text) -> TranslateLanguage.JAPANESE
            else -> TranslateLanguage.ENGLISH
        }
    }

    private fun containsTamil(text: String): Boolean {
        return text.any { it in '\u0B80'..'\u0BFF' }
    }

    private fun containsHindi(text: String): Boolean {
        return text.any { it in '\u0900'..'\u097F' }
    }

    private fun containsJapanese(text: String): Boolean {
        return text.any {
            it in '\u3040'..'\u30FF' || it in '\u3400'..'\u9FFF' || it in '\uF900'..'\uFAFF'
        }
    }
}