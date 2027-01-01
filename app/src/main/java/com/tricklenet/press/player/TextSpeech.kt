package com.tricklenet.press.player

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.max

/** A selectable system TTS voice exposed in the advanced settings panel. */
data class TtsVoiceOption(
    val name: String,
    val language: String,
    val localeTag: String,
    val gender: String?, // "female" | "male" | null when the engine does not declare it
    val requiresNetwork: Boolean,
    val quality: Int,
)

data class TtsState(
    val ready: Boolean = false,
    val speaking: Boolean = false,
    val articleId: String? = null,
    val sentenceIndex: Int = 0,
    val totalSentences: Int = 0,
    val error: String? = null,
)

class TextSpeech(context: Context) : UtteranceProgressListener() {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state

    private var sentences: List<String> = emptyList()
    private var onSentenceStart: ((Int) -> Unit)? = null
    private var onDone: (() -> Unit)? = null
    private var onError: ((String) -> Unit)? = null
    private var rate: Float = 1.0f
    private var pitch: Float = 1.0f
    private var pauseMs: Int = 0
    private var voiceByLang: Map<String, String> = emptyMap()
    // When true the app never calls setSpeechRate / setPitch, so Android's own Text-to-speech
    // output rate and pitch apply. When false the user opted into app-level sliders.
    private var useSystemRatePitch: Boolean = true
    private var engineHasCustomRatePitch: Boolean = false
    private var pendingSpeak: (() -> Unit)? = null
    private var suppressingErrors = false
    private val handler = Handler(Looper.getMainLooper())
    private var watchdog: Runnable? = null
    private var utteranceStarted = false
    private var currentLang: String = "en"

    init { createEngine() }

    private fun createEngine() {
        val old = tts
        tts = null
        runCatching { old?.stop(); old?.shutdown() }
        _state.value = _state.value.copy(ready = false)
        var created: TextToSpeech? = null
        val engine = TextToSpeech(appContext) { status ->
            val ok = status == TextToSpeech.SUCCESS
            // Ignore callbacks from a superseded engine instance.
            val ready = created
            if (ready != null && tts !== ready) return@TextToSpeech
            if (ok && ready != null) {
                engineHasCustomRatePitch = false
                ready.setOnUtteranceProgressListener(this)
                applySpeechRatePitch(ready)
                applyLanguage(currentLang)
            }
            _state.value = _state.value.copy(ready = ok, error = if (ok) null else "Text-to-speech not available on this device")
            if (ok) com.tricklenet.press.data.PressLog.i("tts", "TTS engine ready")
            else com.tricklenet.press.data.PressLog.e("tts", "TTS init failed (status=$status)")
            pendingSpeak?.let { if (ok) it(); pendingSpeak = null }
        }
        created = engine
        tts = engine
    }

    private fun applySpeechRatePitch(engine: TextToSpeech) {
        if (useSystemRatePitch) return
        runCatching { engine.setSpeechRate(rate); engine.setPitch(pitch) }
        engineHasCustomRatePitch = true
    }

    fun setConfig(
        rate: Float, pitch: Float, pauseMs: Int, lang: String = currentLang,
        voiceByLang: Map<String, String> = this.voiceByLang,
        useSystemRatePitch: Boolean = this.useSystemRatePitch,
    ) {
        this.rate = rate; this.pitch = pitch; this.pauseMs = pauseMs
        this.voiceByLang = voiceByLang
        this.useSystemRatePitch = useSystemRatePitch
        this.currentLang = lang.ifBlank { "en" }
        val engine = tts
        if (engine != null && _state.value.ready) {
            if (useSystemRatePitch && engineHasCustomRatePitch && _state.value.speaking) {
                com.tricklenet.press.data.PressLog.i("tts", "Android system speed & pitch will apply from the next story")
            }
            applySpeechRatePitch(engine)
            applyLanguage(this.currentLang)
        }
    }

    private fun targetLocale(lang: String): Locale = com.tricklenet.press.data.PressLanguages.locale(lang)

    /**
     * Sets the story language and applies an explicit, user-pinned voice for that language when one
     * exists. With no pinned voice the app deliberately does NOT call setVoice(): Android's
     * setLanguage() selects the engine's own default voice for the locale, which is the natural
     * voice the listener picked in Android Settings → Accessibility → Text-to-speech output.
     */
    private fun applyLanguage(lang: String) {
        val engine = tts ?: return
        val wanted = targetLocale(lang)
        val res = runCatching { engine.setLanguage(wanted) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val activeLanguage = if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            val why = if (res == TextToSpeech.LANG_MISSING_DATA) "voice data not installed" else "voice not supported by engine"
            com.tricklenet.press.data.PressLog.e("tts", "Voice for ${wanted.toLanguageTag()} unavailable ($why, code=$res) — falling back to device language ${Locale.getDefault().toLanguageTag()}")
            runCatching { engine.language = Locale.getDefault() }
            Locale.getDefault().language
        } else {
            com.tricklenet.press.data.PressLog.i("tts", "Language set to ${wanted.toLanguageTag()} (Android system default voice unless pinned)")
            wanted.language
        }
        runCatching {
            val voices = engine.voices?.toList() ?: return@runCatching
            val code = lang.trim().lowercase(Locale.US).take(2)
            val exactName = voiceByLang[code]
            val exact = if (!exactName.isNullOrBlank()) {
                voices.firstOrNull { it.name == exactName && it.locale.language.equals(activeLanguage, true) }
            } else null
            if (exact != null) {
                val ok = engine.setVoice(exact)
                com.tricklenet.press.data.PressLog.i(
                    "tts",
                    "Voice selected · ${exact.name} (${exact.locale.toLanguageTag()}, ${if (exact.isNetworkConnectionRequired) "network" else "offline"}) · user-pinned override" +
                        if (ok != TextToSpeech.SUCCESS) " · setVoice returned $ok" else "",
                )
            } else if (!exactName.isNullOrBlank()) {
                com.tricklenet.press.data.PressLog.i("tts", "Pinned voice $exactName not available for $activeLanguage; using Android system default voice")
                logSystemVoice(engine)
            } else {
                logSystemVoice(engine)
            }
        }
    }

    private fun logSystemVoice(engine: TextToSpeech) {
        runCatching {
            val v = engine.voice ?: return@runCatching
            val rateLabel = if (useSystemRatePitch) "system rate & pitch" else "app rate & pitch"
            com.tricklenet.press.data.PressLog.i(
                "tts",
                "Using Android system voice · ${v.name} (${v.locale.toLanguageTag()}, ${if (v.isNetworkConnectionRequired) "network" else "offline"}, quality ${v.quality}, $rateLabel)",
            )
        }
    }

    private fun cancelWatchdog() {
        watchdog?.let { handler.removeCallbacks(it) }
        watchdog = null
    }

    fun voices(): List<Voice> = runCatching { tts?.voices?.toList()?.sortedBy { it.locale.toLanguageTag() } ?: emptyList() }.getOrDefault(emptyList())

    fun speakArticle(articleId: String, fullText: String, startSentence: Int = 0, onStart: (Int) -> Unit, onComplete: () -> Unit, onErr: (String) -> Unit) {
        sentences = splitSentences(fullText)
        if (sentences.isEmpty()) { onErr("Nothing to read"); return }
        onSentenceStart = onStart; onDone = onComplete; onError = onErr
        val start = startSentence.coerceIn(0, max(0, sentences.lastIndex))
        val action = { speakFrom(articleId, start) }
        if (_state.value.ready) {
            if (useSystemRatePitch && engineHasCustomRatePitch) {
                // Switching back from app-level rate/pitch to Android system settings requires a fresh
                // engine binding because TextToSpeech has no API to restore the system defaults.
                pendingSpeak = action
                createEngine()
            } else action()
        } else pendingSpeak = action
    }

    private fun speakFrom(articleId: String, index: Int) {
        val engine = tts ?: return
        cancelWatchdog()
        utteranceStarted = false
        suppressingErrors = true
        engine.stop()
        if (index >= sentences.size) {
            suppressingErrors = false
            _state.value = _state.value.copy(speaking = false, sentenceIndex = sentences.size, totalSentences = sentences.size)
            onDone?.invoke(); return
        }
        _state.value = _state.value.copy(speaking = true, articleId = articleId, sentenceIndex = index, totalSentences = sentences.size, error = null)
        onSentenceStart?.invoke(index)
        // Queue current and a small lookahead for smoothness; but track by utterance id per sentence.
        suppressingErrors = false
        for (i in index until minOf(sentences.size, index + 2)) {
            val params = Bundle()
            val uttId = "$articleId#$i#${UUID.randomUUID().toString().take(6)}"
            val queueMode = if (i == index) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(sentences[i], queueMode, params, uttId)
            if (pauseMs > 0 && i < sentences.lastIndex) {
                engine.playSilentUtterance(pauseMs.toLong(), TextToSpeech.QUEUE_ADD, "pause-$i")
            }
        }
        val wd = Runnable {
            if (!utteranceStarted && _state.value.speaking) {
                val msg = "TTS did not start (check voice data for ${targetLocale(currentLang).displayLanguage})"
                _state.value = _state.value.copy(speaking = false, error = msg)
                onError?.invoke(msg)
            }
        }
        watchdog = wd
        handler.postDelayed(wd, 4500L)
    }

    fun pause() {
        cancelWatchdog()
        suppressingErrors = true
        tts?.stop()
        _state.value = _state.value.copy(speaking = false)
    }

    fun stop() {
        cancelWatchdog()
        suppressingErrors = true
        tts?.stop()
        sentences = emptyList()
        _state.value = TtsState(ready = _state.value.ready)
    }

    fun isSpeaking(): Boolean = tts?.isSpeaking == true

    override fun onStart(utteranceId: String?) {
        utteranceStarted = true
        cancelWatchdog()
        val idx = utteranceId?.substringAfter('#')?.substringBefore('#')?.toIntOrNull()
        if (idx != null) _state.value = _state.value.copy(speaking = true, sentenceIndex = idx, error = null)
    }

    override fun onDone(utteranceId: String?) {
        cancelWatchdog()
        val parts = utteranceId?.split("#") ?: return
        if (parts.size < 2) return
        val articleId = parts[0]
        val idx = parts[1].toIntOrNull() ?: return
        val next = idx + 1
        val current = _state.value
        if (current.articleId != articleId) return
        if (next >= sentences.size) {
            _state.value = current.copy(speaking = false, sentenceIndex = sentences.size)
            onDone?.invoke()
        } else if (!tts!!.isSpeaking) {
            // queue drained (we queued 2 at a time) — continue
            speakFrom(articleId, next)
        } else {
            // ensure next batch is queued
            val queuedAhead = next + 1
            if (queuedAhead < sentences.size) {
                val params = Bundle()
                val uttId = "$articleId#$queuedAhead#${UUID.randomUUID().toString().take(6)}"
                tts?.speak(sentences[queuedAhead], TextToSpeech.QUEUE_ADD, params, uttId)
                if (pauseMs > 0 && queuedAhead < sentences.lastIndex) {
                    tts?.playSilentUtterance(pauseMs.toLong(), TextToSpeech.QUEUE_ADD, "pause-$queuedAhead")
                }
            }
            _state.value = current.copy(speaking = true, sentenceIndex = next)
            onSentenceStart?.invoke(next)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onError(utteranceId: String?) {
        if (suppressingErrors) return
        _state.value = _state.value.copy(speaking = false, error = "TTS error")
        onError?.invoke("TTS error")
    }

    override fun onError(utteranceId: String?, errorCode: Int) {
        if (suppressingErrors) return // caused by intentional pause/stop/seek
        _state.value = _state.value.copy(speaking = false, error = "TTS error ($errorCode)")
        onError?.invoke("TTS error ($errorCode)")
    }

    fun shutdown() {
        cancelWatchdog()
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
    }

    companion object {
        fun splitSentences(text: String): List<String> {
            val cleaned = text.replace('\n', ' ').replace('\r', ' ')
                .replace(Regex("\\s+"), " ").trim()
            if (cleaned.isBlank()) return emptyList()
            // Split on sentence punctuation followed by space+capital/digit/quote, also handle Hindi danda.
            val raw = cleaned.split(Regex("(?<=[.!?。॥])\\s+(?=[\"'“”\\(A-Z0-9\\u0900-\\u097F])|(?<=[\\n])|(?<=:)\\s+(?=[A-Z])"))
            val out = mutableListOf<String>()
            for (part in raw) {
                var s = part.trim()
                if (s.isBlank()) continue
                // If no terminal punctuation and long, split on clause boundaries
                if (s.length > 220 && !s.endsWith(".") && !s.endsWith("!") && !s.endsWith("?")) {
                    val chunks = s.split(Regex("(?<=,|;| - | — )\\s+"))
                    for (c in chunks) { val cc = c.trim(); if (cc.isNotBlank()) out.addAll(chunkLong(cc, 220)) }
                } else {
                    out.addAll(chunkLong(s, 260))
                }
            }
            return out.map { it.trim() }.filter { it.length > 1 }.map {
                if (it.last().isLetterOrDigit() || it.last() == '"' || it.last() == '\'' ) "$it." else it
            }
        }

        private fun chunkLong(s: String, max: Int): List<String> {
            if (s.length <= max) return listOf(s)
            val words = s.split(" ")
            val out = mutableListOf<String>()
            var cur = StringBuilder()
            for (w in words) {
                if (cur.isNotEmpty() && cur.length + 1 + w.length > max) { out.add(cur.toString().trim()); cur = StringBuilder() }
                if (cur.isNotEmpty()) cur.append(' '); cur.append(w)
            }
            if (cur.isNotEmpty()) out.add(cur.toString().trim())
            return out
        }
    }
}

/**
 * Queries the device's system TTS engine for its installed voices without keeping an engine bound.
 * Used by Settings → Listening → Advanced voice settings; failures simply return an empty list.
 */
object TtsVoiceCatalog {
    suspend fun list(context: Context): List<TtsVoiceOption> = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { cont ->
            val ref = AtomicReference<TextToSpeech?>()
            var finished = false
            val handler = Handler(Looper.getMainLooper())
            fun finish(options: List<TtsVoiceOption>) {
                if (finished) return
                finished = true
                runCatching { ref.get()?.shutdown() }
                cont.resume(options)
            }
            val engine = TextToSpeech(context.applicationContext) { status ->
                handler.post {
                    val options = if (status == TextToSpeech.SUCCESS) runCatching {
                        ref.get()?.voices?.mapNotNull { v ->
                            runCatching {
                                TtsVoiceOption(
                                    name = v.name,
                                    language = v.locale.language.lowercase(Locale.US),
                                    localeTag = v.locale.toLanguageTag(),
                                    gender = genderOf(v),
                                    requiresNetwork = v.isNetworkConnectionRequired,
                                    quality = v.quality,
                                )
                            }.getOrNull()
                        }?.distinctBy { it.name }?.sortedWith(
                            compareBy<TtsVoiceOption>({ it.language }, { it.requiresNetwork }, { it.gender ?: "zzz" }, { -it.quality }, { it.localeTag }, { it.name })
                        ) ?: emptyList()
                    }.getOrDefault(emptyList()) else emptyList()
                    finish(options)
                }
            }
            ref.set(engine)
            cont.invokeOnCancellation {
                finished = true
                runCatching { ref.get()?.shutdown() }
            }
        }
    }

    /** Only trusts gender when the TTS engine declares it as a voice feature — never guesses from names. */
    private fun genderOf(v: Voice): String? {
        val features = runCatching { v.features }.getOrNull().orEmpty()
        return when {
            features.any { it.equals("gender=female", ignoreCase = true) } -> "female"
            features.any { it.equals("gender=male", ignoreCase = true) } -> "male"
            else -> null
        }
    }
}
