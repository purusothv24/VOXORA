package com.example.voxora;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class TranslatorActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {

    public static final String EXTRA_READ_TEXT_ALOUD = "read_text_aloud";

    private PreviewView previewView;
    private TextView tvDetectedText;
    private TextView tvTranslatedText;
    private TextView tvTranslatorTitle;
    private TextView tvTranslatorDescription;
    private TextView tvDetectedLabel;
    private TextView tvTranslationLabel;
    private Button btnCaptureAgain;
    private Button btnReadText;
    private Spinner spinnerTargetLanguage;

    private ImageCapture imageCapture;
    private TextToSpeech tts;
    private Translator activeTranslator;
    private LanguageIdentifier activeLanguageIdentifier;
    private boolean hasCaptured = false;
    private boolean readTextAloudMode;
    private boolean isTtsReady;
    private String capturedText;

    private static final int CAMERA_PERMISSION_REQUEST = 101;

    private final String[] languageNames = {
            "Tamil",
            "Hindi",
            "English",
            "Telugu",
            "Malayalam",
            "Kannada"
    };

    private final Map<String, String> languageCodeMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_translator);

        readTextAloudMode = getIntent().getBooleanExtra(EXTRA_READ_TEXT_ALOUD, false);
        previewView = findViewById(R.id.previewView);
        tvDetectedText = findViewById(R.id.tvDetectedText);
        tvTranslatedText = findViewById(R.id.tvTranslatedText);
        tvTranslatorTitle = findViewById(R.id.tvTranslatorTitle);
        tvTranslatorDescription = findViewById(R.id.tvTranslatorDescription);
        tvDetectedLabel = findViewById(R.id.tvDetectedLabel);
        tvTranslationLabel = findViewById(R.id.tvTranslationLabel);
        btnCaptureAgain = findViewById(R.id.btnCaptureAgain);
        btnReadText = findViewById(R.id.btnReadText);
        spinnerTargetLanguage = findViewById(R.id.spinnerTargetLanguage);

        if (readTextAloudMode) {
            tvTranslatorTitle.setText("Read text aloud");
            tvTranslatorDescription.setText("Hold a sign or page in front of the camera.");
            tvDetectedLabel.setText("Words Voxora found");
            spinnerTargetLanguage.setVisibility(View.GONE);
            tvTranslationLabel.setVisibility(View.GONE);
            tvTranslatedText.setVisibility(View.GONE);
            btnReadText.setVisibility(View.VISIBLE);
            btnCaptureAgain.setText("Read something else");
        }

        tts = new TextToSpeech(this, this);

        setupLanguageMap();
        setupLanguageSpinner();

        btnReadText.setOnClickListener(v -> speakDetectedText());
        btnCaptureAgain.setOnClickListener(v -> {
            hasCaptured = false;
            capturedText = null;
            tvDetectedText.setText("Detecting text...");
            if (readTextAloudMode) {
                btnReadText.setEnabled(false);
                btnReadText.setText("Finding words...");
            } else {
                tvTranslatedText.setText("Translating...");
            }
            startCamera();
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    CAMERA_PERMISSION_REQUEST
            );
        }
    }

    private void setupLanguageMap() {
        languageCodeMap.put("Tamil", TranslateLanguage.fromLanguageTag("ta"));
        languageCodeMap.put("Hindi", TranslateLanguage.fromLanguageTag("hi"));
        languageCodeMap.put("English", TranslateLanguage.fromLanguageTag("en"));
        languageCodeMap.put("Telugu", TranslateLanguage.fromLanguageTag("te"));
        languageCodeMap.put("Malayalam", TranslateLanguage.fromLanguageTag("ml"));
        languageCodeMap.put("Kannada", TranslateLanguage.fromLanguageTag("kn"));
    }
    private void setupLanguageSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                languageNames
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTargetLanguage.setAdapter(adapter);
        spinnerTargetLanguage.setSelection(0);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder().build();

                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(
                        this,
                        cameraSelector,
                        preview,
                        imageCapture
                );

                previewView.postDelayed(() -> {
                    if (!hasCaptured) {
                        takePhoto();
                    }
                }, 1500);

            } catch (Exception e) {
                Toast.makeText(this, "Camera start failed", Toast.LENGTH_SHORT).show();
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void takePhoto() {
        if (imageCapture == null) return;

        imageCapture.takePicture(
                ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageCapturedCallback() {
                    @ExperimentalGetImage
                    @Override
                    public void onCaptureSuccess(@NonNull ImageProxy image) {
                        hasCaptured = true;
                        processCapturedImage(image);
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        Toast.makeText(TranslatorActivity.this, "Capture failed", Toast.LENGTH_SHORT).show();
                        exception.printStackTrace();
                    }
                }
        );
    }

    @ExperimentalGetImage
    private void processCapturedImage(ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }

        InputImage inputImage = InputImage.fromMediaImage(
                imageProxy.getImage(),
                imageProxy.getImageInfo().getRotationDegrees()
        );

        TextRecognizer latinRecognizer =
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        TextRecognizer devanagariRecognizer =
                TextRecognition.getClient(new DevanagariTextRecognizerOptions.Builder().build());

        latinRecognizer.process(inputImage)
                .addOnSuccessListener(latinResult -> {
                    String latinText = latinResult.getText() != null ? latinResult.getText().trim() : "";

                    devanagariRecognizer.process(inputImage)
                            .addOnSuccessListener(devanagariResult -> {
                                String devanagariText = devanagariResult.getText() != null
                                        ? devanagariResult.getText().trim() : "";

                                String detectedText;

                                if (devanagariText.length() > latinText.length()) {
                                    detectedText = devanagariText;
                                } else {
                                    detectedText = latinText;
                                }

                                if (detectedText.isEmpty()) {
                                    tvDetectedText.setText("No text found");
                                    if (readTextAloudMode) {
                                        btnReadText.setEnabled(false);
                                        btnReadText.setText("No words found. Try again.");
                                    } else {
                                        tvTranslatedText.setText("Nothing to translate");
                                    }
                                    latinRecognizer.close();
                                    devanagariRecognizer.close();
                                    imageProxy.close();
                                    return;
                                }

                                tvDetectedText.setText(detectedText);
                                if (readTextAloudMode) {
                                    prepareTextToRead(detectedText);
                                } else {
                                    identifyLanguageAndTranslate(detectedText);
                                }
                                latinRecognizer.close();
                                devanagariRecognizer.close();
                                imageProxy.close();
                            })
                            .addOnFailureListener(e -> {
                                if (!latinText.isEmpty()) {
                                    tvDetectedText.setText(latinText);
                                    if (readTextAloudMode) {
                                        prepareTextToRead(latinText);
                                    } else {
                                        identifyLanguageAndTranslate(latinText);
                                    }
                                } else {
                                    tvDetectedText.setText("Text recognition failed");
                                    if (readTextAloudMode) {
                                        btnReadText.setEnabled(false);
                                        btnReadText.setText("Could not read words. Try again.");
                                    } else {
                                        tvTranslatedText.setText("");
                                    }
                                }
                                latinRecognizer.close();
                                devanagariRecognizer.close();
                                imageProxy.close();
                                e.printStackTrace();
                            });
                })
                .addOnFailureListener(e -> {
                    tvDetectedText.setText("Text recognition failed");
                    if (readTextAloudMode) {
                        btnReadText.setEnabled(false);
                        btnReadText.setText("Could not read words. Try again.");
                    } else {
                        tvTranslatedText.setText("");
                    }
                    latinRecognizer.close();
                    devanagariRecognizer.close();
                    imageProxy.close();
                    e.printStackTrace();
                });
    }

    private void prepareTextToRead(String text) {
        capturedText = text;
        updateReadTextButton();
    }

    private void updateReadTextButton() {
        btnReadText.setText("Listen to these words");
        btnReadText.setEnabled(isTtsReady && capturedText != null && !capturedText.trim().isEmpty());
    }

    private void speakDetectedText() {
        if (!isTtsReady || capturedText == null || capturedText.isEmpty()) {
            Toast.makeText(this, "Voice is not ready yet. Please try again.", Toast.LENGTH_SHORT).show();
            return;
        }

        SelectedLanguageSpeech.speak(this, tts, capturedText, "voxora_read_text");
    }

    private void identifyLanguageAndTranslate(String text) {
        LanguageIdentifier languageIdentifier = replaceLanguageIdentifier();

        languageIdentifier.identifyLanguage(text)
                .addOnSuccessListener(languageCode -> {
                    closeLanguageIdentifier(languageIdentifier);
                    if (languageCode == null || languageCode.equals("und")) {
                        translateDetectedText(text, "en");
                    } else {
                        translateDetectedText(text, languageCode);
                    }
                })
                .addOnFailureListener(e -> {
                    closeLanguageIdentifier(languageIdentifier);
                    translateDetectedText(text, "en");
                    e.printStackTrace();
                });
    }

    private void translateDetectedText(String text, String sourceLanguageCode) {
        String selectedLanguage = spinnerTargetLanguage.getSelectedItem().toString();
        String targetLanguageCode = languageCodeMap.get(selectedLanguage);

        if (targetLanguageCode == null) {
            tvTranslatedText.setText("Invalid target language");
            return;
        }

        if (sourceLanguageCode.equals(targetLanguageCode)) {
            tvTranslatedText.setText(text);
            speakTranslatedText(text, selectedLanguage);
            return;
        }

        String mlKitSource = TranslateLanguage.fromLanguageTag(sourceLanguageCode);

        if (mlKitSource == null) {
            mlKitSource = TranslateLanguage.ENGLISH;
        }

        TranslatorOptions options =
                new TranslatorOptions.Builder()
                        .setSourceLanguage(mlKitSource)
                        .setTargetLanguage(targetLanguageCode)
                        .build();

        Translator translator = Translation.getClient(options);
        Translator previousTranslator = activeTranslator;
        activeTranslator = translator;
        if (previousTranslator != null) {
            previousTranslator.close();
        }

        translator.downloadModelIfNeeded()
                .addOnSuccessListener(unused ->
                        translator.translate(text)
                                .addOnSuccessListener(translatedText -> {
                                    tvTranslatedText.setText(translatedText);
                                    speakTranslatedText(translatedText, selectedLanguage);
                                    closeTranslator(translator);
                                })
                                .addOnFailureListener(e -> {
                                    tvTranslatedText.setText("Translation failed");
                                    closeTranslator(translator);
                                    e.printStackTrace();
                                })
                )
                .addOnFailureListener(e -> {
                    tvTranslatedText.setText("Model download failed");
                    closeTranslator(translator);
                    e.printStackTrace();
                });
    }

    private void closeTranslator(Translator translator) {
        if (activeTranslator == translator) {
            activeTranslator = null;
            translator.close();
        }
    }

    private LanguageIdentifier replaceLanguageIdentifier() {
        if (activeLanguageIdentifier != null) {
            activeLanguageIdentifier.close();
        }
        activeLanguageIdentifier = LanguageIdentification.getClient();
        return activeLanguageIdentifier;
    }

    private void closeLanguageIdentifier(LanguageIdentifier identifier) {
        if (activeLanguageIdentifier == identifier) {
            activeLanguageIdentifier = null;
            identifier.close();
        }
    }

    private void speakTranslatedText(String text, String selectedLanguage) {
        if (tts == null) return;

        Locale locale;

        switch (selectedLanguage) {
            case "Tamil":
                locale = new Locale("ta", "IN");
                break;
            case "Hindi":
                locale = new Locale("hi", "IN");
                break;
            case "Telugu":
                locale = new Locale("te", "IN");
                break;
            case "Malayalam":
                locale = new Locale("ml", "IN");
                break;
            case "Kannada":
                locale = new Locale("kn", "IN");
                break;
            default:
                locale = Locale.US;
                break;
        }

        int result = tts.setLanguage(locale);

        if (result < TextToSpeech.LANG_AVAILABLE) {
            Toast.makeText(this, selectedLanguage + " voice is not installed on this phone.", Toast.LENGTH_LONG).show();
            return;
        }

        TamilLanguageManager.applyCharacterVoice(this, tts, locale);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voxora_translation");
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = TamilLanguageManager.applyTTSLanguage(this, tts);
            if (!isTtsReady) {
                Toast.makeText(
                        this,
                        "The selected language voice is not installed on this phone.",
                        Toast.LENGTH_LONG
                ).show();
            }
            if (readTextAloudMode && capturedText != null) {
                updateReadTextButton();
            }
        } else {
            Toast.makeText(this, "TTS initialization failed", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (activeTranslator != null) {
            activeTranslator.close();
            activeTranslator = null;
        }
        if (activeLanguageIdentifier != null) {
            activeLanguageIdentifier.close();
            activeLanguageIdentifier = null;
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == CAMERA_PERMISSION_REQUEST
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            Toast.makeText(this, "Camera permission denied", Toast.LENGTH_SHORT).show();
            finish();
        }
    }
}