package com.example.voxora

import android.content.Intent
import android.os.Bundle
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class LanguageActivity : AppCompatActivity() {

    private lateinit var switchTamil: Switch
    private lateinit var switchEnglish: Switch
    private lateinit var switchHindi: Switch
    private lateinit var switchJapanese: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_language)

        switchTamil = findViewById(R.id.switchTamil)
        switchEnglish = findViewById(R.id.switchEnglish)
        switchHindi = findViewById(R.id.switchHindi)
        switchJapanese = findViewById(R.id.switchJapanese)

        val currentLang = TamilLanguageManager.getLanguage(this)
        updateSwitches(currentLang)

        switchTamil.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("ta")
        }

        switchEnglish.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("en")
        }

        switchHindi.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("hi")
        }

        switchJapanese.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("ja")
        }
    }

    private fun selectLanguage(lang: String) {
        TamilLanguageManager.setLanguage(this, lang)
        updateSwitches(lang)
        if (getSharedPreferences("voxora_settings", MODE_PRIVATE)
                .getBoolean("text_to_speech", true)) {
            val prewarmIntent = Intent(
                VoxoraAccessibilityService.ACTION_PREWARM_SELECTED_SPEECH
            )
            prewarmIntent.setPackage(packageName)
            sendBroadcast(prewarmIntent)
        }

        val label = when (lang) {
            "ta" -> "Tamil"
            "hi" -> "Hindi"
            "ja" -> "Japanese"
            else -> "English"
        }

        Toast.makeText(this, "Language set to $label", Toast.LENGTH_SHORT).show()
    }

    private fun updateSwitches(lang: String) {
        switchTamil.setOnCheckedChangeListener(null)
        switchEnglish.setOnCheckedChangeListener(null)
        switchHindi.setOnCheckedChangeListener(null)
        switchJapanese.setOnCheckedChangeListener(null)

        switchTamil.isChecked = lang == "ta"
        switchEnglish.isChecked = lang == "en"
        switchHindi.isChecked = lang == "hi"
        switchJapanese.isChecked = lang == "ja"

        switchTamil.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("ta")
        }

        switchEnglish.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("en")
        }

        switchHindi.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("hi")
        }

        switchJapanese.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectLanguage("ja")
        }
    }
}