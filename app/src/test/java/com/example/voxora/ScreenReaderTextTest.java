package com.example.voxora;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class ScreenReaderTextTest {

    @Test
    public void splitsMixedTamilHindiAndEnglishIntoScriptSegments() {
        List<ScreenReaderText.Segment> segments =
                ScreenReaderText.splitByScript("Hello வணக்கம் नमस्ते!");

        assertEquals(3, segments.size());
        assertEquals("Hello ", segments.get(0).getText());
        assertEquals(Character.UnicodeScript.LATIN, segments.get(0).getScript());
        assertEquals("வணக்கம் ", segments.get(1).getText());
        assertEquals(Character.UnicodeScript.TAMIL, segments.get(1).getScript());
        assertEquals("नमस्ते!", segments.get(2).getText());
        assertEquals(Character.UnicodeScript.DEVANAGARI, segments.get(2).getScript());
    }

    @Test
    public void translatesForeignSegmentsEvenWhenTextAlsoHasTheSelectedLanguage() {
        List<ScreenReaderText.Segment> segments =
                ScreenReaderText.splitByScript("Hello வணக்கம்");

        assertTrue(ScreenReaderText.requiresTranslation(segments.get(0), "ta"));
        assertFalse(ScreenReaderText.requiresTranslation(segments.get(1), "ta"));
    }

    @Test
    public void detectsAlreadySelectedLanguageTextForAllSupportedScripts() {
        assertTrue(ScreenReaderText.containsOnlySelectedLanguage(
                ScreenReaderText.splitByScript("Hello, world!"),
                "en"
        ));
        assertTrue(ScreenReaderText.containsOnlySelectedLanguage(
                ScreenReaderText.splitByScript("வணக்கம்"),
                "ta"
        ));
        assertTrue(ScreenReaderText.containsOnlySelectedLanguage(
                ScreenReaderText.splitByScript("नमस्ते"),
                "hi"
        ));
        assertTrue(ScreenReaderText.containsOnlySelectedLanguage(
                ScreenReaderText.splitByScript("今日は"),
                "ja"
        ));
        assertFalse(ScreenReaderText.containsOnlySelectedLanguage(
                ScreenReaderText.splitByScript("今日"),
                "ja"
        ));
        assertFalse(ScreenReaderText.containsOnlySelectedLanguage(
                ScreenReaderText.splitByScript("Hello नमस्ते"),
                "en"
        ));
    }

    @Test
    public void mapsCommonScriptsToFallbackTranslationLanguages() {
        assertEquals(
                "ta",
                ScreenReaderText.fallbackLanguage(Character.UnicodeScript.TAMIL)
        );
        assertEquals(
                "hi",
                ScreenReaderText.fallbackLanguage(Character.UnicodeScript.DEVANAGARI)
        );
        assertEquals(
                "ja",
                ScreenReaderText.fallbackLanguage(Character.UnicodeScript.HIRAGANA)
        );
        assertEquals(
                "ja",
                ScreenReaderText.fallbackLanguage(Character.UnicodeScript.KATAKANA)
        );
        assertFalse(ScreenReaderText.matchesTargetLanguageScript(
                Character.UnicodeScript.HAN,
                "ja"
        ));
        assertTrue(ScreenReaderText.matchesTargetLanguageScript(
                Character.UnicodeScript.HIRAGANA,
                "ja"
        ));
        assertTrue(ScreenReaderText.matchesTargetLanguageScript(
                Character.UnicodeScript.KATAKANA,
                "ja"
        ));
    }

    @Test
    public void fastSourceLanguageSkipsDetectionOnlyForUnambiguousScripts() {
        assertEquals(
                "ta",
                ScreenReaderText.fastSourceLanguage(Character.UnicodeScript.TAMIL)
        );
        assertEquals(
                "ja",
                ScreenReaderText.fastSourceLanguage(Character.UnicodeScript.HIRAGANA)
        );
        assertEquals(
                "ja",
                ScreenReaderText.fastSourceLanguage(Character.UnicodeScript.KATAKANA)
        );
        assertNull(ScreenReaderText.fastSourceLanguage(Character.UnicodeScript.LATIN));
        assertNull(ScreenReaderText.fastSourceLanguage(Character.UnicodeScript.HAN));
    }

    @Test
    public void preservesShortClickedReplies() {
        assertEquals("Hi", ScreenReaderText.normalizeClickedText(" Hi "));
        assertEquals("OK", ScreenReaderText.normalizeClickedText("OK"));
        assertEquals("நீ", ScreenReaderText.normalizeClickedText("நீ"));
    }

    @Test
    public void returnsOnlyPrimaryAccessibleNameWithoutChatDetails() {
        assertEquals("Lokesh", ScreenReaderText.primaryAccessibleLabel("Lokesh chat"));
        assertEquals("Lokesh", ScreenReaderText.primaryAccessibleLabel("Lokesh, 2 unread messages"));
        assertEquals(
                "Lokesh",
                ScreenReaderText.primaryAccessibleLabel("Lokesh chat is opening")
        );
        assertEquals("Downloads", ScreenReaderText.primaryAccessibleLabel("Downloads"));
    }

    @Test
    public void filtersTimestampsAndDeliveryMetadataFromClickedContainers() {
        assertTrue(ScreenReaderText.isUnwantedClickedMetadata("10:45 am"));
        assertTrue(ScreenReaderText.isUnwantedClickedMetadata("Delivered"));
        assertFalse(ScreenReaderText.isUnwantedClickedMetadata("OK"));
        assertFalse(ScreenReaderText.isUnwantedClickedMetadata("See you tomorrow"));
    }

    @Test
    public void removesMessageTimestampsWithoutDroppingShortReplies() {
        assertTrue(ScreenReaderText.containsTimestampMetadata("10:45 am OK"));
        assertEquals(
                "OK",
                ScreenReaderText.removeTimestampMetadata("10:45 am OK")
        );
        assertEquals(
                "okay, thanks",
                ScreenReaderText.removeTimestampMetadata("okay, thanks")
        );
    }

    @Test
    public void locatesOcrWordsInOrderWithoutMatchingAnEarlierRepeatedWord() {
        int[] first = ScreenReaderText.findTextRange("hello there, hello again", "hello", 0);
        int[] second = ScreenReaderText.findTextRange("hello there, hello again", "hello", 1);

        assertEquals(0, first[0]);
        assertEquals(5, first[1]);
        assertEquals(13, second[0]);
        assertEquals(18, second[1]);
        assertNull(ScreenReaderText.findTextRange("hello there", "missing", 0));
    }

    @Test
    public void matchesOcrWordsEvenWhenPunctuationDoesNotMatchTheAccessibleText() {
        int[] range = ScreenReaderText.findTextRange(
                "Dear Learners The quiz will start today.",
                "Learners,",
                0
        );

        assertEquals(5, range[0]);
        assertEquals(13, range[1]);
    }

    @Test
    public void continuesOcrWordMatchingAcrossParagraphBreaks() {
        String text = "Dear Learners,\n\nThe Week 1 Quiz has been scheduled.";
        int[] first = ScreenReaderText.findTextRange(text, "Dear", 0);
        int[] nextLine = ScreenReaderText.findTextRange(text, "The", first[1]);
        int[] finalWord = ScreenReaderText.findTextRange(text, "scheduled", nextLine[1]);

        assertEquals(0, first[0]);
        assertEquals(4, first[1]);
        assertEquals(16, nextLine[0]);
        assertEquals(19, nextLine[1]);
        assertEquals(41, finalWord[0]);
        assertEquals(50, finalWord[1]);
    }

    @Test
    public void onlyTreatsLauncherPackagesAsHomeScreenTransitions() {
        assertTrue(ScreenReaderText.isHomeScreenPackage("com.miui.home"));
        assertTrue(ScreenReaderText.isHomeScreenPackage("com.android.launcher3"));
        assertFalse(ScreenReaderText.isHomeScreenPackage("com.android.systemui"));
        assertFalse(ScreenReaderText.isHomeScreenPackage("com.whatsapp"));
    }

    @Test
    public void stopsScreenReadingForClicksInTheAppBeingReadOnly() {
        assertTrue(ScreenReaderText.shouldCancelScreenReadOnClick(
                "com.whatsapp",
                "com.whatsapp",
                200,
                100
        ));
        assertFalse(ScreenReaderText.shouldCancelScreenReadOnClick(
                "com.example.voxora",
                "com.whatsapp",
                200,
                100
        ));
        assertFalse(ScreenReaderText.shouldCancelScreenReadOnClick(
                "com.whatsapp",
                "com.whatsapp",
                100,
                100
        ));
        assertFalse(ScreenReaderText.shouldCancelScreenReadOnClick(
                "com.whatsapp",
                "",
                200,
                100
        ));
    }

    @Test
    public void keepsExplicitScreenReadingWhenAnswerReadAloudIsOff() {
        assertFalse(ScreenReaderText.shouldCancelForReadAloudDisabled(false));
        assertTrue(ScreenReaderText.shouldCancelForReadAloudDisabled(true));
    }

    @Test
    public void recognizesOnlyVoxoraFloatingButtonClickSources() {
        assertTrue(ScreenReaderText.isFloatingButtonClick(
                "com.example.voxora:id/floatingScreenReadButton",
                "com.example.voxora"
        ));
        assertTrue(ScreenReaderText.isFloatingButtonClick(
                "com.example.voxora:id/floatingScreenWriteButton",
                "com.example.voxora"
        ));
        assertFalse(ScreenReaderText.isFloatingButtonClick(
                "com.whatsapp:id/message",
                "com.whatsapp"
        ));
    }

    @Test
    public void ignoresOnlyScreenReadOverlayAndQueuedStartupClicks() {
        assertTrue(ScreenReaderText.shouldIgnoreClickDuringScreenRead(
                "com.example.voxora",
                "com.example.voxora",
                200,
                100,
                false
        ));
        assertTrue(ScreenReaderText.shouldIgnoreClickDuringScreenRead(
                "com.whatsapp",
                "com.example.voxora",
                200,
                100,
                true
        ));
        assertTrue(ScreenReaderText.shouldIgnoreClickDuringScreenRead(
                "com.whatsapp",
                "com.example.voxora",
                100,
                100,
                false
        ));
        assertFalse(ScreenReaderText.shouldIgnoreClickDuringScreenRead(
                "com.whatsapp",
                "com.example.voxora",
                200,
                100,
                false
        ));
    }

    @Test
    public void suppressesOnlyAppNameFocusedWhileOpeningThatApp() {
        assertTrue(ScreenReaderText.shouldSuppressOpeningAppLabel(
                "WhatsApp",
                "WhatsApp",
                "com.whatsapp",
                "com.miui.home"
        ));
        assertTrue(ScreenReaderText.shouldSuppressOpeningAppLabel(
                "WhatsApp",
                "WhatsApp",
                "com.whatsapp",
                "com.whatsapp"
        ));
        assertFalse(ScreenReaderText.shouldSuppressOpeningAppLabel(
                "New message",
                "WhatsApp",
                "com.whatsapp",
                "com.miui.home"
        ));
    }

    @Test
    public void mapsSpeechRangeToTheExactSourceWordWhenTextIsUnchanged() {
        int[] range = ScreenReaderText.mapSpeechRangeToSource(
                "hi am purusothaman",
                "hi am purusothaman",
                3,
                5
        );

        assertEquals(3, range[0]);
        assertEquals(5, range[1]);
    }

    @Test
    public void mapsTranslatedSpeechWordsToTheirSourceWordPosition() {
        int[] range = ScreenReaderText.mapSpeechRangeToSource(
                "hi am purusothaman",
                "வணக்கம் நான்",
                8,
                12
        );

        assertEquals(6, range[0]);
        assertEquals(18, range[1]);
    }

    @Test
    public void mapsPreservedShortWordsExactlyInsideTranslatedGroupMessage() {
        String source = "In the group, Bob sent OK to the group.";
        String spoken = "En el grupo, Bob envió OK al grupo.";
        int spokenStart = spoken.indexOf("OK");
        int[] range = ScreenReaderText.mapSpeechRangeToSource(
                source,
                spoken,
                spokenStart,
                spokenStart + 2
        );

        assertEquals(source.indexOf("OK"), range[0]);
        assertEquals(source.indexOf("OK") + 2, range[1]);
    }

    @Test
    public void mapsTheFirstTranslatedSpeechRangeToTheFirstSourceWord() {
        int[] range = ScreenReaderText.mapSpeechRangeToSource(
                "hello friend",
                "வணக்கம் நண்பா",
                0,
                1
        );

        assertEquals(0, range[0]);
        assertEquals(5, range[1]);
    }

    @Test
    public void mapsTranslatedWordsInsideTheirSourceSentence() {
        String source = "Alice arrives. In the group, Bob sent the complete message.";
        String spoken = "Alice llegó. En el grupo, Bob envió el mensaje completo al equipo.";
        int spokenStart = spoken.indexOf("envió");

        int[] range = ScreenReaderText.mapSpeechRangeToSource(
                source,
                spoken,
                spokenStart,
                spokenStart + "envió".length()
        );

        assertTrue(range[0] >= source.indexOf("In the group"));
        assertTrue(range[0] < source.indexOf("complete message"));
    }

    @Test
    public void estimatesLongTextAcrossMultipleUnderlineLines() {
        float[][] bounds = ScreenReaderText.estimateCharacterBounds(
                "one two three four five six",
                0,
                0,
                80,
                100,
                1
        );

        assertTrue(bounds[0][1] < bounds[18][1]);
        assertTrue(bounds[18][0] >= 0);
        assertTrue(bounds[18][2] <= 80);
    }

    @Test
    public void recognizesBackActionsWithoutMatchingOrdinaryMessageText() {
        assertTrue(ScreenReaderText.isNavigationAwayLabel("Navigate up"));
        assertTrue(ScreenReaderText.isNavigationAwayLabel("திரும்பு"));
        assertTrue(ScreenReaderText.isNavigationAwayLabel("戻る"));
        assertFalse(ScreenReaderText.isNavigationAwayLabel("I will be back later"));
    }
}
