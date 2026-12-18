package com.example.voxora;

import java.util.Locale;
import java.util.Set;

final class ScreenTextContent {

    private ScreenTextContent() {
    }

    static String combine(Set<String> accessibilityText, String ocrText) {
        String recognizedText = normalizeWhitespace(ocrText);
        StringBuilder combined = new StringBuilder(recognizedText);
        String normalizedOcr = normalizeForComparison(recognizedText);

        if (accessibilityText == null) {
            return recognizedText;
        }

        for (String item : accessibilityText) {
            String accessibleText = normalizeWhitespace(item);
            String normalizedItem = normalizeForComparison(accessibleText);
            if (normalizedItem.isEmpty() || normalizedOcr.contains(normalizedItem)) {
                continue;
            }

            if (combined.length() > 0) {
                combined.append(". ");
            }
            combined.append(accessibleText);
        }

        return combined.toString();
    }

    static boolean containsPhrase(String text, String phrase) {
        String normalizedText = normalizeForComparison(text);
        String normalizedPhrase = normalizeForComparison(phrase);
        return !normalizedPhrase.isEmpty()
                && (" " + normalizedText + " ").contains(" " + normalizedPhrase + " ");
    }

    private static String normalizeWhitespace(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    static String normalizeForComparison(String text) {
        return (text == null ? "" : text).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }
}
