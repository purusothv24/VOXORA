package com.example.voxora;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.Locale;

public class VoiceActionHandler {

    private final Context context;
    private final TextToSpeech tts;
    private String torchCameraId = null;
    private String normalizeBilingual(String input) {
        if (input == null) return "";

        String text = input.toLowerCase(Locale.getDefault()).trim();

        text = text.replaceAll("[^\\p{L}\\p{M}\\p{N}\\s]", " ");
        text = text.replaceAll("\\s+", " ").trim();

        // Tamil-English CALL phrases FIRST
        text = text.replace("ku call pannu", "call");
        text = text.replace("ku phone pannu", "call");
        text = text.replace("call pannu", "call");
        text = text.replace("phone pannu", "call");
        text = text.replace("dial pannu", "dial");
        text = text.replace("call pan", "call");
        text = text.replace("phone pan", "call");
        text = text.replace("call panel", "call");
        text = text.replace("phone panel", "call");
        text = text.replace("call pannunga", "call");
        text = text.replace("phone pannunga", "call");

        // Tamil-English OPEN phrases
        text = text.replace("open pannu", "open");
        text = text.replace("open pan", "open");
        text = text.replace("open panel", "open");
        text = text.replace("open pano", "open");
        text = text.replace("thira", "open");
        text = text.replace("thir", "open");
        text = text.replace("thirakku", "open");
        text = text.replace("thora", "open");

        // App name fixes
        text = text.replace("you tube", "youtube");
        text = text.replace("whats app", "whatsapp");
        text = text.replace("what's app", "whatsapp");
        text = text.replace("whats up", "whatsapp");

        // Tamil script fixes
        text = text.replace("கேமரா", "camera");
        text = text.replace("யூடியூப்", "youtube");
        text = text.replace("வாட்ஸ்அப்", "whatsapp");
        text = text.replace("குரோம்", "chrome");
        text = text.replace("செட்டிங்ஸ்", "settings");

        return text.trim();
    }

    public interface CommandResultCallback {
        void onHandled();
        void onNeedsTranslation();
    }
    private String extractContactName(String text) {

        text = normalizeBilingual(text);

        text = text.replace("call", "");
        text = text.replace("phone", "");
        text = text.replace("dial", "");
        text = text.replace("ku", "");

        return text.trim();
    }
    public VoiceActionHandler(Context context, TextToSpeech tts) {
        this.context = context;
        this.tts = tts;
    }

    public void handleCommand(String command, CommandResultCallback callback) {
        if (command == null || command.trim().isEmpty()) {
            searchOnGoogle("google");
            callback.onHandled();
            return;
        }

        String text = normalizeBilingual(command);
        if (isReplyCommand(text)) {
            sendReplyToLastNotification(text);
            callback.onHandled();
            return;
        }
        if (text.contains("call") || text.contains("dial") || text.contains("phone")) {
            String name = extractCallName(text);
            if (!name.isEmpty()) {
                if (isPhoneNumber(name)) {
                    callPhoneNumber(name);
                } else {
                    ContactCallHelper.callByName(context, name, tts);
                }
                callback.onHandled();
            } else {
                callback.onNeedsTranslation();
            }
            return;
        }

        if (text.equals("help") || text.contains("open help") || text.contains("show help")) {
            openHelp();
            callback.onHandled();
            return;
        }

        if (text.equals("translator") || text.contains("open translator") || text.contains("translate")) {
            openTranslator();
            callback.onHandled();
            return;
        }

        if (text.contains("voxora settings") || text.contains("open settings in voxora")) {
            openVoxoraSettings();
            callback.onHandled();
            return;
        }

        if (text.contains("developer options") || text.contains("developer settings")) {
            openDeveloperOptions();
            callback.onHandled();
            return;
        }
        if (text.equals("camera")
                || text.contains("open camera")
                || text.contains("camera open")
                || (text.contains("camera") && text.contains("open"))
                || text.contains("take photo")
                || text.contains("photo")) {
            openCamera();
            callback.onHandled();
            return;
        }

        if (text.contains("turn on flashlight")
                || text.contains("flashlight on")
                || text.contains("torch on")
                || text.contains("turn on torch")
                || text.contains("light on")) {
            setFlashlight(true);
            callback.onHandled();
            return;
        }

        if (text.contains("turn off flashlight")
                || text.contains("flashlight off")
                || text.contains("torch off")
                || text.contains("turn off torch")
                || text.contains("light off")) {
            setFlashlight(false);
            callback.onHandled();
            return;
        }



        if (text.equals("settings")
                || text.contains("open settings")
                || text.contains("settings open")
                || (text.contains("settings") && text.contains("open"))) {
            openSettings();
            callback.onHandled();
            return;
        }

        if (text.equals("wifi") || text.contains("open wifi") || text.contains("wifi settings")) {
            openWifiSettings();
            callback.onHandled();
            return;
        }

        if (text.equals("bluetooth") || text.contains("open bluetooth") || text.contains("bluetooth settings")) {
            openBluetoothSettings();
            callback.onHandled();
            return;
        }

        if (text.contains("mobile data")
                || text.contains("internet")
                || text.contains("data")
                || text.contains("network settings")) {
            openMobileDataSettings();
            callback.onHandled();
            return;
        }

        if (text.contains("message") || text.contains("sms")) {
            openMessages();
            callback.onHandled();
            return;
        }

        if (text.contains("calculator")) {
            openCalculator();
            callback.onHandled();
            return;
        }

        if (text.contains("browser") || text.contains("chrome")) {
            openBrowser();
            callback.onHandled();
            return;
        }

        if (text.contains("accessibility")) {
            openAccessibilitySettings();
            callback.onHandled();
            return;
        }

        if (text.contains("open")){
            String appName = extractBilingualAppName(text);
            if (!appName.isEmpty()) {
                boolean opened = openAnyApp(appName);
                if (opened) {
                    callback.onHandled();
                } else {
                    callback.onNeedsTranslation();
                }
                return;
            }
        }
        callback.onNeedsTranslation();
    }
    private String extractBilingualAppName(String text) {
        String cleaned = normalizeBilingual(text);

        cleaned = cleaned.replace("open", "").trim();

        if (cleaned.contains("camera")) return "camera";
        if (cleaned.contains("youtube")) return "youtube";
        if (cleaned.contains("whatsapp")) return "whatsapp";
        if (cleaned.contains("chrome")) return "chrome";
        if (cleaned.contains("settings")) return "settings";
        if (cleaned.contains("calculator")) return "calculator";
        if (cleaned.contains("translator")) return "translator";

        return cleaned.trim();
    }
    public void handleTranslatedCommandOrSearch(String translatedText) {
        if (translatedText == null || translatedText.trim().isEmpty()) {
            searchOnGoogle("google");
            return;
        }

        String text = normalizeBilingual(translatedText);
        if (isReplyCommand(text)) {
            sendReplyToLastNotification(text);
            return;
        }
        if (text.contains("call") || text.contains("dial") || text.contains("phone")) {
            String name = extractCallName(text);
            if (!name.isEmpty()) {
                if (isPhoneNumber(name)) {
                    callPhoneNumber(name);
                } else {
                    ContactCallHelper.callByName(context, name, tts);
                }
                return;
            }
        }



        if (text.equals("help") || text.contains("open help") || text.contains("show help")) {
            openHelp();
            return;
        }

        if (text.equals("translator") || text.contains("open translator") || text.contains("translate")) {
            openTranslator();
            return;
        }

        if (text.contains("voxora settings") || text.contains("open settings in voxora")) {
            openVoxoraSettings();
            return;
        }

        if (text.contains("developer options") || text.contains("developer settings")) {
            openDeveloperOptions();
            return;
        }

        if (text.equals("camera") || text.contains("open camera") || text.contains("take photo") || text.contains("photo")) {
            openCamera();
            return;
        }

        if (text.contains("turn on flashlight")
                || text.contains("flashlight on")
                || text.contains("torch on")
                || text.contains("turn on torch")
                || text.contains("light on")) {
            setFlashlight(true);
            return;
        }

        if (text.contains("turn off flashlight")
                || text.contains("flashlight off")
                || text.contains("torch off")
                || text.contains("turn off torch")
                || text.contains("light off")) {
            setFlashlight(false);
            return;
        }


        if (text.equals("settings") || text.contains("open settings")) {
            openSettings();
            return;
        }

        if (text.equals("wifi") || text.contains("open wifi") || text.contains("wifi settings")) {
            openWifiSettings();
            return;
        }

        if (text.equals("bluetooth") || text.contains("open bluetooth") || text.contains("bluetooth settings")) {
            openBluetoothSettings();
            return;
        }

        if (text.contains("mobile data")
                || text.contains("internet")
                || text.contains("data")
                || text.contains("network settings")) {
            openMobileDataSettings();
            return;
        }

        if (text.contains("message") || text.contains("sms")) {
            openMessages();
            return;
        }

        if (text.contains("calculator")) {
            openCalculator();
            return;
        }

        if (text.contains("browser") || text.contains("chrome")) {
            openBrowser();
            return;
        }

        if (text.contains("accessibility")) {
            openAccessibilitySettings();
            return;
        }

        if (startsWithAny(text, "open ", "launch ", "start ")) {
            String appName = extractAppName(text);
            if (!appName.isEmpty() && openAnyApp(appName)) {
                return;
            }
        }

        searchOnGoogle(translatedText);
    }

    private String normalize(String text) {
        if (text == null) return "";

        String t = text.toLowerCase(Locale.getDefault())
                .trim()
                .replaceAll("[^\\p{L}\\p{M}\\p{N}\\s]", " ")
                .replaceAll("\\s+", " ");

        // Tamil-English call phrases
        t = t.replace("call pannu", "call");
        t = t.replace("phone pannu", "call");
        t = t.replace("dial pannu", "dial");
        t = t.replace("ku call pannu", "call");
        t = t.replace("ku phone pannu", "call");
        t = t.replace("call pan", "call");
        t = t.replace("phone pan", "call");
        t = t.replace("call pannu", "call");
        t = t.replace("phone pannu", "call");
        t = t.replace("call pannu", "call");
        t = t.replace("phone pannu", "call");
        t = t.replace("dial pannu", "dial");
        t = t.replace("ku call pannu", "call");
        t = t.replace("ku phone pannu", "call");
        t = t.replace("call pan", "call");
        t = t.replace("phone pan", "call");

        return t.trim();
    }

    private boolean startsWithAny(String text, String... prefixes) {
        for (String prefix : prefixes) {
            if (text.startsWith(prefix)) return true;
        }
        return false;
    }



    private String extractAppName(String text) {
        if (text.startsWith("open ")) return text.substring(5).trim();
        if (text.startsWith("launch ")) return text.substring(7).trim();
        if (text.startsWith("start ")) return text.substring(6).trim();
        return "";
    }

    private boolean openAnyApp(String appName) {
        if (appName.equals("help")) {
            openHelp();
            return true;
        }

        if (appName.equals("translator")) {
            openTranslator();
            return true;
        }

        if (appName.equals("developer options") || appName.equals("developer settings")) {
            openDeveloperOptions();
            return true;
        }

        if (appName.equals("settings")) {
            openSettings();
            return true;
        }

        if (tryPackages(appName, "whatsapp", "com.whatsapp", "com.whatsapp.w4b")) return true;
        if (tryPackages(appName, "youtube", "com.google.android.youtube")) return true;
        if (tryPackages(appName, "chrome", "com.android.chrome")) return true;
        if (tryPackages(appName, "gmail", "com.google.android.gm")) return true;
        if (tryPackages(appName, "instagram", "com.instagram.android")) return true;
        if (tryPackages(appName, "maps", "com.google.android.apps.maps")) return true;

        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> apps = context.getPackageManager().queryIntentActivities(mainIntent, 0);
        String target = normalize(appName);

        for (ResolveInfo app : apps) {
            String label = app.loadLabel(context.getPackageManager()).toString();
            String normalizedLabel = normalize(label);

            if (normalizedLabel.equals(target)
                    || normalizedLabel.contains(target)
                    || target.contains(normalizedLabel)) {

                Intent launchIntent = context.getPackageManager()
                        .getLaunchIntentForPackage(app.activityInfo.packageName);

                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(launchIntent);
                    speak("Opening " + label);
                    return true;
                }
            }
        }

        return false;
    }

    private boolean tryPackages(String spokenAppName, String expectedName, String... packages) {
        String normalized = normalize(spokenAppName);
        if (!normalized.contains(expectedName)) return false;

        for (String pkg : packages) {
            Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launchIntent);
                speak("Opening " + spokenAppName);
                return true;
            }
        }
        return false;
    }

    private void openCamera() {
        try {
            Intent intent = new Intent("android.media.action.IMAGE_CAPTURE");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening camera");
        } catch (Exception e) {
            toast("Camera not available");
        }
    }

    private void openSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening settings");
        } catch (Exception e) {
            toast("Unable to open settings");
        }
    }

    private void openWifiSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_WIFI_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening Wi Fi settings");
        } catch (Exception e) {
            toast("Unable to open Wi Fi settings");
        }
    }

    private void openBluetoothSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening bluetooth settings");
        } catch (Exception e) {
            toast("Unable to open bluetooth settings");
        }
    }

    private void openMobileDataSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_DATA_USAGE_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening mobile data settings");
        } catch (Exception e) {
            toast("Unable to open data settings");
        }
    }

    private void openMessages() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_APP_MESSAGING);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening messages");
        } catch (Exception e) {
            toast("Unable to open messages");
        }
    }

    private void openCalculator() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_APP_CALCULATOR);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening calculator");
        } catch (Exception e) {
            toast("Unable to open calculator");
        }
    }

    private void openBrowser() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening browser");
        } catch (Exception e) {
            toast("Unable to open browser");
        }
    }

    private void openAccessibilitySettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening accessibility settings");
        } catch (Exception e) {
            toast("Unable to open accessibility settings");
        }
    }

    private void openDeveloperOptions() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening developer options");
        } catch (Exception e) {
            toast("Unable to open developer options");
        }
    }
    private boolean isReplyCommand(String text) {
        if (text == null) return false;

        return text.startsWith("reply ")
                || text.startsWith("send reply ")
                || text.startsWith("answer ")
                || text.startsWith("message back ")
                || text.equals("reply")
                || text.equals("send reply")
                || text.equals("answer");
    }

    private String extractReplyText(String text) {
        if (text == null) return "";

        String cleaned = text.trim();

        if (cleaned.startsWith("send reply ")) {
            return cleaned.substring("send reply ".length()).trim();
        }

        if (cleaned.startsWith("message back ")) {
            return cleaned.substring("message back ".length()).trim();
        }

        if (cleaned.startsWith("reply ")) {
            return cleaned.substring("reply ".length()).trim();
        }

        if (cleaned.startsWith("answer ")) {
            return cleaned.substring("answer ".length()).trim();
        }

        return "";
    }

    private void sendReplyToLastNotification(String originalCommandText) {
        String replyText = extractReplyText(originalCommandText);

        if (replyText.isEmpty()) {
            speak("Tell me the reply message");
            return;
        }

        if (!NotificationReplyManager.hasReplyTarget()) {
            speak("No recent message to reply");
            return;
        }

        boolean sent = NotificationReplyManager.sendReply(context, replyText);

        if (sent) {
            speak("Reply sent");
        } else {
            speak("Failed to send reply");
        }
    }
    private void openHelp() {
        try {
            Intent intent = new Intent(context, HelpActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening help");
        } catch (Exception e) {
            toast("Unable to open help");
        }
    }

    private void openTranslator() {
        try {
            Intent intent = new Intent(context, TranslatorActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening translator");
        } catch (Exception e) {
            toast("Unable to open translator");
        }
    }

    private void openVoxoraSettings() {
        try {
            Intent intent = new Intent(context, SettingsActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Opening Voxora settings");
        } catch (Exception e) {
            toast("Unable to open Voxora settings");
        }
    }

    private void setFlashlight(boolean enabled) {
        try {
            CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);

            if (torchCameraId == null) {
                for (String id : cameraManager.getCameraIdList()) {
                    CameraCharacteristics chars = cameraManager.getCameraCharacteristics(id);
                    Boolean flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    Integer lensFacing = chars.get(CameraCharacteristics.LENS_FACING);

                    if (Boolean.TRUE.equals(flashAvailable)
                            && lensFacing != null
                            && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                        torchCameraId = id;
                        break;
                    }
                }
            }

            if (torchCameraId == null) {
                speak("Flashlight not available");
                return;
            }

            cameraManager.setTorchMode(torchCameraId, enabled);
            speak(enabled ? "Turning on flashlight" : "Turning off flashlight");
        } catch (Exception e) {
            speak("Unable to control flashlight");
        }
    }

    private void searchOnGoogle(String query) {
        try {
            String finalQuery = (query == null || query.trim().isEmpty()) ? "google" : query.trim();
            Intent intent = new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(finalQuery))
            );
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            speak("Searching on Google");
        } catch (Exception e) {
            toast("Unable to search on Google");
        }
    }


    private void speak(String text) {
        if (tts != null) {
            SelectedLanguageSpeech.speak(context, tts, text, "VOICE_ACTION");
        }
    }

    private boolean isPhoneNumber(String value) {
        return value.replaceAll("[\\s-]", "").matches("\\+?\\d{3,}");
    }

    private void callPhoneNumber(String value) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED) {
            speak("Allow phone access to make this call");
            return;
        }

        String number = value.replaceAll("[\\s-]", "");
        Intent intent = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)));
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            context.startActivity(intent);
        } catch (SecurityException e) {
            speak("Allow phone access to make this call");
        } catch (android.content.ActivityNotFoundException e) {
            toast("Unable to place this call");
        }
    }

    private void toast(String msg) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show();
    }
    private String extractCallName(String text) {
        String t = normalizeBilingual(text);

        t = t.replace("call", " ")
                .replace("dial", " ")
                .replace("phone", " ")
                .replace("open", " ")
                .replace("ku", " ")
                .replace("க்கு", " ")
                .replace("கு", " ")
                .replaceAll("\\s+", " ")
                .trim();

        return t;
    }
}