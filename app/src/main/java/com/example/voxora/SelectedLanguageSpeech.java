package com.example.voxora;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.widget.Toast;

import com.google.android.gms.tasks.Task;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.List;
import java.util.function.Consumer;

public final class SelectedLanguageSpeech {

    private static final String TAG = "VoxoraSpeech";

    private SelectedLanguageSpeech() {
    }

    public static void speak(Context context, TextToSpeech tts, String text, String utteranceId) {
        if (tts == null || text == null || text.trim().isEmpty()) {
            return;
        }

        Context appContext = context.getApplicationContext();
        String targetLanguage = TamilLanguageManager.getTranslateLanguageCode(appContext);
        List<ScreenReaderText.Segment> segments = ScreenReaderText.splitByScript(text);
        if (ScreenReaderText.containsOnlySelectedLanguage(segments, targetLanguage)) {
            speakInSelectedLanguage(appContext, tts, text, utteranceId);
            return;
        }
        translateSegments(
                appContext,
                tts,
                segments,
                0,
                new StringBuilder(),
                targetLanguage,
                utteranceId
        );
    }

    private static void translateSegments(
            Context context,
            TextToSpeech tts,
            List<ScreenReaderText.Segment> segments,
            int index,
            StringBuilder translatedText,
            String targetLanguage,
            String utteranceId
    ) {
        if (index >= segments.size()) {
            speakInSelectedLanguage(context, tts, translatedText.toString(), utteranceId);
            return;
        }

        ScreenReaderText.Segment segment = segments.get(index);
        String segmentText = segment.getText();
        int start = 0;
        int end = segmentText.length();
        while (start < end && Character.isWhitespace(segmentText.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(segmentText.charAt(end - 1))) {
            end--;
        }
        String prefix = segmentText.substring(0, start);
        String core = segmentText.substring(start, end);
        String suffix = segmentText.substring(end);
        if (core.isEmpty() || !ScreenReaderText.requiresTranslation(segment, targetLanguage)) {
            translatedText.append(segmentText);
            translateSegments(
                    context,
                    tts,
                    segments,
                    index + 1,
                    translatedText,
                    targetLanguage,
                    utteranceId
            );
            return;
        }

        identifySegmentLanguage(context, core, segment.getScript(), sourceLanguage ->
                translateSegment(
                        context,
                        tts,
                        sourceLanguage,
                        core,
                        prefix,
                        suffix,
                        segments,
                        index,
                        translatedText,
                        targetLanguage,
                        utteranceId
                ));
    }

    private static void identifySegmentLanguage(
            Context context,
            String text,
            Character.UnicodeScript script,
            Consumer<String> onIdentified
    ) {
        String fastSourceLanguage = ScreenReaderText.fastSourceLanguage(script);
        if (fastSourceLanguage != null) {
            onIdentified.accept(fastSourceLanguage);
            return;
        }

        LanguageIdentifier identifier = LanguageIdentification.getClient();
        String sample = text.length() > 1000 ? text.substring(0, 1000) : text;
        Task<String> identification = identifier.identifyLanguage(sample);
        identification.addOnSuccessListener(sourceLanguage -> {
            identifier.close();
            String resolvedSourceLanguage = sourceLanguage == null
                    || sourceLanguage.equals("und")
                    ? ScreenReaderText.fallbackLanguage(script)
                    : sourceLanguage;
            onIdentified.accept(resolvedSourceLanguage);
        }).addOnFailureListener(error -> {
            identifier.close();
            failTranslation(context, error);
        });
    }

    private static void translateSegment(
            Context context,
            TextToSpeech tts,
            String sourceLanguage,
            String text,
            String prefix,
            String suffix,
            List<ScreenReaderText.Segment> segments,
            int index,
            StringBuilder translatedText,
            String targetLanguage,
            String utteranceId
    ) {
        if (sourceLanguage == null
                || !TranslateLanguage.getAllLanguages().contains(sourceLanguage)
                || !TranslateLanguage.getAllLanguages().contains(targetLanguage)) {
            Log.e(TAG, "Unsupported selected-language translation: "
                    + sourceLanguage + " -> " + targetLanguage);
            failTranslation(context, null);
            return;
        }
        if (sourceLanguage.equals(targetLanguage)) {
            translatedText.append(prefix).append(text).append(suffix);
            translateSegments(
                    context,
                    tts,
                    segments,
                    index + 1,
                    translatedText,
                    targetLanguage,
                    utteranceId
            );
            return;
        }

        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(targetLanguage)
                .build();
        Translator translator = Translation.getClient(options);
        translator.downloadModelIfNeeded()
                .addOnSuccessListener(unused -> translator.translate(text)
                        .addOnSuccessListener(translated -> {
                            translator.close();
                            if (translated == null || translated.trim().isEmpty()) {
                                failTranslation(context, null);
                                return;
                            }
                            translatedText.append(prefix)
                                    .append(translated.trim())
                                    .append(suffix);
                            translateSegments(
                                    context,
                                    tts,
                                    segments,
                                    index + 1,
                                    translatedText,
                                    targetLanguage,
                                    utteranceId
                            );
                        })
                        .addOnFailureListener(error -> {
                            translator.close();
                            failTranslation(context, error);
                        }))
                .addOnFailureListener(error -> {
                    translator.close();
                    failTranslation(context, error);
                });
    }

    private static void failTranslation(Context context, Exception error) {
        if (error == null) {
            Log.e(TAG, "Translation returned no text");
        } else {
            Log.e(TAG, "Selected-language translation failed", error);
        }
        Toast.makeText(
                context,
                TamilLanguageManager.translationUnavailableMessage(context),
                Toast.LENGTH_LONG
        ).show();
    }

    private static void speakInSelectedLanguage(
            Context context,
            TextToSpeech tts,
            String text,
            String utteranceId
    ) {
        if (!TamilLanguageManager.applyTTSLanguage(context, tts)) {
            Toast.makeText(
                    context,
                    TamilLanguageManager.speechUnavailableMessage(context),
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        int result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
        if (result == TextToSpeech.ERROR) {
            Log.e(TAG, "Text-to-speech rejected the selected-language utterance");
        }
    }
}
