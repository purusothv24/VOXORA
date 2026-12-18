package com.example.voxora.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandRecognitionTest {

    @Test
    fun normalizerMapsCommonTamilCommands() {
        assertEquals("open help", CommandNormalizer.normalize("உதவி!"))
        assertEquals("open camera", CommandNormalizer.normalize("கேமராவை திற"))
        assertEquals("open camera", CommandNormalizer.normalize("Open, camera!"))
    }

    @Test
    fun normalizerRewritesWholeTamilEnglishWordsOnly() {
        assertEquals("open pannu", CommandNormalizer.normalize("open pannunga"))
        assertEquals("open panorama", CommandNormalizer.normalize("open panorama"))
    }

    @Test
    fun matcherRecognizesCommandsWithSurroundingWords() {
        assertEquals(
            AssistantIntent.OPEN_CAMERA,
            CommandMatcher.matchCommand(CommandNormalizer.normalize("please open camera"))
        )
        assertEquals(
            AssistantIntent.OPEN_CAMERA,
            CommandMatcher.matchCommand(CommandNormalizer.normalize("கேமராவை திற"))
        )
    }

    @Test
    fun matcherDoesNotMatchInsideAnotherWord() {
        assertEquals(
            AssistantIntent.UNKNOWN,
            CommandMatcher.matchCommand(CommandNormalizer.normalize("sosomething"))
        )
    }

    @Test
    fun matcherRecognizesSimpleSpokenInformationRequests() {
        assertEquals(
            AssistantIntent.ASK_TIME,
            CommandMatcher.matchCommand(CommandNormalizer.normalize("What time is it?"))
        )
        assertEquals(
            AssistantIntent.ASK_DATE,
            CommandMatcher.matchCommand(CommandNormalizer.normalize("What date is today"))
        )
        assertEquals(
            AssistantIntent.ASK_BATTERY,
            CommandMatcher.matchCommand(CommandNormalizer.normalize("Battery percentage"))
        )
    }
}
