package com.example.voxora;

final class ScreenTextInsertion {

    private ScreenTextInsertion() {
    }

    static String insert(String currentText, int selectionStart, int selectionEnd, String insertedText) {
        String current = currentText == null ? "" : currentText;
        String inserted = insertedText == null ? "" : insertedText;
        int length = current.length();
        int start;
        int end;
        if (selectionStart < 0 || selectionEnd < 0) {
            start = length;
            end = length;
        } else {
            start = Math.max(0, Math.min(selectionStart, length));
            end = Math.max(0, Math.min(selectionEnd, length));
        }
        if (start > end) {
            int previousStart = start;
            start = end;
            end = previousStart;
        }
        return current.substring(0, start) + inserted + current.substring(end);
    }

    static int cursorAfterInsertion(String currentText, int selectionStart, int selectionEnd, String insertedText) {
        String current = currentText == null ? "" : currentText;
        String inserted = insertedText == null ? "" : insertedText;
        int length = current.length();
        if (selectionStart < 0 || selectionEnd < 0) {
            return length + inserted.length();
        }
        int start = Math.max(0, Math.min(selectionStart, length));
        int end = Math.max(0, Math.min(selectionEnd, length));
        return Math.min(start, end) + inserted.length();
    }
}
