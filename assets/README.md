<p align="center">
  <img src="voxora-media/light.webp" width="144" alt="VOXORA logo">
</p>

<h1 align="center">VOXORA</h1>
<p align="center"><strong>Intelligence for Inclusion</strong><br>Multilingual voice assistance for Android</p>

<p align="center"><a href="#features">Features</a> · <a href="#screen-gallery">Screens</a> · <a href="#try-voxora">Setup</a> · <a href="#developer-guide">Developer guide</a></p>

> 🏆 **First place · ₹5,000 prize**  
> VOXORA won the Ideathon at Panimalar Engineering College, held in collaboration with Capgemini.

## Why VOXORA

Reading a message and replying to it can mean switching between a translator, a screen reader and a keyboard. VOXORA brings those steps together for people with limited literacy, people with visual impairments and anyone using a phone in an unfamiliar language.

**A message arrives in English.** A user who prefers Tamil can hear the message in Tamil, tap the reply field and dictate a response. VOXORA inserts the words at the cursor. The user decides when to send.

## Features

| What you want to do | How VOXORA helps |
| --- | --- |
| Open an app or call a contact | Tap **Talk to Voxora** and say “Open YouTube” or “Call Amma”. |
| Follow text as you listen | Hear selected text in your preferred language and follow the highlighted word. |
| Read across apps | Tap the movable **Screen read** button to hear accessible text on the current screen. |
| Write without typing | Tap **Screen write** to dictate into a focused text field. |
| Keep track of activity | Enable spoken notifications and announcements when apps open or close. |
| Read a sign or a page | Use **Read text aloud** to recognize printed words with the camera and listen to them. |
| Translate printed text | Choose a target language in **Translate text**, point the camera at the words and hear the translation. |

### Languages

**தமிழ் · Tamil**　 /　 **English**　 /　 **हिन्दी · Hindi**　 /　 **日本語 · Japanese**

Choose a preferred language in **Settings → Language**. VOXORA supports bilingual interaction across all six pairings of these four languages. Some devices may need to download voice or language data.

## Screen gallery

Select any screenshot to open it at full size.

<table>
<tr>
<td align="center" width="33%"><a href="voxora-media/welcome.webp"><img src="voxora-media/welcome.webp" width="220" alt="VOXORA loading screen"></a><br><strong>Welcome</strong></td>
<td align="center" width="33%"><a href="voxora-media/home.webp"><img src="voxora-media/home.webp" width="220" alt="Home with voice, translation and reading controls"></a><br><strong>Home</strong></td>
<td align="center" width="33%"><a href="voxora-media/voice.webp"><img src="voxora-media/voice.webp" width="220" alt="Voice assistant listening and showing recognized speech"></a><br><strong>Voice assistant</strong></td>
</tr>
<tr>
<td align="center" width="33%"><a href="voxora-media/reader.webp"><img src="voxora-media/reader.webp" width="220" alt="Camera preview and recognized words ready to read aloud"></a><br><strong>Camera reader</strong></td>
<td align="center" width="33%"><a href="voxora-media/translator.webp"><img src="voxora-media/translator.webp" width="220" alt="Camera translator processing English text with Tamil selected"></a><br><strong>Camera translator</strong></td>
<td align="center" width="33%"><a href="voxora-media/language.webp"><img src="voxora-media/language.webp" width="220" alt="Tamil, English, Hindi and Japanese options"></a><br><strong>Language selection</strong></td>
</tr>
<tr>
<td align="center" width="33%"><a href="voxora-media/settings.webp"><img src="voxora-media/settings.webp" width="220" alt="Screen reading, dictation and notification switches"></a><br><strong>Settings</strong></td>
<td align="center" width="33%"><a href="voxora-media/help-1.webp"><img src="voxora-media/help-1.webp" width="220" alt="Voice and camera instructions"></a><br><strong>Help · Getting started</strong></td>
<td align="center" width="33%"><a href="voxora-media/help-2.webp"><img src="voxora-media/help-2.webp" width="220" alt="Screen access, language and theme instructions"></a><br><strong>Help · Screen tools</strong></td>
</tr>
</table>

## Try VOXORA

1. Open **Settings → Language** and choose a language. Use **Voice** to select the speaking voice.
2. From Home, tap **Read text aloud**. Allow camera access and point the phone at a printed page.
3. Check the recognized words and tap **Listen to these words**.

<details>
<summary><strong>Set up the floating Screen read and Screen write buttons</strong></summary>

1. In VOXORA settings, enable either button or both.
2. In Android accessibility settings, select VOXORA and enable its service.
3. Allow **Display over other apps** when prompted. Drag the buttons to a convenient position.
4. Open a supported app. Tap **Screen read** to listen, or select a text field and tap **Screen write** to dictate.

</details>

### Permissions and privacy

Camera access enables printed text recognition. Microphone access enables voice commands and dictation. The accessibility service can access on-screen content, and notification access can expose message previews. Enable only the features you need. For a demonstration, use sample messages and avoid sensitive screens.

## Developer guide

**Android · Java · Kotlin · XML layouts · Gradle Kotlin DSL**

| Explore the code | Starting point |
| --- | --- |
| Screen reading and interaction | [Accessibility service](app/src/main/java/com/example/voxora/VoxoraAccessibilityService.java) |
| Speech input and text insertion | [Speech input](app/src/main/java/com/example/voxora/SpeechToTextActivity.java) · [Text insertion](app/src/main/java/com/example/voxora/ScreenTextInsertion.java) |
| Voice command recognition | [Command matching](app/src/main/java/com/example/voxora/assistant/CommandMatcher.kt) |
| Translation | [Translation helper](app/src/main/java/com/example/voxora/TranslationHelper.kt) |
| Android permissions and services | [Manifest](app/src/main/AndroidManifest.xml) |

### Build and test on Windows

With Git, Android Studio and the Android SDK installed, clone the repository.

```powershell
git clone https://github.com/purusothv24/VOXORA.git
Set-Location VOXORA
```

Open the folder containing `settings.gradle.kts` in Android Studio. Let Gradle sync and install any requested SDK components. Select an Android device and run the **app** configuration.

To run the local unit tests and build a debug APK, use PowerShell in the project root with a compatible JDK configured.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The [unit tests](app/src/test/java/com/example/voxora) cover command recognition, screen text handling, text insertion and Tamil language handling. Check speech output, camera recognition and cross-app behavior on a physical device.
