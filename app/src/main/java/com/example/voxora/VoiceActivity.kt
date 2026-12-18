package com.example.voxora

import android.Manifest
import com.example.voxora.assistant.CommandMatcher
import com.example.voxora.assistant.CommandNormalizer
import com.example.voxora.assistant.AssistantIntent
import android.content.Intent
import android.content.SharedPreferences
import android.provider.Settings
import android.content.IntentFilter
import android.os.BatteryManager

import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import java.text.DateFormat
import java.util.Date

class VoiceActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private companion object {
        const val REQUEST_MICROPHONE_PERMISSION = 100
        const val REQUEST_CALL_PERMISSIONS = 101
    }

    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var speechIntent: Intent
    private val handler = Handler(Looper.getMainLooper())

    private var userStartedSpeaking = false
    private var isListeningNow = false
    private var pendingCallAction: (() -> Unit)? = null

    private lateinit var tts: TextToSpeech
    private lateinit var tvListening: TextView
    private lateinit var tvSpokenText: TextView
    private lateinit var btnTapToSpeak: FrameLayout
    private lateinit var imgWave: ImageView
    private lateinit var voiceActionHandler: VoiceActionHandler

    private val silenceTimeout = Runnable {
        if (!userStartedSpeaking) {
            isListeningNow = false
            speechRecognizer.cancel()
            tvListening.text = "Please speak again"
            tvListening.visibility = View.VISIBLE
            speakSelected("Please speak again")

            handler.postDelayed({
                tvListening.visibility = View.INVISIBLE
            }, 1500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_voice)

        tts = TextToSpeech(this, this)
        voiceActionHandler = VoiceActionHandler(this, tts)

        tvListening = findViewById(R.id.tvListening)
        tvSpokenText = findViewById(R.id.tvSpokenText)
        btnTapToSpeak = findViewById(R.id.btnTapToSpeak)
        imgWave = findViewById(R.id.imgWave)

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            val speechLanguage = when (TamilLanguageManager.getLanguage(this@VoiceActivity)) {
                "ta" -> "ta-IN"
                "hi" -> "hi-IN"
                "ja" -> "ja-JP"
                else -> "en-IN"
            }
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguage)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLanguage)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000L)
        }

        speechRecognizer.setRecognitionListener(object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                isListeningNow = true
                userStartedSpeaking = false

                tvListening.text = "Listening..."
                tvListening.visibility = View.VISIBLE

                imgWave.alpha = 0.35f
                imgWave.scaleY = 1f
                imgWave.scaleX = 1f

                handler.removeCallbacks(silenceTimeout)
                handler.postDelayed(silenceTimeout, 4000)
            }

            override fun onBeginningOfSpeech() {
                userStartedSpeaking = true
                handler.removeCallbacks(silenceTimeout)
            }

            override fun onRmsChanged(rmsdB: Float) {
                val safeRms = rmsdB.coerceAtLeast(0f)

                val alpha = (0.2f + (safeRms / 12f)).coerceIn(0.2f, 1f)
                val scaleY = (0.6f + (safeRms / 8f)).coerceIn(0.6f, 2.2f)
                val scaleX = (0.95f + (safeRms / 30f)).coerceIn(0.95f, 1.15f)

                runOnUiThread {
                    imgWave.alpha = alpha
                    imgWave.scaleY = scaleY
                    imgWave.scaleX = scaleX
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningNow = false
            }

            override fun onError(error: Int) {
                isListeningNow = false
                handler.removeCallbacks(silenceTimeout)

                imgWave.alpha = 0f
                imgWave.scaleY = 1f
                imgWave.scaleX = 1f

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        tvListening.text = "Please speak again"
                        tvListening.visibility = View.VISIBLE
                        speakSelected("Please speak again")

                        handler.postDelayed({
                            tvListening.visibility = View.INVISIBLE
                        }, 1500)
                    }

                    else -> {
                        tvListening.visibility = View.INVISIBLE
                        Toast.makeText(
                            this@VoiceActivity,
                            "Voice recognition error: $error",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            private fun chooseBestCommandCandidate(matches: List<String>): String {
                var best = matches.first().trim()
                var bestScore = scoreCommand(best)

                for (item in matches) {
                    val score = scoreCommand(item)
                    if (score > bestScore) {
                        best = item.trim()
                        bestScore = score
                    }
                }
                return best
            }

            private fun scoreCommand(raw: String): Int {
                val text = raw.lowercase(Locale.getDefault()).trim()
                var score = 0

                if (text.contains("camera")) score += 5
                if (text.contains("youtube")) score += 5
                if (text.contains("whatsapp")) score += 5
                if (text.contains("chrome")) score += 5
                if (text.contains("settings")) score += 5

                if (text.contains("open")) score += 4
                if (text.contains("pannu")) score += 4
                if (text.contains("pan")) score += 3
                if (text.contains("panel")) score += 3
                if (text.contains("pano")) score += 3
                if (text.contains("thira")) score += 4
                if (text.contains("thir")) score += 4

                if (text.contains("camera open")) score += 8
                if (text.contains("open camera")) score += 8
                if (text.contains("youtube open")) score += 8
                if (text.contains("open youtube")) score += 8
                if (text.contains("whatsapp open")) score += 8
                if (text.contains("open whatsapp")) score += 8

                return score
            }
            override fun onResults(results: Bundle?) {
                isListeningNow = false
                handler.removeCallbacks(silenceTimeout)

                tvListening.visibility = View.INVISIBLE
                imgWave.alpha = 0f
                imgWave.scaleY = 1f
                imgWave.scaleX = 1f

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val bestText = chooseBestCommandCandidate(matches)
                    tvSpokenText.text = bestText
                    handleNewCommandEngine(bestText)
                }

            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    tvSpokenText.text = matches[0]
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        btnTapToSpeak.setOnClickListener {
            requestMicrophoneAndListen()
        }

        window.decorView.post {
            startVoiceInputAutomatically()
        }
    }
    private fun handleNewCommandEngine(spokenText: String) {
        val normalizedText = CommandNormalizer.normalize(spokenText)
        val intent = CommandMatcher.matchCommand(normalizedText)

        when (intent) {
            AssistantIntent.OPEN_CAMERA -> {
                voiceActionHandler.handleTranslatedCommandOrSearch("open camera")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_SETTINGS -> {
                voiceActionHandler.handleTranslatedCommandOrSearch("open settings")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_TRANSLATOR -> {
                voiceActionHandler.handleTranslatedCommandOrSearch("open translator")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_HELP -> {
                startActivity(Intent(this, HelpActivity::class.java))
                clearVoiceUi()
            }

            AssistantIntent.ASK_TIME -> {
                answerTime()
                clearVoiceUi()
            }

            AssistantIntent.ASK_DATE -> {
                answerDate()
                clearVoiceUi()
            }

            AssistantIntent.ASK_BATTERY -> {
                answerBattery()
                clearVoiceUi()
            }

            AssistantIntent.FLASHLIGHT_ON -> {
                voiceActionHandler.handleTranslatedCommandOrSearch("flashlight on")
                clearVoiceUi()
            }

            AssistantIntent.FLASHLIGHT_OFF -> {
                voiceActionHandler.handleTranslatedCommandOrSearch("flashlight off")
                clearVoiceUi()
            }

            AssistantIntent.EMERGENCY_SOS -> {
                speakSelected("Emergency mode activated")
                clearVoiceUi()
            }
            AssistantIntent.CALL_POLICE -> {
                callNumberWithPermission("100", "Calling police")
            }
            AssistantIntent.CALL_AMBULANCE -> {
                callNumberWithPermission("108", "Calling ambulance")
            }
            AssistantIntent.CALL_FIRE_ENGINE -> {
                callNumberWithPermission("101", "Calling fire service")
            }

            AssistantIntent.SHARE_LOCATION -> {
                speakSelected("Location sharing will be added next")
                clearVoiceUi()
            }

            AssistantIntent.WIFI_ON -> {
                openSystemSettingsPage(Settings.ACTION_WIFI_SETTINGS, "Opening Wi Fi settings")
                clearVoiceUi()
            }

            AssistantIntent.WIFI_OFF -> {
                openSystemSettingsPage(Settings.ACTION_WIFI_SETTINGS, "Opening Wi Fi settings")
                clearVoiceUi()
            }

            AssistantIntent.MOBILE_DATA_ON -> {
                openSystemSettingsPage(Settings.ACTION_DATA_USAGE_SETTINGS, "Opening mobile data settings")
                clearVoiceUi()
            }

            AssistantIntent.MOBILE_DATA_OFF -> {
                openSystemSettingsPage(Settings.ACTION_DATA_USAGE_SETTINGS, "Opening mobile data settings")
                clearVoiceUi()
            }

            AssistantIntent.BLUETOOTH_ON -> {
                openSystemSettingsPage(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening bluetooth settings")
                clearVoiceUi()
            }

            AssistantIntent.BLUETOOTH_OFF -> {
                openSystemSettingsPage(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening bluetooth settings")
                clearVoiceUi()
            }

            AssistantIntent.AIRPLANE_MODE_ON -> {
                openSystemSettingsPage(Settings.ACTION_AIRPLANE_MODE_SETTINGS, "Opening airplane mode settings")
                clearVoiceUi()
            }

            AssistantIntent.AIRPLANE_MODE_OFF -> {
                openSystemSettingsPage(Settings.ACTION_AIRPLANE_MODE_SETTINGS, "Opening airplane mode settings")
                clearVoiceUi()
            }

            AssistantIntent.BATTERY_SAVER_ON -> {
                openSystemSettingsPage(Settings.ACTION_BATTERY_SAVER_SETTINGS, "Opening battery saver settings")
                clearVoiceUi()
            }

            AssistantIntent.BATTERY_SAVER_OFF -> {
                openSystemSettingsPage(Settings.ACTION_BATTERY_SAVER_SETTINGS, "Opening battery saver settings")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_WIFI_SETTINGS -> {
                openSystemSettingsPage(Settings.ACTION_WIFI_SETTINGS, "Opening Wi Fi settings")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_NETWORK_SETTINGS -> {
                openSystemSettingsPage(Settings.ACTION_DATA_USAGE_SETTINGS, "Opening network settings")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_DEVELOPER_OPTIONS -> {
                openSystemSettingsPage(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "Opening developer options")
                clearVoiceUi()
            }

            AssistantIntent.OPEN_WIRELESS_DEBUGGING -> {
                openSystemSettingsPage(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "Opening developer options for wireless debugging")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_TTS_ON -> {
                setVoxoraBooleanSetting("text_to_speech", true, "Text to speech turned on")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_TTS_OFF -> {
                setVoxoraBooleanSetting("text_to_speech", false, "Text to speech turned off")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_TALKBACK_ON -> {
                setVoxoraBooleanSetting("talkback", true, "TalkBack turned on")
                openSystemSettingsPage(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Opening accessibility settings")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_TALKBACK_OFF -> {
                setVoxoraBooleanSetting("talkback", false, "TalkBack turned off")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_NOTIFICATION_READER_ON -> {
                setVoxoraBooleanSetting("notification_reader", true, "Notification reader turned on")
                openSystemSettingsPage(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, "Opening notification access settings")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_NOTIFICATION_READER_OFF -> {
                setVoxoraBooleanSetting("notification_reader", false, "Notification reader turned off")
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_LANGUAGE_ENGLISH_ON -> {
                startActivity(Intent(this, LanguageActivity::class.java))
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_LANGUAGE_ENGLISH_OFF -> {
                startActivity(Intent(this, LanguageActivity::class.java))
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_LANGUAGE_TAMIL_ON -> {
                startActivity(Intent(this, LanguageActivity::class.java))
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_LANGUAGE_TAMIL_OFF -> {
                startActivity(Intent(this, LanguageActivity::class.java))
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_THEME_ON -> {
                setVoxoraTheme(true)
                clearVoiceUi()
            }

            AssistantIntent.VOXORA_THEME_OFF -> {
                setVoxoraTheme(false)
                clearVoiceUi()
            }
            AssistantIntent.UNKNOWN -> {
                handleVoiceCommand(spokenText)
            }

            else -> {
                handleVoiceCommand(spokenText)
            }
        }
    }
    private fun handleVoiceCommand(command: String) {
        val normalized = CommandNormalizer.normalize(command)
        if (containsCallAction(normalized)) {
            runWithCallPermissions(command) {
                dispatchVoiceCommand(command)
            }
            return
        }
        dispatchVoiceCommand(command)
    }

    private fun dispatchVoiceCommand(command: String) {
        voiceActionHandler.handleCommand(command, object : VoiceActionHandler.CommandResultCallback {
            override fun onHandled() {
                clearVoiceUi()
            }

            override fun onNeedsTranslation() {
                TranslationHelper.translateToEnglish(
                    this@VoiceActivity,
                    command,
                    onSuccess = { translatedText ->
                        runOnUiThread {
                                runWithCallPermissions(translatedText) {
                                    voiceActionHandler.handleTranslatedCommandOrSearch(translatedText)
                                    clearVoiceUi()
                                }
                        }
                    },
                    onFailure = {
                        runOnUiThread {
                            runWithCallPermissions(command) {
                                voiceActionHandler.handleTranslatedCommandOrSearch(command)
                                clearVoiceUi()
                            }
                        }
                    }
                )
            }
        })
    }
    private fun startVoiceInputAutomatically() {
        requestMicrophoneAndListen()
    }

    private fun requestMicrophoneAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            tvListening.text = "Allow microphone access to speak"
            tvListening.visibility = View.VISIBLE
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQUEST_MICROPHONE_PERMISSION
            )
            return
        }
        startListeningWithPrompt()
    }

    private fun startListeningWithPrompt() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition is not available on this phone", Toast.LENGTH_LONG).show()
            return
        }

        tvSpokenText.text = ""
        tvListening.text = "Listening..."
        tvListening.visibility = View.VISIBLE
        if (tts.isSpeaking) {
            tts.stop()
        }
        speakSelected(TamilLanguageManager.listeningMessage(this))

        handler.postDelayed({
            if (!isListeningNow && !isFinishing && !isDestroyed) {
                try {
                    handler.removeCallbacks(silenceTimeout)
                    speechRecognizer.cancel()
                    speechRecognizer.startListening(speechIntent)
                } catch (e: IllegalStateException) {
                    Toast.makeText(this, "Unable to start listening. Please try again.", Toast.LENGTH_SHORT).show()
                }
            }
        }, 1400)
    }

    private fun containsCallAction(text: String): Boolean {
        return Regex("\\b(call|dial|phone)\\b").containsMatchIn(text)
    }

    private fun runWithCallPermissions(command: String, action: () -> Unit) {
        val normalized = CommandNormalizer.normalize(command)
        if (!containsCallAction(normalized) && !Regex("\\b\\d{3,}\\b").containsMatchIn(normalized)) {
            action()
            return
        }

        val neededPermissions = if (Regex("\\b\\d{3,}\\b").containsMatchIn(normalized)) {
            arrayOf(Manifest.permission.CALL_PHONE)
        } else {
            arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
        }
        val missingPermissions = neededPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isEmpty()) {
            action()
            return
        }

        pendingCallAction = action
        ActivityCompat.requestPermissions(
            this,
            missingPermissions.toTypedArray(),
            REQUEST_CALL_PERMISSIONS
        )
    }

    private fun callNumberWithPermission(number: String, announcement: String) {
        runWithCallPermissions(number) {
            speakSelected(announcement)
            voiceActionHandler.handleTranslatedCommandOrSearch("call $number")
            clearVoiceUi()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQUEST_MICROPHONE_PERMISSION -> {
                val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    startListeningWithPrompt()
                } else {
                    tvListening.text = "Microphone access is needed to speak"
                    tvListening.visibility = View.VISIBLE
                    Toast.makeText(this, "Allow microphone access to use voice commands", Toast.LENGTH_LONG).show()
                }
            }
            REQUEST_CALL_PERMISSIONS -> {
                val granted = grantResults.isNotEmpty() &&
                    grantResults.all { it == PackageManager.PERMISSION_GRANTED }
                val action = pendingCallAction
                pendingCallAction = null
                if (granted) {
                    action?.invoke()
                } else {
                    Toast.makeText(this, "Allow phone access to make this call", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    private fun clearVoiceUi() {
        handler.postDelayed({
            tvSpokenText.text = ""
            tvListening.visibility = View.INVISIBLE
            imgWave.alpha = 0f
            imgWave.scaleY = 1f
            imgWave.scaleX = 1f
        }, 1500)
    }

    private fun openSystemSettingsPage(action: String, spokenMessage: String) {
        try {
            val intent = Intent(action)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            speakSelected(spokenMessage)
        } catch (e: Exception) {
            try {
                val fallbackIntent = Intent(Settings.ACTION_SETTINGS)
                fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(fallbackIntent)
                speakSelected("Requested settings page is not available on this phone. Opening settings instead.")
            } catch (ex: Exception) {
                Toast.makeText(this, "Unable to open settings", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setVoxoraBooleanSetting(key: String, value: Boolean, spokenMessage: String) {
        val prefs: SharedPreferences = getSharedPreferences("voxora_settings", MODE_PRIVATE)
        prefs.edit().putBoolean(key, value).apply()
        speakSelected(spokenMessage)
    }

    private fun answerTime() {
        val locale = Locale.forLanguageTag(TamilLanguageManager.getSpeechLanguageTag(this))
        val formattedTime = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date())
        val prefix = when (TamilLanguageManager.getLanguage(this)) {
            "ta" -> "இப்போது நேரம் "
            "hi" -> "अभी समय है "
            "ja" -> "現在の時刻は"
            else -> "The time is "
        }
        speakSelected(prefix + formattedTime)
    }

    private fun answerDate() {
        val locale = Locale.forLanguageTag(TamilLanguageManager.getSpeechLanguageTag(this))
        val formattedDate = DateFormat.getDateInstance(DateFormat.FULL, locale).format(Date())
        val prefix = when (TamilLanguageManager.getLanguage(this)) {
            "ta" -> "இன்றைய தேதி "
            "hi" -> "आज की तारीख "
            "ja" -> "今日は"
            else -> "Today is "
        }
        speakSelected(prefix + formattedDate)
    }

    private fun answerBattery() {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level < 0 || scale <= 0) {
            speakSelected(when (TamilLanguageManager.getLanguage(this)) {
                "ta" -> "மின்கலன் அளவைப் பெற முடியவில்லை"
                "hi" -> "बैटरी का स्तर पता नहीं चल सका"
                "ja" -> "バッテリー残量を確認できません"
                else -> "I couldn't check the battery level"
            })
            return
        }

        val percent = level * 100 / scale
        val prefix = when (TamilLanguageManager.getLanguage(this)) {
            "ta" -> "மின்கலனில் "
            "hi" -> "बैटरी "
            "ja" -> "バッテリー残量は"
            else -> "Battery is at "
        }
        val suffix = when (TamilLanguageManager.getLanguage(this)) {
            "ta" -> " சதவீதம்"
            "hi" -> " प्रतिशत"
            "ja" -> "パーセントです"
            else -> " percent"
        }
        speakSelected("$prefix$percent$suffix")
    }

    private fun setVoxoraTheme(darkMode: Boolean) {
        getSharedPreferences("voxora_settings", MODE_PRIVATE)
            .edit()
            .putBoolean("dark_mode", darkMode)
            .apply()
        AppCompatDelegate.setDefaultNightMode(
            if (darkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        speakSelected(if (darkMode) "Dark theme turned on" else "Light theme turned on")
    }

    private fun openInternetPanelCompat(spokenMessage: String) {
        try {
            val action = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            } else {
                Settings.ACTION_WIRELESS_SETTINGS
            }

            val intent = Intent(action)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            speakSelected(spokenMessage)
        } catch (e: Exception) {
            openSystemSettingsPage(Settings.ACTION_WIRELESS_SETTINGS, spokenMessage)
        }
    }

    private fun openBluetoothPageCompat(spokenMessage: String) {
        try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            speakSelected(spokenMessage)
        } catch (e: Exception) {
            openSystemSettingsPage(Settings.ACTION_SETTINGS, spokenMessage)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            TamilLanguageManager.applyTTSLanguage(this, tts)
        }
    }

    private fun speakSelected(text: String) {
        SelectedLanguageSpeech.speak(this, tts, text, "VOXORA_VOICE_RESPONSE")
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        speechRecognizer.cancel()
        speechRecognizer.destroy()
        tts.stop()
        tts.shutdown()
    }
}