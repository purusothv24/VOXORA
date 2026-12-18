package com.example.voxora;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

public class TamilLanguageManagerTest {

    @Test
    public void selectedLanguagesMapToMatchingSpeechLocales() {
        assertEquals("ta-IN", TamilLanguageManager.getLocale("ta").toLanguageTag());
        assertEquals("hi-IN", TamilLanguageManager.getLocale("hi").toLanguageTag());
        assertEquals("ja-JP", TamilLanguageManager.getLocale("ja").toLanguageTag());
        assertEquals("en", TamilLanguageManager.getLocale("en").toLanguageTag());
    }

    @Test
    public void unknownLanguageUsesEnglishLocale() {
        assertEquals(Locale.ENGLISH, TamilLanguageManager.getLocale("unknown"));
    }

    @Test
    public void appOpeningAnnouncementUsesTheSelectedLanguage() {
        assertEquals(
                "WhatsApp is opening",
                TamilLanguageManager.appOpened("en", "WhatsApp")
        );
        assertEquals(
                "WhatsApp திறக்கப்படுகிறது",
                TamilLanguageManager.appOpened("ta", "WhatsApp")
        );
        assertEquals(
                "WhatsApp खुल रहा है",
                TamilLanguageManager.appOpened("hi", "WhatsApp")
        );
        assertEquals(
                "WhatsApp を開いています",
                TamilLanguageManager.appOpened("ja", "WhatsApp")
        );
    }

    @Test
    public void appClosedAnnouncementUsesClosingActionInSelectedLanguage() {
        assertEquals(
                "WhatsApp is closing",
                TamilLanguageManager.appClosed("en", "WhatsApp")
        );
        assertEquals(
                "WhatsApp மூடப்படுகிறது",
                TamilLanguageManager.appClosed("ta", "WhatsApp")
        );
        assertEquals(
                "WhatsApp बंद हो रहा है",
                TamilLanguageManager.appClosed("hi", "WhatsApp")
        );
        assertEquals(
                "WhatsApp を閉じています",
                TamilLanguageManager.appClosed("ja", "WhatsApp")
        );
    }
}
