package com.example.voxora;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;

public class SpeechToTextActivity extends AppCompatActivity {

    private static final String TAG = "VoxoraScreenWrite";
    private static final int REQ_AUDIO_PERMISSION = 101;
    private SpeechRecognizer speechRecognizer;
    private TextView statusView;
    private TextView previewView;
    private boolean finished;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_screen_write);

        TextView promptView = findViewById(R.id.screenWritePrompt);
        statusView = findViewById(R.id.screenWriteStatus);
        previewView = findViewById(R.id.screenWritePreview);
        Button cancelButton = findViewById(R.id.screenWriteCancel);
        promptView.setText(TamilLanguageManager.screenWritePrompt(this));
        statusView.setText(TamilLanguageManager.screenWriteListeningMessage(this));
        cancelButton.setText(TamilLanguageManager.screenWriteCancelLabel(this));
        cancelButton.setOnClickListener(view -> cancelScreenWrite());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                cancelScreenWrite();
            }
        });

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            failScreenWrite(TamilLanguageManager.screenWriteUnavailableMessage(this));
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQ_AUDIO_PERMISSION
            );
            return;
        }
        startListening();
    }

    private void startListening() {
        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override
                public void onReadyForSpeech(Bundle params) {
                    statusView.setText(TamilLanguageManager.screenWriteListeningMessage(
                            SpeechToTextActivity.this
                    ));
                }

                @Override
                public void onBeginningOfSpeech() {
                    statusView.setText(TamilLanguageManager.listeningMessage(
                            SpeechToTextActivity.this
                    ));
                }

                @Override
                public void onRmsChanged(float rmsdB) {
                }

                @Override
                public void onBufferReceived(byte[] buffer) {
                }

                @Override
                public void onEndOfSpeech() {
                    statusView.setText(TamilLanguageManager.listeningMessage(
                            SpeechToTextActivity.this
                    ));
                }

                @Override
                public void onError(int error) {
                    if (finished) {
                        return;
                    }
                    Log.w(TAG, "Speech recognition ended with error code " + error);
                    failScreenWrite(TamilLanguageManager.screenWriteNoSpeechMessage(
                            SpeechToTextActivity.this
                    ));
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> recognized = results == null
                            ? null
                            : results.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                    );
                    if (recognized == null || recognized.isEmpty()
                            || recognized.get(0).trim().isEmpty()) {
                        failScreenWrite(TamilLanguageManager.screenWriteNoSpeechMessage(
                                SpeechToTextActivity.this
                        ));
                        return;
                    }
                    insertSpokenText(
                            ScreenWriteText.normalizeRecognizedText(recognized.get(0))
                    );
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> recognized = partialResults == null
                            ? null
                            : partialResults.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                    );
                    if (recognized != null && !recognized.isEmpty()) {
                        previewView.setText(
                                ScreenWriteText.normalizeRecognizedText(recognized.get(0))
                        );
                    }
                }

                @Override
                public void onEvent(int eventType, Bundle params) {
                }
            });

            Intent recognitionIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            recognitionIntent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            );
            String languageTag = TamilLanguageManager.getSpeechLanguageTag(this);
            recognitionIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag);
            recognitionIntent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    languageTag
            );
            recognitionIntent.putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    TamilLanguageManager.screenWritePrompt(this)
            );
            recognitionIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            recognitionIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            speechRecognizer.startListening(recognitionIntent);
        } catch (IllegalStateException | SecurityException error) {
            Log.e(TAG, "Could not start Voxora speech recognition", error);
            failScreenWrite(TamilLanguageManager.screenWriteUnavailableMessage(this));
        }
    }

    private void insertSpokenText(String spokenText) {
        if (finished) {
            return;
        }
        finished = true;
        Intent insertIntent = new Intent(
                VoxoraAccessibilityService.ACTION_INSERT_SPOKEN_TEXT
        );
        insertIntent.setPackage(getPackageName());
        insertIntent.putExtra("spoken_text", spokenText);
        sendBroadcast(insertIntent);
        sendFinishedBroadcast();
        finish();
    }

    private void cancelScreenWrite() {
        if (finished) {
            return;
        }
        finished = true;
        if (speechRecognizer != null) {
            speechRecognizer.cancel();
        }
        Intent cancelIntent = new Intent(
                VoxoraAccessibilityService.ACTION_CANCEL_SCREEN_WRITE
        );
        cancelIntent.setPackage(getPackageName());
        sendBroadcast(cancelIntent);
        sendFinishedBroadcast();
        finish();
    }

    private void failScreenWrite(String message) {
        if (finished) {
            return;
        }
        finished = true;
        if (speechRecognizer != null) {
            speechRecognizer.cancel();
        }
        Intent cancelIntent = new Intent(
                VoxoraAccessibilityService.ACTION_CANCEL_SCREEN_WRITE
        );
        cancelIntent.setPackage(getPackageName());
        sendBroadcast(cancelIntent);
        Intent statusIntent = new Intent(
                VoxoraAccessibilityService.ACTION_SCREEN_WRITE_STATUS
        );
        statusIntent.setPackage(getPackageName());
        statusIntent.putExtra("status_message", message);
        sendBroadcast(statusIntent);
        sendFinishedBroadcast();
        finish();
    }

    private void sendFinishedBroadcast() {
        Intent finishedIntent = new Intent(
                VoxoraAccessibilityService.ACTION_SCREEN_WRITE_FINISHED
        );
        finishedIntent.setPackage(getPackageName());
        sendBroadcast(finishedIntent);
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_AUDIO_PERMISSION) {
            return;
        }
        if (grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else {
            failScreenWrite(
                    TamilLanguageManager.screenWriteMicrophonePermissionMessage(this)
            );
        }
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
        }
        super.onDestroy();
    }
}
