package com.tricklenet.press.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class FeedKind { ARTICLE, PODCAST }
enum class DataMode(val label: String, val maxItems: Int, val maxAttempts: Int, val parallelism: Int) {
    NANO("Nano (2G)", 12, 1, 3),
    LEAN("Lean", 20, 2, 5),
    RICH("Wi-Fi rich", 40, 2, 6)
}
enum class ThemeMode { DARK, AMOLED, LIGHT }
enum class PlaybackMode(val label: String, val description: String) {
    SERIAL("Serial", "Plays the queue in order, then stops"),
    REPEAT_ONE("Repeat one", "Repeats the current story or episode"),
    REPEAT_ALL("Loop", "Loops the whole queue forever"),
    SHUFFLE("Shuffle", "Plays the queue in random order");

    /** Music-player style cycle order: Serial → Repeat one → Loop → Shuffle → Serial. */
    fun next(): PlaybackMode = entries[(ordinal + 1) % entries.size]
}
enum class ThumbnailMode(val label: String) {
    OFF("Off"),
    WIFI_ONLY("Wi-Fi only"),
    ALWAYS("Always")
}

data class Feed(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val group: String = "My feeds",
    val lang: String = "en",
    val kind: FeedKind = FeedKind.ARTICLE,
    val fallbacks: List<String> = emptyList(),
    val enabled: Boolean = true,
    val etag: String? = null,
    val lastModified: String? = null,
    val lastFetched: Long = 0L,
    val lastSuccess: Long = 0L,
    val lastError: String? = null,
    val bytesFetched: Long = 0L,
    val isCustom: Boolean = false,
    val tags: List<String> = emptyList(),
    val tardisId: String = "",
    // True when the user removed this built-in feed from their library. Kept (not deleted) so catalog
    // refreshes never resurrect it; "Restore built-in catalog" clears it.
    val dismissed: Boolean = false,
)

data class Article(
    val id: String, // stable hash feedUrl+guid/link
    val feedId: String,
    val feedName: String,
    val title: String,
    val link: String,
    val author: String = "",
    val published: Long = 0L,
    val summary: String = "",
    val text: String = "", // cleaned readable text for TTS
    val audioUrl: String? = null,
    val durationSec: Int = 0,
    val imageUrl: String? = null,
    val lang: String = "en",
    val fetchedAt: Long = System.currentTimeMillis(),
    val listened: Boolean = false,
    val saved: Boolean = false,
    val fullTextFetched: Boolean = false,
    val rawBytes: Long = 0L,
    val savedPct: Int = 0,
    val words: Int = 0,
    val readMins: Int = 0,
)

data class PlaybackProgress(val articleId: String = "", val sentenceIndex: Int = 0, val audioPosMs: Long = 0L)

/** A podcast/audio episode saved to app storage for offline listening. */
data class DownloadInfo(
    val articleId: String = "",
    val file: String = "",
    val bytes: Long = 0L,
    val downloadedAt: Long = 0L,
    val url: String = "",
    val title: String = "",
    val feedName: String = "",
    val durationSec: Int = 0,
)
fun DownloadInfo.toJson(): JSONObject = JSONObject().apply {
    put("articleId", articleId); put("file", file); put("bytes", bytes); put("downloadedAt", downloadedAt)
    put("url", url); put("title", title); put("feedName", feedName); put("durationSec", durationSec)
}
fun JSONObject.toDownload(): DownloadInfo = DownloadInfo(
    articleId = optString("articleId"), file = optString("file"), bytes = optLong("bytes", 0L),
    downloadedAt = optLong("downloadedAt", 0L), url = optString("url"), title = optString("title"),
    feedName = optString("feedName"), durationSec = optInt("durationSec", 0),
)
/** One feed entry parsed from OPML / plain URL list. */
data class OpmlEntry(
    val name: String = "",
    val url: String = "",
    val group: String = "Imported",
    val kind: FeedKind = FeedKind.ARTICLE,
    val lang: String = "en",
)

/** A podcast show returned by the online podcast directory (iTunes Search API). */
data class PodcastHit(
    val name: String = "",
    val artist: String = "",
    val feedUrl: String = "",
    val genre: String = "",
    val artworkUrl: String = "",
    val episodes: Int = 0,
    val country: String = "",
)

data class PressSettings(
    val dataMode: DataMode = DataMode.LEAN,
    val themeMode: ThemeMode = ThemeMode.DARK,
    // App speech rate / pitch are only used when ttsUseSystemPitchRate is false.
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    // Extra silence inserted between sentences; 0 ms keeps the engine's natural pauses.
    val sentencePauseMs: Int = 0,
    // Follow Android's own Text-to-speech rate & pitch (recommended). When true the app never
    // overrides the device's speech rate or pitch; the engine keeps the values from Android Settings.
    val ttsUseSystemPitchRate: Boolean = true,
    // Optional exact system TTS voice per language code (language -> Voice.name); empty = Android's
    // system default voice for that language.
    val ttsVoices: Map<String, String> = emptyMap(),
    val autoAdvance: Boolean = true,
    val stopAfter: Int = 0, // 0 = never
    val wifiOnlyRefresh: Boolean = false,
    val thumbnailMode: ThumbnailMode = ThumbnailMode.WIFI_ONLY,
    // Shortlist of language codes shown as filter chips on Stations (see PressLanguages).
    val languages: List<String> = PressLanguages.defaultShortlist,
    // Queue behaviour cycled by the shuffle/mode button (Serial → Repeat one → Loop → Shuffle).
    val playbackMode: PlaybackMode = PlaybackMode.SERIAL,
) {
    /** Valid, de-duplicated language codes from the shortlist. */
    val languageCodes: List<String> get() = PressLanguages.normalizeList(languages)
}

fun Feed.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("name", name); put("url", url); put("group", group); put("lang", lang)
    put("kind", kind.name); put("enabled", enabled); put("isCustom", isCustom)
    put("etag", etag); put("lastModified", lastModified); put("lastFetched", lastFetched)
    put("lastSuccess", lastSuccess); put("lastError", lastError); put("bytesFetched", bytesFetched)
    put("fallbacks", JSONArray(fallbacks)); put("tags", JSONArray(tags)); put("tardisId", tardisId)
    put("dismissed", dismissed)
}
fun JSONObject.toFeed(): Feed = Feed(
    id = optString("id", UUID.randomUUID().toString()),
    name = optString("name", "Feed"),
    url = optString("url"),
    group = optString("group", "My feeds"),
    lang = optString("lang", "en"),
    kind = runCatching { FeedKind.valueOf(optString("kind", "ARTICLE")) }.getOrDefault(FeedKind.ARTICLE),
    fallbacks = optJSONArray("fallbacks")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
    enabled = optBoolean("enabled", true),
    etag = optString("etag").takeIf { it.isNotBlank() },
    lastModified = optString("lastModified").takeIf { it.isNotBlank() },
    lastFetched = optLong("lastFetched", 0L),
    lastSuccess = optLong("lastSuccess", 0L),
    lastError = optString("lastError").takeIf { it.isNotBlank() },
    bytesFetched = optLong("bytesFetched", 0L),
    isCustom = optBoolean("isCustom", false),
    tags = optJSONArray("tags")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
    tardisId = optString("tardisId", ""),
    dismissed = optBoolean("dismissed", false),
)
fun Article.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("feedId", feedId); put("feedName", feedName); put("title", title); put("link", link)
    put("author", author); put("published", published); put("summary", summary); put("text", text)
    put("audioUrl", audioUrl); put("durationSec", durationSec); put("imageUrl", imageUrl); put("lang", lang)
    put("fetchedAt", fetchedAt); put("listened", listened); put("saved", saved)
    put("fullTextFetched", fullTextFetched); put("rawBytes", rawBytes); put("savedPct", savedPct)
    put("words", words); put("readMins", readMins)
}
fun JSONObject.toArticle(): Article = Article(
    id = optString("id"), feedId = optString("feedId"), feedName = optString("feedName"),
    title = optString("title", "(untitled)"), link = optString("link"), author = optString("author"),
    published = optLong("published", 0L), summary = optString("summary"), text = optString("text"),
    audioUrl = optString("audioUrl").takeIf { it.isNotBlank() }, durationSec = optInt("durationSec", 0),
    imageUrl = optString("imageUrl").takeIf { it.isNotBlank() }, lang = optString("lang", "en"),
    fetchedAt = optLong("fetchedAt", 0L), listened = optBoolean("listened", false), saved = optBoolean("saved", false),
    fullTextFetched = optBoolean("fullTextFetched", false), rawBytes = optLong("rawBytes", 0L),
    savedPct = optInt("savedPct", 0), words = optInt("words", 0), readMins = optInt("readMins", 0),
)
fun PressSettings.toJson(): JSONObject = JSONObject().apply {
    put("dataMode", dataMode.name); put("themeMode", themeMode.name); put("speechRate", speechRate.toDouble())
    put("pitch", pitch.toDouble()); put("sentencePauseMs", sentencePauseMs); put("autoAdvance", autoAdvance)
    put("ttsUseSystemPitchRate", ttsUseSystemPitchRate)
    put("ttsVoices", JSONObject().apply { ttsVoices.forEach { (k, v) -> put(k, v) } })
    put("stopAfter", stopAfter); put("wifiOnlyRefresh", wifiOnlyRefresh)
    put("thumbnailMode", thumbnailMode.name)
    put("languages", JSONArray(languageCodes))
    put("playbackMode", playbackMode.name)
}
fun JSONObject.toSettings(): PressSettings {
    val storedRate = optDouble("speechRate", 1.0).toFloat().coerceIn(0.5f, 2.0f)
    val storedPitch = optDouble("pitch", 1.0).toFloat().coerceIn(0.5f, 1.5f)
    // Older builds always stored speechRate/pitch but only used them if the user moved the sliders
    // away from 1.0. Upgrade silently to Android system speech rate & pitch unless a custom value
    // was actually chosen; once the new flag exists it is honoured as-is.
    val useSystemRatePitch = if (has("ttsUseSystemPitchRate")) {
        optBoolean("ttsUseSystemPitchRate", true)
    } else {
        kotlin.math.abs(storedRate - 1.0f) < 0.01f && kotlin.math.abs(storedPitch - 1.0f) < 0.01f
    }
    // Old builds inserted a 350 ms gap by default; treat that default as the new natural 0 ms.
    val storedPause = optInt("sentencePauseMs", 0)
    val pause = if (storedPause == 350 && !has("ttsUseSystemPitchRate")) 0 else storedPause
    return PressSettings(
        dataMode = runCatching { DataMode.valueOf(optString("dataMode", "LEAN")) }.getOrDefault(DataMode.LEAN),
        themeMode = runCatching { ThemeMode.valueOf(optString("themeMode", "DARK")) }.getOrDefault(ThemeMode.DARK),
        speechRate = storedRate,
        pitch = storedPitch,
        sentencePauseMs = pause.coerceIn(0, 2000),
        ttsUseSystemPitchRate = useSystemRatePitch,
        ttsVoices = optJSONObject("ttsVoices")?.let { o ->
            o.keys().asSequence().associateWith { o.optString(it) }.filterValues { it.isNotBlank() }
        } ?: emptyMap(),
        autoAdvance = optBoolean("autoAdvance", true),
        stopAfter = optInt("stopAfter", 0).coerceIn(0, 50),
        wifiOnlyRefresh = optBoolean("wifiOnlyRefresh", false),
        thumbnailMode = runCatching { ThumbnailMode.valueOf(optString("thumbnailMode", "WIFI_ONLY")) }.getOrDefault(ThumbnailMode.WIFI_ONLY),
        languages = optJSONArray("languages")?.let { arr -> PressLanguages.normalizeList((0 until arr.length()).map { arr.optString(it) }) }
            ?: PressLanguages.defaultShortlist,
        playbackMode = runCatching { PlaybackMode.valueOf(optString("playbackMode", "SERIAL")) }.getOrDefault(PlaybackMode.SERIAL),
    )
}
