package com.example.voxora;

import android.content.Context;
import android.content.SharedPreferences;

final class FloatingButtonPreferences {

    static final String PREFERENCES = "voxora_settings";
    static final String LEGACY_KEY = "floating_button_enabled";
    static final String SCREEN_READ_KEY = "screen_read_button_enabled";
    static final String SCREEN_WRITE_KEY = "screen_write_button_enabled";

    private FloatingButtonPreferences() {
    }

    static void migrate(SharedPreferences preferences, boolean legacyDefault) {
        boolean legacyEnabled = preferences.getBoolean(LEGACY_KEY, legacyDefault);
        boolean readEnabled = preferences.getBoolean(SCREEN_READ_KEY, legacyEnabled);
        boolean writeEnabled = preferences.getBoolean(SCREEN_WRITE_KEY, false);
        preferences.edit()
                .putBoolean(SCREEN_READ_KEY, readEnabled)
                .putBoolean(SCREEN_WRITE_KEY, writeEnabled)
                .putBoolean(LEGACY_KEY, readEnabled || writeEnabled)
                .apply();
    }

    static boolean isAnyEnabled(SharedPreferences preferences, boolean legacyDefault) {
        boolean legacyEnabled = preferences.getBoolean(LEGACY_KEY, legacyDefault);
        return preferences.getBoolean(SCREEN_READ_KEY, legacyEnabled)
                || preferences.getBoolean(SCREEN_WRITE_KEY, false);
    }

    static void setEnabled(
            SharedPreferences preferences,
            String key,
            boolean enabled,
            boolean legacyDefault
    ) {
        boolean readEnabled = SCREEN_READ_KEY.equals(key)
                ? enabled
                : preferences.getBoolean(
                SCREEN_READ_KEY,
                preferences.getBoolean(LEGACY_KEY, legacyDefault)
        );
        boolean writeEnabled = SCREEN_WRITE_KEY.equals(key)
                ? enabled
                : preferences.getBoolean(SCREEN_WRITE_KEY, false);
        preferences.edit()
                .putBoolean(key, enabled)
                .putBoolean(LEGACY_KEY, readEnabled || writeEnabled)
                .apply();
    }

    static boolean isAnyEnabled(Context context, boolean legacyDefault) {
        return isAnyEnabled(
                context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE),
                legacyDefault
        );
    }
}
