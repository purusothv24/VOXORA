package com.example.voxora;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

public final class LauncherIconManager {

    private LauncherIconManager() {
    }

    public static void setDarkMode(Context context, boolean darkMode) {
        PackageManager packageManager = context.getPackageManager();
        String packageName = context.getPackageName();
        ComponentName lightAlias = new ComponentName(packageName, packageName + ".LauncherLight");
        ComponentName darkAlias = new ComponentName(packageName, packageName + ".LauncherDark");
        ComponentName enabledAlias = darkMode ? darkAlias : lightAlias;
        ComponentName disabledAlias = darkMode ? lightAlias : darkAlias;

        packageManager.setComponentEnabledSetting(
                enabledAlias,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
        );
        packageManager.setComponentEnabledSetting(
                disabledAlias,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
        );
    }
}
