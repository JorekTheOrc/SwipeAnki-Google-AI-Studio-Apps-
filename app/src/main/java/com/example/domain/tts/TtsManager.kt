package com.example.domain.tts

import android.content.Context
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class TtsManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var tts: TextToSpeech? = null
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isAvailable = MutableStateFlow(true)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                val ready = status == TextToSpeech.SUCCESS
                _isReady.value = ready
                _isAvailable.value = ready
            }
        }.onFailure {
            _isReady.value = false
            _isAvailable.value = false
        }
    }

    fun isMediaVolumeMuted(): Boolean {
        val manager = audioManager ?: return false
        return runCatching {
            manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        }.getOrDefault(false)
    }

    fun showVolumePanel() {
        val manager = audioManager ?: return
        runCatching {
            manager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_SAME,
                AudioManager.FLAG_SHOW_UI
            )
        }
    }

    fun speak(text: String, languageCode: String = "auto", speechRate: Float = 1.0f) {
        val engine = tts ?: return
        if (!_isReady.value) return
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        val resolvedCode = if (languageCode.isBlank() || languageCode.equals("auto", ignoreCase = true)) {
            detectLanguageFromText(cleanText)
        } else {
            languageCode
        }
        val locale = parseLocale(resolvedCode)
        val langStatus = engine.setLanguage(locale)
        if (langStatus == TextToSpeech.LANG_MISSING_DATA || langStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
            val baseLocale = Locale.Builder().setLanguage(locale.language).build()
            val baseStatus = engine.setLanguage(baseLocale)
            if (baseStatus == TextToSpeech.LANG_MISSING_DATA || baseStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
        }
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 1.5f))
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "swipeanki_${System.currentTimeMillis()}")
    }

    fun getAvailableLanguageTags(): List<Pair<String, String>> {
        val engine = tts ?: return emptyList()
        if (!_isReady.value) return emptyList()
        return runCatching {
            engine.availableLanguages.orEmpty()
                .filter { it.language.isNotBlank() }
                .map { locale ->
                    val tag = locale.toLanguageTag()
                    val label = locale.getDisplayName(Locale("ru")).replaceFirstChar { it.uppercase() }
                    label to tag
                }
                .distinctBy { it.second.lowercase() }
                .sortedBy { it.first }
        }.getOrDefault(emptyList())
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        _isReady.value = false
    }

    private fun parseLocale(languageCode: String): Locale {
        val parts = languageCode.replace('_', '-').split('-')
        return if (parts.size >= 2 && parts[1].isNotBlank()) {
            runCatching {
                Locale.Builder().setLanguage(parts[0]).setRegion(parts[1]).build()
            }.getOrElse { Locale.Builder().setLanguage(parts[0].ifBlank { "en" }).build() }
        } else {
            Locale.Builder().setLanguage(parts[0].ifBlank { "en" }).build()
        }
    }

    companion object {
        fun detectLanguageFromText(text: String): String {
            var hasHangul = false
            var hasJapanese = false
            var hasCjk = false
            var hasArabic = false
            var hasHebrew = false
            var hasGreek = false
            var hasDevanagari = false
            var hasThai = false
            var hasCyrillic = false
            var hasUkrainianSpecific = false
            var hasTurkishSpecific = false
            var hasSpanishSpecific = false
            var hasGermanSpecific = false
            var hasFrenchSpecific = false
            var hasPolishSpecific = false

            for (ch in text) {
                when (ch.code) {
                    in 0xAC00..0xD7AF, in 0x1100..0x11FF -> hasHangul = true
                    in 0x3040..0x30FF -> hasJapanese = true
                    in 0x4E00..0x9FFF -> hasCjk = true
                    in 0x0600..0x06FF -> hasArabic = true
                    in 0x0590..0x05FF -> hasHebrew = true
                    in 0x0370..0x03FF -> hasGreek = true
                    in 0x0900..0x097F -> hasDevanagari = true
                    in 0x0E00..0x0E7F -> hasThai = true
                    in 0x0400..0x04FF -> {
                        hasCyrillic = true
                        if (ch in "їієґЇІЄҐ") hasUkrainianSpecific = true
                    }
                }
                when (ch) {
                    'ğ', 'Ğ', 'ş', 'Ş', 'ı', 'İ' -> hasTurkishSpecific = true
                    'ñ', 'Ñ', '¿', '¡' -> hasSpanishSpecific = true
                    'ß' -> hasGermanSpecific = true
                    'ç', 'Ç', 'œ', 'Œ', 'ê', 'Ê', 'è', 'È', 'à', 'À', 'î', 'Î', 'ô', 'Ô', 'ù', 'Ù' -> hasFrenchSpecific = true
                    'ł', 'Ł', 'ą', 'Ą', 'ę', 'Ę', 'ś', 'Ś', 'ć', 'Ć', 'ź', 'Ź', 'ż', 'Ż', 'ń', 'Ń' -> hasPolishSpecific = true
                }
            }

            return when {
                hasHangul -> "ko-KR"
                hasJapanese -> "ja-JP"
                hasCjk -> "zh-CN"
                hasArabic -> "ar-SA"
                hasHebrew -> "he-IL"
                hasGreek -> "el-GR"
                hasDevanagari -> "hi-IN"
                hasThai -> "th-TH"
                hasUkrainianSpecific -> "uk-UA"
                hasCyrillic -> "ru-RU"
                hasTurkishSpecific -> "tr-TR"
                hasPolishSpecific -> "pl-PL"
                hasGermanSpecific -> "de-DE"
                hasSpanishSpecific -> "es-ES"
                hasFrenchSpecific -> "fr-FR"
                else -> "en-US"
            }
        }
    }
}
