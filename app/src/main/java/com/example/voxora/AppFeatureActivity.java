package com.example.voxora;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Locale;

public class AppFeatureActivity extends AppCompatActivity
        implements RecognitionListener {

    String[] apps = {"WhatsApp", "Instagram", "YouTube", "Spotify"};

    private ListView listView;
    private TextView textView;

    private SpeechRecognizer speechRecognizer;
    private Intent speechIntent;
    private TextToSpeech tts;
    private static final int REQUEST_MICROPHONE_PERMISSION = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_features);

        listView = findViewById(R.id.appList);
        textView = findViewById(R.id.featureText);

        listView.setAdapter(
                new ArrayAdapter<>(this,
                        android.R.layout.simple_list_item_1,
                        apps)
        );

        // 🖱️ Touch support (keep existing feature)
        listView.setOnItemClickListener((parent, view, position, id) ->
                showFeature(apps[position])
        );

        // 🔊 TTS
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                TamilLanguageManager.applyTTSLanguage(this, tts);
                SelectedLanguageSpeech.speak(
                        this,
                        tts,
                        "Say an app name to hear its features",
                        "VOXORA_APP_FEATURES_PROMPT"
                );
            }
        });

        // 🎙️ Speech Recognizer
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(this);

        speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                TamilLanguageManager.getSpeechLanguageTag(this)
        );

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            speechRecognizer.startListening(speechIntent);
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_MICROPHONE_PERMISSION
            );
        }
    }

    // 🗣️ Voice Results
    @Override
    public void onResults(Bundle results) {
        ArrayList<String> matches =
                results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);

        if (matches == null || matches.isEmpty()) return;

        String spokenText = matches.get(0).toLowerCase(Locale.ROOT);

        for (String app : apps) {
            if (spokenText.contains(app.toLowerCase(Locale.ROOT))) {
                showFeature(app);
                return;
            }
        }

        SelectedLanguageSpeech.speak(this, tts, "App not recognized", "VOXORA_APP_NOT_FOUND");
    }

    // 📋 Show feature (used by click + voice)
    private void showFeature(String app) {
        switch (app) {
            case "WhatsApp":
                speakAndShow("WhatsApp:\nMessaging, calls, media sharing");
                break;
            case "Instagram":
                speakAndShow("Instagram:\nPhotos, reels, stories");
                break;
            case "YouTube":
                speakAndShow("YouTube:\nWatch and upload videos");
                break;
            case "Spotify":
                speakAndShow("Spotify:\nMusic and podcasts");
                break;
        }
    }

    private void speakAndShow(String text) {
        textView.setText(text);
        SelectedLanguageSpeech.speak(this, tts, text, "VOXORA_APP_FEATURE");
    }

    // 🎧 Required overrides
    @Override public void onReadyForSpeech(Bundle params) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float rmsdB) {}
    @Override public void onBufferReceived(byte[] buffer) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onError(int error) {
        Toast.makeText(this, "Voice error", Toast.LENGTH_SHORT).show();
    }
    @Override public void onPartialResults(Bundle partialResults) {}
    @Override public void onEvent(int eventType, Bundle params) {}

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MICROPHONE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                speechRecognizer.startListening(speechIntent);
            } else {
                Toast.makeText(this, "Allow microphone access to use voice commands", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speechRecognizer != null) {
            speechRecognizer.cancel();
            speechRecognizer.destroy();
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }
}
