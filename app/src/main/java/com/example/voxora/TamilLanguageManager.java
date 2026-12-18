package com.example.voxora;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.util.Log;

import com.google.mlkit.nl.translate.TranslateLanguage;

import java.util.Locale;
import java.util.Set;

public class TamilLanguageManager {

    private static final String TAG = "VoxoraLanguage";
    public static final String PREF_NAME = "settings";
    public static final String KEY_LANG = "lang";

    public static boolean applyTTSLanguage(Context context, TextToSpeech tts) {
        if (tts == null) {
            return false;
        }

        int result = tts.setLanguage(getLocale(getLanguage(context)));
        if (result < TextToSpeech.LANG_AVAILABLE) {
            Log.e(TAG, "Selected TTS language is unavailable: " + getLanguage(context));
            return false;
        }

        applyCharacterVoice(context, tts);
        return true;
    }

    public static void applyCharacterVoice(Context context, TextToSpeech tts) {
        applyCharacterVoice(context, tts, getLocale(getLanguage(context)));
    }

    public static void applyCharacterVoice(
            Context context,
            TextToSpeech tts,
            Locale locale
    ) {
        if (tts == null) {
            return;
        }

        boolean male = "male".equals(
                context.getSharedPreferences("voxora_settings", Context.MODE_PRIVATE)
                        .getString("voice_character", "male")
        );
        tts.setPitch(male ? 0.65f : 1.35f);
        tts.setSpeechRate(1.0f);

        Set<Voice> voices = tts.getVoices();
        if (voices == null || voices.isEmpty()) {
            return;
        }

        if (locale == null) {
            locale = getLocale(getLanguage(context));
        }
        Locale voiceLocale = locale;
        String language = voiceLocale.getLanguage();
        Voice fallback = null;
        for (Voice voice : voices) {
            if (voice == null || voice.getLocale() == null
                    || !voice.getLocale().getLanguage().equalsIgnoreCase(language)) {
                continue;
            }
            if (fallback == null) {
                fallback = voice;
            }
            if (matchesCharacterVoice(voice, male)) {
                if (tts.setVoice(voice) == TextToSpeech.SUCCESS) {
                    return;
                }
            }
        }
        if (fallback != null) {
            tts.setVoice(fallback);
        }
    }

    private static boolean matchesCharacterVoice(Voice voice, boolean male) {
        String name = voice.getName() == null ? "" : voice.getName().toLowerCase(Locale.ROOT);
        StringBuilder features = new StringBuilder();
        if (voice.getFeatures() != null) {
            for (String feature : voice.getFeatures()) {
                if (feature != null) {
                    features.append(' ').append(feature.toLowerCase(Locale.ROOT));
                }
            }
        }
        String identity = name + " " + features;
        if (male) {
            return identity.contains("male")
                    || hasSeparatedToken(identity, "man")
                    || hasSeparatedToken(identity, "m");
        }
        return identity.contains("female")
                || hasSeparatedToken(identity, "woman")
                || hasSeparatedToken(identity, "f");
    }

    private static boolean hasSeparatedToken(String identity, String token) {
        String normalized = identity.replace('_', ' ')
                .replace('-', ' ')
                .replace('.', ' ')
                .replace('#', ' ');
        for (String part : normalized.split("\\s+")) {
            if (token.equals(part)) {
                return true;
            }
        }
        return false;
    }

    public static Locale getLocale(String lang) {
        switch (lang) {
            case "ta":
                return new Locale("ta", "IN");
            case "hi":
                return new Locale("hi", "IN");
            case "ja":
                return Locale.JAPAN;
            case "en":
            default:
                return Locale.ENGLISH;
        }
    }

    public static String getSpeechLanguageTag(Context context) {
        switch (getLanguage(context)) {
            case "ta":
                return "ta-IN";
            case "hi":
                return "hi-IN";
            case "ja":
                return "ja-JP";
            case "en":
            default:
                return "en-IN";
        }
    }

    public static void setLanguage(Context context, String lang) {
        SharedPreferences prefs =
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_LANG, lang).apply();
    }

    public static String getLanguage(Context context) {
        SharedPreferences prefs =
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_LANG, "en");
    }

    public static String getTranslateLanguageCode(Context context) {
        String lang = getLanguage(context);

        switch (lang) {
            case "ta":
                return TranslateLanguage.TAMIL;
            case "hi":
                return TranslateLanguage.HINDI;
            case "ja":
                return TranslateLanguage.JAPANESE;
            case "en":
            default:
                return TranslateLanguage.ENGLISH;
        }
    }

    public static String appOpened(Context context, String appName) {
        return appOpened(getLanguage(context), appName);
    }

    static String appOpened(String language, String appName) {
        switch (language) {
            case "ta":
                return appName + " திறக்கப்படுகிறது";
            case "hi":
                return appName + " खुल रहा है";
            case "ja":
                return appName + " を開いています";
            case "en":
            default:
                return appName + " is opening";
        }
    }

    public static String appClosed(Context context, String appName) {
        return appClosed(getLanguage(context), appName);
    }

    static String appClosed(String language, String appName) {
        switch (language) {
            case "ta":
                return appName + " மூடப்படுகிறது";
            case "hi":
                return appName + " बंद हो रहा है";
            case "ja":
                return appName + " を閉じています";
            default:
                return appName + " is closing";
        }
    }

    public static String openingCamera(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "கேமராவை திறக்கிறது";
            case "hi": return "कैमरा खुल रहा है";
            case "ja": return "カメラを開いています";
            default: return "Opening camera";
        }
    }

    public static String openingSettings(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "அமைப்புகளை திறக்கிறது";
            case "hi": return "सेटिंग्स खुल रही हैं";
            case "ja": return "設定を開いています";
            default: return "Opening settings";
        }
    }

    public static String openingAccessibility(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "அணுகல்தன்மை அமைப்புகளை திறக்கிறது";
            case "hi": return "एक्सेसिबिलिटी सेटिंग्स खुल रही हैं";
            case "ja": return "ユーザー補助の設定を開いています";
            default: return "Opening accessibility settings";
        }
    }

    public static String unknownCommand(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "மன்னிக்கவும், எனக்கு புரியவில்லை";
            case "hi": return "क्षमा करें, मैं समझ नहीं पाया";
            case "ja": return "すみません、理解できませんでした";
            default: return "Sorry, I did not understand";
        }
    }

    public static String appRunningMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "Voxora இயங்குகிறது. அணுகல்தன்மை அனுமதியை இயக்கவும்.";
            case "hi": return "Voxora चल रहा है। कृपया एक्सेसिबिलिटी अनुमति चालू करें।";
            case "ja": return "Voxora は動作中です。ユーザー補助の許可を有効にしてください。";
            default: return "Voxora is running. Please enable accessibility permission.";
        }
    }

    public static String listeningMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "கேட்கிறேன்";
            case "hi": return "सुन रहा हूँ";
            case "ja": return "聞いています";
            default: return "Listening";
        }
    }

    public static String noReadableTextMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "இந்தத் திரையில் படிக்கக்கூடிய உரை இல்லை";
            case "hi": return "इस स्क्रीन पर पढ़ने योग्य कोई पाठ नहीं है";
            case "ja": return "この画面には読み取れる文字がありません";
            default: return "There is no readable text on this screen";
        }
    }

    public static String readingScreenMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "இந்தத் திரையைப் படிக்கிறேன்";
            case "hi": return "इस स्क्रीन को पढ़ रहा हूँ";
            case "ja": return "この画面を読み上げています";
            default: return "Reading this screen";
        }
    }

    public static String screenWritePrompt(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "எழுத வேண்டியதைச் சொல்லுங்கள்";
            case "hi": return "जो लिखना है, वह बोलें";
            case "ja": return "入力したい言葉を話してください";
            default: return "Speak what you want to write";
        }
    }

    public static String screenWriteCancelLabel(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "ரத்து செய்";
            case "hi": return "रद्द करें";
            case "ja": return "キャンセル";
            default: return "Cancel";
        }
    }

    public static String screenReadButtonDescription(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "திரை வாசிப்பு. திரையைச் சத்தமாகப் படிக்கத் தட்டவும்; நகர்த்த இழுக்கவும்";
            case "hi": return "स्क्रीन पढ़ें। स्क्रीन को पढ़ने के लिए टैप करें, या हटाने के लिए खींचें";
            case "ja": return "画面読み上げ。タップすると画面を読み、ドラッグすると移動します";
            default: return "Screen read. Tap to read this screen aloud, or drag to move";
        }
    }

    public static String screenReadSettingDescription(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "பிற செயலிகளில் திரை வாசிப்பு பொத்தானைக் காட்டு";
            case "hi": return "दूसरे ऐप्स पर स्क्रीन पढ़ने का बटन दिखाएँ";
            case "ja": return "他のアプリの上に画面読み上げボタンを表示します";
            default: return "Show the screen read button over other apps";
        }
    }

    public static String screenWriteSettingDescription(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "பிற செயலிகளில் திரை எழுதும் பொத்தானைக் காட்டு";
            case "hi": return "दूसरे ऐप्स पर बोलकर लिखने का बटन दिखाएँ";
            case "ja": return "他のアプリの上に画面入力ボタンを表示します";
            default: return "Show the screen write button over other apps";
        }
    }

    public static String screenWriteButtonDescription(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "திரை எழுதுதல். எழுதும் பெட்டியில் பேசித் தட்டச்சு செய்யத் தட்டவும்; நகர்த்த இழுக்கவும்";
            case "hi": return "स्क्रीन पर लिखें। बोलकर टेक्स्ट लिखने के लिए टैप करें, या हटाने के लिए खींचें";
            case "ja": return "画面入力。話して入力するにはタップ、移動するにはドラッグします";
            default: return "Screen write. Tap to speak and write in the text box, or drag to move";
        }
    }

    public static String screenWriteListeningMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "கேட்கிறேன். இப்போது பேசுங்கள்";
            case "hi": return "सुन रहा हूँ। अब बोलें";
            case "ja": return "聞いています。話してください";
            default: return "Listening. Speak now";
        }
    }

    public static String screenWriteNoFocusedFieldMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "முதலில் எழுதும் இடத்தைத் தட்டவும்; பிறகு மீண்டும் முயற்சிக்கவும்";
            case "hi": return "पहले लिखने की जगह पर टैप करें, फिर दोबारा कोशिश करें";
            case "ja": return "先に入力欄をタップしてから、もう一度お試しください";
            default: return "Tap where you want to write first, then try again";
        }
    }

    public static String screenWriteInsertedMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "உரை சேர்க்கப்பட்டது";
            case "hi": return "टेक्स्ट जोड़ दिया गया";
            case "ja": return "テキストを入力しました";
            default: return "Text added";
        }
    }

    public static String screenWriteFailedMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "உரையைச் சேர்க்க முடியவில்லை. எழுதும் இடத்தைத் தட்டி மீண்டும் முயற்சிக்கவும்";
            case "hi": return "टेक्स्ट नहीं जोड़ सके। लिखने की जगह पर टैप करके फिर कोशिश करें";
            case "ja": return "テキストを入力できませんでした。入力欄をタップして再試行してください";
            default: return "Couldn't add the words. Tap the text box and try again";
        }
    }

    public static String screenWriteNoSpeechMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "குரல் கேட்கவில்லை. மீண்டும் முயற்சிக்கவும்";
            case "hi": return "आवाज़ सुनाई नहीं दी। फिर कोशिश करें";
            case "ja": return "音声を認識できませんでした。もう一度お試しください";
            default: return "I didn't hear any words. Please try again";
        }
    }

    public static String screenWriteUnavailableMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "குரல் உள்ளீடு இந்தச் சாதனத்தில் கிடைக்கவில்லை";
            case "hi": return "इस डिवाइस पर आवाज़ से लिखने की सुविधा उपलब्ध नहीं है";
            case "ja": return "この端末では音声入力を利用できません";
            default: return "Voice input is not available on this device";
        }
    }

    public static String screenWriteMicrophonePermissionMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "குரல் மூலம் எழுத, மைக்ரோஃபோன் அனுமதியை இயக்கவும்";
            case "hi": return "बोलकर लिखने के लिए माइक्रोफ़ोन की अनुमति दें";
            case "ja": return "音声入力にはマイクの使用を許可してください";
            default: return "Allow microphone access to write by voice";
        }
    }

    public static String speechUnavailableMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "இந்த மொழிக்கான குரல் நிறுவப்படவில்லை. உரை-க்கு-பேச்சு அமைப்புகளில் நிறுவவும்.";
            case "hi": return "इस भाषा की आवाज़ इंस्टॉल नहीं है। टेक्स्ट-टू-स्पीच सेटिंग्स में इसे इंस्टॉल करें।";
            case "ja": return "この言語の音声がインストールされていません。テキスト読み上げ設定でインストールしてください。";
            default: return "The selected language voice is not installed. Install it in text-to-speech settings.";
        }
    }

    public static String screenReadFailedMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "இந்தத் திரையைப் படிக்க முடியவில்லை";
            case "hi": return "इस स्क्रीन को पढ़ा नहीं जा सका";
            case "ja": return "この画面を読み取れませんでした";
            default: return "Could not read this screen";
        }
    }

    public static String screenshotCapabilityMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta":
                return "படங்களையும் உரைகளையும் படிக்க, Voxora திரை வாசிப்பை அணைத்து மீண்டும் இயக்கவும்";
            case "hi":
                return "चित्र और स्क्रीन पढ़ने के लिए Voxora स्क्रीन रीडर को बंद करके फिर चालू करें";
            case "ja":
                return "画像や画面を読むには、Voxoraのスクリーンリーダーを一度オフにして再度オンにしてください";
            default:
                return "To read image text, turn Voxora screen reader off and on in Accessibility settings.";
        }
    }

    public static String translationUnavailableMessage(Context context) {
        switch (getLanguage(context)) {
            case "ta": return "இந்த உரையைத் தேர்ந்தெடுத்த மொழியில் மொழிபெயர்க்க முடியவில்லை";
            case "hi": return "इस पाठ का चुनी हुई भाषा में अनुवाद नहीं हो सका";
            case "ja": return "選択した言語に翻訳できませんでした";
            default: return "This text couldn't be translated into the selected language";
        }
    }
}