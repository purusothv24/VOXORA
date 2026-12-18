package com.example.voxora;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

public class SettingsActivity extends AppCompatActivity {

    private Switch switchTextToSpeech;
    private Switch switchNotificationReader;
    private Switch switchTalkBack;
    private Switch switchScreenReadButton;
    private Switch switchScreenWriteButton;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        LinearLayout btnLanguage = findViewById(R.id.btnLanguage);
        LinearLayout btnCharacterVoice = findViewById(R.id.btnCharacterVoice);

        switchTextToSpeech = findViewById(R.id.switchTextToSpeech);
        switchNotificationReader = findViewById(R.id.switchNotificationReader);
        switchTalkBack = findViewById(R.id.switchTalkBack);
        switchScreenReadButton = findViewById(R.id.switchScreenReadButton);
        switchScreenWriteButton = findViewById(R.id.switchScreenWriteButton);
        switchScreenReadButton.setContentDescription(
                TamilLanguageManager.screenReadSettingDescription(this)
        );
        switchScreenWriteButton.setContentDescription(
                TamilLanguageManager.screenWriteSettingDescription(this)
        );
        Switch switchTheme = findViewById(R.id.switchTheme);

        prefs = getSharedPreferences(FloatingButtonPreferences.PREFERENCES, MODE_PRIVATE);
        FloatingButtonPreferences.migrate(
                prefs,
                Settings.canDrawOverlays(this)
        );
        switchTheme.setChecked(prefs.getBoolean("dark_mode", false));

        btnLanguage.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, LanguageActivity.class);
            startActivity(intent);
        });

        btnCharacterVoice.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, CharacterVoiceActivity.class);
            startActivity(intent);
        });

        switchNotificationReader.setChecked(prefs.getBoolean("notification_reader", false));
        switchTextToSpeech.setChecked(prefs.getBoolean("text_to_speech", true));
        switchTalkBack.setChecked(prefs.getBoolean("talkback", false));
        switchScreenReadButton.setChecked(prefs.getBoolean(
                FloatingButtonPreferences.SCREEN_READ_KEY,
                false
        ));
        switchScreenWriteButton.setChecked(prefs.getBoolean(
                FloatingButtonPreferences.SCREEN_WRITE_KEY,
                false
        ));

        switchNotificationReader.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("notification_reader", isChecked).apply();

            if (isChecked) {
                Toast.makeText(this,
                        "Enable notification access for Voxora",
                        Toast.LENGTH_SHORT).show();
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } else {
                Toast.makeText(this,
                        "Notification Reader OFF",
                        Toast.LENGTH_SHORT).show();
            }
        });

        switchTextToSpeech.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("text_to_speech", isChecked).apply();

            if (isChecked) {
                Intent prewarmIntent = new Intent(
                        VoxoraAccessibilityService.ACTION_PREWARM_SELECTED_SPEECH
                );
                prewarmIntent.setPackage(getPackageName());
                sendBroadcast(prewarmIntent);
            }

            Toast.makeText(this,
                    isChecked ? "Text to Speech ON" : "Text to Speech OFF",
                    Toast.LENGTH_SHORT).show();
        });

        switchTalkBack.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("talkback", isChecked).apply();

            if (isChecked) {
                Toast.makeText(this,
                        "Please enable Voxora Accessibility manually",
                        Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } else {
                Toast.makeText(this,
                        "TalkBack OFF",
                        Toast.LENGTH_SHORT).show();
            }
        });

        switchScreenReadButton.setOnCheckedChangeListener((buttonView, isChecked) ->
                updateFloatingButtonPreference(
                        FloatingButtonPreferences.SCREEN_READ_KEY,
                        isChecked
                ));
        switchScreenWriteButton.setOnCheckedChangeListener((buttonView, isChecked) ->
                updateFloatingButtonPreference(
                        FloatingButtonPreferences.SCREEN_WRITE_KEY,
                        isChecked
                ));

        switchTheme.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("dark_mode", isChecked).apply();
            LauncherIconManager.setDarkMode(this, isChecked);
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
            );
        });
    }

    @Override
    protected void onResume() {
        super.onResume();

        boolean overlayPermissionGranted = Settings.canDrawOverlays(this);
        if (!overlayPermissionGranted) {
            FloatingButtonPreferences.setEnabled(
                    prefs,
                    FloatingButtonPreferences.SCREEN_READ_KEY,
                    false,
                    false
            );
            FloatingButtonPreferences.setEnabled(
                    prefs,
                    FloatingButtonPreferences.SCREEN_WRITE_KEY,
                    false,
                    false
            );
        }
        switchScreenReadButton.setChecked(prefs.getBoolean(
                FloatingButtonPreferences.SCREEN_READ_KEY,
                false
        ));
        switchScreenWriteButton.setChecked(prefs.getBoolean(
                FloatingButtonPreferences.SCREEN_WRITE_KEY,
                false
        ));
        syncFloatingButtonService(
                overlayPermissionGranted
                        && FloatingButtonPreferences.isAnyEnabled(prefs, false)
        );

        boolean listenerAccess = isNotificationServiceEnabled();
        if (switchNotificationReader.isChecked() && !listenerAccess) {
            Toast.makeText(this,
                    "Notification access still not enabled for Voxora",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void updateFloatingButtonPreference(String key, boolean enabled) {
        if (enabled && !Settings.canDrawOverlays(this)) {
            FloatingButtonPreferences.setEnabled(
                    prefs,
                    key,
                    true,
                    Settings.canDrawOverlays(this)
            );
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
            return;
        }

        FloatingButtonPreferences.setEnabled(
                prefs,
                key,
                enabled,
                Settings.canDrawOverlays(this)
        );
        syncFloatingButtonService(
                FloatingButtonPreferences.isAnyEnabled(prefs, false)
        );
    }

    private void syncFloatingButtonService(boolean enabled) {
        Intent serviceIntent = new Intent(this, VoxoraFloatingService.class);
        if (enabled && Settings.canDrawOverlays(this)) {
            startService(serviceIntent);
        } else {
            stopService(serviceIntent);
        }
    }

    private boolean isNotificationServiceEnabled() {
        String pkgName = getPackageName();
        final String flat = Settings.Secure.getString(
                getContentResolver(),
                "enabled_notification_listeners"
        );

        if (!TextUtils.isEmpty(flat)) {
            String[] names = flat.split(":");
            for (String name : names) {
                ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null && TextUtils.equals(pkgName, cn.getPackageName())) {
                    return true;
                }
            }
        }
        return false;
    }
}