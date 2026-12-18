package com.example.voxora;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.speech.tts.TextToSpeech;

import androidx.core.content.ContextCompat;

public class ContactCallHelper {

    public static void callByName(Context context, String name, TextToSpeech tts) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            speak(context, tts, "Allow contact access to find this person");
            return;
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED) {
            speak(context, tts, "Allow phone access to make this call");
            return;
        }

        String number = null;
        try (Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                new String[]{"%" + name + "%"},
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                number = cursor.getString(
                        cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                );
            }
        }

        if (number == null || number.trim().isEmpty()) {
            speak(context, tts, "இந்த தொடர்பு கிடைக்கவில்லை");
            return;
        }

        speak(context, tts, name + " க்கு அழைக்கிறேன்");
        Intent intent = new Intent(Intent.ACTION_CALL);
        intent.setData(Uri.parse("tel:" + Uri.encode(number)));
        if (!(context instanceof android.app.Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            context.startActivity(intent);
        } catch (SecurityException e) {
            speak(context, tts, "Allow phone access to make this call");
        } catch (android.content.ActivityNotFoundException e) {
            speak(context, tts, "Unable to place this call");
        }
    }

    private static void speak(Context context, TextToSpeech tts, String message) {
        if (tts != null) {
            SelectedLanguageSpeech.speak(context, tts, message, "VOXORA_CONTACT");
        }
    }
}
