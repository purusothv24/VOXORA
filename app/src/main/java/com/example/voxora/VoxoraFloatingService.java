package com.example.voxora;

import android.app.Service;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

public class VoxoraFloatingService extends Service {

    private static final String TAG = "VoxoraFloatingService";
    private WindowManager windowManager;
    private View screenReadButton;
    private View screenWriteButton;
    private BroadcastReceiver statusReceiver;
    private Toast statusToast;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return;
        }

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        statusReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (VoxoraAccessibilityService.ACTION_SCREEN_WRITE_READY.equals(action)) {
                    openScreenWriteSpeechInput();
                    return;
                }
                if (VoxoraAccessibilityService.ACTION_SCREEN_WRITE_FINISHED.equals(action)) {
                    if (screenWriteButton != null) {
                        screenWriteButton.setVisibility(View.VISIBLE);
                    }
                }
                String statusMessage = intent.getStringExtra("status_message");
                if (statusMessage != null && !statusMessage.isEmpty()) {
                    showStatus(statusMessage);
                }
            }
        };
        IntentFilter statusFilter = new IntentFilter();
        statusFilter.addAction(VoxoraAccessibilityService.ACTION_SCREEN_READ_STATUS);
        statusFilter.addAction(VoxoraAccessibilityService.ACTION_SCREEN_WRITE_READY);
        statusFilter.addAction(VoxoraAccessibilityService.ACTION_SCREEN_WRITE_STATUS);
        statusFilter.addAction(VoxoraAccessibilityService.ACTION_SCREEN_WRITE_FINISHED);
        ContextCompat.registerReceiver(
                this,
                statusReceiver,
                statusFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
        );

        syncFloatingButtons();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        syncFloatingButtons();
        return START_STICKY;
    }

    private void syncFloatingButtons() {
        android.content.SharedPreferences preferences = getSharedPreferences(
                FloatingButtonPreferences.PREFERENCES,
                MODE_PRIVATE
        );
        boolean legacyEnabled = preferences.getBoolean(
                FloatingButtonPreferences.LEGACY_KEY,
                Settings.canDrawOverlays(this)
        );
        boolean readEnabled = preferences.getBoolean(
                FloatingButtonPreferences.SCREEN_READ_KEY,
                legacyEnabled
        );
        boolean writeEnabled = preferences.getBoolean(
                FloatingButtonPreferences.SCREEN_WRITE_KEY,
                false
        );
        syncFloatingButton(false, readEnabled);
        syncFloatingButton(true, writeEnabled);
        if (!readEnabled && !writeEnabled) {
            stopSelf();
        }
    }

    private void syncFloatingButton(boolean writeButton, boolean enabled) {
        View button = writeButton ? screenWriteButton : screenReadButton;
        if (enabled && button == null) {
            LayoutInflater inflater =
                    (LayoutInflater) getSystemService(LAYOUT_INFLATER_SERVICE);
            button = inflater.inflate(
                    writeButton
                            ? R.layout.floating_screen_write_button
                            : R.layout.floating_screen_read_button,
                    null
            );
            button.setContentDescription(writeButton
                    ? TamilLanguageManager.screenWriteButtonDescription(this)
                    : TamilLanguageManager.screenReadButtonDescription(this));
            if (writeButton) {
                screenWriteButton = button;
            } else {
                screenReadButton = button;
            }
            addFloatingButton(
                    button,
                    writeButton ? "floating_screen_write" : "floating_button",
                    writeButton
            );
        } else if (!enabled && button != null) {
            windowManager.removeView(button);
            if (writeButton) {
                screenWriteButton = null;
            } else {
                screenReadButton = null;
            }
        }
    }

    private void addFloatingButton(View button, String positionName, boolean writeButton) {
        int size = (int) (56 * getResources().getDisplayMetrics().density);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;

        android.content.SharedPreferences position =
                getSharedPreferences(positionName, MODE_PRIVATE);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int defaultY = writeButton ? size * 4 + size / 3 : size * 3;
        int savedX = position.getInt("x", Math.max(0, screenWidth - size));
        int savedY = position.getInt("y", defaultY);
        params.x = Math.max(0, Math.min(Math.max(0, screenWidth - size), savedX));
        params.y = Math.max(0, Math.min(Math.max(0, screenHeight - size), savedY));
        if (params.x != savedX || params.y != savedY) {
            position.edit().putInt("x", params.x).putInt("y", params.y).apply();
        }

        button.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int startX;
            private int startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = params.x;
                        startY = params.y;
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int deltaX = Math.round(event.getRawX() - downX);
                        int deltaY = Math.round(event.getRawY() - downY);
                        int touchSlop = ViewConfiguration.get(VoxoraFloatingService.this)
                                .getScaledTouchSlop();
                        if (!dragging && Math.max(Math.abs(deltaX), Math.abs(deltaY)) > touchSlop) {
                            dragging = true;
                        }
                        if (dragging) {
                            params.x = Math.max(
                                    0,
                                    Math.min(
                                            Math.max(
                                                    0,
                                                    getResources().getDisplayMetrics().widthPixels - size
                                            ),
                                            startX + deltaX
                                    )
                            );
                            params.y = Math.max(
                                    0,
                                    Math.min(
                                            Math.max(
                                                    0,
                                                    getResources().getDisplayMetrics().heightPixels - size
                                            ),
                                            startY + deltaY
                                    )
                            );
                            windowManager.updateViewLayout(button, params);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dragging) {
                            position.edit().putInt("x", params.x).putInt("y", params.y).apply();
                        } else if (event.getAction() == MotionEvent.ACTION_UP) {
                            if (writeButton) {
                                startScreenWrite();
                            } else {
                                readCurrentScreen();
                            }
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
        windowManager.addView(button, params);
    }

    private void startScreenWrite() {
        Log.i(TAG, "Screen Write button tapped");
        if (!isScreenReaderEnabled()) {
            showStatus(TamilLanguageManager.appRunningMessage(this));
            Intent settingsIntent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(settingsIntent);
            return;
        }

        Intent writeIntent = new Intent(VoxoraAccessibilityService.ACTION_START_SCREEN_WRITE);
        writeIntent.setPackage(getPackageName());
        sendBroadcast(writeIntent);
    }

    private void openScreenWriteSpeechInput() {
        Intent speechIntent = new Intent(this, SpeechToTextActivity.class);
        speechIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        );
        try {
            startActivity(speechIntent);
        } catch (ActivityNotFoundException | SecurityException error) {
            Log.e(TAG, "Could not open Voxora screen writing", error);
            showStatus(TamilLanguageManager.screenWriteUnavailableMessage(this));
            Intent cancelIntent = new Intent(
                    VoxoraAccessibilityService.ACTION_CANCEL_SCREEN_WRITE
            );
            cancelIntent.setPackage(getPackageName());
            sendBroadcast(cancelIntent);
        }
    }

    private void readCurrentScreen() {
        if (!isScreenReaderEnabled()) {
            showStatus(TamilLanguageManager.appRunningMessage(this));
            Intent settingsIntent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(settingsIntent);
            return;
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            showStatus(TamilLanguageManager.noReadableTextMessage(this));
            return;
        }

        showStatus(TamilLanguageManager.readingScreenMessage(this));
        Intent readIntent = new Intent(VoxoraAccessibilityService.ACTION_READ_SCREEN);
        readIntent.setPackage(getPackageName());
        sendBroadcast(readIntent);
    }

    private void showStatus(String message) {
        if (statusToast != null) {
            statusToast.cancel();
        }
        statusToast = Toast.makeText(this, message, Toast.LENGTH_LONG);
        statusToast.show();
    }

    private boolean isScreenReaderEnabled() {
        String enabledServices = Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        if (enabledServices == null) {
            return false;
        }

        String serviceName = new ComponentName(this, VoxoraAccessibilityService.class)
                .flattenToString();
        for (String enabledService : enabledServices.split(":")) {
            if (serviceName.equalsIgnoreCase(enabledService)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onDestroy() {
        if (windowManager != null) {
            if (screenReadButton != null) {
                windowManager.removeView(screenReadButton);
            }
            if (screenWriteButton != null) {
                windowManager.removeView(screenWriteButton);
            }
        }
        if (statusReceiver != null) {
            unregisterReceiver(statusReceiver);
        }
        if (statusToast != null) {
            statusToast.cancel();
        }
        super.onDestroy();
    }
}
