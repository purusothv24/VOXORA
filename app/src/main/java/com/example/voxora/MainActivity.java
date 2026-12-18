package com.example.voxora;

import android.app.SearchManager;
import android.content.Intent;
import androidx.core.content.ContextCompat;
import android.content.ActivityNotFoundException;
import android.provider.Settings;
import android.net.Uri;
import android.os.Build;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import android.Manifest;
import android.speech.tts.TextToSpeech;
import androidx.core.app.ActivityCompat;

public class MainActivity extends AppCompatActivity implements RecognitionListener {

    private String currentLanguageCode = "en-IN";
    private static final int REQUEST_VOICE_PERMISSION = 103;
    private SpeechRecognizer speechRecognizer;

    private Intent speechIntent;


    private TextToSpeech tts;
    private boolean ttsInitialized;

    private FrameLayout btnVoice;
    private ImageView imgLogo;
    private void prepareSpeechIntent(String languageCode) {
        speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        speechIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        speechIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode);
        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageCode);
        speechIntent.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false);
        speechIntent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        speechIntent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L);
        speechIntent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L);
        speechIntent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000L);
    }

    private String getSelectedSpeechLanguageCode() {
        switch (TamilLanguageManager.getLanguage(this)) {
            case "ta":
                return "ta-IN";
            case "hi":
                return "hi-IN";
            case "ja":
                return "ja-JP";
            default:
                return "en-IN";
        }
    }

    private String normalizeText(String input) {
        if (input == null) return "";

        String text = input.toLowerCase(Locale.ROOT).trim();

        // Remove punctuation
        text = text.replaceAll("[^\\p{L}\\p{M}\\p{N}\\s]", " ");
        text = text.replaceAll("\\s+", " ").trim();

        text = text.replaceAll("\\b(launch|start)\\b", "open");
        text = text.replaceAll("\\bopen\\s+pannu\\b", "open");
        text = text.replaceAll("\\bpannu\\s+da\\b", "open");
        text = text.replaceAll(
                "\\b(pannunga|pannuu|pannu|pan|pana|pano|panel|thirakku|thira|thir|thor|thora|thera)\\b",
                "open"
        );

        // Common app misrecognitions
        text = text.replace("you tube", "youtube");
        text = text.replace("u tube", "youtube");
        text = text.replace("what's app", "whatsapp");
        text = text.replace("whats app", "whatsapp");
        text = text.replace("what app", "whatsapp");
        text = text.replace("whats up", "whatsapp");
        text = text.replace("what's up", "whatsapp");
        text = text.replace("insta gram", "instagram");
        text = text.replace("tele gram", "telegram");
        text = text.replace("goo gal", "google");

        // Tamil words that may appear directly
        text = text.replace("கேமரா", "camera");
        text = text.replace("யூடியூப்", "youtube");
        text = text.replace("வாட்ஸ்அப்", "whatsapp");
        text = text.replace("குரோம்", "chrome");
        text = text.replace("செட்டிங்ஸ்", "settings");
        text = text.replace("உதவி", "help");
        // Extra cleanup
        text = text.replace("the app", "");
        text = text.replace(" app", "");
        text = text.replace("please", "");
        text = text.replaceAll("\\s+", " ").trim();

        return text;
    }
    private boolean containsAnyWord(String text, String... words) {
        if (text == null) return false;
        for (String word : words) {
            if ((" " + text + " ").contains(" " + word + " ")) return true;
        }
        return false;
    }

    private boolean hasOpenAction(String text) {
        text = normalizeText(text);
        return containsAnyWord(text, "open");
    }

    private boolean hasTarget(String text, String... targets) {
        text = normalizeText(text);
        return containsAnyWord(text, targets);
    }
    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) return true;
        }
        return false;
    }
    private boolean isLikelyCommand(String rawText) {
        String text = normalizeText(rawText);

        boolean hasAction = hasOpenAction(text);

        boolean hasKnownTarget = hasTarget(text,
                "camera", "settings", "help",
                "whatsapp", "youtube", "chrome",
                "instagram", "telegram", "calculator", "maps");

        return hasAction || hasKnownTarget;
    }

    private void searchInGoogle(String query) {
        Intent intent = new Intent(Intent.ACTION_WEB_SEARCH);
        intent.putExtra(SearchManager.QUERY, query);
        startActivity(intent);
    }
    private boolean isClearlyNotCommand(String rawText) {
        String text = normalizeText(rawText);

        boolean looksCommandLike =
                hasOpenAction(text) ||
                        hasTarget(text,
                                "camera", "settings", "help",
                                "youtube", "whatsapp", "chrome",
                                "instagram", "telegram", "calculator", "maps");

        return !looksCommandLike;
    }

    private boolean openAppByNameWithAliases(String spokenText) {
        if (spokenText == null || spokenText.trim().isEmpty()) return false;

        String text = normalizeText(spokenText);

        // Strong aliases
        if (text.contains("whatsapp")) text = "whatsapp";
        else if (text.contains("youtube")) text = "youtube";
        else if (text.contains("chrome")) text = "chrome";
        else if (text.contains("instagram")) text = "instagram";
        else if (text.contains("telegram")) text = "telegram";
        else if (text.contains("calculator")) text = "calculator";
        else if (text.contains("maps")) text = "maps";
        else if (text.contains("google")) text = "google";

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);

        for (ApplicationInfo appInfo : apps) {
            String appName = pm.getApplicationLabel(appInfo).toString().toLowerCase().trim();

            if (appName.equals(text) || appName.contains(text) || text.contains(appName)) {
                Intent launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName);
                if (launchIntent != null) {
                    startActivity(launchIntent);
                    return true;
                }
            }
        }

        return false;
    }
    private boolean hasActionWord(String text) {
        text = normalizeText(text);
        return containsAny(text,
                "open", "launch", "start",
                "pannu", "panel", "pano",
                "kholo", "kolo", "colo",
                "開いて", "ひらいて", "開く");
    }
    private int commandScore(String rawText) {
        String text = normalizeText(rawText);
        int score = 0;

        if (hasOpenAction(text)) score += 5;

        if (hasTarget(text, "camera")) score += 5;
        if (hasTarget(text, "youtube")) score += 5;
        if (hasTarget(text, "whatsapp")) score += 5;
        if (hasTarget(text, "chrome")) score += 5;
        if (hasTarget(text, "settings")) score += 5;
        if (hasTarget(text, "help")) score += 3;
        if (hasTarget(text, "instagram", "telegram", "calculator", "maps")) score += 4;

        // strong known phrases
        if (text.contains("camera open")) score += 5;
        if (text.contains("open camera")) score += 5;
        if (text.contains("youtube open")) score += 5;
        if (text.contains("open youtube")) score += 5;
        if (text.contains("whatsapp open")) score += 5;
        if (text.contains("open whatsapp")) score += 5;
        if (text.contains("chrome open")) score += 5;
        if (text.contains("open chrome")) score += 5;

        return score;
    }

    private boolean hasTargetWord(String text, String... targets) {
        text = normalizeText(text);
        return containsAny(text, targets);
    }

    private boolean processCommand(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) return false;

        String text = normalizeText(rawText);

        // CAMERA
        if (hasTarget(text, "camera") && hasOpenAction(text)) {
            Intent intent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            startActivity(intent);
            return true;
        }

        // SETTINGS
        if (hasTarget(text, "settings", "setting") && hasOpenAction(text)) {
            Intent intent = new Intent(android.provider.Settings.ACTION_SETTINGS);
            startActivity(intent);
            return true;
        }

        // HELP
        if (hasTarget(text, "help") && hasOpenAction(text)) {
            Toast.makeText(this, "Help clicked", Toast.LENGTH_SHORT).show();
            return true;
        }

        // FIXED APPS
        if (hasTarget(text, "youtube") && hasOpenAction(text)) {
            return openAppByNameWithAliases("youtube");
        }

        if (hasTarget(text, "whatsapp") && hasOpenAction(text)) {
            return openAppByNameWithAliases("whatsapp");
        }

        if (hasTarget(text, "chrome") && hasOpenAction(text)) {
            return openAppByNameWithAliases("chrome");
        }

        if (hasTarget(text, "instagram") && hasOpenAction(text)) {
            return openAppByNameWithAliases("instagram");
        }

        if (hasTarget(text, "telegram") && hasOpenAction(text)) {
            return openAppByNameWithAliases("telegram");
        }

        if (hasTarget(text, "calculator") && hasOpenAction(text)) {
            return openAppByNameWithAliases("calculator");
        }

        if (hasTarget(text, "maps") && hasOpenAction(text)) {
            return openAppByNameWithAliases("maps");
        }

        // GENERIC "open <app>"
        if (hasOpenAction(text)) {
            String appName = text.replace("open", "").trim();
            if (!appName.isEmpty()) {
                return openAppByNameWithAliases(appName);
            }
        }

        return false;
    }
    private String chooseBestCommandCandidate(List<String> matches) {
        String best = matches.get(0);
        int bestScore = commandScore(best);

        for (String match : matches) {
            int score = commandScore(match);
            if (score > bestScore) {
                best = match;
                bestScore = score;
            }
        }

        return normalizeText(best);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        btnVoice = findViewById(R.id.btnVoice);
        imgLogo = findViewById(R.id.imgLogo);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ttsInitialized = true;
                TamilLanguageManager.applyTTSLanguage(this, tts);
            }
        });

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(this);
        currentLanguageCode = getSelectedSpeechLanguageCode();
        prepareSpeechIntent(currentLanguageCode);

        FrameLayout btnTranslator = findViewById(R.id.btnTranslator);
        FrameLayout btnReadText = findViewById(R.id.btnReadText);
        FrameLayout btnSettings = findViewById(R.id.btnSettings);
        FrameLayout btnHelp = findViewById(R.id.btnHelp);

        btnVoice.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, VoiceActivity.class);
            startActivity(intent);
        });

        btnTranslator.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, TranslatorActivity.class);
            startActivity(intent);
        });

        btnReadText.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, TranslatorActivity.class);
            intent.putExtra(TranslatorActivity.EXTRA_READ_TEXT_ALOUD, true);
            startActivity(intent);
        });

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
            startActivity(intent);
        });

        btnHelp.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, HelpActivity.class);
            startActivity(intent);
        });


        if (getIntent().getBooleanExtra("startListening", false)) {
            startVoiceListening();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        imgLogo.setImageResource(R.drawable.voxora_content_logo);
        if (ttsInitialized) {
            TamilLanguageManager.applyTTSLanguage(this, tts);
        }
        currentLanguageCode = getSelectedSpeechLanguageCode();
        prepareSpeechIntent(currentLanguageCode);
        boolean canDrawOverlays = android.provider.Settings.canDrawOverlays(this);
        boolean floatingButtonEnabled = FloatingButtonPreferences.isAnyEnabled(
                this,
                canDrawOverlays
        );
        if (canDrawOverlays && floatingButtonEnabled) {
            startService(new Intent(this, VoxoraFloatingService.class));
        }
    }

    public void startVoiceListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_VOICE_PERMISSION
            );
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition is not available on this phone", Toast.LENGTH_LONG).show();
            return;
        }

        try {
            speechRecognizer.startListening(speechIntent);
            if (tts != null) {
                SelectedLanguageSpeech.speak(
                        this,
                        tts,
                        TamilLanguageManager.listeningMessage(this),
                        "VOXORA_LISTENING"
                );
            }
        } catch (IllegalStateException e) {
            Toast.makeText(this, "Unable to start listening. Please try again.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getBooleanExtra("startListening", false)) {
            startVoiceListening();
        }
    }

    private boolean isOpenCommand(String text) {
        if (text == null) return false;

        text = text.toLowerCase().trim();

        return text.contains("open")
                || text.contains("launch")
                || text.contains("start")
                || text.contains("kholo")
                || text.contains("open pannu")
                || text.contains("thira")
                || text.contains("thir");
    }
    private String normalizeCommand(String text) {
        if (text == null) return "";

        text = text.toLowerCase().trim();

        text = text.replace("launch", "open");
        text = text.replace("start", "open");
        text = text.replace("kholo", "open");
        text = text.replace("open pannu", "open");
        text = text.replace("app", "");
        text = text.replace("the", "");
        text = text.replace("please", "");

        return text.trim();
    }
    private String extractAppName(String command) {
        command = normalizeCommand(command);

        command = command.replace("open", "").trim();

        return command;
    }
    private boolean openAppByName(String spokenAppName) {
        if (spokenAppName == null || spokenAppName.isEmpty()) {
            return false;
        }

        spokenAppName = spokenAppName.toLowerCase().trim();

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);

        for (ApplicationInfo appInfo : apps) {
            String appName = pm.getApplicationLabel(appInfo).toString().toLowerCase().trim();

            if (appName.equals(spokenAppName) || appName.contains(spokenAppName) || spokenAppName.contains(appName)) {
                Intent launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName);
                if (launchIntent != null) {
                    startActivity(launchIntent);
                    return true;
                }
            }
        }

        return false;
    }



    // 🎧 RESULTS
    @Override
    public void onResults(Bundle results) {
        ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);

        if (matches == null || matches.isEmpty()) {
            Toast.makeText(MainActivity.this, "No speech result", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean executed = false;
        String bestText = "";

        for (String rawText : matches) {
            String normalized = normalizeText(rawText);

            if (bestText.isEmpty()) {
                bestText = normalized;
            }

            if (processCommand(normalized)) {
                Toast.makeText(MainActivity.this, "Command: " + normalized, Toast.LENGTH_SHORT).show();
                executed = true;
                break;
            }

            if (isLikelyCommand(normalized)) {
                bestText = normalized;
            }
        }

        if (!executed) {
            Toast.makeText(MainActivity.this, "You said: " + bestText, Toast.LENGTH_SHORT).show();

            if (!isLikelyCommand(bestText)) {
                searchInGoogle(bestText);
            } else {
                Toast.makeText(MainActivity.this, "Command recognized but not executed", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ⚠ ERRORS
    @Override
    public void onError(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                Toast.makeText(this, "Didn't catch that clearly. Try again.", Toast.LENGTH_SHORT).show();
                break;

            case SpeechRecognizer.ERROR_AUDIO:
            case SpeechRecognizer.ERROR_CLIENT:
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
            case SpeechRecognizer.ERROR_SERVER:
                Toast.makeText(this, "Voice recognition error: " + error, Toast.LENGTH_SHORT).show();
                break;

            default:
                Toast.makeText(this, "Voice recognition failed", Toast.LENGTH_SHORT).show();
                break;
        }
    }


    // 🔁 Required overrides
    @Override public void onReadyForSpeech(Bundle params) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float rmsdB) {}
    @Override public void onBufferReceived(byte[] buffer) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle partialResults) {}
    @Override public void onEvent(int eventType, Bundle params) {}

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_VOICE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceListening();
            } else {
                Toast.makeText(this, "Allow microphone access to use voice commands", Toast.LENGTH_LONG).show();
            }
        }
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        if (tts != null) {
            tts.shutdown();
        }
    }
}
