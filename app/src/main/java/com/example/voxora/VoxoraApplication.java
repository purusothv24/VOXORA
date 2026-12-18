package com.example.voxora;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

public class VoxoraApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        boolean darkMode = getSharedPreferences("voxora_settings", MODE_PRIVATE)
                .getBoolean("dark_mode", false);
        LauncherIconManager.setDarkMode(this, darkMode);
        AppCompatDelegate.setDefaultNightMode(
                darkMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );
    }
}
