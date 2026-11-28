package com.solomus.app.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Resultado de uma tentativa de pronúncia. */
sealed interface SpeakResult {
    /** @param needsNetwork verdadeiro quando a voz usada depende de conexão. */
    data class Spoken(val voiceName: String?, val needsNetwork: Boolean) : SpeakResult
    data class LanguageUnavailable(val languageName: String?) : SpeakResult
    data object EngineUnavailable : SpeakResult
}

data class EngineInfo(val packageName: String, val label: String)

/**
 * Wrapper do TextToSpeech nativo. Inicializa sob demanda (sem custo na abertura do app)
 * e libera o mecanismo quando o mecanismo preferido muda.
 */
class PronunciationPlayer(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var currentEngine: String? = null
    private var ready = false
    private val mutex = Mutex()

    private suspend fun ensure(engine: String?): TextToSpeech? = mutex.withLock {
        if (tts != null && ready && engine == currentEngine) return tts
        tts?.shutdown()
        ready = false
        val deferred = CompletableDeferred<Boolean>()
        val listener = TextToSpeech.OnInitListener { status -> deferred.complete(status == TextToSpeech.SUCCESS) }
        val instance = if (engine.isNullOrBlank()) {
            TextToSpeech(context.applicationContext, listener)
        } else {
            TextToSpeech(context.applicationContext, listener, engine)
        }
        val ok = withTimeoutOrNull(5_000) { deferred.await() } ?: false
        if (!ok) {
            instance.shutdown(); tts = null; return null
        }
        tts = instance
        currentEngine = engine
        ready = true
        instance
    }

    suspend fun speak(
        text: String,
        languageTag: String?,
        languageName: String?,
        rate: Float,
        pitch: Float,
        engine: String?,
    ): SpeakResult {
        val engineInstance = ensure(engine) ?: return SpeakResult.EngineUnavailable
        val locale = languageTag?.let { Locale.forLanguageTag(it) } ?: Locale.getDefault()
        val availability = engineInstance.isLanguageAvailable(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            return SpeakResult.LanguageUnavailable(languageName)
        }
        val setResult = engineInstance.setLanguage(locale)
        if (setResult == TextToSpeech.LANG_MISSING_DATA || setResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            return SpeakResult.LanguageUnavailable(languageName)
        }
        // Prefere uma voz local, quando houver, para funcionar sem internet.
        val voices: Set<Voice> = runCatching { engineInstance.voices }.getOrNull().orEmpty()
        val localVoice = voices
            .filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired }
            .filter { v -> runCatching { !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }.getOrDefault(true) }
            .maxByOrNull { (if (it.locale.country == locale.country) 1000 else 0) + it.quality }
        if (localVoice != null) runCatching { engineInstance.voice = localVoice }
        engineInstance.setSpeechRate(rate)
        engineInstance.setPitch(pitch)
        engineInstance.speak(text, TextToSpeech.QUEUE_FLUSH, null, "solomus-${text.hashCode()}")
        val voice = runCatching { engineInstance.voice }.getOrNull()
        return SpeakResult.Spoken(voice?.name, voice?.isNetworkConnectionRequired == true)
    }

    suspend fun engines(): List<EngineInfo> {
        val instance = ensure(currentEngine) ?: return emptyList()
        return instance.engines.map { EngineInfo(it.name, it.label) }
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
        ready = false
    }
}
