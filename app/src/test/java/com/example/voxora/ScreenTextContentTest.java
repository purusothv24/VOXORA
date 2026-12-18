package com.example.voxora;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.Test;

public class ScreenTextContentTest {

    @Test
    public void combinesOcrScreenTextWithAccessibilityOnlyLabels() {
        Set<String> accessibilityText = new LinkedHashSet<>();
        accessibilityText.add("Settings");
        accessibilityText.add("Read text aloud");
        accessibilityText.add("Helpful feature");
        accessibilityText.add("Settings");

        assertEquals(
                "Settings Read text aloud. Helpful feature",
                ScreenTextContent.combine(accessibilityText, "Settings Read text aloud")
        );
    }

    @Test
    public void usesAccessibilityTextWhenOcrIsUnavailable() {
        Set<String> accessibilityText = new LinkedHashSet<>();
        accessibilityText.add("Message");
        accessibilityText.add("Send");

        assertEquals(
                "Message. Send",
                ScreenTextContent.combine(accessibilityText, "")
        );
    }

    @Test
    public void returnsEmptyWhenNeitherSourceHasText() {
        assertEquals("", ScreenTextContent.combine(null, "   "));
    }

    @Test
    public void detectsAccessibleTextInsideOcrTextWithoutMatchingPartialWords() {
        assertTrue(
                ScreenTextContent.containsPhrase("VOXORA Talk to Voxora", "talk, to voxora")
        );
        assertFalse(ScreenTextContent.containsPhrase("Settings", "set"));
    }
}
