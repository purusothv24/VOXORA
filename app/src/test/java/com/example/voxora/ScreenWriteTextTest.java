package com.example.voxora;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ScreenWriteTextTest {

    @Test
    public void preservesDictatedTextStartingWithMessage() {
        assertEquals(
                "Message Hi Purusoth",
                ScreenWriteText.normalizeRecognizedText("  Message Hi Purusoth  ")
        );
    }

    @Test
    public void trimsOnlySurroundingWhitespaceFromRecognizedText() {
        assertEquals(
                "Send a message",
                ScreenWriteText.normalizeRecognizedText("  Send a message  ")
        );
    }

    @Test
    public void removesExactWhatsAppComposerPlaceholderBeforeInsertion() {
        String currentText = ScreenWriteText.removeWhatsAppMessagePlaceholder(
                "com.whatsapp",
                "Message"
        );
        assertEquals(
                "Hello Rizwan",
                ScreenTextInsertion.insert(currentText, 7, 7, "Hello Rizwan")
        );
    }

    @Test
    public void preservesMessageTextOutsideWhatsAppPlaceholder() {
        assertEquals(
                "Message",
                ScreenWriteText.removeWhatsAppMessagePlaceholder(
                        "com.google.android.youtube",
                        "Message"
                )
        );
        assertEquals(
                "Message to the group",
                ScreenWriteText.removeWhatsAppMessagePlaceholder(
                        "com.whatsapp",
                        "Message to the group"
                )
        );
    }
}
