package com.example.voxora;

import android.content.Context;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import android.widget.Toast;

import com.google.android.gms.tasks.Task;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Consumer;

public class ScreenTextTranslator {

    private static final String TAG = "VoxoraScreenReader";
    private static final int MAX_TRANSLATION_CHUNK_LENGTH = 3500;
    private static final int MAX_SPEECH_CHUNK_LENGTH = 3500;

    private final Context appContext;
    private final Queue<String> pendingTexts = new ArrayDeque<>();
    private final LanguageIdentifier languageIdentifier;
    private final Map<String, Translator> translatorCache = new LinkedHashMap<>();
    private final Set<String> readyModels = new HashSet<>();
    private final Map<String, Integer> utteranceStartOffsets = new HashMap<>();
    private TextToSpeech tts;
    private Translator translator;
    private boolean ttsReady;
    private boolean closed;
    private int requestId;
    private long requestStartedAt;
    private String configuredTtsLanguage;
    private String finalUtteranceId;
    private String currentSpeechText;
    private SpeechStateListener speechStateListener;

    public interface SpeechStateListener {
        void onSpeechStarted(int requestId, String spokenText, int start);

        void onSpeechRange(int requestId, String spokenText, int start, int end);

        void onSpeechFinished(int requestId);
    }

    public ScreenTextTranslator(Context context) {
        appContext = context.getApplicationContext();
        languageIdentifier = LanguageIdentification.getClient();
        tts = new TextToSpeech(appContext, status -> {
            if (status != TextToSpeech.SUCCESS || closed) {
                Log.e(TAG, "Text-to-speech initialization failed");
                if (!closed) {
                    showSpeechUnavailable();
                }
                return;
            }

            ttsReady = applySelectedTTSLanguage();
            if (!ttsReady) {
                showSpeechUnavailable();
                return;
            }
            installUtteranceListener();
            while (ttsReady && !pendingTexts.isEmpty()) {
                translateAndSpeakNow(pendingTexts.remove());
            }
        });
    }

    public void setSpeechStateListener(SpeechStateListener listener) {
        speechStateListener = listener;
    }

    public void prewarmSelectedLanguage() {
        if (closed) {
            return;
        }
        languageIdentifier.identifyLanguage("Hello, how are you?")
                .addOnFailureListener(error -> Log.w(
                        TAG,
                        "Could not warm screen language detection",
                        error
                ));
        String targetLanguage = TamilLanguageManager.getTranslateLanguageCode(appContext);
        if (TranslateLanguage.ENGLISH.equals(targetLanguage)) {
            return;
        }
        Translator warmTranslator = getTranslator(TranslateLanguage.ENGLISH, targetLanguage);
        warmTranslator.downloadModelIfNeeded()
                .addOnSuccessListener(unused -> warmTranslator.translate("Hello")
                        .addOnSuccessListener(warmText -> {
                            readyModels.add(modelKey(TranslateLanguage.ENGLISH, targetLanguage));
                            Log.i(
                                    TAG,
                                    "Prepared selected-language speech model for "
                                            + targetLanguage
                            );
                        })
                        .addOnFailureListener(error -> Log.w(
                                TAG,
                                "Selected-language speech will warm on the first translation",
                                error
                        )))
                .addOnFailureListener(error -> Log.w(
                        TAG,
                        "Selected-language speech model will be prepared when needed",
                        error
                ));
    }

    public int translateAndSpeak(String text) {
        if (closed || text == null || text.trim().isEmpty()) {
            return -1;
        }

        cancel();
        int currentRequest = requestId;
        requestStartedAt = SystemClock.elapsedRealtime();
        if (!ttsReady) {
            pendingTexts.add(text);
            return currentRequest;
        }
        translateAndSpeakNow(text);
        return currentRequest;
    }

    public void cancel() {
        requestId++;
        pendingTexts.clear();
        translator = null;
        finalUtteranceId = null;
        currentSpeechText = null;
        utteranceStartOffsets.clear();
        if (tts != null) {
            tts.stop();
        }
    }

    private void translateAndSpeakNow(String text) {
        int currentRequest = requestId;
        String targetLanguage = TamilLanguageManager.getTranslateLanguageCode(appContext);
        List<ScreenReaderText.Segment> segments = ScreenReaderText.splitByScript(text);
        translateSegments(
                segments,
                0,
                new StringBuilder(),
                targetLanguage,
                currentRequest
        );
    }

    private void translateSegments(
            List<ScreenReaderText.Segment> segments,
            int index,
            StringBuilder translatedText,
            String targetLanguage,
            int currentRequest
    ) {
        if (!isCurrent(currentRequest)) {
            return;
        }
        if (index >= segments.size()) {
            speakText(translatedText.toString(), currentRequest);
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
            translateSegments(segments, index + 1, translatedText, targetLanguage, currentRequest);
            return;
        }

        identifySegmentLanguage(
                core,
                segment.getScript(),
                sourceLanguage -> translateSegment(
                        sourceLanguage,
                        core,
                        prefix,
                        suffix,
                        segments,
                        index,
                        translatedText,
                        targetLanguage,
                        currentRequest
                ),
                currentRequest
        );
    }

    private void identifySegmentLanguage(
            String text,
            Character.UnicodeScript script,
            java.util.function.Consumer<String> onIdentified,
            int currentRequest
    ) {
        String fastSourceLanguage = ScreenReaderText.fastSourceLanguage(script);
        if (fastSourceLanguage != null) {
            onIdentified.accept(fastSourceLanguage);
            return;
        }

        String sample = text.length() > 1000 ? text.substring(0, 1000) : text;
        Task<String> identification = languageIdentifier.identifyLanguage(sample);
        identification.addOnSuccessListener(sourceLanguage -> {
            if (!isCurrent(currentRequest)) {
                return;
            }
            String resolvedSourceLanguage = sourceLanguage == null
                    || sourceLanguage.equals("und")
                    ? ScreenReaderText.fallbackLanguage(script)
                    : sourceLanguage;
            onIdentified.accept(resolvedSourceLanguage);
        }).addOnFailureListener(error -> {
            if (isCurrent(currentRequest)) {
                Log.e(TAG, "Screen language detection failed", error);
                failTranslation(currentRequest, error);
            }
        });
    }

    private void translateSegment(
            String sourceLanguage,
            String text,
            String prefix,
            String suffix,
            List<ScreenReaderText.Segment> segments,
            int index,
            StringBuilder translatedText,
            String targetLanguage,
            int currentRequest
    ) {
        if (!isCurrent(currentRequest)) {
            return;
        }
        if (sourceLanguage == null
                || !TranslateLanguage.getAllLanguages().contains(sourceLanguage)
                || !TranslateLanguage.getAllLanguages().contains(targetLanguage)) {
            Log.e(TAG, "Unsupported screen translation: "
                    + sourceLanguage + " -> " + targetLanguage);
            failTranslation(currentRequest, null);
            return;
        }
        if (sourceLanguage.equals(targetLanguage)) {
            translatedText.append(prefix).append(text).append(suffix);
            translateSegments(segments, index + 1, translatedText, targetLanguage, currentRequest);
            return;
        }

        Translator currentTranslator = getTranslator(sourceLanguage, targetLanguage);
        translator = currentTranslator;
        String key = modelKey(sourceLanguage, targetLanguage);
        if (readyModels.contains(key)) {
            translateWithModel(
                    currentTranslator,
                    text,
                    prefix,
                    suffix,
                    segments,
                    index,
                    translatedText,
                    targetLanguage,
                    currentRequest
            );
            return;
        }

        currentTranslator.downloadModelIfNeeded()
                .addOnSuccessListener(unused -> {
                    readyModels.add(key);
                    translateWithModel(
                            currentTranslator,
                            text,
                            prefix,
                            suffix,
                            segments,
                            index,
                            translatedText,
                            targetLanguage,
                            currentRequest
                    );
                })
                .addOnFailureListener(error -> {
                    if (isCurrent(currentRequest)) {
                        Log.e(TAG, "Screen translation model unavailable", error);
                        failTranslation(currentRequest, error);
                    }
                });
    }

    private void translateWithModel(
            Translator currentTranslator,
            String text,
            String prefix,
            String suffix,
            List<ScreenReaderText.Segment> segments,
            int index,
            StringBuilder translatedText,
            String targetLanguage,
            int currentRequest
    ) {
        if (!isCurrent(currentRequest, currentTranslator)) {
            return;
        }
        translateChunks(
                currentTranslator,
                splitIntoChunks(text, MAX_TRANSLATION_CHUNK_LENGTH),
                0,
                new StringBuilder(),
                translatedSegment -> {
                    if (!isCurrent(currentRequest, currentTranslator)) {
                        return;
                    }
                    translatedText.append(prefix)
                            .append(translatedSegment)
                            .append(suffix);
                    translateSegments(
                            segments,
                            index + 1,
                            translatedText,
                            targetLanguage,
                            currentRequest
                    );
                },
                currentRequest
        );
    }

    private void translateChunks(
            Translator currentTranslator,
            List<String> chunks,
            int index,
            StringBuilder translatedChunks,
            Consumer<String> onComplete,
            int currentRequest
    ) {
        if (!isCurrent(currentRequest, currentTranslator)) {
            return;
        }
        if (index >= chunks.size()) {
            onComplete.accept(translatedChunks.toString());
            return;
        }

        currentTranslator.translate(chunks.get(index))
                .addOnSuccessListener(translatedChunk -> {
                    if (!isCurrent(currentRequest, currentTranslator)) {
                        return;
                    }
                    if (translatedChunk == null || translatedChunk.trim().isEmpty()) {
                        failTranslation(currentRequest, null);
                        return;
                    }
                    if (translatedChunks.length() > 0) {
                        translatedChunks.append(' ');
                    }
                    translatedChunks.append(translatedChunk.trim());
                    translateChunks(
                            currentTranslator,
                            chunks,
                            index + 1,
                            translatedChunks,
                            onComplete,
                            currentRequest
                    );
                })
                .addOnFailureListener(error -> {
                    if (isCurrent(currentRequest)) {
                        Log.e(TAG, "Screen text translation failed", error);
                        failTranslation(currentRequest, error);
                    }
                });
    }

    private void speakText(String text, int currentRequest) {
        if (!isCurrent(currentRequest)) {
            return;
        }
        if (!applySelectedTTSLanguage()) {
            showSpeechUnavailable();
            notifySpeechFinished(currentRequest);
            return;
        }

        Log.i(TAG, "Selected-language speech starts after "
                + (SystemClock.elapsedRealtime() - requestStartedAt) + " ms");
        List<String> chunks = splitIntoChunks(text, MAX_SPEECH_CHUNK_LENGTH);
        currentSpeechText = text;
        utteranceStartOffsets.clear();
        finalUtteranceId = "VOXORA_SCREEN_" + currentRequest + "_" + (chunks.size() - 1);
        if (chunks.isEmpty()) {
            finalUtteranceId = null;
            notifySpeechFinished(currentRequest);
            return;
        }
        int searchFrom = 0;
        for (int i = 0; i < chunks.size(); i++) {
            String utteranceId = "VOXORA_SCREEN_" + currentRequest + "_" + i;
            int chunkStart = text.indexOf(chunks.get(i), searchFrom);
            if (chunkStart < 0) {
                Log.e(TAG, "Could not locate a speech chunk in its source text");
                finalUtteranceId = null;
                notifySpeechFinished(currentRequest);
                return;
            }
            utteranceStartOffsets.put(utteranceId, chunkStart);
            searchFrom = chunkStart + chunks.get(i).length();
            int result = tts.speak(
                    chunks.get(i),
                    i == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                    null,
                    utteranceId
            );
            if (result == TextToSpeech.ERROR) {
                Log.e(TAG, "Text-to-speech rejected a screen-reading chunk");
                finalUtteranceId = null;
                notifySpeechFinished(currentRequest);
                return;
            }
        }
    }

    private void installUtteranceListener() {
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                if (isScreenUtterance(utteranceId) && speechStateListener != null) {
                    Integer chunkStart = utteranceStartOffsets.get(utteranceId);
                    if (chunkStart != null) {
                        speechStateListener.onSpeechStarted(
                                requestId,
                                currentSpeechText,
                                chunkStart
                        );
                    }
                }
            }

            @Override
            public void onDone(String utteranceId) {
                if (utteranceId != null && utteranceId.equals(finalUtteranceId)
                        && isScreenUtterance(utteranceId)) {
                    finalUtteranceId = null;
                    currentSpeechText = null;
                    utteranceStartOffsets.clear();
                    notifySpeechFinished(requestId);
                }
            }

            @Override
            public void onRangeStart(String utteranceId, int start, int end, int frame) {
                if (!isScreenUtterance(utteranceId) || speechStateListener == null) {
                    return;
                }
                Integer chunkStart = utteranceStartOffsets.get(utteranceId);
                if (chunkStart == null || currentSpeechText == null) {
                    return;
                }
                speechStateListener.onSpeechRange(
                        requestId,
                        currentSpeechText,
                        chunkStart + start,
                        chunkStart + end
                );
            }

            @Override
            public void onError(String utteranceId) {
                finishFailedUtterance(utteranceId);
            }

            @Override
            public void onStop(String utteranceId, boolean interrupted) {
                finishFailedUtterance(utteranceId);
            }
        });
    }

    private boolean isScreenUtterance(String utteranceId) {
        return utteranceId != null
                && utteranceId.startsWith("VOXORA_SCREEN_" + requestId + "_");
    }

    private void finishFailedUtterance(String utteranceId) {
        if (isScreenUtterance(utteranceId)) {
            finalUtteranceId = null;
            currentSpeechText = null;
            utteranceStartOffsets.clear();
            notifySpeechFinished(requestId);
        }
    }

    private void notifySpeechFinished(int currentRequest) {
        if (speechStateListener != null) {
            speechStateListener.onSpeechFinished(currentRequest);
        }
    }

    private void failTranslation(int currentRequest, Exception error) {
        if (!isCurrent(currentRequest)) {
            return;
        }
        if (error == null) {
            Log.e(TAG, "Screen translation returned no translated text");
        } else {
            Log.e(TAG, "Screen translation is unavailable", error);
        }
        requestId++;
        pendingTexts.clear();
        translator = null;
        finalUtteranceId = null;
        currentSpeechText = null;
        utteranceStartOffsets.clear();
        if (tts != null) {
            tts.stop();
        }
        Toast.makeText(
                appContext,
                TamilLanguageManager.translationUnavailableMessage(appContext),
                Toast.LENGTH_LONG
        ).show();
        notifySpeechFinished(currentRequest);
    }

    private void showSpeechUnavailable() {
        Toast.makeText(
                appContext,
                TamilLanguageManager.speechUnavailableMessage(appContext),
                Toast.LENGTH_LONG
        ).show();
    }

    private boolean applySelectedTTSLanguage() {
        String selectedLanguage = TamilLanguageManager.getLanguage(appContext);
        if (selectedLanguage.equals(configuredTtsLanguage)) {
            return ttsReady;
        }

        ttsReady = TamilLanguageManager.applyTTSLanguage(appContext, tts);
        configuredTtsLanguage = ttsReady ? selectedLanguage : null;
        return ttsReady;
    }

    private List<String> splitIntoChunks(String text, int maxLength) {
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + maxLength, text.length());
            if (end < text.length()) {
                int lastSpace = text.lastIndexOf(' ', end);
                if (lastSpace > start) {
                    end = lastSpace;
                }
            }
            String chunk = text.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }
            start = end;
        }
        return chunks;
    }

    private boolean isCurrent(int currentRequest) {
        return !closed && currentRequest == requestId;
    }

    private boolean isCurrent(int currentRequest, Translator currentTranslator) {
        return isCurrent(currentRequest) && translator == currentTranslator;
    }

    private void closeTranslator() {
        for (Translator cachedTranslator : translatorCache.values()) {
            cachedTranslator.close();
        }
        translatorCache.clear();
        translator = null;
    }

    private Translator getTranslator(String sourceLanguage, String targetLanguage) {
        String key = modelKey(sourceLanguage, targetLanguage);
        Translator cachedTranslator = translatorCache.get(key);
        if (cachedTranslator != null) {
            return cachedTranslator;
        }

        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(targetLanguage)
                .build();
        Translator newTranslator = Translation.getClient(options);
        translatorCache.put(key, newTranslator);
        readyModels.remove(key);
        if (translatorCache.size() > 4) {
            String oldestKey = translatorCache.keySet().iterator().next();
            Translator oldestTranslator = translatorCache.remove(oldestKey);
            if (oldestTranslator != null && oldestTranslator != newTranslator) {
                readyModels.remove(oldestKey);
                oldestTranslator.close();
            }
        }
        return newTranslator;
    }

    private String modelKey(String sourceLanguage, String targetLanguage) {
        return sourceLanguage + "->" + targetLanguage;
    }

    public void close() {
        if (closed) {
            return;
        }
        cancel();
        closed = true;
        closeTranslator();
        if (tts != null) {
            tts.shutdown();
            tts = null;
        }
        languageIdentifier.close();
    }
}
