package com.example.voxora;

import android.app.Notification;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import androidx.annotation.NonNull;

import java.util.Locale;

public class VoxoraNotificationListener extends NotificationListenerService {

    private static final String TAG = "VoxoraNotif";
    private TextToSpeech tts;
    private boolean ttsReady = false;

    @Override
    public void onCreate() {
        super.onCreate();

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = TamilLanguageManager.applyTTSLanguage(this, tts);
                Log.d(TAG, "TTS ready");
            } else {
                ttsReady = false;
                Log.e(TAG, "TTS init failed");
            }
        });
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        Log.d(TAG, "Notification listener connected");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null || sbn.getNotification() == null) {
                return;
            }

            SharedPreferences prefs = getSharedPreferences("voxora_settings", MODE_PRIVATE);
            boolean notificationEnabled = prefs.getBoolean("notification_reader", false);
            boolean textToSpeechEnabled = prefs.getBoolean("text_to_speech", true);

            if (!notificationEnabled || !textToSpeechEnabled) {
                Log.d(TAG, "Notification reader OFF or TTS OFF");
                return;
            }

            if (!ttsReady || tts == null) {
                Log.d(TAG, "TTS not ready");
                return;
            }

            String packageName = sbn.getPackageName();
            if (packageName != null && packageName.equals(getPackageName())) {
                return;
            }

            Notification notification = sbn.getNotification();
            Bundle extras = notification.extras;
            if (extras == null) {
                Log.d(TAG, "Extras null");
                return;
            }

            String title = getSafeText(extras.getCharSequence(Notification.EXTRA_TITLE));
            String text = getSafeText(extras.getCharSequence(Notification.EXTRA_TEXT));
            String bigText = getSafeText(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
            String subText = getSafeText(extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
            String conversationTitle = getSafeText(extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
            String messagesText = extractMessagesText(extras);

            String finalMessage = buildMessage(title, text, bigText, subText, conversationTitle, messagesText);

            if (finalMessage.isEmpty()) {
                Log.d(TAG, "No readable notification text from " + packageName);
                return;
            }

            ttsReady = TamilLanguageManager.applyTTSLanguage(this, tts);
            if (!ttsReady) {
                Log.e(TAG, "Selected speech language is unavailable");
                return;
            }
            if (shouldIgnoreNotification(packageName, finalMessage)) {
                Log.d(TAG, "Ignored OTP/Spam notification from " + packageName);
                return;
            }

            SelectedLanguageSpeech.speak(
                    this,
                    tts,
                    finalMessage,
                    "VOXORA_NOTIFICATION_" + sbn.getKey()
            );

            Log.d(TAG, "Reading notification from " + packageName
                    + " (" + finalMessage.length() + " characters)");

        } catch (Exception e) {
            Log.e(TAG, "Notification read failed", e);
        }
    }

    private String getSafeText(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }

    private String extractMessagesText(Bundle extras) {
        try {
            Parcelable[] parcelables = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (parcelables == null || parcelables.length == 0) {
                return "";
            }

            StringBuilder builder = new StringBuilder();

            for (Parcelable p : parcelables) {
                if (p instanceof Bundle) {
                    Bundle messageBundle = (Bundle) p;
                    CharSequence textCs = messageBundle.getCharSequence("text");

                    if (textCs != null) {
                        String line = textCs.toString().trim();
                        if (!line.isEmpty()) {
                            if (builder.length() > 0) {
                                builder.append(". ");
                            }
                            builder.append(line);
                        }
                    }
                }
            }

            return builder.toString().trim();
        } catch (Exception e) {
            Log.e(TAG, "Failed to extract messaging style text", e);
            return "";
        }
    }

    private String buildMessage(String title,
                                String text,
                                String bigText,
                                String subText,
                                String conversationTitle,
                                String messagesText) {

        String body = !messagesText.isEmpty() ? messagesText
                : !bigText.isEmpty() ? bigText
                : !text.isEmpty() ? text
                : "";

        StringBuilder builder = new StringBuilder();

        if (!conversationTitle.isEmpty()) {
            builder.append(conversationTitle);
        } else if (!title.isEmpty()) {
            builder.append(title);
        }

        if (!body.isEmpty()) {
            if (builder.length() > 0) builder.append(". ");
            builder.append(body);
        }

        if (!subText.isEmpty() && !subText.equals(body)) {
            if (builder.length() > 0) builder.append(". ");
            builder.append(subText);
        }

        return builder.toString().trim();
    }

    private boolean shouldIgnoreNotification(String packageName, String message) {
        if (message == null) return true;

        String text = message.toLowerCase(Locale.ROOT).trim();

        // OTP / verification keywords
        if (text.contains("otp")
                || text.contains("one time password")
                || text.contains("one-time password")
                || text.contains("verification code")
                || text.contains("security code")
                || text.contains("login code")
                || text.contains("passcode")
                || text.contains("authentication code")) {
            return true;
        }

        // common spam / promo keywords
        if (text.contains("offer")
                || text.contains("limited time")
                || text.contains("discount")
                || text.contains("% off")
                || text.contains("cashback")
                || text.contains("sale")
                || text.contains("buy now")
                || text.contains("promo")
                || text.contains("promotion")
                || text.contains("deal")
                || text.contains("free delivery")
                || text.contains("shop now")
                || text.contains("win")
                || text.contains("prize")) {
            return true;
        }

        // Optional: ignore some promotional app packages
        if (packageName != null) {
            String pkg = packageName.toLowerCase();
            if (pkg.contains("truecaller")
                    || pkg.contains("miui.yellowpage")) {
                return true;
            }
        }

        return false;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }
}