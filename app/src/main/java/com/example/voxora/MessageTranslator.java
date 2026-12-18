package com.example.voxora;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

public class MessageTranslator {

    private final Context appContext;
    private Translator translator;
    private TextToSpeech tts;

    public MessageTranslator(Context context, TextToSpeech tts,
                             String sourceLang, String targetLang) {

        appContext = context.getApplicationContext();
        this.tts = tts;

        TranslatorOptions options =
                new TranslatorOptions.Builder()
                        .setSourceLanguage(sourceLang)
                        .setTargetLanguage(targetLang)
                        .build();

        translator = Translation.getClient(options);

        // 📥 Download language model (one time, then offline)
        translator.downloadModelIfNeeded();
    }

    // 🔁 Translate then speak
    public void translateAndSpeak(String text) {

        translator.translate(text)
                .addOnSuccessListener(translatedText ->
                        SelectedLanguageSpeech.speak(
                                appContext,
                                tts,
                                translatedText,
                                "TRANSLATED_MSG"
                        ))
                .addOnFailureListener(error ->
                        SelectedLanguageSpeech.speak(
                                appContext,
                                tts,
                                TamilLanguageManager.translationUnavailableMessage(appContext),
                                "TRANSLATED_MSG_ERROR"
                        ));
    }
}
