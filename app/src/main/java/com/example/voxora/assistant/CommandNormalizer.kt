package com.example.voxora.assistant

import java.util.Locale

object CommandNormalizer {

    fun normalize(text: String): String {
        var result = text.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        result = result
            .replace("கேமராவை திற", "open camera")
            .replace("கேமரா திற", "open camera")
            .replace("உதவி செய்", "help me")
            .replace("எனக்கு உதவி", "help me")
            .replace("விளக்கை ஏற்று", "flashlight on")
            .replace("விளக்கை அணை", "flashlight off")
            .replace("கேமரா", "camera")
            .replace("யூடியூப்", "youtube")
            .replace("வாட்ஸ்அப்", "whatsapp")
            .replace("குரோம்", "chrome")
            .replace("செட்டிங்ஸ்", "settings")
            .replace("அமைப்புகள்", "settings")
            .replace("மொழிபெயர்ப்பு", "translator")
            .replace("உதவி", "open help")

        result = result.replace(Regex("\\b(pannunga|pan)\\b"), "pannu")
        result = result.replace(Regex("\\bsei\\b"), "pannu")
        result = result.replace(Regex("\\bthirakku\\b"), "open")
        result = result.replace(Regex("\\bthira\\b"), "open")
        result = result.replace(Regex("(^|\\s)(திறக்க|திற)(?=\\s|$)"), "$1open")

        return result.replace(Regex("\\s+"), " ").trim()
    }
}