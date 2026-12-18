package com.example.voxora;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ScreenTextInsertionTest {

    @Test
    public void insertsAtCursorWithoutChangingSurroundingText() {
        assertEquals(
                "hello hi purusoth!",
                ScreenTextInsertion.insert("hello !", 6, 6, "hi purusoth")
        );
        assertEquals(
                17,
                ScreenTextInsertion.cursorAfterInsertion("hello !", 6, 6, "hi purusoth")
        );
    }

    @Test
    public void replacesSelectedText() {
        assertEquals(
                "say hi purusoth now",
                ScreenTextInsertion.insert("say hello now", 4, 9, "hi purusoth")
        );
        assertEquals(
                15,
                ScreenTextInsertion.cursorAfterInsertion("say hello now", 4, 9, "hi purusoth")
        );
    }

    @Test
    public void appendsWhenSelectionIsUnavailableAndClampsInvalidOffsets() {
        assertEquals("message words", ScreenTextInsertion.insert("message", -1, -1, " words"));
        assertEquals("message!", ScreenTextInsertion.insert("message", 99, 99, "!"));
    }
}
