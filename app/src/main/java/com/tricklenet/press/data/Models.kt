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

data class PressSettings(
    val dataMode: DataMode = DataMode.LEAN,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val sentencePauseMs: Int = 350,
    val autoAdvance: Boolean = true,
    val stopAfter: Int = 0, // 0 = never
    val wifiOnlyRefresh: Boolean = false,
    val thumbnailMode: ThumbnailMode = ThumbnailMode.WIFI_ONLY,
    // Shortlist of language codes shown as filter chips on Stations (see PressLanguages).
    val languages: List<String> = PressLanguages.defaultShortlist,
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
    put("stopAfter", stopAfter); put("wifiOnlyRefresh", wifiOnlyRefresh)
    put("thumbnailMode", thumbnailMode.name)
    put("languages", JSONArray(languageCodes))
}
fun JSONObject.toSettings(): PressSettings = PressSettings(
    dataMode = runCatching { DataMode.valueOf(optString("dataMode", "LEAN")) }.getOrDefault(DataMode.LEAN),
    themeMode = runCatching { ThemeMode.valueOf(optString("themeMode", "DARK")) }.getOrDefault(ThemeMode.DARK),
    speechRate = optDouble("speechRate", 1.0).toFloat().coerceIn(0.5f, 2.0f),
    pitch = optDouble("pitch", 1.0).toFloat().coerceIn(0.5f, 1.5f),
    sentencePauseMs = optInt("sentencePauseMs", 350).coerceIn(0, 2000),
    autoAdvance = optBoolean("autoAdvance", true),
    stopAfter = optInt("stopAfter", 0).coerceIn(0, 50),
    wifiOnlyRefresh = optBoolean("wifiOnlyRefresh", false),
    thumbnailMode = runCatching { ThumbnailMode.valueOf(optString("thumbnailMode", "WIFI_ONLY")) }.getOrDefault(ThumbnailMode.WIFI_ONLY),
    languages = optJSONArray("languages")?.let { arr -> PressLanguages.normalizeList((0 until arr.length()).map { arr.optString(it) }) }
        ?: PressLanguages.defaultShortlist,
)