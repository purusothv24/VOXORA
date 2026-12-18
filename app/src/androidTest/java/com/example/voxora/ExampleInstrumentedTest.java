package com.example.voxora;

import android.content.Context;
import android.content.ComponentName;
import android.view.accessibility.AccessibilityManager;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Instrumented test, which will execute on an Android device.
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {

    private String originalLanguage;
    private Context appContext;

    @Test
    public void useAppContext() {
        appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.example.voxora", appContext.getPackageName());
    }

    @Test
    public void selectedLanguageControlsSpeechRecognitionLocale() {
        appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        originalLanguage = TamilLanguageManager.getLanguage(appContext);
        try {
            TamilLanguageManager.setLanguage(appContext, "ta");
            assertEquals("ta-IN", TamilLanguageManager.getSpeechLanguageTag(appContext));
            TamilLanguageManager.setLanguage(appContext, "hi");
            assertEquals("hi-IN", TamilLanguageManager.getSpeechLanguageTag(appContext));
            TamilLanguageManager.setLanguage(appContext, "ja");
            assertEquals("ja-JP", TamilLanguageManager.getSpeechLanguageTag(appContext));
            TamilLanguageManager.setLanguage(appContext, "en");
            assertEquals("en-IN", TamilLanguageManager.getSpeechLanguageTag(appContext));
        } finally {
            TamilLanguageManager.setLanguage(appContext, originalLanguage);
        }
    }

    @Test
    public void screenReaderDeclaresWindowAndScreenshotAccess() {
        appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        AccessibilityManager manager = (AccessibilityManager)
                appContext.getSystemService(Context.ACCESSIBILITY_SERVICE);
        ComponentName serviceName = new ComponentName(
                appContext,
                VoxoraAccessibilityService.class
        );

        assertNotNull(manager);
        boolean canRetrieveWindows = false;
        boolean canTakeScreenshots = false;
        for (android.accessibilityservice.AccessibilityServiceInfo info
                : manager.getInstalledAccessibilityServiceList()) {
            if (info.getResolveInfo().serviceInfo.packageName.equals(serviceName.getPackageName())
                    && info.getResolveInfo().serviceInfo.name.equals(serviceName.getClassName())) {
                canRetrieveWindows = (info.getCapabilities()
                        & android.accessibilityservice.AccessibilityServiceInfo
                        .CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0;
                canTakeScreenshots = (info.getCapabilities()
                        & android.accessibilityservice.AccessibilityServiceInfo
                        .CAPABILITY_CAN_TAKE_SCREENSHOT) != 0;
            }
        }

        assertTrue("Voxora must be able to read screen content", canRetrieveWindows);
        assertTrue("Voxora must be allowed to capture the screen for OCR", canTakeScreenshots);
    }

    @After
    public void restoreSelectedLanguage() {
        if (appContext != null && originalLanguage != null) {
            TamilLanguageManager.setLanguage(appContext, originalLanguage);
        }
    }
}