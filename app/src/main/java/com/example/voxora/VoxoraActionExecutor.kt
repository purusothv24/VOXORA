package com.example.voxora

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat

object VoxoraActionExecutor {

    private var torchCameraId: String? = null

    fun execute(context: Context, data: IntentData, tts: TextToSpeech) {
        when (data.intent) {

            VoxoraIntent.OPEN_APP -> {
                val appName = data.appName ?: ""
                openAppByName(context, appName, tts)
            }

            VoxoraIntent.OPEN_SETTINGS -> {
                val intent = Intent(Settings.ACTION_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening settings")
            }

            VoxoraIntent.OPEN_WIFI -> {
                val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening Wi Fi settings")
            }

            VoxoraIntent.OPEN_BLUETOOTH -> {
                val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening bluetooth settings")
            }

            VoxoraIntent.OPEN_NETWORK -> {
                val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening network settings")
            }

            VoxoraIntent.OPEN_HELP -> {
                val intent = Intent(context, HelpActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening help")
            }

            VoxoraIntent.OPEN_TRANSLATOR -> {
                val intent = Intent(context, TranslatorActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening translator")
            }

            VoxoraIntent.OPEN_VOXORA_SETTINGS -> {
                val intent = Intent(context, SettingsActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening Voxora settings")
            }

            VoxoraIntent.OPEN_DEVELOPER_OPTIONS -> {
                val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                speak(context, tts, "Opening developer options")
            }

            VoxoraIntent.CALL_CONTACT -> {
                val name = data.contactName ?: ""
                if (name.isBlank()) {
                    speak(context, tts, "Please say the contact name")
                } else {
                    callContactByName(context, name, tts)
                }
            }

            VoxoraIntent.FLASHLIGHT_ON -> {
                setFlashlight(context, true, tts)
            }

            VoxoraIntent.FLASHLIGHT_OFF -> {
                setFlashlight(context, false, tts)
            }

            VoxoraIntent.GO_HOME -> {
                val intent = Intent(Intent.ACTION_MAIN)
                intent.addCategory(Intent.CATEGORY_HOME)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                speak(context, tts, "Going home")
            }

            VoxoraIntent.GO_BACK -> {
                speak(context, tts, "Going back")
            }

            VoxoraIntent.UNKNOWN -> {
                speak(context, tts, "Command not understood")
            }
        }
    }

    private fun openAppByName(context: Context, appName: String, tts: TextToSpeech) {
        if (appName.isBlank()) {
            speak(context, tts, "Please say the app name")
            return
        }

        val target = appName.trim().lowercase()
        val pm = context.packageManager

        val specialPackages = when (target) {
            "whatsapp" -> listOf("com.whatsapp", "com.whatsapp.w4b")
            "youtube" -> listOf("com.google.android.youtube")
            "chrome" -> listOf("com.android.chrome")
            "gmail" -> listOf("com.google.android.gm")
            "maps" -> listOf("com.google.android.apps.maps")
            "instagram" -> listOf("com.instagram.android")
            else -> emptyList()
        }

        for (pkg in specialPackages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                speak(context, tts, "Opening $appName")
                return
            }
        }

        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        for (app in apps) {
            val label = pm.getApplicationLabel(app).toString().trim().lowercase()
            if (label == target) {
                val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    speak(context, tts, "Opening $appName")
                    return
                }
            }
        }

        for (app in apps) {
            val label = pm.getApplicationLabel(app).toString().trim().lowercase()
            if (label.contains(target) || target.contains(label)) {
                val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    speak(context, tts, "Opening $appName")
                    return
                }
            }
        }

        speak(context, tts, "$appName is not installed")
    }

    private fun callContactByName(context: Context, name: String, tts: TextToSpeech) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            speak(context, tts, "Please allow contacts permission")
            return
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            speak(context, tts, "Please allow phone call permission")
            return
        }

        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$name%")

        var cursor: Cursor? = null

        try {
            cursor = context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                null
            )

            if (cursor != null && cursor.moveToFirst()) {
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val number = cursor.getString(numberIndex)

                val callIntent = Intent(Intent.ACTION_CALL)
                callIntent.data = Uri.parse("tel:${Uri.encode(number)}")
                callIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(callIntent)
                speak(context, tts, "Calling $name")
            } else {
                speak(context, tts, "Contact $name not found")
            }
        } catch (e: Exception) {
            speak(context, tts, "Unable to call $name")
        } finally {
            cursor?.close()
        }
    }

    private fun setFlashlight(context: Context, enabled: Boolean, tts: TextToSpeech) {
        try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

            if (torchCameraId == null) {
                for (id in cameraManager.cameraIdList) {
                    val chars = cameraManager.getCameraCharacteristics(id)
                    val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                    if (flashAvailable && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                        torchCameraId = id
                        break
                    }
                }
            }

            val id = torchCameraId
            if (id == null) {
                speak(context, tts, "Flashlight not available")
                return
            }

            cameraManager.setTorchMode(id, enabled)
            speak(context, tts, if (enabled) "Turning on flashlight" else "Turning off flashlight")
        } catch (e: Exception) {
            speak(context, tts, "Unable to control flashlight")
        }
    }

    private fun speak(context: Context, tts: TextToSpeech, text: String) {
        SelectedLanguageSpeech.speak(context, tts, text, "VOXORA_ACTION")
    }
}