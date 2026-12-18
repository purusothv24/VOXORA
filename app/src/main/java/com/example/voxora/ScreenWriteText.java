package com.example.voxora;

final class ScreenWriteText {

    private ScreenWriteText() {
    }

    static String normalizeRecognizedText(String text) {
        return text == null ? "" : text.trim();
    }

    static String removeWhatsAppMessagePlaceholder(String packageName, String text) {
        if ("com.whatsapp".equals(packageName)
                && text != null
                && text.trim().equalsIgnoreCase("Message")) {
            return "";
        }
        return text == null ? "" : text;
    }
}
