package com.example.voxora;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.hardware.HardwareBuffer;
import android.os.Bundle;
import android.os.Parcelable;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.speech.tts.TextToSpeech;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import androidx.core.content.ContextCompat;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

@SuppressLint("AccessibilityPolicy")
public class VoxoraAccessibilityService extends AccessibilityService {

    static final String ACTION_READ_SCREEN = "com.example.voxora.action.READ_SCREEN";
    static final String ACTION_SCREEN_READ_STATUS =
            "com.example.voxora.action.SCREEN_READ_STATUS";
    static final String ACTION_PREWARM_SELECTED_SPEECH =
            "com.example.voxora.action.PREWARM_SELECTED_SPEECH";
    static final String ACTION_START_SCREEN_WRITE =
            "com.example.voxora.action.START_SCREEN_WRITE";
    static final String ACTION_INSERT_SPOKEN_TEXT =
            "com.example.voxora.action.INSERT_SPOKEN_TEXT";
    static final String ACTION_CANCEL_SCREEN_WRITE =
            "com.example.voxora.action.CANCEL_SCREEN_WRITE";
    static final String ACTION_SCREEN_WRITE_STATUS =
            "com.example.voxora.action.SCREEN_WRITE_STATUS";
    static final String ACTION_SCREEN_WRITE_READY =
            "com.example.voxora.action.SCREEN_WRITE_READY";
    static final String ACTION_SCREEN_WRITE_FINISHED =
            "com.example.voxora.action.SCREEN_WRITE_FINISHED";
    private static final String TAG = "VoxoraScreenReader";

    private boolean isVolumeUpPressed = false;
    private boolean isVolumeDownPressed = false;
    private long volumeUpDownPressTime = 0;
    private static final long COMBO_PRESS_WINDOW = 500;
    private long lastPressTime = 0;
    private int pressCount = 0;
    private static final long DOUBLE_PRESS_TIME = 400;
    private long lastSpeakTime = 0;
    private String lastSpokenText = "";
    private static final long SPEAK_DEBOUNCE_MS = 1200;

    private ScreenTextTranslator translator;
    private TextToSpeech tts;

    // Only store the last REAL app, never launcher/system/app vault
    private String lastRealAppPackage = "";
    private int appTransitionGeneration;
    private String pendingOpeningPackage = "";
    private long appAnnouncementSequence;
    private static final long APP_TRANSITION_CONFIRMATION_MS = 300;
    private static final int MAX_SCREEN_WRITE_ATTEMPTS = 10;
    private static final long SCREEN_WRITE_RETRY_MS = 150;

    private boolean volUpPressed = false;
    private boolean volDownPressed = false;
    private BroadcastReceiver readScreenReceiver;
    private ScreenWriteTarget screenWriteTarget;
    private int screenWriteGeneration;
    private String clickSpeechPackage;
    private boolean screenReadActive;
    private int screenReadGeneration;
    private long screenReadStartTime;
    private int activeSpeechRequest = -1;
    private String screenReadPackage;
    private String screenReadWindowClass;
    private String lastWindowClass = "";
    private String lastWindowTitle = "";
    private WindowManager windowManager;
    private View speechHighlightView;
    private String pendingSourceText;
    private RectF[] pendingSourceCharacterBounds;
    private RectF pendingSourceTextBounds;
    private boolean pendingClickHighlight;
    private boolean highlightBoundsStale;
    private int clickedGeometryGeneration;
    private String currentSpeechHighlightText;
    private int currentSpeechHighlightStart = -1;
    private int currentSpeechHighlightEnd = -1;
    private Runnable clickedHighlightRefresh;
    private Runnable clickedOcrRefresh;
    private int clickedOcrGeneration;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static final class ClickedItemContent {
        final String text;
        final RectF[] characterBounds;
        final RectF textBounds;
        final boolean requiresOcr;

        ClickedItemContent(
                String text,
                RectF[] characterBounds,
                RectF textBounds,
                boolean requiresOcr
        ) {
            this.text = text;
            this.characterBounds = characterBounds;
            this.textBounds = textBounds == null ? new RectF() : new RectF(textBounds);
            this.requiresOcr = requiresOcr;
        }
    }

    private static final class NodeTextSnapshot {
        final String text;
        final RectF[] characterBounds;
        final RectF bounds;

        NodeTextSnapshot(String text, RectF[] characterBounds) {
            this(text, characterBounds, getBounds(characterBounds));
        }

        NodeTextSnapshot(String text, RectF[] characterBounds, RectF bounds) {
            this.text = text;
            this.characterBounds = characterBounds;
            this.bounds = bounds == null ? new RectF() : new RectF(bounds);
        }

        private static RectF getBounds(RectF[] characterBounds) {
            RectF result = new RectF();
            if (characterBounds == null) {
                return result;
            }
            for (RectF bound : characterBounds) {
                if (bound != null) {
                    if (result.isEmpty()) {
                        result.set(bound);
                    } else {
                        result.union(bound);
                    }
                }
            }
            return result;
        }
    }

    private static final class ScreenWriteTarget {
        final String packageName;
        final String viewId;
        final String className;

        ScreenWriteTarget(String packageName, String viewId, String className) {
            this.packageName = packageName;
            this.viewId = viewId;
            this.className = className;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                TamilLanguageManager.applyTTSLanguage(this, tts);
            }
        });
    }

    @Override
    protected void onServiceConnected() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) {
            Log.e(TAG, "Accessibility service configuration is unavailable");
        } else {
            Log.i(
                    TAG,
                    "Accessibility screen reading connected with manifest capabilities="
                            + info.getCapabilities()
                            + ", events="
                            + info.eventTypes
            );
        }
        translator = new ScreenTextTranslator(this);
        translator.setSpeechStateListener(new ScreenTextTranslator.SpeechStateListener() {
            @Override
            public void onSpeechStarted(int request, String spokenText, int start) {
                mainHandler.post(() -> {
                    if (request == activeSpeechRequest) {
                        rememberSpeechHighlight(
                                spokenText,
                                start,
                                Math.min(start + 1, spokenText == null ? start : spokenText.length())
                        );
                    }
                });
            }

            @Override
            public void onSpeechRange(int request, String spokenText, int start, int end) {
                mainHandler.post(() -> {
                    if (request == activeSpeechRequest) {
                        rememberSpeechHighlight(spokenText, start, end);
                    }
                });
            }

            @Override
            public void onSpeechFinished(int request) {
                mainHandler.post(() -> {
                    if (request != activeSpeechRequest) {
                        return;
                    }
                    activeSpeechRequest = -1;
                    clickSpeechPackage = null;
                    screenReadActive = false;
                    screenReadPackage = null;
                    screenReadWindowClass = null;
                    hideSpeechHighlight();
                });
            }
        });
        if (getSharedPreferences("voxora_settings", MODE_PRIVATE)
                .getBoolean("text_to_speech", true)) {
            translator.prewarmSelectedLanguage();
        }

        if (readScreenReceiver != null) {
            unregisterReceiver(readScreenReceiver);
        }
        readScreenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (ACTION_PREWARM_SELECTED_SPEECH.equals(action)) {
                    if (translator != null) {
                        translator.prewarmSelectedLanguage();
                    }
                } else if (ACTION_START_SCREEN_WRITE.equals(action)) {
                    startScreenWrite();
                } else if (ACTION_INSERT_SPOKEN_TEXT.equals(action)) {
                    insertSpokenText(intent.getStringExtra("spoken_text"));
                } else if (ACTION_CANCEL_SCREEN_WRITE.equals(action)) {
                    screenWriteGeneration++;
                    screenWriteTarget = null;
                } else {
                    Log.i(TAG, "Received screen-read request");
                    startScreenRead();
                }
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_READ_SCREEN);
        filter.addAction(ACTION_PREWARM_SELECTED_SPEECH);
        filter.addAction(ACTION_START_SCREEN_WRITE);
        filter.addAction(ACTION_INSERT_SPOKEN_TEXT);
        filter.addAction(ACTION_CANCEL_SCREEN_WRITE);
        ContextCompat.registerReceiver(
                this,
                readScreenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
        );
    }

    private void startScreenWrite() {
        Log.i(TAG, "Received screen-writing request");
        cancelClickSpeech("screen writing requested");
        screenWriteGeneration++;
        screenWriteTarget = null;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            finishScreenWriteWithStatus(
                    TamilLanguageManager.screenWriteNoFocusedFieldMessage(this)
            );
            return;
        }

        AccessibilityNodeInfo focusedField = null;
        try {
            CharSequence packageName = root.getPackageName();
            if (packageName != null && !getPackageName().contentEquals(packageName)) {
                focusedField = findFocusedEditable(root);
                if (focusedField != null) {
                    CharSequence className = focusedField.getClassName();
                    screenWriteTarget = new ScreenWriteTarget(
                            packageName.toString(),
                            focusedField.getViewIdResourceName(),
                            className == null ? "" : className.toString()
                    );
                }
            }
        } finally {
            if (focusedField != null) {
                focusedField.recycle();
            }
            root.recycle();
        }

        if (screenWriteTarget == null) {
            Log.i(TAG, "Screen writing needs a focused editable field");
            finishScreenWriteWithStatus(
                    TamilLanguageManager.screenWriteNoFocusedFieldMessage(this)
            );
            return;
        }

        Log.i(TAG, "Prepared screen-writing target in " + screenWriteTarget.packageName);
        boolean recognitionAvailable =
                android.speech.SpeechRecognizer.isRecognitionAvailable(this);
        Log.i(TAG, "Screen-writing speech recognition available=" + recognitionAvailable);
        if (!recognitionAvailable) {
            finishScreenWriteWithStatus(
                    TamilLanguageManager.screenWriteUnavailableMessage(this)
            );
            return;
        }

        notifyScreenWriteStatus(TamilLanguageManager.screenWriteListeningMessage(this));
        Intent readyIntent = new Intent(ACTION_SCREEN_WRITE_READY);
        readyIntent.setPackage(getPackageName());
        sendBroadcast(readyIntent);
    }

    private AccessibilityNodeInfo findFocusedEditable(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || node.isPassword()) {
            return null;
        }
        if (node.isEditable() && node.isFocused()) {
            return AccessibilityNodeInfo.obtain(node);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) {
                continue;
            }
            AccessibilityNodeInfo focused = null;
            try {
                focused = findFocusedEditable(child);
            } finally {
                child.recycle();
            }
            if (focused != null) {
                return focused;
            }
        }
        return null;
    }

    private void insertSpokenText(String spokenText) {
        String text = ScreenWriteText.normalizeRecognizedText(spokenText);
        if (text.isEmpty() || screenWriteTarget == null) {
            finishScreenWriteWithStatus(
                    text.isEmpty()
                            ? TamilLanguageManager.screenWriteNoSpeechMessage(this)
                            : TamilLanguageManager.screenWriteFailedMessage(this)
            );
            return;
        }

        int generation = ++screenWriteGeneration;
        attemptInsertSpokenText(text, generation, 0);
    }

    private void attemptInsertSpokenText(String text, int generation, int attempt) {
        if (generation != screenWriteGeneration || screenWriteTarget == null) {
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            retryScreenWrite(text, generation, attempt);
            return;
        }

        AccessibilityNodeInfo focusedField = null;
        boolean correctWindow = false;
        try {
            CharSequence packageName = root.getPackageName();
            correctWindow = packageName != null
                    && screenWriteTarget.packageName.contentEquals(packageName);
            if (correctWindow) {
                focusedField = findFocusedEditable(root);
            }
        } finally {
            root.recycle();
        }

        if (!correctWindow
                || focusedField == null
                || !isSameScreenWriteTarget(focusedField, screenWriteTarget)) {
            if (focusedField != null) {
                focusedField.recycle();
            }
            retryScreenWrite(text, generation, attempt);
            return;
        }

        try {
            String currentText = focusedField.getText() == null
                    ? ""
                    : focusedField.getText().toString();
            String accessibilityText = currentText;
            currentText = actualEditableText(
                    focusedField,
                    currentText,
                    screenWriteTarget.packageName
            );
            int selectionStart = focusedField.getTextSelectionStart();
            int selectionEnd = focusedField.getTextSelectionEnd();
            if (!currentText.equals(accessibilityText)
                        || currentText.isEmpty()) {
                    selectionStart = 0;
                    selectionEnd = 0;
            }
            String updatedText = ScreenTextInsertion.insert(
                    currentText,
                    selectionStart,
                    selectionEnd,
                    text
            );
            int newCursor = ScreenTextInsertion.cursorAfterInsertion(
                    currentText,
                    selectionStart,
                    selectionEnd,
                    text
            );

            Bundle setTextArguments = new Bundle();
            setTextArguments.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    updatedText
            );
            if (!focusedField.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT,
                    setTextArguments
            )) {
                finishScreenWriteWithStatus(
                        TamilLanguageManager.screenWriteFailedMessage(this)
                );
                return;
            }

            Bundle selectionArguments = new Bundle();
            selectionArguments.putInt(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,
                    newCursor
            );
            selectionArguments.putInt(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                    newCursor
            );
            focusedField.performAction(
                    AccessibilityNodeInfo.ACTION_SET_SELECTION,
                    selectionArguments
            );
            Log.i(TAG, "Inserted dictated text into focused field in " + screenWriteTarget.packageName);
            finishScreenWriteWithStatus(
                    TamilLanguageManager.screenWriteInsertedMessage(this)
            );
        } finally {
            focusedField.recycle();
        }
    }

    private String actualEditableText(
            AccessibilityNodeInfo field,
            String accessibilityText,
            String packageName
    ) {
        if (accessibilityText == null || accessibilityText.trim().isEmpty()) {
            return "";
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence hint = field.getHintText();
            if (hint != null) {
                String placeholder = hint.toString().trim();
                if (!placeholder.isEmpty()) {
                    if (accessibilityText.trim().equalsIgnoreCase(placeholder)) {
                        return "";
                    }
                    if (accessibilityText.toLowerCase(Locale.ROOT)
                            .startsWith(placeholder.toLowerCase(Locale.ROOT))) {
                        int cut = placeholder.length();
                        while (cut > 0
                                && cut < accessibilityText.length()
                                && Character.isWhitespace(accessibilityText.charAt(cut))) {
                            cut++;
                        }
                        String afterPlaceholder =
                                accessibilityText.substring(cut).trim();
                        if (!afterPlaceholder.isEmpty()) {
                            return afterPlaceholder;
                        }
                    }
                }
            }
        }

        CharSequence description = field.getContentDescription();
        if (description != null
                && accessibilityText.trim().equalsIgnoreCase(description.toString().trim())) {
            return "";
        }
        if (description != null) {
            String placeholder = description.toString().trim();
            if (!placeholder.isEmpty()
                    && accessibilityText.toLowerCase(Locale.ROOT)
                    .startsWith(placeholder.toLowerCase(Locale.ROOT))) {
                int cut = placeholder.length();
                while (cut > 0
                        && cut < accessibilityText.length()
                        && Character.isWhitespace(accessibilityText.charAt(cut))) {
                    cut++;
                }
                String afterPlaceholder = accessibilityText.substring(cut).trim();
                if (!afterPlaceholder.isEmpty()) {
                    return afterPlaceholder;
                }
            }
        }
        return ScreenWriteText.removeWhatsAppMessagePlaceholder(
                packageName,
                accessibilityText
        );
    }

    private boolean isSameScreenWriteTarget(
            AccessibilityNodeInfo field,
            ScreenWriteTarget target
    ) {
        CharSequence className = field.getClassName();
        if (className == null || !target.className.contentEquals(className)) {
            return false;
        }
        return target.viewId == null
                || target.viewId.isEmpty()
                || target.viewId.equals(field.getViewIdResourceName());
    }

    private void retryScreenWrite(String text, int generation, int attempt) {
        if (attempt + 1 >= MAX_SCREEN_WRITE_ATTEMPTS) {
            Log.w(TAG, "Could not restore the original focused field for screen writing");
            finishScreenWriteWithStatus(
                    TamilLanguageManager.screenWriteFailedMessage(this)
            );
            return;
        }
        mainHandler.postDelayed(
                () -> attemptInsertSpokenText(text, generation, attempt + 1),
                SCREEN_WRITE_RETRY_MS
        );
    }

    private void finishScreenWriteWithStatus(String message) {
        screenWriteGeneration++;
        screenWriteTarget = null;
        notifyScreenWriteStatus(message);
        Intent finishedIntent = new Intent(ACTION_SCREEN_WRITE_FINISHED);
        finishedIntent.setPackage(getPackageName());
        sendBroadcast(finishedIntent);
    }

    private void notifyScreenWriteStatus(String message) {
        Intent statusIntent = new Intent(ACTION_SCREEN_WRITE_STATUS);
        statusIntent.setPackage(getPackageName());
        statusIntent.putExtra("status_message", message);
        sendBroadcast(statusIntent);
    }

    private void startScreenRead() {
        cancelClickSpeech("new screen-read request");
        screenReadStartTime = SystemClock.uptimeMillis();
        screenReadActive = true;
        int request = ++screenReadGeneration;
        List<NodeTextSnapshot> accessibilityText = new ArrayList<>();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) {
            try {
                CharSequence packageName = root.getPackageName();
                screenReadPackage = packageName == null ? "" : packageName.toString();
                screenReadWindowClass = root.getClassName() == null
                        ? ""
                        : root.getClassName().toString();
                collectVisibleScreenText(root, accessibilityText);
            } finally {
                root.recycle();
            }
        } else {
            screenReadPackage = "";
            screenReadWindowClass = "";
        }
        accessibilityText.sort(SCREEN_POSITION_ORDER);
        readScreenWithOcr(accessibilityText, request);
    }

    private static final Comparator<NodeTextSnapshot> SCREEN_POSITION_ORDER =
            Comparator.comparingDouble((NodeTextSnapshot item) -> item.bounds.top)
                    .thenComparingDouble(item -> item.bounds.left);

    private void collectVisibleScreenText(
            AccessibilityNodeInfo node,
            List<NodeTextSnapshot> results
    ) {
        if (node == null || !node.isVisibleToUser() || node.isPassword()) {
            return;
        }

        CharSequence nodeText = node.getText();
        if (nodeText != null && !nodeText.toString().trim().isEmpty()) {
            addNodeScreenText(node, nodeText, results, true);
        } else {
            CharSequence description = node.getContentDescription();
            if (description != null && !description.toString().trim().isEmpty()) {
                addNodeScreenText(node, description, results, false);
            }
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try {
                    collectVisibleScreenText(child, results);
                } finally {
                    child.recycle();
                }
            }
        }
    }

    private void addNodeScreenText(
            AccessibilityNodeInfo node,
            CharSequence rawText,
            List<NodeTextSnapshot> results,
            boolean hasTextBounds
    ) {
        String text = ScreenReaderText.normalizeClickedText(rawText);
        if (text.isEmpty() || ScreenReaderText.isUnwantedClickedMetadata(text)) {
            return;
        }

        for (NodeTextSnapshot existing : results) {
            if (ScreenTextContent.normalizeForComparison(existing.text)
                    .equals(ScreenTextContent.normalizeForComparison(text))) {
                return;
            }
        }

        Rect nodeBounds = new Rect();
        node.getBoundsInScreen(nodeBounds);
        RectF screenBounds = new RectF(nodeBounds);
        RectF[] characterBounds = null;
        if (hasTextBounds && text.equals(rawText.toString().trim())) {
            NodeTextSnapshot textSnapshot = createNodeTextSnapshot(node, rawText);
            characterBounds = textSnapshot.characterBounds;
        }
        if (characterBounds == null || characterBounds.length != text.length()) {
            characterBounds = boundsForText(text, screenBounds);
        }
        results.add(new NodeTextSnapshot(text, characterBounds, screenBounds));
    }

    private RectF[] boundsForText(String text, RectF bounds) {
        float density = getResources().getDisplayMetrics().density;
        float[][] estimated = ScreenReaderText.estimateCharacterBounds(
                text,
                bounds.left,
                bounds.top,
                bounds.right,
                bounds.bottom,
                density
        );
        RectF[] characterBounds = new RectF[estimated.length];
        for (int i = 0; i < estimated.length; i++) {
            if (estimated[i] != null) {
                characterBounds[i] = new RectF(
                        estimated[i][0],
                        estimated[i][1],
                        estimated[i][2],
                        estimated[i][3]
                );
            }
        }
        return characterBounds;
    }

    private void readScreenWithOcr(
            List<NodeTextSnapshot> accessibilityText,
            int request
    ) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                speakScreenSnapshots(accessibilityText, new ArrayList<>(), request);
                return;
            }

            final boolean[] delivered = {false};
            final Runnable[] fallback = new Runnable[1];
            fallback[0] = () -> {
                if (!isCurrentScreenRead(request) || delivered[0]) {
                    return;
                }
                delivered[0] = true;
                Log.w(TAG, "Screen capture/OCR did not complete; reading accessibility text");
                speakScreenSnapshots(accessibilityText, new ArrayList<>(), request);
            };
            mainHandler.postDelayed(fallback[0], 4000);

            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override
                public void onSuccess(ScreenshotResult screenshot) {
                    if (!isCurrentScreenRead(request)) {
                        screenshot.getHardwareBuffer().close();
                        return;
                    }
                    if (delivered[0]) {
                            screenshot.getHardwareBuffer().close();
                            return;
                    }
                    Bitmap bitmap = copyScreenshotToBitmap(screenshot);
                    if (bitmap == null) {
                            mainHandler.removeCallbacks(fallback[0]);
                            if (!delivered[0]) {
                                delivered[0] = true;
                                speakScreenSnapshots(
                                        accessibilityText,
                                        new ArrayList<>(),
                                        request
                                );
                            }
                        return;
                    }

                    TextRecognizer recognizer = TextRecognition.getClient(
                            TextRecognizerOptions.DEFAULT_OPTIONS
                    );
                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                            .addOnSuccessListener(result -> {
                                    mainHandler.removeCallbacks(fallback[0]);
                                    if (delivered[0]) {
                                        return;
                                    }
                                    if (isCurrentScreenRead(request)) {
                                        delivered[0] = true;
                                        List<NodeTextSnapshot> ocrText = collectOcrText(result);
                                        Log.i(TAG, "OCR recognized "
                                                + ocrText.size() + " ordered screen elements");
                                        speakScreenSnapshots(
                                                accessibilityText,
                                                ocrText,
                                                request
                                        );
                                }
                            })
                            .addOnFailureListener(error -> {
                                Log.e(TAG, "Could not read text from the screen image", error);
                                    mainHandler.removeCallbacks(fallback[0]);
                                    if (!delivered[0] && isCurrentScreenRead(request)) {
                                        delivered[0] = true;
                                        speakScreenSnapshots(
                                                accessibilityText,
                                                new ArrayList<>(),
                                                request
                                        );
                                    }
                            })
                            .addOnCompleteListener(task -> {
                                recognizer.close();
                                bitmap.recycle();
                            });
                }

                @Override
                public void onFailure(int errorCode) {
                    Log.e(TAG, "Screen capture failed with code " + errorCode);
                    mainHandler.removeCallbacks(fallback[0]);
                    if (!delivered[0] && isCurrentScreenRead(request)) {
                            delivered[0] = true;
                            speakScreenSnapshots(
                                    accessibilityText,
                                    new ArrayList<>(),
                                    request
                            );
                    }
                }
            });
        } catch (RuntimeException error) {
            Log.e(TAG, "Could not read accessibility window content; trying OCR", error);
            speakScreenSnapshots(accessibilityText, new ArrayList<>(), request);
        }
    }

    private Bitmap copyScreenshotToBitmap(ScreenshotResult screenshot) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        HardwareBuffer hardwareBuffer = screenshot.getHardwareBuffer();
        try {
            Bitmap hardwareBitmap = Bitmap.wrapHardwareBuffer(
                    hardwareBuffer,
                    screenshot.getColorSpace()
            );
            if (hardwareBitmap == null) {
                return null;
            }
            try {
                return hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false);
            } finally {
                hardwareBitmap.recycle();
            }
        } catch (RuntimeException error) {
            Log.e(TAG, "Could not decode the captured screen image", error);
            return null;
        } finally {
            hardwareBuffer.close();
        }
    }

    private List<NodeTextSnapshot> collectOcrText(Text result) {
        List<NodeTextSnapshot> snapshots = new ArrayList<>();
        for (Text.TextBlock block : result.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                for (Text.Element element : line.getElements()) {
                    addOcrElement(element.getText(), element.getBoundingBox(), snapshots);
                }
            }
        }
        return snapshots;
    }

    private void captureClickedTextBoundsWithOcr(
            String sourceText,
            int request,
            int geometryGeneration
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || request < 0) {
            return;
        }
        int ocrGeneration = ++clickedOcrGeneration;

        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override
                public void onSuccess(ScreenshotResult screenshot) {
                    if (!isCurrentClickedOcr(request, geometryGeneration, ocrGeneration)) {
                        screenshot.getHardwareBuffer().close();
                        return;
                    }

                    Bitmap bitmap = copyScreenshotToBitmap(screenshot);
                    if (bitmap == null) {
                        return;
                    }

                    TextRecognizer recognizer = TextRecognition.getClient(
                            TextRecognizerOptions.DEFAULT_OPTIONS
                    );
                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                            .addOnSuccessListener(result -> {
                                if (!isCurrentClickedOcr(
                                        request,
                                        geometryGeneration,
                                        ocrGeneration
                                )
                                        || highlightBoundsStale) {
                                    return;
                                }
                                RectF[] recognizedBounds = mapOcrWordsToText(
                                        sourceText,
                                        result,
                                        pendingSourceTextBounds
                                );
                                if (recognizedBounds == null) {
                                    return;
                                }
                                RectF[] estimatedBounds = boundsForText(
                                        sourceText,
                                        pendingSourceTextBounds == null
                                                ? new RectF()
                                                : pendingSourceTextBounds
                                );
                                pendingSourceCharacterBounds = mergeCharacterBounds(
                                        mergeCharacterBounds(
                                                pendingSourceCharacterBounds,
                                                estimatedBounds
                                        ),
                                        recognizedBounds
                                );
                                if (currentSpeechHighlightText != null
                                        && currentSpeechHighlightStart >= 0
                                        && currentSpeechHighlightEnd > currentSpeechHighlightStart) {
                                    updateSpeechWordHighlight(
                                            currentSpeechHighlightText,
                                            currentSpeechHighlightStart,
                                            currentSpeechHighlightEnd
                                    );
                                }
                            })
                            .addOnFailureListener(error ->
                                    Log.e(TAG, "Could not locate the clicked text with OCR", error))
                            .addOnCompleteListener(task -> {
                                recognizer.close();
                                bitmap.recycle();
                            });
                }

                @Override
                public void onFailure(int errorCode) {
                    Log.e(TAG, "Clicked-text screenshot failed with code " + errorCode);
                }
            });
        } catch (RuntimeException error) {
            Log.e(TAG, "Could not capture the clicked text for precise highlighting", error);
        }
    }

    private void scheduleClickedOcrRefresh(int request) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R
                || request < 0
                || !pendingClickHighlight
                || pendingSourceText == null
                || pendingSourceText.length() <= 16) {
            return;
        }
        if (clickedOcrRefresh != null) {
            mainHandler.removeCallbacks(clickedOcrRefresh);
        }

        clickedOcrRefresh = () -> {
            clickedOcrRefresh = null;
            if (request == activeSpeechRequest && clickSpeechPackage != null) {
                captureClickedTextBoundsWithOcr(
                        pendingSourceText,
                        request,
                        clickedGeometryGeneration
                );
            }
        };
        mainHandler.postDelayed(clickedOcrRefresh, 200);
    }

    private boolean isCurrentClickedSpeech(int request, int geometryGeneration) {
        return request == activeSpeechRequest
                && clickSpeechPackage != null
                && geometryGeneration == clickedGeometryGeneration;
    }

    private boolean isCurrentClickedOcr(
            int request,
            int geometryGeneration,
            int ocrGeneration
    ) {
        return isCurrentClickedSpeech(request, geometryGeneration)
                && ocrGeneration == clickedOcrGeneration;
    }

    private RectF[] mergeCharacterBounds(RectF[] existing, RectF[] recognized) {
        RectF[] merged = new RectF[recognized.length];
        for (int i = 0; i < merged.length; i++) {
            RectF bounds = i < recognized.length ? recognized[i] : null;
            if (bounds == null && existing != null && i < existing.length) {
                bounds = existing[i];
            }
            if (bounds != null && !bounds.isEmpty()) {
                merged[i] = new RectF(bounds);
            }
        }
        return merged;
    }

    private RectF[] mapOcrWordsToText(
            String sourceText,
            Text result,
            RectF clickedTextBounds
    ) {
        RectF[] characterBounds = new RectF[sourceText.length()];
        int searchFrom = 0;
        boolean foundAnchor = clickedTextBounds == null || clickedTextBounds.isEmpty();
        for (Text.TextBlock block : result.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                for (Text.Element element : line.getElements()) {
                    Rect elementBounds = element.getBoundingBox();
                    if (elementBounds == null || elementBounds.isEmpty()) {
                        continue;
                    }

                    RectF wordBounds = new RectF(elementBounds);
                    String elementText =
                            ScreenReaderText.normalizeClickedText(element.getText());
                    for (String word : elementText.split("\\s+")) {
                        int[] range = ScreenReaderText.findTextRange(
                                sourceText,
                                word,
                                searchFrom
                        );
                        if (range == null) {
                            continue;
                        }
                        if (!foundAnchor) {
                            if (!RectF.intersects(clickedTextBounds, wordBounds)) {
                                continue;
                            }
                            foundAnchor = true;
                            Log.i(TAG, "OCR anchored at source character "
                                    + range[0]
                                    + " within clicked text bounds");
                        }
                        for (int i = range[0]; i < range[1]; i++) {
                            characterBounds[i] = new RectF(wordBounds);
                        }
                        searchFrom = range[1];
                    }
                }
            }
        }
        boolean foundWord = countLocatedCharacters(characterBounds) > 0;
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            for (Text.TextBlock block : result.getTextBlocks()) {
                for (Text.Line line : block.getLines()) {
                    Log.d(TAG, "Pointer OCR line: " + line.getText());
                }
            }
        }
        if (!foundAnchor) {
            Log.w(TAG, "OCR could not anchor text to the clicked message bounds");
            return null;
        }
        if (foundWord) {
            Log.i(TAG, "OCR mapped "
                    + countLocatedCharacters(characterBounds)
                    + " of "
                    + sourceText.length()
                    + " clicked-text characters");
        } else {
            Log.w(TAG, "OCR found no words matching clicked text of "
                    + sourceText.length()
                    + " characters");
        }
        return foundWord ? characterBounds : null;
    }

    private int countLocatedCharacters(RectF[] characterBounds) {
        int located = 0;
        for (RectF bounds : characterBounds) {
            if (bounds != null && !bounds.isEmpty()) {
                located++;
            }
        }
        return located;
    }

    private boolean needsOcrCharacterBounds(String text, RectF[] characterBounds) {
        if (text == null || text.length() <= 16) {
            return false;
        }
        int textCharacters = 0;
        int locatedCharacters = 0;
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);
            if (Character.isLetterOrDigit(codePoint)) {
                textCharacters += charCount;
                if (characterBounds != null) {
                    for (int i = offset; i < offset + charCount; i++) {
                        if (i < characterBounds.length
                                && characterBounds[i] != null
                                && !characterBounds[i].isEmpty()) {
                            locatedCharacters++;
                        }
                    }
                }
            }
            offset += charCount;
        }
        return textCharacters > 0 && locatedCharacters < textCharacters * 0.85f;
    }

    private void addOcrElement(String rawText, Rect bounds, List<NodeTextSnapshot> results) {
        String text = ScreenReaderText.normalizeClickedText(rawText);
        if (text.isEmpty() || ScreenReaderText.isUnwantedClickedMetadata(text)) {
            return;
        }

        RectF screenBounds = bounds == null ? new RectF() : new RectF(bounds);
        int statusBarHeight = getStatusBarHeight();
        if (!screenBounds.isEmpty()
                && (screenBounds.bottom <= statusBarHeight
                || screenBounds.top < statusBarHeight)) {
            return;
        }
        results.add(new NodeTextSnapshot(
                text,
                boundsForText(text, screenBounds),
                screenBounds
        ));
    }

    private int getStatusBarHeight() {
        int resourceId = getResources().getIdentifier(
                "status_bar_height",
                "dimen",
                "android"
        );
        if (resourceId > 0) {
            return getResources().getDimensionPixelSize(resourceId);
        }
        return Math.round(24 * getResources().getDisplayMetrics().density);
    }

    private void speakScreenSnapshots(
            List<NodeTextSnapshot> accessibilityText,
            List<NodeTextSnapshot> ocrText,
            int request
    ) {
        if (!isCurrentScreenRead(request)) {
            return;
        }

        List<NodeTextSnapshot> snapshots = mergeScreenSnapshots(accessibilityText, ocrText);
        NodeTextSnapshot screenContent = combineScreenSnapshots(snapshots);
        if (screenContent.text.isEmpty()) {
            screenReadActive = false;
            screenReadPackage = null;
            String message = TamilLanguageManager.noReadableTextMessage(this);
            notifyFloatingStatus(message);
            speakSelected(message);
            return;
        }

        pendingClickHighlight = false;
        highlightBoundsStale = false;
        pendingSourceText = screenContent.text;
        pendingSourceCharacterBounds = screenContent.characterBounds;
        pendingSourceTextBounds = screenContent.bounds;
        Log.i(TAG, "Reading " + snapshots.size() + " ordered screen elements");
        if (translator != null) {
            activeSpeechRequest = translator.translateAndSpeak(screenContent.text);
        } else {
            screenReadActive = false;
            speakSelected(screenContent.text);
        }
    }

    private List<NodeTextSnapshot> mergeScreenSnapshots(
            List<NodeTextSnapshot> accessibilityText,
            List<NodeTextSnapshot> ocrText
    ) {
        List<NodeTextSnapshot> merged = new ArrayList<>(accessibilityText);
        StringBuilder accessibilityCorpus = new StringBuilder();
        for (NodeTextSnapshot snapshot : accessibilityText) {
            accessibilityCorpus.append(' ')
                    .append(ScreenTextContent.normalizeForComparison(snapshot.text));
        }

        for (NodeTextSnapshot candidate : ocrText) {
            String normalized = ScreenTextContent.normalizeForComparison(candidate.text);
            if (normalized.isEmpty()
                    || ScreenTextContent.containsPhrase(
                    accessibilityCorpus.toString(),
                    normalized
            )) {
                continue;
            }
            boolean duplicate = false;
            for (NodeTextSnapshot existing : merged) {
                if (ScreenTextContent.normalizeForComparison(existing.text).equals(normalized)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                merged.add(candidate);
            }
        }

        merged.sort(SCREEN_POSITION_ORDER);
        return merged;
    }

    private NodeTextSnapshot combineScreenSnapshots(List<NodeTextSnapshot> snapshots) {
        StringBuilder text = new StringBuilder();
        List<RectF> bounds = new ArrayList<>();
        RectF screenBounds = new RectF();
        RectF previousBounds = null;
        for (NodeTextSnapshot snapshot : snapshots) {
            if (snapshot.text.isEmpty()) {
                continue;
            }
            if (text.length() > 0) {
                boolean sameLine = previousBounds != null
                        && Math.abs(previousBounds.centerY() - snapshot.bounds.centerY())
                        <= Math.max(previousBounds.height(), snapshot.bounds.height()) / 2;
                String separator = sameLine ? " " : ". ";
                text.append(separator);
                for (int i = 0; i < separator.length(); i++) {
                    bounds.add(null);
                }
            }
            text.append(snapshot.text);
            if (!snapshot.bounds.isEmpty()) {
                if (screenBounds.isEmpty()) {
                    screenBounds.set(snapshot.bounds);
                } else {
                    screenBounds.union(snapshot.bounds);
                }
            }
            for (int i = 0; i < snapshot.text.length(); i++) {
                RectF characterBound = snapshot.characterBounds != null
                        && i < snapshot.characterBounds.length
                        ? snapshot.characterBounds[i]
                        : null;
                bounds.add(characterBound == null ? null : new RectF(characterBound));
            }
            previousBounds = snapshot.bounds;
        }
        return new NodeTextSnapshot(
                text.toString(),
                bounds.toArray(new RectF[0]),
                screenBounds
        );
    }

    private boolean isCurrentScreenRead(int request) {
        return screenReadActive && request == screenReadGeneration;
    }

    private void notifyFloatingStatus(String message) {
        Intent statusIntent = new Intent(ACTION_SCREEN_READ_STATUS);
        statusIntent.setPackage(getPackageName());
        statusIntent.putExtra("status_message", message);
        sendBroadcast(statusIntent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        SharedPreferences prefs = getSharedPreferences("voxora_settings", MODE_PRIVATE);
        boolean talkbackEnabled = prefs.getBoolean("talkback", false);
        boolean textToSpeechEnabled = prefs.getBoolean("text_to_speech", true);

        if (event == null || event.getPackageName() == null) {
            return;
        }

        int eventType = event.getEventType();
        String eventPackage = event.getPackageName().toString();
        if (screenReadActive && eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            AccessibilityNodeInfo clickedSource = event.getSource();
            boolean floatingButtonClick = false;
            if (clickedSource != null) {
                try {
                    floatingButtonClick = ScreenReaderText.isFloatingButtonClick(
                            clickedSource.getViewIdResourceName(),
                            eventPackage
                    );
                } finally {
                    clickedSource.recycle();
                }
            }
            if (ScreenReaderText.shouldIgnoreClickDuringScreenRead(
                    eventPackage,
                    getPackageName(),
                    event.getEventTime(),
                    screenReadStartTime,
                    floatingButtonClick
            )) {
                Log.d(TAG, "Ignoring overlay/startup click during screen reading");
                return;
            }
            if (ScreenReaderText.shouldCancelScreenReadOnClick(
                    eventPackage,
                    screenReadPackage,
                    event.getEventTime(),
                    screenReadStartTime
            )) {
                cancelClickSpeech("user clicked the app being read");
            } else {
                Log.d(TAG, "Ignoring click outside the screen being read: " + eventPackage);
            }
        } else if (screenReadActive
                && eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && isScreenReadWindowChange(event)) {
            cancelClickSpeech("screen navigation");
        }
        if (!textToSpeechEnabled) {
            if (ScreenReaderText.shouldCancelForReadAloudDisabled(
                    clickSpeechPackage != null
            )) {
                cancelClickSpeech("read-aloud disabled");
            }
        } else if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (isBackNavigationEvent(event)) {
                cancelClickSpeech("back navigation click");
            } else {
                AccessibilityNodeInfo source = event.getSource();
                try {
                    ClickedItemContent clickedItem = extractClickedItem(event, source);
                    if (clickedItem != null && !clickedItem.text.isEmpty() && translator != null) {
                        if (isHomeScreenPackage(eventPackage) || isIgnoredPackage(eventPackage)) {
                            Log.d(
                                    TAG,
                                    "Skipping Read Answers Aloud for launcher app-name activation"
                            );
                            return;
                        }
                        String appLabel = getAppName(eventPackage);
                        if (pendingOpeningPackage.equals(eventPackage)
                                && appLabel != null
                                && clickedItem.text.trim().equalsIgnoreCase(appLabel.trim())) {
                            Log.d(
                                    TAG,
                                    "Skipping Read Answers Aloud for app-opening name"
                            );
                            return;
                        }
                        hideSpeechHighlight();
                        pendingClickHighlight = true;
                        highlightBoundsStale = false;
                        clickedGeometryGeneration++;
                        pendingSourceText = clickedItem.text;
                        pendingSourceCharacterBounds = clickedItem.characterBounds;
                        pendingSourceTextBounds = clickedItem.textBounds;
                        prepareSpeechHighlight();
                        clickSpeechPackage = event.getPackageName().toString();
                        Log.i(TAG, "Reading clicked item with " + clickedItem.text.length()
                                + " characters in " + TamilLanguageManager.getLanguage(this));
                        Log.i(TAG, "Clicked-text bounds=" + clickedItem.textBounds
                                + ", located characters="
                                + countLocatedCharacters(clickedItem.characterBounds));
                        activeSpeechRequest = translator.translateAndSpeak(clickedItem.text);
                        if (clickedItem.requiresOcr || needsOcrCharacterBounds(
                                clickedItem.text,
                                clickedItem.characterBounds
                        )) {
                            captureClickedTextBoundsWithOcr(
                                    clickedItem.text,
                                    activeSpeechRequest,
                                    clickedGeometryGeneration
                            );
                        }
                    }
                } finally {
                    if (source != null) {
                        source.recycle();
                    }
                }
            }
        }

        if (clickSpeechPackage != null
                && (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                || eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED)) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    && !clickSpeechPackage.contentEquals(eventPackage)) {
                if (isActiveAppDifferentFrom(clickSpeechPackage)) {
                    cancelClickSpeech("active app changed");
                }
            } else if (clickSpeechPackage.contentEquals(eventPackage)) {
                if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    scheduleClickedHighlightRefresh(activeSpeechRequest);
                    scheduleClickedOcrRefresh(activeSpeechRequest);
                } else if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    if (!highlightBoundsStale) {
                        scheduleClickedHighlightRelocation(activeSpeechRequest);
                    }
                    scheduleClickedOcrRefresh(activeSpeechRequest);
                } else if (!highlightBoundsStale) {
                    scheduleClickedHighlightRelocation(activeSpeechRequest);
                }
            }
        }

        if (!talkbackEnabled && !textToSpeechEnabled) {
            return;
        }
        if (talkbackEnabled && !textToSpeechEnabled
                && (eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED
                || eventType == AccessibilityEvent.TYPE_VIEW_CLICKED)) {
            String focusedText = extractPrimaryTextFromEvent(event);
            String appLabel = getAppName(eventPackage);
            boolean pendingAppOpeningName = pendingOpeningPackage.equals(eventPackage)
                    && focusedText != null
                    && appLabel != null
                    && focusedText.trim().equalsIgnoreCase(appLabel.trim());
            boolean openingAppLabel = ScreenReaderText.shouldSuppressOpeningAppLabel(
                    focusedText,
                    appLabel,
                    eventPackage,
                    lastRealAppPackage
            );
            boolean alreadyAnnouncedWindowTitle = focusedText != null
                    && !lastWindowTitle.isEmpty()
                    && focusedText.equalsIgnoreCase(lastWindowTitle);
            boolean launcherClick = eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
                    && isHomeScreenPackage(eventPackage);
            if (launcherClick) {
                Log.i(TAG, "Skipping launcher click label; confirmed app transition will announce it");
            }
            if (!launcherClick
                    && !openingAppLabel
                    && !pendingAppOpeningName
                    && !alreadyAnnouncedWindowTitle
                    && focusedText != null && !focusedText.isEmpty()
                    && shouldSpeakText(focusedText)) {
                speakSelected(focusedText);
            }
        }

        if (talkbackEnabled && eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String currentPackage = event.getPackageName().toString().trim();

            if (currentPackage.equals(getPackageName())) {
                appTransitionGeneration++;
                lastRealAppPackage = "";
                lastWindowClass = "";
                lastWindowTitle = "";
                return;
            }

            // Temporary system windows do not mean the active app has been closed.
            if (isIgnoredPackage(currentPackage)) {
                if (isHomeScreenPackage(currentPackage) && !lastRealAppPackage.isEmpty()) {
                    scheduleAppClosedAnnouncement(currentPackage);
                }
                return;
            }

            if (pendingOpeningPackage.equals(currentPackage)
                    && !currentPackage.equals(lastRealAppPackage)) {
                return;
            }

            String appName = getAppName(currentPackage);
            if (appName.isEmpty() || isIgnoredAppLabel(appName)) {
                return;
            }

            // Real app
            if (currentPackage.equals(lastRealAppPackage)) {
                String windowClass = event.getClassName() == null
                        ? ""
                        : event.getClassName().toString();
                if (!windowClass.equals(lastWindowClass)) {
                    String title = extractWindowTitle(event, getAppName(currentPackage));
                    if (!title.isEmpty() && !title.equalsIgnoreCase(lastWindowTitle)) {
                        speakSelected(title);
                        lastWindowTitle = title;
                    }
                    lastWindowClass = windowClass;
                }
                return;
            }

            String eventWindowClass = event.getClassName() == null
                    ? ""
                    : event.getClassName().toString();
            scheduleAppOpenedAnnouncement(currentPackage, appName, eventWindowClass);
        }
    }

    private void scheduleAppOpenedAnnouncement(
            String packageName,
            String appName,
            String windowClass
    ) {
        int generation = ++appTransitionGeneration;
        pendingOpeningPackage = packageName;
        if (translator != null) {
            translator.cancel();
        }
        hideSpeechHighlight();
        mainHandler.postDelayed(new Runnable() {
            private int attempts;

            @Override
            public void run() {
                if (generation != appTransitionGeneration
                        || !isTalkBackEnabled()
                        || packageName.equals(lastRealAppPackage)) {
                    Log.d(TAG, "Skipped stale app-open event for " + packageName);
                    return;
                }
                if (!isActiveWindowPackage(packageName)) {
                    if (++attempts < 8) {
                        mainHandler.postDelayed(this, 150);
                    } else {
                        Log.d(TAG, "App-open event never became foreground: " + packageName);
                    }
                    return;
                }

                speakAppTransition(TamilLanguageManager.appOpened(VoxoraAccessibilityService.this, appName));
                lastRealAppPackage = packageName;
                lastWindowClass = windowClass;
                lastWindowTitle = "";
                pendingOpeningPackage = "";
                Log.i(TAG, "Announced foreground app opening: " + packageName);
            }
        }, APP_TRANSITION_CONFIRMATION_MS);
    }

    private void scheduleAppClosedAnnouncement(String launcherPackage) {
        int generation = ++appTransitionGeneration;
        String closedPackage = lastRealAppPackage;
        String appName = getAppName(closedPackage);
        if (appName.isEmpty() || isIgnoredAppLabel(appName)) {
            return;
        }

        mainHandler.postDelayed(new Runnable() {
            private int attempts;

            @Override
            public void run() {
                if (generation != appTransitionGeneration
                        || !isTalkBackEnabled()
                        || !isHomeScreenPackage(launcherPackage)
                        || !closedPackage.equals(lastRealAppPackage)) {
                    Log.d(TAG, "Skipped stale app-close event for " + closedPackage);
                    return;
                }
                if (!isActiveWindowPackage(launcherPackage)) {
                    if (++attempts < 8) {
                        mainHandler.postDelayed(this, 150);
                    } else {
                        Log.d(TAG, "Home transition was not confirmed for " + closedPackage);
                    }
                    return;
                }

                speakAppTransition(TamilLanguageManager.appClosed(VoxoraAccessibilityService.this, appName));
                lastRealAppPackage = "";
                lastWindowClass = "";
                lastWindowTitle = "";
                Log.i(TAG, "Announced app closed after confirmed home transition: " + closedPackage);
            }
        }, APP_TRANSITION_CONFIRMATION_MS);
    }

    private boolean isTalkBackEnabled() {
        return getSharedPreferences("voxora_settings", MODE_PRIVATE)
                .getBoolean("talkback", false);
    }

    private boolean isActiveWindowPackage(String expectedPackage) {
        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot == null) {
            return false;
        }
        try {
            CharSequence activePackage = activeRoot.getPackageName();
            return activePackage != null && expectedPackage.contentEquals(activePackage);
        } finally {
            activeRoot.recycle();
        }
    }

    private void speakAppTransition(String text) {
        if (tts == null || text == null || text.trim().isEmpty()) {
            return;
        }
        String selectedLanguage = TamilLanguageManager.getLanguage(this);
        if (!TamilLanguageManager.applyTTSLanguage(this, tts)) {
            Log.e(TAG, "Cannot announce app transition in selected language "
                    + selectedLanguage);
            return;
        }

        String utteranceId = "VOXORA_APP_TRANSITION_" + (++appAnnouncementSequence);
        Log.i(TAG, "Speaking app transition in " + selectedLanguage + ": " + text);
        int result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
        if (result == TextToSpeech.ERROR) {
            Log.e(TAG, "Text-to-speech rejected app transition announcement");
        }
    }

    private void speakSelected(String text) {
        if (tts != null && text != null && !text.trim().isEmpty()) {
            SelectedLanguageSpeech.speak(this, tts, text, "VOXORA_APP_EVENT");
        }
    }
    private boolean isIgnoredPackage(String pkg) {
        if (pkg == null) return true;

        String p = pkg.toLowerCase();

        return p.equals("android")
                || p.equals("com.android.systemui")
                || p.equals("com.miui.home")
                || p.equals("com.mi.android.globallauncher")
                || p.equals("com.mi.android.globalminusscreen")
                || p.contains("launcher")
                || p.contains("quickstep")
                || p.contains("trebuchet")
                || p.contains("launcher3")
                || p.contains("home")
                || p.contains("vault")
                || p.contains("minusscreen")
                || p.contains("systemui")
                || p.contains("permissioncontroller")
                || p.contains("inputmethod")
                || p.contains("keyboard")
                || p.contains("googlequicksearchbox");
    }

    private boolean isIgnoredAppLabel(String appName) {
        if (appName == null) return true;

        String n = appName.toLowerCase().trim();

        return n.contains("app vault")
                || n.contains("vault")
                || n.contains("launcher")
                || n.contains("system ui")
                || n.contains("home")
                || n.contains("wallpaper")
                || n.contains("minus screen");
    }

    private boolean isHomeScreenPackage(String pkg) {
        return ScreenReaderText.isHomeScreenPackage(pkg);
    }

    private String getAppName(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            return label == null ? "" : label.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }



    private void triggerVoxora() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra("startListening", true);
        startActivity(intent);
    }
    private ClickedItemContent extractClickedItem(
            AccessibilityEvent event,
            AccessibilityNodeInfo source
    ) {
        NodeTextSnapshot best = new NodeTextSnapshot("", new RectF[0]);
        int sourceTextLength = 0;
        if (source != null) {
            best = collectNodeTextSnapshot(source);
            sourceTextLength = best.text.length();

            AccessibilityNodeInfo ancestor = source.getParent();
            for (int depth = 0; ancestor != null && depth < 6; depth++) {
                AccessibilityNodeInfo parent = ancestor.getParent();
                NodeTextSnapshot ancestorSnapshot = collectNodeTextSnapshot(ancestor);
                Rect ancestorBounds = new Rect();
                ancestor.getBoundsInScreen(ancestorBounds);
                if (sourceTextLength <= 32
                        && ancestorSnapshot.text.length() > best.text.length()
                        && isMessageSizedBounds(ancestorBounds)) {
                    best = ancestorSnapshot;
                    if (ancestor.isClickable()
                            && best.text.length() > sourceTextLength) {
                        if (parent != null) {
                            parent.recycle();
                        }
                        ancestor.recycle();
                        ancestor = null;
                        break;
                    }
                }
                ancestor.recycle();
                ancestor = parent;
            }
            if (ancestor != null) {
                ancestor.recycle();
            }
        }

        if (event.getText() != null) {
            for (CharSequence text : event.getText()) {
                String value = preserveClickedText(text);
                if (best.text.length() <= 32
                        && !value.isEmpty()
                        && !ScreenReaderText.isUnwantedClickedMetadata(value)
                        && value.length() > best.text.length()) {
                    RectF[] bounds = source == null
                            ? null
                            : findCharacterLocationsForText(source, value);
                    best = new NodeTextSnapshot(
                            value,
                            bounds == null ? new RectF[value.length()] : bounds
                    );
                }
            }
        }

        if (best.text.isEmpty() && source != null) {
            String description = ScreenReaderText.normalizeClickedText(
                    source.getContentDescription()
            );
            if (!ScreenReaderText.isUnwantedClickedMetadata(description)) {
                best = new NodeTextSnapshot(description, new RectF[description.length()]);
            }
        }
        if (best.text.isEmpty()) {
            String description = ScreenReaderText.normalizeClickedText(event.getContentDescription());
            if (!ScreenReaderText.isUnwantedClickedMetadata(description)) {
                best = new NodeTextSnapshot(description, new RectF[description.length()]);
            }
        }
        boolean requiresOcr = ScreenReaderText.containsTimestampMetadata(best.text);
        if (requiresOcr) {
            String cleanedText = ScreenReaderText.removeTimestampMetadata(best.text);
            RectF[] estimatedBounds = boundsForText(cleanedText, best.bounds);
            best = new NodeTextSnapshot(cleanedText, estimatedBounds, best.bounds);
        }
        if (!best.text.isEmpty() && source != null) {
            Rect sourceBounds = new Rect();
            source.getBoundsInScreen(sourceBounds);
            RectF fallbackBounds = new RectF(sourceBounds);
            best = new NodeTextSnapshot(
                    best.text,
                    best.characterBounds,
                    best.bounds.isEmpty() ? fallbackBounds : best.bounds
            );
        }
        return new ClickedItemContent(
                    best.text,
                    best.characterBounds,
                    best.bounds,
                    requiresOcr
        );
    }

    private String preserveClickedText(CharSequence text) {
        return text == null ? "" : text.toString().trim();
    }

    private boolean isMessageSizedBounds(Rect bounds) {
        if (bounds.isEmpty()) {
            return false;
        }
        long screenArea = (long) getResources().getDisplayMetrics().widthPixels
                * getResources().getDisplayMetrics().heightPixels;
        long nodeArea = (long) bounds.width() * bounds.height();
        return nodeArea > 0 && nodeArea < screenArea * 3 / 4;
    }

    private NodeTextSnapshot collectNodeTextSnapshot(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || node.isPassword()) {
            return new NodeTextSnapshot("", new RectF[0]);
        }

        NodeTextSnapshot ownText = createNodeTextSnapshot(node, node.getText());
        List<NodeTextSnapshot> childSnapshots = new ArrayList<>();
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try {
                    NodeTextSnapshot snapshot = collectNodeTextSnapshot(child);
                    if (!snapshot.text.isEmpty()) {
                        childSnapshots.add(snapshot);
                    }
                } finally {
                    child.recycle();
                }
            }
        }

        NodeTextSnapshot descendantText = new NodeTextSnapshot("", new RectF[0]);
        for (NodeTextSnapshot childSnapshot : childSnapshots) {
            if (childSnapshot.text.length() > descendantText.text.length()) {
                descendantText = childSnapshot;
            }
        }
        if (ownText.text.isEmpty()) {
            return descendantText;
        }
        if (descendantText.text.isEmpty()
                || ownText.text.equals(descendantText.text)
                || ownText.text.length() >= descendantText.text.length()) {
            return ownText;
        }
        return descendantText;
    }

    private NodeTextSnapshot createNodeTextSnapshot(
            AccessibilityNodeInfo node,
            CharSequence rawText
    ) {
        if (rawText == null) {
            return new NodeTextSnapshot("", new RectF[0]);
        }
        String fullText = rawText.toString();
        int start = 0;
        int end = fullText.length();
        while (start < end && Character.isWhitespace(fullText.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(fullText.charAt(end - 1))) {
            end--;
        }
        String text = fullText.substring(start, end);
        if (text.isEmpty()) {
            return new NodeTextSnapshot("", new RectF[0]);
        }
        RectF[] bounds = requestCharacterLocations(node, start, text.length());
        Rect boundsOnScreen = new Rect();
        node.getBoundsInScreen(boundsOnScreen);
        RectF fallbackBounds = new RectF(boundsOnScreen);
        return new NodeTextSnapshot(
                text,
                bounds == null ? new RectF[text.length()] : bounds,
                fallbackBounds
        );
    }

    private RectF[] findCharacterLocationsForText(AccessibilityNodeInfo node, String text) {
        if (node == null || text.isEmpty() || !node.isVisibleToUser() || node.isPassword()) {
            return null;
        }

        AccessibilityNodeInfo current = AccessibilityNodeInfo.obtain(node);
        try {
            for (int depth = 0; current != null && depth < 7; depth++) {
                CharSequence nodeText = current.getText();
                if (nodeText != null) {
                    String fullText = nodeText.toString();
                    int textStart = fullText.indexOf(text);
                    if (textStart >= 0) {
                        RectF[] locations = requestCharacterLocations(
                                current,
                                textStart,
                                text.length()
                        );
                        if (locations != null) {
                            return locations;
                        }
                    }
                }

                AccessibilityNodeInfo parent = current.getParent();
                current.recycle();
                current = parent;
            }
        } finally {
            if (current != null) {
                current.recycle();
            }
        }
        return null;
    }

    private RectF[] requestCharacterLocations(
            AccessibilityNodeInfo node,
            int startIndex,
            int length
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || length <= 0
                || length > AccessibilityNodeInfo
                .EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_MAX_LENGTH) {
            return null;
        }

        Bundle arguments = new Bundle();
        arguments.putInt(
                AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX,
                startIndex
        );
        arguments.putInt(
                AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH,
                length
        );
        if (!node.refreshWithExtraData(
                AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY,
                arguments
        )) {
            return null;
        }

        Parcelable[] locations = node.getExtras().getParcelableArray(
                AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY
        );
        if (locations == null || locations.length < length) {
            return null;
        }

        RectF[] characterBounds = new RectF[length];
        for (int i = 0; i < length; i++) {
            if (locations[i] instanceof RectF) {
                RectF bounds = (RectF) locations[i];
                if (bounds.width() > 0 && bounds.height() > 0) {
                    characterBounds[i] = new RectF(bounds);
                }
            }
        }
        return characterBounds;
    }

    private void prepareSpeechHighlight() {
        if (windowManager == null) {
            windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        }
        if (windowManager == null) {
            Log.e(TAG, "Unable to prepare speech highlighting: window manager unavailable");
            return;
        }
        if (speechHighlightView != null) {
            return;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        speechHighlightView = new SpeechHighlightView(this);
        try {
            windowManager.addView(speechHighlightView, params);
        } catch (WindowManager.BadTokenException | IllegalStateException error) {
            speechHighlightView = null;
            Log.e(TAG, "Unable to prepare the speech word underline", error);
        }
    }

    private void rememberSpeechHighlight(String spokenText, int start, int end) {
        currentSpeechHighlightText = spokenText;
        currentSpeechHighlightStart = start;
        currentSpeechHighlightEnd = end;
        if (!highlightBoundsStale) {
            updateSpeechWordHighlight(spokenText, start, end);
        }
    }

    private void scheduleClickedHighlightRefresh(int request) {
        highlightBoundsStale = true;
        clickedGeometryGeneration++;
        clickedOcrGeneration++;
        if (speechHighlightView instanceof SpeechHighlightView) {
            ((SpeechHighlightView) speechHighlightView).setCharacterBounds(new RectF[0]);
        }
        if (clickedHighlightRefresh != null) {
            mainHandler.removeCallbacks(clickedHighlightRefresh);
        }

        clickedHighlightRefresh = new Runnable() {
            private int attempts;

            @Override
            public void run() {
                if (request != activeSpeechRequest || clickSpeechPackage == null) {
                    clickedHighlightRefresh = null;
                    return;
                }

                NodeTextSnapshot match = findCurrentTextSnapshot(pendingSourceText);
                if (match != null
                        && (highlightBoundsStale
                        || !isSameBounds(match.bounds, pendingSourceTextBounds))) {
                    pendingSourceCharacterBounds = match.characterBounds;
                    pendingSourceTextBounds = match.bounds;
                    highlightBoundsStale = false;
                    clickedHighlightRefresh = null;
                    scheduleClickedOcrRefresh(request);
                    if (currentSpeechHighlightText != null
                            && currentSpeechHighlightStart >= 0
                            && currentSpeechHighlightEnd > currentSpeechHighlightStart) {
                        updateSpeechWordHighlight(
                                currentSpeechHighlightText,
                                currentSpeechHighlightStart,
                                currentSpeechHighlightEnd
                        );
                    }
                    return;
                }

                if (++attempts < 20) {
                    mainHandler.postDelayed(this, 100);
                } else {
                    clickedHighlightRefresh = null;
                    Log.w(TAG, "Could not relocate the clicked text after the screen changed");
                }
            }
        };
        mainHandler.postDelayed(clickedHighlightRefresh, 100);
    }

    private void scheduleClickedHighlightRelocation(int request) {
        if (clickedHighlightRefresh != null) {
            return;
        }

        clickedHighlightRefresh = new Runnable() {
            private int attempts;

            @Override
            public void run() {
                if (request != activeSpeechRequest || clickSpeechPackage == null) {
                    clickedHighlightRefresh = null;
                    return;
                }

                NodeTextSnapshot match = findCurrentTextSnapshot(pendingSourceText);
                if (match != null && !isSameBounds(match.bounds, pendingSourceTextBounds)) {
                    clickedGeometryGeneration++;
                    pendingSourceCharacterBounds = match.characterBounds;
                    pendingSourceTextBounds = match.bounds;
                    clickedHighlightRefresh = null;
                    if (currentSpeechHighlightText != null
                            && currentSpeechHighlightStart >= 0
                            && currentSpeechHighlightEnd > currentSpeechHighlightStart) {
                        updateSpeechWordHighlight(
                                currentSpeechHighlightText,
                                currentSpeechHighlightStart,
                                currentSpeechHighlightEnd
                        );
                    }
                    return;
                }

                if (++attempts < 20) {
                    mainHandler.postDelayed(this, 100);
                } else {
                    clickedHighlightRefresh = null;
                }
            }
        };
        mainHandler.postDelayed(clickedHighlightRefresh, 100);
    }

    private NodeTextSnapshot findCurrentTextSnapshot(String expectedText) {
        if (expectedText == null || expectedText.isEmpty()) {
            return null;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            return null;
        }
        try {
            String expected = ScreenTextContent.normalizeForComparison(expectedText);
            return findCurrentTextSnapshot(root, expectedText, expected, null);
        } finally {
            root.recycle();
        }
    }

    private NodeTextSnapshot findCurrentTextSnapshot(
            AccessibilityNodeInfo node,
            String expectedText,
            String normalizedExpected,
            NodeTextSnapshot best
    ) {
        if (node == null || !node.isVisibleToUser() || node.isPassword()) {
            return best;
        }

        CharSequence rawText = node.getText();
        if (containsExpectedText(rawText, normalizedExpected)) {
            best = preferSmallerSnapshot(
                    createCurrentTextSnapshot(node, rawText, expectedText),
                    best
            );
        }
        CharSequence description = node.getContentDescription();
        if (containsExpectedText(description, normalizedExpected)) {
            best = preferSmallerSnapshot(
                    createCurrentTextSnapshot(node, description, expectedText),
                    best
            );
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try {
                    best = findCurrentTextSnapshot(
                            child,
                            expectedText,
                            normalizedExpected,
                            best
                    );
                } finally {
                    child.recycle();
                }
            }
        }
        return best;
    }

    private boolean containsExpectedText(CharSequence candidate, String normalizedExpected) {
        if (candidate == null || normalizedExpected.isEmpty()) {
            return false;
        }
        String normalizedCandidate =
                ScreenTextContent.normalizeForComparison(candidate.toString());
        return normalizedCandidate.equals(normalizedExpected)
                || (" " + normalizedCandidate + " ").contains(
                " " + normalizedExpected + " "
        );
    }

    private NodeTextSnapshot createCurrentTextSnapshot(
            AccessibilityNodeInfo node,
            CharSequence candidateText,
            String expectedText
    ) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty()) {
            return null;
        }

        String rawText = candidateText.toString();
        RectF[] characterBounds = findCharacterLocationsForText(node, expectedText);
        if (characterBounds == null && rawText.equals(expectedText)) {
            characterBounds = createNodeTextSnapshot(node, candidateText).characterBounds;
        }
        if (characterBounds == null || characterBounds.length != expectedText.length()) {
            characterBounds = new RectF[expectedText.length()];
        }
        return new NodeTextSnapshot(
                expectedText,
                characterBounds,
                new RectF(bounds)
        );
    }

    private NodeTextSnapshot preferSmallerSnapshot(
            NodeTextSnapshot candidate,
            NodeTextSnapshot currentBest
    ) {
        if (candidate == null || candidate.bounds.isEmpty()) {
            return currentBest;
        }
        if (currentBest == null || currentBest.bounds.isEmpty()) {
            return candidate;
        }
        float candidateArea = candidate.bounds.width() * candidate.bounds.height();
        float bestArea = currentBest.bounds.width() * currentBest.bounds.height();
        return candidateArea < bestArea ? candidate : currentBest;
    }

    private boolean isSameBounds(RectF first, RectF second) {
        return first != null && second != null
                && Math.abs(first.left - second.left) < 2
                && Math.abs(first.top - second.top) < 2
                && Math.abs(first.right - second.right) < 2
                && Math.abs(first.bottom - second.bottom) < 2;
    }

    private void updateSpeechWordHighlight(String spokenText, int start, int end) {
        if (highlightBoundsStale
                || pendingSourceText == null
                || pendingSourceCharacterBounds == null) {
            return;
        }
        int[] sourceRange = ScreenReaderText.mapSpeechRangeToSource(
                pendingSourceText,
                spokenText,
                start,
                end
        );
        if (sourceRange == null) {
            return;
        }

        float[][] estimatedBounds = pendingSourceTextBounds == null
                ? new float[0][]
                : ScreenReaderText.estimateCharacterBounds(
                pendingSourceText,
                pendingSourceTextBounds.left,
                pendingSourceTextBounds.top,
                pendingSourceTextBounds.right,
                pendingSourceTextBounds.bottom,
                getResources().getDisplayMetrics().density
        );
        List<RectF> availableBounds = new ArrayList<>();
        for (int i = sourceRange[0]; i < sourceRange[1]; i++) {
            if (i >= 0 && i < pendingSourceCharacterBounds.length
                    && pendingSourceCharacterBounds[i] != null) {
                availableBounds.add(new RectF(pendingSourceCharacterBounds[i]));
            } else if (i >= 0 && i < estimatedBounds.length
                    && estimatedBounds[i] != null) {
                float[] estimate = estimatedBounds[i];
                availableBounds.add(new RectF(
                        estimate[0],
                        estimate[1],
                        estimate[2],
                        estimate[3]
                ));
            }
        }
        RectF[] wordBounds;
        if (availableBounds.isEmpty()) {
            if (pendingSourceTextBounds == null || pendingSourceTextBounds.isEmpty()) {
                clearSpeechHighlightBounds();
                return;
            }
            wordBounds = new RectF[]{new RectF(pendingSourceTextBounds)};
        } else {
            wordBounds = availableBounds.toArray(new RectF[0]);
        }
        Log.d(TAG, "Pointer range " + start + "-" + end + " maps to source "
                + sourceRange[0] + "-" + sourceRange[1]
                + " with " + wordBounds.length + " bounds");

        if (windowManager == null) {
            windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        }
        if (windowManager == null) {
            Log.e(TAG, "Unable to highlight the clicked item: window manager unavailable");
            return;
        }

        if (speechHighlightView == null) {
            prepareSpeechHighlight();
            if (speechHighlightView == null) {
                return;
            }
        }
        ((SpeechHighlightView) speechHighlightView).setCharacterBounds(wordBounds);
    }

    private void clearSpeechHighlightBounds() {
        if (speechHighlightView instanceof SpeechHighlightView) {
            ((SpeechHighlightView) speechHighlightView).setCharacterBounds(new RectF[0]);
        }
    }

    private void hideSpeechHighlight() {
        if (clickedHighlightRefresh != null) {
            mainHandler.removeCallbacks(clickedHighlightRefresh);
            clickedHighlightRefresh = null;
        }
        clickedGeometryGeneration++;
        pendingClickHighlight = false;
        highlightBoundsStale = false;
        currentSpeechHighlightText = null;
        currentSpeechHighlightStart = -1;
        currentSpeechHighlightEnd = -1;
        pendingSourceText = null;
        pendingSourceCharacterBounds = null;
        pendingSourceTextBounds = null;
        if (speechHighlightView == null || windowManager == null) {
            return;
        }
        try {
            windowManager.removeView(speechHighlightView);
        } catch (IllegalArgumentException error) {
            Log.w(TAG, "Speech highlight was already removed", error);
        } finally {
            speechHighlightView = null;
        }
    }

    private static final class SpeechHighlightView extends View {
        private final Paint underlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float underlineOffset;
        private RectF[] characterBounds;

        SpeechHighlightView(Context context) {
            super(context);
            float density = context.getResources().getDisplayMetrics().density;
            underlineOffset = 1.5f * density;
            underlinePaint.setColor(Color.rgb(0, 191, 255));
            underlinePaint.setStrokeWidth(4 * density);
            underlinePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setCharacterBounds(RectF[] bounds) {
            characterBounds = bounds;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (characterBounds == null) {
                return;
            }

            int[] viewLocation = new int[2];
            getLocationOnScreen(viewLocation);
            RectF line = null;
            for (RectF character : characterBounds) {
                if (character == null) {
                    continue;
                }
                RectF local = new RectF(
                        character.left - viewLocation[0],
                        character.top - viewLocation[1],
                        character.right - viewLocation[0],
                        character.bottom - viewLocation[1]
                );
                if (line == null) {
                    line = local;
                    continue;
                }

                float sameLineThreshold = Math.max(line.height(), local.height()) / 2;
                if (Math.abs(line.centerY() - local.centerY()) <= sameLineThreshold) {
                    line.left = Math.min(line.left, local.left);
                    line.right = Math.max(line.right, local.right);
                    line.top = Math.min(line.top, local.top);
                    line.bottom = Math.max(line.bottom, local.bottom);
                } else {
                    drawUnderline(canvas, line);
                    line = local;
                }
            }
            if (line != null) {
                drawUnderline(canvas, line);
            }
        }

        private void drawUnderline(Canvas canvas, RectF bounds) {
            canvas.drawLine(
                    bounds.left,
                    bounds.bottom + underlineOffset,
                    bounds.right,
                    bounds.bottom + underlineOffset,
                    underlinePaint
            );
        }
    }

    private String extractPrimaryTextFromEvent(AccessibilityEvent event) {
        if (event.getText() != null) {
            for (CharSequence text : event.getText()) {
                String label = ScreenReaderText.primaryAccessibleLabel(text);
                if (isSpeakableTalkBackLabel(label)) {
                    return label;
                }
            }
        }

        AccessibilityNodeInfo source = event.getSource();
        if (source != null) {
            try {
                String label = getPrimaryNodeLabel(source, 0);
                if (isSpeakableTalkBackLabel(label)) {
                    return label;
                }
            } finally {
                source.recycle();
            }
        }
        return "";
    }

    private String getPrimaryNodeLabel(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 6 || !node.isVisibleToUser() || node.isPassword()) {
            return "";
        }

        String label = ScreenReaderText.primaryAccessibleLabel(node.getText());
        if (isSpeakableTalkBackLabel(label)) {
            return label;
        }
        label = ScreenReaderText.primaryAccessibleLabel(node.getContentDescription());
        if (isSpeakableTalkBackLabel(label)) {
            return label;
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try {
                    label = getPrimaryNodeLabel(child, depth + 1);
                    if (isSpeakableTalkBackLabel(label)) {
                        return label;
                    }
                } finally {
                    child.recycle();
                }
            }
        }
        return "";
    }

    private boolean isSpeakableTalkBackLabel(String label) {
        if (label == null || label.trim().isEmpty()
                || ScreenReaderText.isUnwantedClickedMetadata(label)
                || ScreenReaderText.isNavigationAwayLabel(label)) {
            return false;
        }
        String normalized = label.trim().toLowerCase(Locale.ROOT);
        return !normalized.equals("search")
                && !normalized.equals("more options")
                && !normalized.equals("video call")
                && !normalized.equals("voice call")
                && !normalized.equals("back");
    }

    private String extractWindowTitle(AccessibilityEvent event, String appName) {
        if (event.getText() != null) {
            for (CharSequence text : event.getText()) {
                String label = ScreenReaderText.primaryAccessibleLabel(text);
                if (isWindowTitle(label, appName)) {
                    return label;
                }
            }
        }

        AccessibilityNodeInfo source = event.getSource();
        if (source != null) {
            try {
                String label = getPrimaryNodeLabel(source, 0);
                if (isWindowTitle(label, appName)) {
                    return label;
                }
            } finally {
                source.recycle();
            }
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) {
            try {
                String label = getPrimaryNodeLabel(root, 0);
                if (isWindowTitle(label, appName)) {
                    return label;
                }
            } finally {
                root.recycle();
            }
        }
        return "";
    }

    private boolean isWindowTitle(String label, String appName) {
        return isSpeakableTalkBackLabel(label)
                && label.length() <= 60
                && (appName == null || !label.equalsIgnoreCase(appName.trim()));
    }

    private boolean isBackNavigationEvent(AccessibilityEvent event) {
        if (event.getText() != null) {
            for (CharSequence text : event.getText()) {
                if (ScreenReaderText.isNavigationAwayLabel(text)) {
                    return true;
                }
            }
        }
        if (ScreenReaderText.isNavigationAwayLabel(event.getContentDescription())) {
            return true;
        }

        AccessibilityNodeInfo source = event.getSource();
        if (source == null) {
            return false;
        }
        try {
            return ScreenReaderText.isNavigationAwayLabel(source.getText())
                    || ScreenReaderText.isNavigationAwayLabel(source.getContentDescription());
        } finally {
            source.recycle();
        }
    }

    private boolean isActiveAppDifferentFrom(String expectedPackage) {
        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot == null) {
            return false;
        }
        try {
            CharSequence activePackage = activeRoot.getPackageName();
            return activePackage != null && !expectedPackage.contentEquals(activePackage);
        } finally {
            activeRoot.recycle();
        }
    }

    private boolean isScreenReadWindowChange(AccessibilityEvent event) {
        String currentPackage = event.getPackageName() == null
                ? ""
                : event.getPackageName().toString();
        if (currentPackage.isEmpty()
                || currentPackage.equals(getPackageName())
                || isTransientSystemPackage(currentPackage)) {
            return false;
        }
        return !currentPackage.equals(screenReadPackage);
    }

    private boolean isTransientSystemPackage(String packageName) {
        if (packageName == null) {
            return true;
        }
        String normalized = packageName.toLowerCase(Locale.ROOT);
        return normalized.equals("android")
                || normalized.equals("com.android.systemui")
                || normalized.contains("systemui")
                || normalized.contains("permissioncontroller")
                || normalized.contains("inputmethod")
                || normalized.contains("keyboard")
                || normalized.contains("googlequicksearchbox");
    }

    private void cancelClickSpeech(String reason) {
        boolean wasReading = clickSpeechPackage != null || screenReadActive;
        clickSpeechPackage = null;
        screenReadActive = false;
        screenReadGeneration++;
        activeSpeechRequest = -1;
        screenReadPackage = null;
        screenReadWindowClass = null;
        hideSpeechHighlight();
        if (!wasReading) {
            return;
        }
        if (translator != null) {
            translator.cancel();
        }
        if (tts != null) {
            tts.stop();
        }
        Log.i(TAG, "Stopped screen speech: " + reason);
    }

    private boolean shouldSpeakText(String text) {
        if (text == null) return false;

        text = text.trim();
        if (text.isEmpty()) return false;

        long now = System.currentTimeMillis();

        if (text.equalsIgnoreCase(lastSpokenText)
                && (now - lastSpeakTime) < SPEAK_DEBOUNCE_MS) {
            return false;
        }

        lastSpokenText = text;
        lastSpeakTime = now;
        return true;
    }
    @Override
    protected boolean onKeyEvent(android.view.KeyEvent event) {
        int keyCode = event.getKeyCode();

        if (keyCode == KeyEvent.KEYCODE_BACK
                && event.getAction() == KeyEvent.ACTION_DOWN) {
            cancelClickSpeech("Back key");
        }

        if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            long currentTime = System.currentTimeMillis();

            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
                isVolumeUpPressed = true;
                volumeUpDownPressTime = currentTime;
            }

            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) {
                isVolumeDownPressed = true;
                volumeUpDownPressTime = currentTime;
            }

            if (isVolumeUpPressed && isVolumeDownPressed) {
                if (currentTime - volumeUpDownPressTime <= COMBO_PRESS_WINDOW) {
                    isVolumeUpPressed = false;
                    isVolumeDownPressed = false;
                    openVoxoraApp();
                    return true;
                }
            }
        }

        if (event.getAction() == android.view.KeyEvent.ACTION_UP) {
            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
                isVolumeUpPressed = false;
            }

            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) {
                isVolumeDownPressed = false;
            }
        }

        return super.onKeyEvent(event);
    }

    private void openVoxoraApp() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("startListening", true);
        startActivity(intent);
    }

    @Override
    public void onInterrupt() {
        cancelClickSpeech("accessibility service interrupted");
        screenWriteGeneration++;
        screenWriteTarget = null;
    }

    @Override
    public void onDestroy() {
        cancelClickSpeech("accessibility service destroyed");
        screenWriteGeneration++;
        screenWriteTarget = null;
        mainHandler.removeCallbacksAndMessages(null);
        if (readScreenReceiver != null) {
            unregisterReceiver(readScreenReceiver);
            readScreenReceiver = null;
        }
        if (translator != null) {
            translator.close();
            translator = null;
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}