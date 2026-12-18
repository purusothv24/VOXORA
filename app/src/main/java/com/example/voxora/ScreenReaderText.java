package com.example.voxora;

import java.util.ArrayList;
import java.text.BreakIterator;
import java.util.List;
import java.util.Locale;

final class ScreenReaderText {

    static final class Segment {
        private final String text;
        private final Character.UnicodeScript script;

        Segment(String text, Character.UnicodeScript script) {
            this.text = text;
            this.script = script;
        }

        String getText() {
            return text;
        }

        Character.UnicodeScript getScript() {
            return script;
        }
    }

    private ScreenReaderText() {
    }

    static List<Segment> splitByScript(String text) {
        List<Segment> segments = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return segments;
        }

        StringBuilder current = new StringBuilder();
        Character.UnicodeScript currentScript = null;
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            offset += Character.charCount(codePoint);
            Character.UnicodeScript nextScript = Character.isLetter(codePoint)
                    ? Character.UnicodeScript.of(codePoint)
                    : Character.UnicodeScript.COMMON;

            if (nextScript != Character.UnicodeScript.COMMON
                    && currentScript != null
                    && currentScript != Character.UnicodeScript.COMMON
                    && currentScript != nextScript) {
                segments.add(new Segment(current.toString(), currentScript));
                current.setLength(0);
                currentScript = nextScript;
            } else if (nextScript != Character.UnicodeScript.COMMON
                    && currentScript == Character.UnicodeScript.COMMON) {
                if (current.length() > 0) {
                    segments.add(new Segment(current.toString(), currentScript));
                    current.setLength(0);
                }
                currentScript = nextScript;
            } else if (currentScript == null) {
                currentScript = nextScript;
            }
            current.appendCodePoint(codePoint);
        }

        if (current.length() > 0) {
            segments.add(new Segment(current.toString(), currentScript));
        }
        return segments;
    }

    static String normalizeClickedText(CharSequence text) {
        return text == null ? "" : text.toString().replaceAll("\\s+", " ").trim();
    }

    static int[] findTextRange(String sourceText, String targetText, int fromIndex) {
        if (sourceText == null || targetText == null || targetText.isEmpty()
                || targetText.length() > sourceText.length()) {
            return null;
        }

        int start = Math.max(0, fromIndex);
        int lastStart = sourceText.length() - targetText.length();
        for (int index = start; index <= lastStart; index++) {
            if (sourceText.regionMatches(true, index, targetText, 0, targetText.length())) {
                return new int[]{index, index + targetText.length()};
            }
        }

        String normalizedTarget = normalizeWord(targetText);
        if (normalizedTarget.isEmpty()) {
            return null;
        }
        for (int[] range : getWordRanges(sourceText)) {
            if (range[0] >= start
                    && normalizedTarget.equals(normalizeWord(
                    sourceText.substring(range[0], range[1])
            ))) {
                return range;
            }
        }
        return null;
    }

    private static String normalizeWord(String word) {
        StringBuilder normalized = new StringBuilder();
        for (int offset = 0; offset < word.length();) {
            int codePoint = word.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (Character.isLetterOrDigit(codePoint)) {
                normalized.appendCodePoint(Character.toLowerCase(codePoint));
            }
        }
        return normalized.toString();
    }

    static String primaryAccessibleLabel(CharSequence label) {
        String normalized = normalizeClickedText(label);
        int detailSeparator = normalized.indexOf(',');
        if (detailSeparator > 0) {
            normalized = normalized.substring(0, detailSeparator).trim();
        }
        if (normalized.toLowerCase(Locale.ROOT).endsWith(" is opening")) {
            normalized = normalized.substring(0, normalized.length() - 11).trim();
        }
        if (normalized.toLowerCase(Locale.ROOT).endsWith(" chat")) {
            normalized = normalized.substring(0, normalized.length() - 5).trim();
        }
        return normalized;
    }

    static boolean isUnwantedClickedMetadata(String text) {
        String normalized = normalizeClickedText(text).toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()
                || normalized.matches("^\\d{1,2}:\\d{2}(\\s?(am|pm))?$")) {
            return true;
        }
        switch (normalized) {
            case "today":
            case "yesterday":
            case "sent":
            case "delivered":
            case "read":
            case "typing":
            case "online":
            case "unread":
            case "forwarded":
            case "audio":
            case "video":
            case "image":
            case "document":
                return true;
            default:
                return false;
        }
    }

    static boolean containsTimestampMetadata(String text) {
        return text != null
                && text.matches("(?s).*?(?<![\\p{L}\\p{N}])\\d{1,2}:\\d{2}"
                + "(?:\\s*(?:am|pm))?(?![\\p{L}\\p{N}]).*");
    }

    static String removeTimestampMetadata(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll(
                "(?i)(?<![\\p{L}\\p{N}])\\d{1,2}:\\d{2}(?:\\s*(?:am|pm))?(?![\\p{L}\\p{N}])",
                " "
        ).replaceAll("\\s+", " ").trim();
    }

    static boolean isHomeScreenPackage(String packageName) {
        if (packageName == null) {
            return false;
        }
        String normalized = packageName.toLowerCase(Locale.ROOT);
        return normalized.contains("launcher")
                || normalized.contains("quickstep")
                || normalized.contains("trebuchet")
                || normalized.equals("com.miui.home")
                || normalized.equals("com.android.home")
                || normalized.equals("com.google.android.apps.nexuslauncher");
    }

    static boolean shouldCancelScreenReadOnClick(
            String eventPackage,
            String screenReadPackage,
            long eventTime,
            long screenReadStartTime
    ) {
        return eventPackage != null
                && !eventPackage.isEmpty()
                && screenReadPackage != null
                && !screenReadPackage.isEmpty()
                && screenReadPackage.equals(eventPackage)
                && eventTime > screenReadStartTime;
    }

    static boolean shouldCancelForReadAloudDisabled(boolean clickedSpeechActive) {
        return clickedSpeechActive;
    }

    static boolean isFloatingButtonClick(String viewId, String packageName) {
        if (!"com.example.voxora".equals(packageName) || viewId == null) {
            return false;
        }
        return viewId.endsWith(":id/floatingScreenReadButton")
                || viewId.endsWith(":id/floatingScreenWriteButton");
    }

    static boolean shouldIgnoreClickDuringScreenRead(
            String eventPackage,
            String voxoraPackage,
            long eventTime,
            long screenReadStartTime,
            boolean floatingButtonClick
    ) {
        return floatingButtonClick
                || (eventPackage != null && eventPackage.equals(voxoraPackage))
                || eventTime <= screenReadStartTime;
    }

    static boolean shouldSuppressOpeningAppLabel(
            String label,
            String appLabel,
            String eventPackage,
            String previouslyAnnouncedPackage
    ) {
        return label != null
                && appLabel != null
                && eventPackage != null
                && !eventPackage.isEmpty()
                && label.trim().equalsIgnoreCase(appLabel.trim());
    }

    static int[] mapSpeechRangeToSource(
            String sourceText,
            String spokenText,
            int rangeStart,
            int rangeEnd
    ) {
        if (sourceText == null || sourceText.isEmpty()
                || spokenText == null || spokenText.isEmpty()) {
            return null;
        }

        int start = Math.max(0, Math.min(rangeStart, spokenText.length()));
        int end = Math.max(start, Math.min(rangeEnd, spokenText.length()));
        if (start == end) {
            return null;
        }
        if (sourceText.equals(spokenText)) {
            return new int[]{start, end};
        }

        List<int[]> sourceWords = getWordRanges(sourceText);
        List<int[]> spokenWords = getWordRanges(spokenText);
        if (sourceWords.isEmpty() || spokenWords.isEmpty()) {
            return null;
        }

        int firstSpokenWord = findWordAt(spokenWords, start);
        int lastSpokenWord = findWordAt(spokenWords, end - 1);
        if (firstSpokenWord < 0 || lastSpokenWord < 0) {
            return null;
        }
        int firstSourceWord = mapSpokenWordToSource(
                sourceText,
                spokenText,
                sourceWords,
                spokenWords,
                firstSpokenWord
        );
        int lastSourceWord = mapSpokenWordToSource(
                sourceText,
                spokenText,
                sourceWords,
                spokenWords,
                lastSpokenWord
        );
        if (lastSourceWord < firstSourceWord) {
            lastSourceWord = firstSourceWord;
        }
        return new int[]{
                sourceWords.get(firstSourceWord)[0],
                sourceWords.get(lastSourceWord)[1]
        };
    }

    private static int mapSpokenWordToSource(
            String sourceText,
            String spokenText,
            List<int[]> sourceWords,
            List<int[]> spokenWords,
            int spokenWordIndex
    ) {
        if (spokenWordIndex < 0 || spokenWordIndex >= spokenWords.size()) {
            return 0;
        }
        int[] spokenRange = spokenWords.get(spokenWordIndex);
        String spokenWord = normalizeWord(
                spokenText.substring(spokenRange[0], spokenRange[1])
        );
        int expectedSourceWord = mapWordIndex(
                spokenWordIndex,
                spokenWords.size(),
                sourceWords.size()
        );
        int exactSourceWord = -1;
        int exactDistance = Integer.MAX_VALUE;
        for (int sourceWordIndex = 0; sourceWordIndex < sourceWords.size(); sourceWordIndex++) {
            int[] range = sourceWords.get(sourceWordIndex);
            if (normalizeWord(sourceText.substring(range[0], range[1])).equals(spokenWord)
                    && Math.abs(sourceWordIndex - expectedSourceWord) < exactDistance) {
                exactSourceWord = sourceWordIndex;
                exactDistance = Math.abs(sourceWordIndex - expectedSourceWord);
            }
        }
        if (exactSourceWord >= 0) {
            return exactSourceWord;
        }

        List<int[]> sourceSentences = getSentenceRanges(sourceText);
        List<int[]> spokenSentences = getSentenceRanges(spokenText);
        if (sourceSentences.size() <= 1 || spokenSentences.size() <= 1) {
            return mapWordIndex(spokenWordIndex, spokenWords.size(), sourceWords.size());
        }

        int spokenSentenceIndex = findContainingRange(spokenSentences, spokenRange[0]);
        int sourceSentenceIndex = mapWordIndex(
                spokenSentenceIndex,
                spokenSentences.size(),
                sourceSentences.size()
        );
        int[] spokenSentence = spokenSentences.get(spokenSentenceIndex);
        int[] sourceSentence = sourceSentences.get(sourceSentenceIndex);
        List<Integer> spokenSentenceWords = wordsInSentence(spokenWords, spokenSentence);
        List<Integer> sourceSentenceWords = wordsInSentence(sourceWords, sourceSentence);
        if (spokenSentenceWords.isEmpty() || sourceSentenceWords.isEmpty()) {
            return mapWordIndex(spokenWordIndex, spokenWords.size(), sourceWords.size());
        }

        int expectedLocalIndex = mapWordIndex(
                spokenSentenceWords.indexOf(spokenWordIndex),
                spokenSentenceWords.size(),
                sourceSentenceWords.size()
        );
        int localExactSourceWord = -1;
        int localExactDistance = Integer.MAX_VALUE;
        for (int localIndex = 0; localIndex < sourceSentenceWords.size(); localIndex++) {
            int sourceWordIndex = sourceSentenceWords.get(localIndex);
            int[] range = sourceWords.get(sourceWordIndex);
            String sourceWord = normalizeWord(sourceText.substring(range[0], range[1]));
            if (sourceWord.equals(spokenWord)
                    && Math.abs(localIndex - expectedLocalIndex) < localExactDistance) {
                localExactSourceWord = sourceWordIndex;
                localExactDistance = Math.abs(localIndex - expectedLocalIndex);
            }
        }
        if (localExactSourceWord >= 0) {
            return localExactSourceWord;
        }

        int localSpokenWord = spokenSentenceWords.indexOf(spokenWordIndex);
        int localSourceWord = mapWordIndex(
                localSpokenWord,
                spokenSentenceWords.size(),
                sourceSentenceWords.size()
        );
        return sourceSentenceWords.get(localSourceWord);
    }

    private static List<int[]> getSentenceRanges(String text) {
        List<int[]> ranges = new ArrayList<>();
        BreakIterator iterator = BreakIterator.getSentenceInstance(Locale.ROOT);
        iterator.setText(text);
        int start = iterator.first();
        for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
            if (containsLetterOrDigit(text, start, end)) {
                ranges.add(new int[]{start, end});
            }
        }
        return ranges;
    }

    private static int findContainingRange(List<int[]> ranges, int offset) {
        for (int i = 0; i < ranges.size(); i++) {
            if (offset >= ranges.get(i)[0] && offset < ranges.get(i)[1]) {
                return i;
            }
        }
        return ranges.size() - 1;
    }

    private static List<Integer> wordsInSentence(List<int[]> words, int[] sentence) {
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            if (words.get(i)[0] >= sentence[0] && words.get(i)[0] < sentence[1]) {
                indexes.add(i);
            }
        }
        return indexes;
    }

    private static List<int[]> getWordRanges(String text) {
        List<int[]> ranges = new ArrayList<>();
        BreakIterator iterator = BreakIterator.getWordInstance(Locale.ROOT);
        iterator.setText(text);
        int start = iterator.first();
        for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
            if (containsLetterOrDigit(text, start, end)) {
                ranges.add(new int[]{start, end});
            }
        }
        return ranges;
    }

    private static boolean containsLetterOrDigit(String text, int start, int end) {
        for (int offset = start; offset < end;) {
            int codePoint = text.codePointAt(offset);
            if (Character.isLetterOrDigit(codePoint)) {
                return true;
            }
            offset += Character.charCount(codePoint);
        }
        return false;
    }

    private static int findWordAt(List<int[]> wordRanges, int offset) {
        for (int i = 0; i < wordRanges.size(); i++) {
            int[] range = wordRanges.get(i);
            if (offset >= range[0] && offset < range[1]) {
                return i;
            }
        }
        int nearest = 0;
        for (int i = 1; i < wordRanges.size(); i++) {
            if (Math.abs(wordRanges.get(i)[0] - offset)
                    < Math.abs(wordRanges.get(nearest)[0] - offset)) {
                nearest = i;
            }
        }
        return nearest;
    }

    private static int mapWordIndex(int wordIndex, int spokenWordCount, int sourceWordCount) {
        if (spokenWordCount <= 1 || sourceWordCount <= 1) {
            return 0;
        }
        return Math.round((float) wordIndex * (sourceWordCount - 1) / (spokenWordCount - 1));
    }

    static String fallbackLanguage(Character.UnicodeScript script) {
        if (script == null) {
            return null;
        }
        switch (script) {
            case LATIN:
                return "en";
            case TAMIL:
                return "ta";
            case DEVANAGARI:
                return "hi";
            case HIRAGANA:
            case KATAKANA:
                return "ja";
            case HAN:
                return "zh";
            default:
                return null;
        }
    }

    static String fastSourceLanguage(Character.UnicodeScript script) {
        if (script == Character.UnicodeScript.TAMIL) {
            return "ta";
        }
        if (script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA) {
            return "ja";
        }
        return null;
    }

    static boolean matchesTargetLanguageScript(
            Character.UnicodeScript script,
            String targetLanguage
    ) {
        if (script == null || targetLanguage == null) {
            return false;
        }
        switch (targetLanguage) {
            case "en":
                return script == Character.UnicodeScript.LATIN;
            case "ta":
                return script == Character.UnicodeScript.TAMIL;
            case "hi":
                return script == Character.UnicodeScript.DEVANAGARI;
            case "ja":
                return script == Character.UnicodeScript.HIRAGANA
                        || script == Character.UnicodeScript.KATAKANA;
            default:
                return false;
        }
    }

    static float[][] estimateCharacterBounds(
            String text,
            float left,
            float top,
            float right,
            float bottom,
            float density
    ) {
        float[][] bounds = new float[text.length()][];
        if (text.isEmpty() || right <= left || bottom <= top) {
            return bounds;
        }

        float safeDensity = Math.max(0.5f, density);
        float maxLineUnits = Math.max(1f, (right - left) / (8f * safeDensity));
        float[] lineUnits = new float[text.length()];
        int[] lineNumbers = new int[text.length()];
        int line = 0;
        float units = 0;
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);
            float glyphUnits = glyphUnits(codePoint);
            if (codePoint == '\n') {
                line++;
                units = 0;
                offset += charCount;
                continue;
            }
            if (Character.isWhitespace(codePoint)) {
                float nextWordUnits = nextWordUnits(text, offset + charCount);
                if (units > 0 && units + glyphUnits + nextWordUnits > maxLineUnits) {
                    line++;
                    units = 0;
                }
            } else if (units > 0 && units + glyphUnits > maxLineUnits) {
                line++;
                units = 0;
            }
            for (int i = 0; i < charCount; i++) {
                lineUnits[offset + i] = units;
                lineNumbers[offset + i] = line;
            }
            units += glyphUnits;
            offset += charCount;
        }

        int lineCount = line + 1;
        float lineStride = (bottom - top) / lineCount;
        float textHeight = Math.min(lineStride * 0.78f, 22f * safeDensity);
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);
            if (codePoint == '\n') {
                offset += charCount;
                continue;
            }
            int lineNumber = lineNumbers[offset];
            float leftEdge = left + lineUnits[offset] * (right - left) / maxLineUnits;
            float width = glyphUnits(codePoint) * (right - left) / maxLineUnits;
            float lineTop = top + lineNumber * lineStride + (lineStride - textHeight) / 2f;
            float[] characterBounds = {
                    leftEdge,
                    lineTop,
                    Math.min(right, leftEdge + Math.max(width, 1f)),
                    lineTop + textHeight
            };
            for (int i = 0; i < charCount; i++) {
                bounds[offset + i] = characterBounds;
            }
            offset += charCount;
        }
        return bounds;
    }

    private static float nextWordUnits(String text, int offset) {
        float units = 0;
        for (int index = offset; index < text.length();) {
            int codePoint = text.codePointAt(index);
            if (Character.isWhitespace(codePoint)) {
                break;
            }
            units += glyphUnits(codePoint);
            index += Character.charCount(codePoint);
        }
        return units;
    }

    private static float glyphUnits(int codePoint) {
        if (Character.isWhitespace(codePoint)) {
            return 0.3f;
        }
        Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        if (script == Character.UnicodeScript.HAN
                || script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA
                || script == Character.UnicodeScript.HANGUL) {
            return 1f;
        }
        if (Character.getType(codePoint) == Character.NON_SPACING_MARK) {
            return 0.1f;
        }
        return Character.isUpperCase(codePoint) ? 0.68f : 0.55f;
    }

    static boolean requiresTranslation(Segment segment, String targetLanguage) {
        Character.UnicodeScript script = segment.getScript();
        return script != null
                && script != Character.UnicodeScript.COMMON
                && !matchesTargetLanguageScript(script, targetLanguage);
    }

    static boolean containsOnlySelectedLanguage(List<Segment> segments, String targetLanguage) {
        boolean hasLetter = false;
        boolean hasHan = false;
        boolean hasJapaneseKana = false;
        for (Segment segment : segments) {
            Character.UnicodeScript script = segment.getScript();
            if (script == null || script == Character.UnicodeScript.COMMON) {
                continue;
            }
            hasLetter = true;
            if (script == Character.UnicodeScript.HAN) {
                hasHan = true;
                continue;
            }
            if ("ja".equals(targetLanguage)
                    && (script == Character.UnicodeScript.HIRAGANA
                    || script == Character.UnicodeScript.KATAKANA)) {
                hasJapaneseKana = true;
            }
            if (!matchesTargetLanguageScript(script, targetLanguage)) {
                return false;
            }
        }
        if ("ja".equals(targetLanguage) && hasHan && !hasJapaneseKana) {
            return false;
        }
        return hasLetter;
    }

    static boolean isNavigationAwayLabel(CharSequence label) {
        if (label == null) {
            return false;
        }
        String normalized = normalizeLabel(label.toString());
        switch (normalized) {
            case "back":
            case "go back":
            case "navigate up":
            case "navigation up":
            case "close":
            case "exit":
            case "home":
            case "பின்":
            case "பின்னால்":
            case "திரும்பு":
            case "மூடு":
            case "வெளியேறு":
            case "वापस":
            case "पीछे":
            case "बंद":
            case "बाहर निकलें":
            case "戻る":
            case "閉じる":
            case "終了":
            case "ホーム":
                return true;
            default:
                return false;
        }
    }

    private static String normalizeLabel(String label) {
        String lowerCase = label.toLowerCase(Locale.ROOT);
        StringBuilder normalized = new StringBuilder();
        boolean previousWasSeparator = true;
        for (int offset = 0; offset < lowerCase.length();) {
            int codePoint = lowerCase.codePointAt(offset);
            offset += Character.charCount(codePoint);
            int type = Character.getType(codePoint);
            if (Character.isLetterOrDigit(codePoint)
                    || type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                normalized.appendCodePoint(codePoint);
                previousWasSeparator = false;
            } else if (!previousWasSeparator) {
                normalized.append(' ');
                previousWasSeparator = true;
            }
        }
        int length = normalized.length();
        if (length > 0 && normalized.charAt(length - 1) == ' ') {
            normalized.setLength(length - 1);
        }
        return normalized.toString();
    }
}
