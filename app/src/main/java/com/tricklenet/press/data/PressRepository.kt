package com.tricklenet.press.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.Charset
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val Context.pressDataStore by preferencesDataStore("press_store")
private val KEY_FEEDS = stringPreferencesKey("feeds")
private val KEY_ARTICLES = stringPreferencesKey("articles")
private val KEY_SETTINGS = stringPreferencesKey("settings")
private val KEY_PROGRESS = stringPreferencesKey("progress")
private val KEY_QUEUE = stringPreferencesKey("queue")
private val KEY_DOWNLOADS = stringPreferencesKey("downloads")
private val KEY_CATALOG_VERSION = intPreferencesKey("catalog_version")
private const val CURRENT_CATALOG_VERSION = 4

// Reader-filtering vocabulary: boilerplate that is never article prose, and common words ignored by the relevance gate.
private val BOILERPLATE_RE = Regex(
    "(?i)(subscribe (to|now|today)|sign up for|newsletter|all rights reserved|copyright ©|cookie (policy|settings|preferences)|" +
        "privacy (policy|notice)|terms (of|and) (use|service)|advertisement|sponsored content|share (this|on) (page|facebook|twitter|x|whatsapp|linkedin)|" +
        "copy link|follow us on|download (our|the) app|continue reading|read more:|related (articles|stories|content|topics|reading)|" +
        "you (may|might) also like|recommended for you|click here|watch (the )?video|listen to (this|the) (podcast|episode)|" +
        "leave a (comment|reply)|comments? are closed|log ?in to (comment|continue)|enable javascript|skip to (main )?content|" +
        "back to top|most (read|popular|viewed)|trending now|accept (all )?cookies|manage (your )?consent|we use cookies|" +
        "this (article|story|site) (was|is) (originally )?(published|updated)|get the (latest|app)|sign in to|already a subscriber|" +
        "become a (member|subscriber)|support our journalism|donate (now|today)|follow (us|@\\w+)|share this article|" +
        "阅读更多|点击关注|关注我们|版权所有|扫码下载|分享到|相关阅读|更多精彩|請按此|訂閱|訂閱電子報|延伸閱讀|熱門推薦|" +
        "share on (facebook|twitter|x|linkedin|whatsapp|email|telegram)|print (this )?article|email this|share icon)"
)
private val STOP_WORDS = setOf(
    "that", "this", "with", "from", "have", "will", "your", "what", "when", "were", "them", "then", "they", "there", "their",
    "been", "being", "would", "could", "should", "about", "after", "before", "into", "over", "under", "more", "most", "some",
    "such", "than", "also", "just", "like", "said", "says", "very", "much", "many", "each", "other", "which", "while", "where",
    "these", "those", "here", "does", "done", "make", "made", "take", "took", "only", "even", "still", "back", "through", "between",
    "because", "since", "until", "against", "during", "without", "within", "upon", "among", "year", "years", "time", "week",
    "para", "como", "pero", "porque", "cuando", "donde", "entre", "sobre", "hasta", "desde", "hacia", "segun", "según", "este",
    "esta", "esto", "estos", "estas", "tambien", "también", "poco", "mucho", "muchos", "todas", "todos", "otro", "otra",
    "avec", "dans", "pour", "plus", "tout", "tous", "toute", "toutes", "mais", "comme", "sans", "sous", "leur", "leurs", "cette",
    "ces", "aux", "des", "les", "une", "par", "sur", "que", "qui", "quoi", "dont", "donc", "alors", "aussi", "encore", "entre",
    "auch", "aber", "oder", "nicht", "noch", "schon", "sehr", "mehr", "wird", "werden", "wurde", "wurden", "durch", "gegen", "ohne",
    "nach", "beim", "vom", "zum", "zur", "über", "ueber", "eine", "einen", "einem", "einer", "eines", "diese", "dieser", "dieses",
    "questo", "questa", "questi", "queste", "come", "anche", "dopo", "prima", "senza", "molto", "tutti", "tutte", "essere",
    "para", "pelo", "pela", "pelos", "pelas", "como", "mais", "mas", "sem", "sobre", "entre", "depois", "antes", "todos", "todas",
    "este", "esta", "isso", "isto", "aquele", "aquela", "muito", "muita", "sao", "são", "foi", "foram", "sera", "será",
    "они", "когда", "этого", "этому", "свои", "своих", "было", "были", "будет", "чтобы", "также", "после", "перед", "через",
    "только", "более", "может", "которые", "который", "которая", "которое", "которых", "этот", "эта", "это", "эти", "того",
    "ومن", "وفي", "على", "إلى", "الى", "التي", "الذي", "هذا", "هذه", "ذلك", "تلك", "كما", "لكن", "بعد", "قبل", "حول", "خلال",
    "حيث", "عند", "بين", "كان", "كانت", "يكون", "هناك", "أيضا", "ايضا", "فقط", "جدا", "جدة",
    "हैं", "है", "की", "का", "के", "को", "से", "में", "पर", "यह", "वह", "और", "भी", "तो", "हो", "था", "थी", "थे", "कुछ", "कई",
    "किया", "गया", "गई", "लिए", "साथ", "बाद", "दौरान", "बारे", "जब", "कि", "ने", "एक", "इस", "उस", "जो", "कर", "रहे", "रही", "रहा"
)

class PressRepository(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    val thumbnails = ThumbnailCache(context, client)

    // TARDIS core.http.CircuitBreaker equivalent: dead feeds fail fast for 90 s after 2 failures.
    private class BreakerState(var failures: Int = 0, var openUntil: Long = 0L)
    private val breakers = ConcurrentHashMap<String, BreakerState>()

    // Feeds that have failed at least once this session, so Doctor can show "recently resolved" when they recover.
    private val erroredFeedIds = ConcurrentHashMap.newKeySet<String>()
    private val recoveredLogged = ConcurrentHashMap.newKeySet<String>()
    // Serializes language-shortlist edits so rapid toggles cannot race or lose updates.
    private val languageMutex = Mutex()
    fun hadError(feedId: String): Boolean = erroredFeedIds.contains(feedId)

    private fun breakerAllows(key: String): Boolean {
        val st = breakers[key] ?: return true
        return st.openUntil <= System.currentTimeMillis()
    }
    private fun breakerFail(key: String) {
        val st = breakers.computeIfAbsent(key) { BreakerState() }
        synchronized(st) {
            st.failures++
            if (st.failures >= 2) st.openUntil = System.currentTimeMillis() + 90_000L
        }
    }
    private fun breakerOk(key: String) { breakers.remove(key) }

    val settingsFlow: Flow<PressSettings> = context.pressDataStore.data.map { prefs ->
        prefs[KEY_SETTINGS]?.let { runCatching { JSONObject(it).toSettings() }.getOrNull() } ?: PressSettings()
    }
    val feedsFlow: Flow<List<Feed>> = context.pressDataStore.data.map { prefs ->
        prefs[KEY_FEEDS]?.let { parseFeeds(it) } ?: emptyList()
    }
    val articlesFlow: Flow<List<Article>> = context.pressDataStore.data.map { prefs ->
        prefs[KEY_ARTICLES]?.let { parseArticles(it) } ?: emptyList()
    }
    val progressFlow: Flow<PlaybackProgress> = context.pressDataStore.data.map { prefs ->
        prefs[KEY_PROGRESS]?.let { runCatching { JSONObject(it).let { o -> PlaybackProgress(o.optString("articleId"), o.optInt("sentenceIndex",0), o.optLong("audioPosMs",0L)) } }.getOrNull() } ?: PlaybackProgress()
    }
    val queueFlow: Flow<List<String>> = context.pressDataStore.data.map { prefs ->
        prefs[KEY_QUEUE]?.let { runCatching { JSONArray(it).let { a -> (0 until a.length()).map { i -> a.getString(i) } } }.getOrNull() } ?: emptyList()
    }

    /** Episode downloads saved for offline listening, keyed by article id. */
    val downloadsFlow: Flow<Map<String, DownloadInfo>> = context.pressDataStore.data.map { prefs ->
        parseDownloads(prefs[KEY_DOWNLOADS])
    }
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** In-flight download progress: article id → 0f..1f (negative means an error just happened). */
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress

    fun downloadDir(): File = File(context.filesDir, "downloads").apply { mkdirs() }
    fun localDownloadFile(info: DownloadInfo): File? = info.file.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

    private fun parseDownloads(raw: String?): Map<String, DownloadInfo> = runCatching {
        val o = JSONObject(raw ?: "{}")
        buildMap { o.keys().forEach { k -> runCatching { put(k, o.getJSONObject(k).toDownload()) } } }
    }.getOrDefault(emptyMap())

    private suspend fun saveDownloads(map: Map<String, DownloadInfo>) = context.pressDataStore.edit { prefs ->
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v.toJson()) }
        prefs[KEY_DOWNLOADS] = o.toString()
    }

    /** Doctor: number of downloaded episodes and the bytes they use on disk. */
    fun downloadStats(): Pair<Int, Long> = runCatching {
        val files = downloadDir().listFiles()?.filter { it.isFile && it.name.endsWith(".part").not() } ?: emptyList()
        files.size to files.sumOf { it.length() }
    }.getOrDefault(0 to 0L)

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val prefs = context.pressDataStore.data.first()
        if (prefs[KEY_FEEDS].isNullOrBlank()) {
            PressLog.i("seed", "Seeding bundled catalog")
            val seeds = loadBundledCatalog()
            context.pressDataStore.edit {
                it[KEY_FEEDS] = JSONArray(seeds.map { f -> f.toJson() }).toString()
                it[KEY_CATALOG_VERSION] = CURRENT_CATALOG_VERSION
            }
        } else if ((prefs[KEY_CATALOG_VERSION] ?: 1) < CURRENT_CATALOG_VERSION) {
            mergeCatalog()
            context.pressDataStore.edit { it[KEY_CATALOG_VERSION] = CURRENT_CATALOG_VERSION }
        }
        // Strict language contract: built-in feeds only stay on for languages on the user's shortlist.
        // This also repairs stale enabled flags left by older builds after a language was removed.
        reconcileLanguageFeeds()
    }

    /** True when a feed is allowed to be fetched/shown under the current language shortlist. */
    fun feedAllowed(feed: Feed?, allowed: Set<String>): Boolean =
        feed == null || feed.isCustom || feed.lang.lowercase(Locale.US).take(2) in allowed

    private suspend fun reconcileLanguageFeeds(): Int = withContext(Dispatchers.IO) {
        val allowed = settingsFlow.first().languageCodes.toSet()
        val cur = feedsFlow.first()
        val next = cur.map { f ->
            if (!f.isCustom && !f.dismissed && f.enabled && f.lang.lowercase(Locale.US).take(2) !in allowed) f.copy(enabled = false) else f
        }
        val disabled = cur.indices.count { cur[it].enabled != next[it].enabled }
        if (disabled > 0) {
            saveFeeds(next)
            PressLog.i("catalog", "Reconciled language shortlist: switched off $disabled built-in feed(s)")
        }
        val purged = purgeDisallowedArticles(allowed)
        disabled + purged
    }

    /** Drops cached non-saved stories from built-in feeds whose language is no longer shortlisted. */
    private suspend fun purgeDisallowedArticles(allowed: Set<String>): Int = withContext(Dispatchers.IO) {
        val feeds = feedsFlow.first().associateBy { it.id }
        var removedIds: Set<String> = emptySet()
        var purged = 0
        context.pressDataStore.edit { prefs ->
            val list = parseArticles(prefs[KEY_ARTICLES] ?: "[]")
            val keep = list.filter { a ->
                val f = feeds[a.feedId]
                val drop = f != null && !f.isCustom && f.lang.lowercase(Locale.US).take(2) !in allowed
                if (drop && !a.saved) { purged++; removedIds = removedIds + a.id; false } else true
            }
            if (purged > 0) prefs[KEY_ARTICLES] = JSONArray(keep.map { it.toJson() }).toString()
        }
        if (removedIds.isNotEmpty()) {
            // Drop purged stories from the persisted queue so they can never play after language removal.
            val q = queueFlow.first().filterNot { it in removedIds }
            if (q.size != queueFlow.first().size) context.pressDataStore.edit { it[KEY_QUEUE] = JSONArray(q).toString() }
        }
        purged
    }

    /** Payload for the Settings language shortlist handler: counts of feeds switched on/off and cached stories dropped. */
    data class LanguageChangeReport(
        val enabled: Int = 0,
        val disabled: Int = 0,
        val purged: Int = 0,
        val added: List<String> = emptyList(),
        val removed: List<String> = emptyList(),
    )

    /**
     * Applies a language shortlist change. Newly added languages switch on their built-in feeds;
     * removed languages switch their built-in feeds off, drop their cached non-saved stories from the
     * feed cache and queue, and are excluded from every future sync. Custom feeds are never touched.
     */
    suspend fun applyLanguageShortlist(added: Collection<String>, removed: Collection<String>): LanguageChangeReport = withContext(Dispatchers.IO) {
        val add = added.map { it.trim().lowercase(Locale.US).take(2) }.filter { it.isNotBlank() }.toSet()
        val rem = removed.map { it.trim().lowercase(Locale.US).take(2) }.filter { it.isNotBlank() }.toSet()
        if (add.isEmpty() && rem.isEmpty()) return@withContext LanguageChangeReport()
        var enabled = 0; var disabled = 0
        val cur = feedsFlow.first()
        val next = cur.map { f ->
            if (f.isCustom || f.dismissed) return@map f
            val code = f.lang.lowercase(Locale.US).take(2)
            when {
                code in rem && f.enabled -> { disabled++; f.copy(enabled = false) }
                code in add && !f.enabled -> { enabled++; f.copy(enabled = true) }
                else -> f
            }
        }
        if (enabled > 0 || disabled > 0) saveFeeds(next)
        var purged = 0
        if (rem.isNotEmpty()) {
            val allowed = settingsFlow.first().languageCodes.toSet()
            // The caller may not have persisted settings yet; treat removed codes as off regardless.
            purged = purgeDisallowedArticles(allowed - rem)
        }
        PressLog.i("catalog", "Language shortlist change · added=${add.joinToString(",").ifBlank { "-" }} enabled=$enabled · removed=${rem.joinToString(",").ifBlank { "-" }} disabled=$disabled purged=$purged")
        LanguageChangeReport(enabled, disabled, purged, add.sorted(), rem.sorted())
    }

    private fun onUnmeteredNetwork(): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && (
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            )
    }.getOrDefault(false)

    /** Human-readable network summary for the Doctor tab. */
    fun networkSummary(): String = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val net = cm?.activeNetwork
        val caps = if (cm != null && net != null) cm.getNetworkCapabilities(net) else null
        if (caps == null) "No active network"
        else buildString {
            val transports = buildList {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("Cellular")
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("Ethernet")
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
            }.joinToString(" + ").ifBlank { "Unknown" }
            append(transports)
            append(" · internet=").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            append(" · validated=").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            append(" · unmetered=").append(onUnmeteredNetwork())
        }
    }.getOrDefault("Network status unavailable")

    fun thumbnailStats(): Pair<Int, Long> = runCatching {
        val files = java.io.File(context.filesDir, "thumbs").listFiles()?.filter { it.isFile } ?: emptyList()
        files.size to files.sumOf { it.length() }
    }.getOrDefault(0 to 0L)

    suspend fun catalogVersion(): Int = runCatching { context.pressDataStore.data.first()[KEY_CATALOG_VERSION] ?: 0 }.getOrDefault(0)

    /** Doctor: list installed system TTS engines and the current default. */
    fun ttsEngineSummary(): String = runCatching {
        val intent = android.content.Intent(android.speech.tts.TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
        val services = if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.packageManager.queryIntentServices(intent, android.content.pm.PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentServices(intent, 0)
        }
        val default = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.TTS_DEFAULT_SYNTH)
        if (services.isEmpty()) "No TTS engine found"
        else "${services.size} engine(s): " + services.joinToString(", ") { it.serviceInfo.packageName } + (default?.let { " · default=$it" } ?: "")
    }.getOrDefault("TTS engine lookup failed")

    /**
     * Doctor: run a real end-to-end fetch (no persistence) of one feed and report timing.
     * With [feedId] null, probes the first enabled feed (or a bundled sample).
     */
    suspend fun probeFeed(settings: PressSettings, feedId: String? = null): String = withContext(Dispatchers.IO) {
        val all = feedsFlow.first()
        val feed = (if (feedId != null) all.firstOrNull { it.id == feedId } else all.firstOrNull { it.enabled })
            ?: runCatching { loadBundledCatalog().firstOrNull() }.getOrNull()
            ?: return@withContext "No feed available to probe"
        val started = System.currentTimeMillis()
        val res = runCatching { fetchFeed(feed, settings, force = true) }
            .getOrElse { FetchResult(error = it.message ?: it.javaClass.simpleName) }
        val ms = System.currentTimeMillis() - started
        val msg = when {
            res.notModified -> "Probe ${feed.name}: HTTP 304 · ${ms} ms"
            res.error != null -> "Probe ${feed.name}: FAILED after ${ms} ms — ${res.error}"
            else -> "Probe ${feed.name}: OK · ${res.articles.size} stories · ${res.bytes / 1024} KB · ${ms} ms"
        }
        if (res.error != null) PressLog.e("probe", msg) else PressLog.i("probe", msg)
        msg
    }

    /** Returns a cached thumbnail if present; otherwise downloads one only when policy/network allows. */
    suspend fun loadThumbnail(article: Article, allowMetered: Boolean): java.io.File? {
        val url = article.imageUrl?.takeIf { it.isNotBlank() } ?: return null
        thumbnails.cachedFile(url)?.let { return it }
        if (!allowMetered && !onUnmeteredNetwork()) return null
        val file = thumbnails.load(url)
        if (file == null) PressLog.e("thumb", "Download/decode failed: ${url.take(140)}")
        return file
    }

    private suspend fun prefetchThumbnails(articles: List<Article>, settings: PressSettings) {
        if (settings.thumbnailMode == ThumbnailMode.OFF) return
        if (settings.thumbnailMode == ThumbnailMode.WIFI_ONLY && !onUnmeteredNetwork()) return
        val urls = articles.mapNotNull { it.imageUrl?.takeIf { u -> u.isNotBlank() } }.distinct().take(24)
        if (urls.isEmpty()) return
        val gate = Semaphore(4)
        val got = coroutineScope {
            urls.map { url ->
                async(Dispatchers.IO) { gate.withPermit { runCatching { thumbnails.load(url) }.getOrNull() } }
            }.awaitAll()
        }
        thumbnails.prune(articles.filter { it.saved }.mapNotNull { it.imageUrl }.toSet())
        PressLog.i("thumb", "Prefetched ${got.count { it != null }}/${urls.size} thumbnails")
    }

    fun loadBundledCatalog(): List<Feed> = runCatching {
        context.assets.open("feeds_preload.json").bufferedReader().use { br ->
            val arr = JSONArray(br.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Feed(
                    name = o.optString("name"),
                    url = o.optString("url"),
                    group = o.optString("group", "World"),
                    lang = o.optString("lang", "en"),
                    kind = if (o.optString("kind") == "podcast") FeedKind.PODCAST else FeedKind.ARTICLE,
                    // World-language feeds ship disabled and are switched on when their language is shortlisted.
                    enabled = o.optBoolean("enabled", true),
                    fallbacks = o.optJSONArray("fallbacks")?.let { fa -> (0 until fa.length()).map { fa.getString(it) } } ?: emptyList(),
                    tags = o.optJSONArray("tags")?.let { ta -> (0 until ta.length()).map { ta.getString(it) } } ?: emptyList(),
                    tardisId = o.optString("tardisId", ""),
                    isCustom = false,
                )
            }.filter { it.url.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    suspend fun saveSettings(s: PressSettings) {
        context.pressDataStore.edit { it[KEY_SETTINGS] = s.toJson().toString() }
        PressLog.i("settings", "Saved · mode=${s.dataMode.label} · thumbs=${s.thumbnailMode.label} · wifiOnly=${s.wifiOnlyRefresh}")
    }

    /**
     * Persists a settings change and applies any language-shortlist delta against the latest stored
     * shortlist, serialized so rapid language toggles cannot race or lose a change.
     */
    suspend fun saveSettingsAndApplyLanguages(s: PressSettings): LanguageChangeReport = languageMutex.withLock {
        val beforeCodes = settingsFlow.first().languageCodes
        saveSettings(s)
        val before = beforeCodes.toSet()
        val after = s.languageCodes.toSet()
        val added = after - before
        val removed = before - after
        if (added.isEmpty() && removed.isEmpty()) LanguageChangeReport()
        else applyLanguageShortlist(added, removed).copy(added = added.sorted(), removed = removed.sorted())
    }
    suspend fun updateSettings(transform: (PressSettings) -> PressSettings) = context.pressDataStore.edit { prefs ->
        val cur = prefs[KEY_SETTINGS]?.let { runCatching { JSONObject(it).toSettings() }.getOrNull() } ?: PressSettings()
        prefs[KEY_SETTINGS] = transform(cur).toJson().toString()
    }

    suspend fun saveFeeds(feeds: List<Feed>) = context.pressDataStore.edit { it[KEY_FEEDS] = JSONArray(feeds.map { f -> f.toJson() }).toString() }
    suspend fun addFeed(name: String, url: String, kind: FeedKind = FeedKind.ARTICLE, group: String = "My feeds", lang: String = "en") = withContext(Dispatchers.IO) {
        val norm = normalizeUrl(url) ?: return@withContext false
        val cur = feedsFlow.first().toMutableList()
        val existing = cur.firstOrNull { it.url.equals(norm, true) }
        if (existing != null) {
            // Re-adding a feed that was removed or switched off restores it instead of failing silently.
            if (existing.dismissed || !existing.enabled) {
                cur[cur.indexOf(existing)] = existing.copy(dismissed = false, enabled = true)
                saveFeeds(cur)
                PressLog.i("settings", "Feed restored · ${existing.name} · $norm")
                return@withContext true
            }
            return@withContext false
        }
        val added = Feed(
            name = name.ifBlank { guessName(norm) }, url = norm, group = group, kind = kind, isCustom = true,
            lang = PressLanguages.find(lang)?.code ?: "en",
        )
        cur.add(added)
        saveFeeds(cur)
        PressLog.i("settings", "Feed added · ${added.name} · $norm")
        true
    }
    suspend fun removeFeed(id: String) {
        val cur = feedsFlow.first()
        val target = cur.firstOrNull { it.id == id }
        // Built-in feeds are soft-removed (dismissed) so catalog refreshes never resurrect them;
        // "Restore built-in catalog" in Settings brings them back. Custom feeds are deleted outright.
        val next = if (target != null && !target.isCustom) {
            cur.map { if (it.id == id) it.copy(dismissed = true, enabled = false) else it }
        } else cur.filterNot { it.id == id }
        PressLog.i("settings", "Feed removed · ${target?.name ?: id}${if (target != null && !target.isCustom) " (built-in, restorable)" else ""}")
        saveFeeds(next); removeArticlesForFeed(id)
    }
    suspend fun toggleFeed(id: String, enabled: Boolean) {
        val target = feedsFlow.first().firstOrNull { it.id == id } ?: return
        if (enabled && !target.isCustom) {
            val allowed = settingsFlow.first().languageCodes.toSet()
            if (target.lang.lowercase(Locale.US).take(2) !in allowed) {
                PressLog.i("settings", "Feed enable blocked · ${target.name}: ${target.lang} is not on the language shortlist")
                return
            }
        }
        saveFeeds(feedsFlow.first().map { if (it.id == id) it.copy(enabled = enabled, dismissed = if (enabled) false else it.dismissed) else it })
        PressLog.i("settings", "Feed ${if (enabled) "enabled" else "disabled"} · $target.name")
    }

    /**
     * Turns on built-in feeds for languages the user just shortlisted. Custom feeds, dismissed feeds
     * and feeds the user already had enabled are left untouched.
     */
    suspend fun enableLanguageFeeds(codes: Collection<String>): Int = withContext(Dispatchers.IO) {
        val wanted = codes.map { it.trim().lowercase(Locale.US).take(2) }.filter { it.isNotBlank() }.toSet()
        if (wanted.isEmpty()) return@withContext 0
        val cur = feedsFlow.first()
        val enableIds = cur.filter { !it.isCustom && !it.dismissed && !it.enabled && it.lang.lowercase(Locale.US).take(2) in wanted }.map { it.id }.toSet()
        if (enableIds.isEmpty()) return@withContext 0
        saveFeeds(cur.map { if (it.id in enableIds) it.copy(enabled = true) else it })
        PressLog.i("catalog", "Enabled ${enableIds.size} built-in feed(s) for ${wanted.joinToString(",")}")
        enableIds.size
    }

    /** Doctor: whether playback notifications can be shown (Android 13+ runtime permission). */
    fun notificationPermissionSummary(): String = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) "granted" else "NOT granted (playback notification hidden; Android 13+ Settings → Apps → Planetary Press → Notifications)"
        } else "granted (not required before Android 13)"
    }.getOrDefault("unknown")

    /**
     * Merges the bundled catalog into the user's library. With [restoreRemoved] true (the Settings
     * "Restore built-in catalog" button) built-in feeds the user removed come back; otherwise removed
     * feeds stay removed and only new/missing catalog entries are added.
     */
    suspend fun mergeCatalog(restoreRemoved: Boolean = false) = withContext(Dispatchers.IO) {
        val bundled = loadBundledCatalog()
        val allowed = settingsFlow.first().languageCodes.toSet()
        val cur = feedsFlow.first().toMutableList()
        val byUrl = cur.associateBy { it.url.lowercase() }.toMutableMap()
        var changed = false
        for (f in bundled) {
            val k = f.url.lowercase()
            val existing = byUrl[k]
            val langOn = f.lang.lowercase(Locale.US).take(2) in allowed
            if (existing == null) {
                val fresh = f.copy(enabled = f.enabled && langOn, dismissed = false)
                cur.add(fresh); byUrl[k] = fresh; changed = true
            } else {
                var updated = existing
                if (existing.tags.isEmpty() && f.tags.isNotEmpty()) updated = updated.copy(tags = f.tags, tardisId = f.tardisId)
                if (!existing.isCustom) {
                    if (restoreRemoved && existing.dismissed) updated = updated.copy(dismissed = false, enabled = langOn)
                    if (updated.enabled && !langOn) updated = updated.copy(enabled = false)
                }
                if (updated != existing) {
                    val idx = cur.indexOfFirst { it.url.equals(k, true) }
                    if (idx >= 0) { cur[idx] = updated; byUrl[k] = updated; changed = true }
                }
            }
        }
        if (changed) saveFeeds(cur)
        PressLog.i("catalog", if (changed) "Catalog merged from bundled catalog${if (restoreRemoved) " (restored removed built-ins)" else ""}" else "Catalog already up to date")
        changed
    }

    suspend fun importOpml(uriText: String): Int = withContext(Dispatchers.IO) {
        val entries = parseOpml(uriText)
        var added = 0
        val cur = feedsFlow.first().toMutableList()
        val allowed = settingsFlow.first().languageCodes.toSet()
        for (e in entries) {
            val norm = normalizeUrl(e.url) ?: continue
            val idx = cur.indexOfFirst { it.url.equals(norm, true) }
            if (idx < 0) {
                cur.add(
                    Feed(
                        name = e.name.ifBlank { guessName(norm) }, url = norm, group = e.group.ifBlank { "Imported" },
                        kind = e.kind, lang = PressLanguages.find(e.lang)?.code ?: "en", isCustom = true, enabled = true,
                    )
                )
                added++
            } else {
                // Importing a feed that is already in the library restores it if it was removed or switched off.
                val ex = cur[idx]
                if (ex.dismissed || !ex.enabled) {
                    cur[idx] = ex.copy(dismissed = false, enabled = ex.isCustom || ex.lang.lowercase(Locale.US).take(2) in allowed)
                    added++
                } else if (ex.isCustom && (ex.kind != e.kind || ex.lang != (PressLanguages.find(e.lang)?.code ?: ex.lang))) {
                    cur[idx] = ex.copy(kind = e.kind, lang = PressLanguages.find(e.lang)?.code ?: ex.lang)
                }
            }
        }
        if (added > 0) saveFeeds(cur)
        PressLog.i("settings", "OPML import · $added new/restored feed(s) from ${entries.size} entries")
        added
    }

    suspend fun exportOpml(): String = withContext(Dispatchers.IO) {
        val feeds = feedsFlow.first().filter { !it.dismissed }
        PressLog.i("settings", "OPML export · ${feeds.size} feeds")
        buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<opml version=\"2.0\"><head><title>Tricklenet Planetary Press feeds</title></head><body>\n")
            feeds.groupBy { it.group.ifBlank { "My feeds" } }.forEach { (group, list) ->
                append("  <outline text=\"${esc(group)}\" title=\"${esc(group)}\">\n")
                list.forEach { f ->
                    append("    <outline type=\"rss\" text=\"${esc(f.name)}\" title=\"${esc(f.name)}\" xmlUrl=\"${esc(f.url)}\"")
                    append(" tricklenetKind=\"${if (f.kind == FeedKind.PODCAST) "podcast" else "article"}\"")
                    append(" tricklenetLang=\"${esc(f.lang)}\" tricklenetGroup=\"${esc(f.group)}\"")
                    append(" tricklenetEnabled=\"${f.enabled}\"/>\n")
                }
                append("  </outline>\n")
            }
            append("</body></opml>\n")
        }
    }

    // ---- TARDIS v4.0.6 Press reader mode (rule-aware extraction + byte-savings telemetry) ----

    suspend fun fetchArticleText(url: String, hint: String = ""): ArticleText? = withContext(Dispatchers.IO) {
        val clean = normalizeUrl(url) ?: return@withContext null
        val req = Request.Builder().url(clean)
            .header("User-Agent", "Mozilla/5.0 TARDIS-Press/4.0")
            .header("Accept", "text/html, application/xhtml+xml, text/plain;q=0.9, */*;q=0.5")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val (body, ctCharset) = readCapped(resp, 1_500_000)
            val rawBytes = body.size.toLong()
            val charset = detectHtmlCharset(body, ctCharset)
            val doc = String(body, charset)
            val extracted = extractReadable(doc, hint)
            if (extracted.text.length < 80) {
                PressLog.e("reader", "No readable text at ${clean.take(120)}")
                return@withContext null
            }
            val textBytes = extracted.text.toByteArray(Charsets.UTF_8).size.toLong()
            val saved = ((1.0 - textBytes.toDouble() / rawBytes.coerceAtLeast(1L)) * 100.0).toInt().coerceAtLeast(0)
            val words = extracted.text.split(Regex("\\s+")).count { it.isNotBlank() }
            ArticleText(
                title = extracted.title,
                text = extracted.text,
                words = words,
                readMins = maxOf(1, words / 200),
                rawBytes = rawBytes,
                textBytes = textBytes,
                savedPct = saved,
                ruleMatched = extracted.rule,
            )
        }
    }

    private fun detectHtmlCharset(bytes: ByteArray, ctCharset: String?): Charset {
        val head = String(bytes, 0, minOf(1024, bytes.size), Charsets.ISO_8859_1)
        val declared = Regex("""<meta[^>]+charset\s*=\s*["']?([A-Za-z0-9_.-]+)""", RegexOption.IGNORE_CASE)
            .find(head)?.groupValues?.get(1)
        return runCatching { Charset.forName(declared ?: ctCharset ?: "UTF-8") }.getOrDefault(Charsets.UTF_8)
    }

    private class Extracted(val title: String, val text: String, val rule: String)

    /**
     * Rule-aware reader extraction with intelligent filtering:
     * 1. strips page chrome and promotional/related/social blocks (also nested inside the article),
     * 2. scores every candidate container ([article], [main], content selectors, whole page) and keeps the
     *    one with the most *relevant* prose instead of blindly trusting the first [article] tag,
     * 3. keeps paragraphs that relate to the headline (or are substantial on their own) and drops nav,
     *    cookie, newsletter, "related articles" and link-dump noise.
     */
    private fun extractReadable(html: String, hint: String = ""): Extracted {
        val title = Regex("""(?is)<title[^>]*>(.*?)</title>""").find(html)?.groupValues?.get(1)
            ?.let { cleanText(it) }.orEmpty()
        var doc = html.replace(Regex("(?is)<!--.*?-->"), " ")
        doc = doc.replace(
            Regex("""(?is)<(script|style|noscript|svg|iframe|object|embed|canvas|nav|header|footer|aside|form|figure|figcaption|template|button|select)[^>]*>.*?</\1>"""),
            " "
        )
        // Drop page chrome / promos that often sit *inside* the article container.
        doc = doc.replace(
            Regex("""(?is)<(div|section|ul|ol|p|span)\b[^>]*(?:class|id|role|data-testid|aria-label)=["'][^"']*(?:related|share|sharing|social|promo|newsletter|sidebar|comment|breadcrumb|advert|sponsor|recommend|popular|trending|outbrain|taboola|paywall|cookie|consent|banner|subscribe|signup|sign-up|read-?more|more-stories|also-read|partner-content|widget)[^"']*["'][^>]*>.*?</\1>"""),
            " "
        )
        val titleKeys = keywords(title + " " + hint)
        val candidates = mutableListOf<Pair<String, String>>()
        Regex("""(?is)<article\b[^>]*>(.*?)</article>""").findAll(doc).forEach { candidates.add("article" to it.groupValues[1]) }
        Regex("""(?is)<main\b[^>]*>(.*?)</main>""").findAll(doc).forEach { candidates.add("main" to it.groupValues[1]) }
        Regex("""(?is)<(?:div|section)\b[^>]+(?:class|id|role|itemprop)=["'][^"']*(?:article-?body|story-?body|entry-?content|post-?content|article-?content|main-?content|story-?content|article__body|rich-text|prose)["'][^>]*>(.*?)</(?:div|section)>""", RegexOption.IGNORE_CASE)
            .findAll(doc).forEach { candidates.add("selector" to it.groupValues[1]) }
        candidates.add("body" to doc)
        var bestRule = "body"; var bestParas: List<String> = emptyList(); var bestScore = 0
        for ((rule, fragment) in candidates) {
            val paras = relevantParagraphs(fragment, titleKeys)
            val total = paras.sumOf { it.length }
            if (total < 140) continue
            // Prefer semantic containers on ties, but never let a tiny first card beat the real body.
            val score = total + if (rule == "article" || rule == "selector") 80 else if (rule == "main") 40 else 0
            if (score > bestScore) { bestScore = score; bestRule = rule; bestParas = paras }
        }
        val text = bestParas.joinToString("\n\n").take(20_000).trim()
        if (text.isEmpty()) {
            // Last resort: whatever readable text exists, minus obvious boilerplate.
            val fallback = cleanText(doc).split(Regex("\\n+")).map { it.trim() }
                .filter { isArticleParagraph(it) }.distinct().joinToString("\n\n").take(20_000).trim()
            return Extracted(title, fallback, "generic")
        }
        return Extracted(title, text, if (bestRule == "body") "generic" else bestRule)
    }

    /** Paragraphs from a candidate fragment, cleaned and relevance-gated against the headline keywords. */
    private fun relevantParagraphs(fragment: String, titleKeys: Set<String>): List<String> {
        val raw: List<String> = if (Regex("(?i)<p[\\s>]").containsMatchIn(fragment)) {
            Regex("""(?is)<p\b[^>]*>(.*?)</p>""").findAll(fragment).map { cleanText(it.groupValues[1]) }.toList()
        } else {
            cleanText(fragment).split(Regex("\\n+"))
        }
        val paras = raw.map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }.filter { isArticleParagraph(it) }
        val kept = mutableListOf<String>()
        val seen = HashSet<String>()
        for ((i, p) in paras.withIndex()) {
            if (!seen.add(p.lowercase().take(120))) continue
            val keys = keywords(p)
            val overlap = keys.count { it in titleKeys }
            val substantial = keys.size >= 22 || p.length >= 220
            // The lede can be general, but later paragraphs must connect to the story or stand on their own.
            if (i >= 2 && overlap == 0 && !substantial) continue
            if (kept.isNotEmpty() && overlap == 0 && keys.size < 6) continue
            kept.add(p)
            if (kept.size >= 60) break
        }
        // Never let the relevance gate empty a real article page: fall back to the first clean paragraphs.
        return if (kept.sumOf { it.length } >= 140) kept else paras.take(6)
    }

    private fun isArticleParagraph(p: String): Boolean {
        if (p.length < 45 || p.length > 4000) return false
        if (p.length < 80 && p.count { it == '.' } == 0) return false
        if (BOILERPLATE_RE.containsMatchIn(p)) return false
        if (p.count { it == '|' } >= 2 || '»' in p) return false
        val letters = p.count { it.isLetter() }
        if (letters < p.length * 0.45) return false
        return true
    }

    /** Lightweight keyword set: words of 4+ letters minus stopwords, plus CJK bigrams (no spaces in CJK). */
    private fun keywords(text: String): Set<String> {
        val out = HashSet<String>()
        for (m in Regex("[\\p{L}\\p{N}']+").findAll(text.lowercase())) {
            val w = m.value
            if (w.length >= 4 && w.length <= 24 && w !in STOP_WORDS && w.any { it.isLetter() }) out.add(w)
        }
        for (m in Regex("[\\u3040-\\u30ff\\u3400-\\u4dbf\\u4e00-\\u9fff\\uac00-\\ud7af]{2,}").findAll(text)) {
            val s = m.value
            for (i in 0 until s.length - 1) out.add(s.substring(i, i + 2))
        }
        return out
    }

    suspend fun saveArticleText(articleId: String, result: ArticleText): Boolean = withContext(Dispatchers.IO) {
        var found = false
        context.pressDataStore.edit { prefs ->
            val list = parseArticles(prefs[KEY_ARTICLES] ?: "[]").map { a ->
                if (a.id == articleId) {
                    found = true
                    a.copy(
                        text = result.text,
                        fullTextFetched = true,
                        rawBytes = result.rawBytes,
                        savedPct = result.savedPct,
                        words = result.words,
                        readMins = result.readMins,
                    )
                } else a
            }
            prefs[KEY_ARTICLES] = JSONArray(list.map { it.toJson() }).toString()
        }
        found
    }

    fun exportTxt(article: Article): String = buildString {
        append(article.title).append('\n')
        append(article.feedName).append(" · ").append(article.link).append("\n\n")
        append(article.text.ifBlank { article.summary })
        append("\n\n— Tricklenet Planetary Press\n")
    }

    fun exportEpub(article: Article): ByteArray {
        val title = article.title.ifBlank { "Planetary Press story" }
        val xhtmlBody = article.text.ifBlank { article.summary }.ifBlank { title }
            .split(Regex("\\n\\s*"))
            .filter { it.isNotBlank() }
            .joinToString("\n") { "<p>${xesc(it)}</p>" }
        val xhtml = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html><html xmlns="http://www.w3.org/1999/xhtml"><head><title>${xesc(title)}</title></head><body><h1>${xesc(title)}</h1><p class="meta">${xesc(article.feedName)} · ${xesc(article.link)}</p>$xhtmlBody</body></html>"""
        val opf = """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="uid"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="uid">press-${xesc(article.id)}</dc:identifier><dc:title>${xesc(title)}</dc:title><dc:creator>${xesc(article.author.ifBlank { "Tricklenet Planetary Press" })}</dc:creator><dc:language>${xesc(article.lang)}</dc:language></metadata><manifest><item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/><item id="body" href="article.xhtml" media-type="application/xhtml+xml"/></manifest><spine toc="ncx"><itemref idref="body"/></spine></package>"""
        val ncx = """<?xml version="1.0" encoding="UTF-8"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><head><meta name="dtb:uid" content="press-${xesc(article.id)}"/></head><docTitle><text>${xesc(title)}</text></docTitle><navMap><navPoint id="p1" playOrder="1"><navLabel><text>${xesc(title)}</text></navLabel><content src="article.xhtml"/></navPoint></navMap></ncx>"""
        val container = """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>"""
        return ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zip ->
                val mime = "application/epub+zip".toByteArray(Charsets.US_ASCII)
                val mimeEntry = ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = mime.size.toLong()
                    compressedSize = mime.size.toLong()
                    crc = CRC32().apply { update(mime) }.value
                }
                zip.putNextEntry(mimeEntry); zip.write(mime); zip.closeEntry()
                for ((path, content) in listOf("META-INF/container.xml" to container, "OEBPS/content.opf" to opf, "OEBPS/toc.ncx" to ncx, "OEBPS/article.xhtml" to xhtml)) {
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            baos.toByteArray()
        }
    }
    private fun xesc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun esc(s: String) = s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;")

    // Preserve an already-fetched reader-mode article body when the feed refreshes its shorter RSS text.
    private fun mergeRefreshed(existing: Article, fresh: Article): Article = existing.copy(
        title = fresh.title,
        summary = fresh.summary,
        text = if (existing.fullTextFetched) existing.text else fresh.text.ifBlank { existing.text },
        audioUrl = fresh.audioUrl ?: existing.audioUrl,
        imageUrl = fresh.imageUrl ?: existing.imageUrl,
        published = if (fresh.published > 0) fresh.published else existing.published,
    )

    suspend fun refreshAll(force: Boolean = false): RefreshReport = withContext(Dispatchers.IO) {
        val settings = settingsFlow.first()
        // Manual sync (force = true) always runs; the Wi-Fi rule only guards non-forced/background refreshes.
        if (!force && settings.wifiOnlyRefresh && !onUnmeteredNetwork()) {
            PressLog.i("sync", "Skipped: Wi-Fi-only refresh is on and network is metered")
            return@withContext RefreshReport(0, 0, 0, 0, "Wi-Fi only refresh is on — connect to Wi-Fi or change Settings")
        }
        val allowed = settings.languageCodes.toSet()
        // Hard language gate: built-in feeds for languages not on the user's shortlist are never fetched,
        // even if a stale enabled flag survived from an older build.
        val feeds = feedsFlow.first().filter { it.enabled && !it.dismissed && (it.isCustom || it.lang.lowercase(Locale.US).take(2) in allowed) }
        val skipped = feedsFlow.first().count { it.enabled && !it.dismissed } - feeds.size
        PressLog.i("sync", "Refresh start · ${feeds.size} enabled feeds" + (if (skipped > 0) " ($skipped skipped: language off shortlist)" else "") + " · mode=${settings.dataMode.name}")
        val curArticles = articlesFlow.first().toMutableList()
        val byId = curArticles.associateBy { it.id }.toMutableMap()
        var ok = 0; var fail = 0; var added = 0; var bytes = 0L
        val updatedFeeds = feedsFlow.first().toMutableList()
        // Bounded parallelism keeps 2G/unstable links responsive without hammering the network.
        val gate = Semaphore(settings.dataMode.parallelism)
        val results = coroutineScope {
            feeds.map { feed ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val res = if (!force && !breakerAllows(feed.url)) {
                            FetchResult(error = "Backed off (dead feed)")
                        } else fetchFeed(feed, settings, force)
                        feed to res
                    }
                }
            }.awaitAll()
        }
        for ((feed, res0) in results) {
            val idx = updatedFeeds.indexOfFirst { it.id == feed.id }
            // If local articles were cleared but the server still answers 304, re-fetch unconditionally once.
            val res = if (!force && res0.notModified && curArticles.none { it.feedId == feed.id }) {
                fetchFeed(feed, settings, true)
            } else res0
            if (res.error == null) {
                ok++; bytes += res.bytes
                if (erroredFeedIds.contains(feed.id) && recoveredLogged.add(feed.id)) {
                    PressLog.i("feed", "${feed.name}: recovered (sync OK after earlier failure)")
                }
                val keepIds = mutableSetOf<String>()
                for (a in res.articles) {
                    keepIds.add(a.id)
                    val existing = byId[a.id]
                    if (existing == null) { byId[a.id] = a; added++ }
                    else byId[a.id] = mergeRefreshed(existing, a)
                }
                if (idx >= 0) updatedFeeds[idx] = updatedFeeds[idx].copy(lastFetched = System.currentTimeMillis(), lastSuccess = System.currentTimeMillis(), lastError = null, etag = res.etag ?: feed.etag, lastModified = res.lastModified ?: feed.lastModified, bytesFetched = feed.bytesFetched + res.bytes)
            } else {
                if (res.notModified) {
                    ok++
                    if (idx >= 0) updatedFeeds[idx] = updatedFeeds[idx].copy(lastFetched = System.currentTimeMillis(), lastError = null)
                } else {
                    fail++
                    erroredFeedIds.add(feed.id)
                    PressLog.e("feed", "${feed.name}: ${res.error}")
                    if (idx >= 0) updatedFeeds[idx] = updatedFeeds[idx].copy(lastFetched = System.currentTimeMillis(), lastError = res.error)
                }
            }
        }
        // trim per-feed to 60, global to 600, prefer unread/saved
        val merged = byId.values.sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }
            .groupBy { it.feedId }.flatMap { (_, list) -> list.sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }.take(60) }
            .sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }
            .let { list ->
                val saved = list.filter { it.saved }.take(200)
                val rest = list.filterNot { it.saved }.take(400)
                (saved + rest).distinctBy { it.id }.sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }
            }
        saveFeeds(updatedFeeds)
        context.pressDataStore.edit { it[KEY_ARTICLES] = JSONArray(merged.map { a -> a.toJson() }).toString() }
        // Prefetch a handful of tiny thumbnails so the next offline/low-network scroll is instant.
        if (ok > 0) runCatching { prefetchThumbnails(merged, settings) }
        PressLog.i("sync", "Refresh done · ok=$ok fail=$fail new=$added · ${bytes / 1024} KB")
        RefreshReport(ok, fail, added, bytes)
    }

    suspend fun refreshFeed(feedId: String, force: Boolean = true): RefreshReport = withContext(Dispatchers.IO) {
        val settings = settingsFlow.first()
        if (!force && settings.wifiOnlyRefresh && !onUnmeteredNetwork()) {
            PressLog.i("sync", "Skipped feed refresh: Wi-Fi-only is on and network is metered")
            return@withContext RefreshReport(0, 0, 0, 0, "Wi-Fi only refresh is on — connect to Wi-Fi or change Settings")
        }
        val feed = feedsFlow.first().find { it.id == feedId } ?: return@withContext RefreshReport(0,1,0,0, "Feed not found")
        val allowed = settings.languageCodes.toSet()
        if (!feed.isCustom && feed.lang.lowercase(Locale.US).take(2) !in allowed) {
            PressLog.i("sync", "Skipped feed refresh: ${feed.name} (${feed.lang} is not on the language shortlist)")
            return@withContext RefreshReport(0, 1, 0, 0, "${PressLanguages.englishName(feed.lang)} is not on your language shortlist — add it in Settings → Languages")
        }
        var res = fetchFeed(feed, settings, force)
        val updatedFeeds = feedsFlow.first().toMutableList()
        val idx = updatedFeeds.indexOfFirst { it.id == feed.id }
        val articles = articlesFlow.first().toMutableList().associateBy { it.id }.toMutableMap()
        if (res.notModified && articles.values.none { it.feedId == feed.id }) {
            res = fetchFeed(feed, settings, true)
        }
        var added = 0
        if (res.error == null) {
            for (a in res.articles) {
                val ex = articles[a.id]
                if (ex == null) { articles[a.id] = a; added++ } else articles[a.id] = mergeRefreshed(ex, a)
            }
            if (idx >= 0) updatedFeeds[idx] = updatedFeeds[idx].copy(lastFetched=System.currentTimeMillis(), lastSuccess=System.currentTimeMillis(), lastError=null, etag=res.etag?:feed.etag, lastModified=res.lastModified?:feed.lastModified, bytesFetched=feed.bytesFetched+res.bytes)
        } else if (res.notModified) {
            if (idx >= 0) updatedFeeds[idx] = updatedFeeds[idx].copy(lastFetched=System.currentTimeMillis(), lastError=null)
        } else {
            erroredFeedIds.add(feed.id)
            PressLog.e("feed", "${feed.name}: ${res.error}")
            if (idx >= 0) updatedFeeds[idx] = updatedFeeds[idx].copy(lastFetched=System.currentTimeMillis(), lastError=res.error)
        }
        if (res.error == null && erroredFeedIds.contains(feed.id) && recoveredLogged.add(feed.id)) {
            PressLog.i("feed", "${feed.name}: recovered (sync OK after earlier failure)")
        }
        saveFeeds(updatedFeeds)
        context.pressDataStore.edit { it[KEY_ARTICLES] = JSONArray(articles.values.sortedByDescending { a -> a.published.takeIf{p->p>0}?:a.fetchedAt }.take(600).map { a -> a.toJson() }).toString() }
        PressLog.i("sync", "Feed refresh ${feed.name} · new=$added" + (res.error?.let { " · error=$it" } ?: ""))
        RefreshReport(if (res.error == null || res.notModified) 1 else 0, if (res.error != null && !res.notModified) 1 else 0, added, res.bytes, res.error)
    }

    private data class FetchResult(val articles: List<Article> = emptyList(), val etag: String? = null, val lastModified: String? = null, val bytes: Long = 0, val notModified: Boolean = false, val error: String? = null)

    private fun fetchFeed(feed: Feed, settings: PressSettings, force: Boolean): FetchResult {
        val urls = listOf(feed.url) + feed.fallbacks
        var lastErr: String? = null
        for (u in urls) {
            val r = fetchFeedUrl(feed, u, settings, force)
            if (r.error == null || r.notModified) return r
            lastErr = r.error
        }
        return FetchResult(error = lastErr ?: "failed")
    }

    private fun readCapped(resp: okhttp3.Response, maxBytes: Int = 2 * 1024 * 1024): Pair<ByteArray, String?> {
        val body = resp.body ?: return ByteArray(0) to null
        val src = body.source()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16384)
        var total = 0
        while (true) {
            val n = src.read(buf)
            if (n == -1) break
            total += n
            if (total > maxBytes) throw IOException("Response exceeded ${maxBytes / 1024} KB limit")
            out.write(buf, 0, n)
        }
        return out.toByteArray() to body.contentType()?.charset()?.name()
    }

    private fun detectXmlCharset(bytes: ByteArray, ctCharset: String?): Charset {
        val head = String(bytes, 0, minOf(256, bytes.size), Charsets.ISO_8859_1)
        val declared = Regex("""encoding\s*=\s*["']([A-Za-z0-9_.-]+)["']""", RegexOption.IGNORE_CASE)
            .find(head)?.groupValues?.get(1)
        return runCatching { Charset.forName(declared ?: ctCharset ?: "UTF-8") }.getOrDefault(Charsets.UTF_8)
    }

    private fun fetchFeedUrl(feed: Feed, url: String, settings: PressSettings, force: Boolean): FetchResult {
        val maxAttempts = settings.dataMode.maxAttempts
        var lastErr = "network error"
        for (attempt in 0 until maxAttempts) {
            lastErr = try {
                val req = Request.Builder().url(url)
                    .header("User-Agent", "Mozilla/5.0 TARDIS-Press/4.0 (TricklenetPlanetaryPress/1.1)")
                    .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                    .apply {
                        if (!force) {
                            feed.etag?.let { header("If-None-Match", it) }
                            feed.lastModified?.let { header("If-Modified-Since", it) }
                        }
                    }.build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 304) {
                        breakerOk(feed.url)
                        return FetchResult(notModified = true, etag = feed.etag, lastModified = feed.lastModified)
                    }
                    if (!resp.isSuccessful) return FetchResult(error = "HTTP ${resp.code}")
                    val (body, ctCharset) = readCapped(resp)
                    val bytes = body.size.toLong()
                    val text = String(body, detectXmlCharset(body, ctCharset))
                    val parsed = parseFeedXml(feed, text, settings)
                    breakerOk(feed.url)
                    return FetchResult(parsed, resp.header("ETag"), resp.header("Last-Modified"), bytes, false, null)
                }
            } catch (e: Exception) {
                e.message?.take(80) ?: "network error"
            }
            if (attempt + 1 < maxAttempts) Thread.sleep(400)
        }
        breakerFail(feed.url)
        return FetchResult(error = lastErr)
    }

    private fun parseFeedXml(feed: Feed, xml: String, settings: PressSettings): List<Article> {
        val isAtom = xml.contains("<feed") && xml.contains("<entry")
        val blocks = if (isAtom) extractBlocks(xml, "entry") else extractBlocks(xml, "item")
        val out = mutableListOf<Article>()
        for (b in blocks.take(settings.dataMode.maxItems + 10)) {
            val title = decodeXml(tagText(b, "title")).ifBlank { "(untitled)" }
            val link = if (isAtom) {
                attrInTag(b, "link", "href", """rel=["']?alternate["']?""") ?: attrInTag(b, "link", "href", null)
            } else {
                tagText(b, "link").ifBlank { null }
            } ?: tagText(b, "guid").ifBlank { null } ?: continue
            val guid = tagText(b, "guid").ifBlank { null } ?: tagText(b, "id").ifBlank { null } ?: link
            val pub = parseDate(tagText(b, "pubDate").ifBlank { null } ?: tagText(b, "published").ifBlank { null } ?: tagText(b, "updated").ifBlank { null } ?: tagText(b, "dc:date").ifBlank { null })
            val author = tagText(b, "name").ifBlank { tagText(b, "author") }.ifBlank { tagText(b, "dc:creator") }.trim()
            val rawHtml = tagText(b, "content:encoded").ifBlank { tagText(b, "content") }.ifBlank { tagText(b, "description") }.ifBlank { tagText(b, "summary") }
            val clean = cleanText(rawHtml)
            val summary = clean.take(420).trim()
            val audio = attrInTag(b, "enclosure", "url", """type=["']?audio""")
                ?: Regex("""<enclosure[^>]+url=["']([^"']+\.(?:mp3|m4a|aac|ogg|opus)(?:\?[^"']*)?)["']""", RegexOption.IGNORE_CASE).find(b)?.groupValues?.get(1)
                ?: if (isAtom) attrInTag(b, "link", "href", """rel=["']?enclosure["']?""") else null
            val podcastFeed = feed.kind == FeedKind.PODCAST || feed.group.equals("Podcasts", true) || feed.tags.any { it.equals("podcasts", true) }
            // Podcast feeds sometimes carry text-only announcements; only real episodes belong in the show list.
            if (podcastFeed && audio.isNullOrBlank()) continue
            val duration = parseDuration(tagText(b, "itunes:duration").ifBlank { null })
            val image = extractImageUrl(b, rawHtml)
            val id = stableId(feed.url, guid)
            val fullText = buildArticleText(title, clean, summary)
            out.add(Article(id=id, feedId=feed.id, feedName=feed.name, title=title, link=link.trim(), author=author, published=pub, summary=summary, text=fullText, audioUrl=audio?.trim(), durationSec=duration, imageUrl=image, lang=feed.lang))
        }
        return out.sortedByDescending { it.published }.take(settings.dataMode.maxItems)
    }

    /** Pull the best story thumbnail from media:* fields, enclosures or inline HTML. */
    private fun extractImageUrl(block: String, rawHtml: String): String? {
        fun cleanUrl(u: String?): String? {
            val v = u?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val abs = when {
                v.startsWith("http://") || v.startsWith("https://") -> v
                v.startsWith("//") -> "https:$v"
                else -> return null
            }
            val lower = abs.lowercase()
            if (lower.endsWith(".svg") || lower.contains("pixel") || lower.contains("feedburner") || lower.contains("doubleclick")) return null
            return abs
        }
        fun attr(attrs: String, name: String): String? =
            Regex("""\b$name=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.let { decodeXml(it) }

        // media:thumbnail, itunes:image
        Regex("""<(?:media:thumbnail|itunes:image)\b([^>]*)/?>""", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            cleanUrl(attr(m.groupValues[1], "url") ?: attr(m.groupValues[1], "href"))?.let { return it }
        }
        // media:content / enclosure: accept image medium/type or image-like file extension
        Regex("""<(?:media:content|enclosure)\b([^>]*)/?>""", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            val attrs = m.groupValues[1]
            val u = attr(attrs, "url") ?: return@forEach
            val type = attr(attrs, "type").orEmpty().lowercase()
            val medium = attr(attrs, "medium").orEmpty().lowercase()
            val lower = u.lowercase().substringBefore('?')
            val looksImage = type.startsWith("image/") || medium == "image" ||
                Regex("""\.(?:jpe?g|png|webp|gif|avif|bmp)$""").containsMatchIn(lower)
            if (looksImage) cleanUrl(u)?.let { return it }
        }
        // Atom link rel=enclosure with image type
        Regex("""<link\b([^>]*)/?>""", RegexOption.IGNORE_CASE).findAll(block).forEach { m ->
            val attrs = m.groupValues[1]
            val rel = attr(attrs, "rel").orEmpty().lowercase()
            val type = attr(attrs, "type").orEmpty().lowercase()
            if (rel == "enclosure" && type.startsWith("image/")) cleanUrl(attr(attrs, "href"))?.let { return it }
        }
        // Inline <img> in content:encoded/description (including escaped HTML)
        val html = rawHtml.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        Regex("""<img\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE).findAll(html).forEach { m ->
            cleanUrl(m.groupValues[1])?.let { return it }
        }
        return null
    }

    private fun extractBlocks(xml: String, tag: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        val open = "<$tag"
        val close = "</$tag>"
        while (i < xml.length) {
            val s = xml.indexOf(open, i); if (s < 0) break
            val e = xml.indexOf(close, s); if (e < 0) break
            out.add(xml.substring(s, e + close.length))
            i = e + close.length
            if (out.size > 80) break
        }
        return out
    }
    private fun tagText(block: String, tag: String): String {
        val r = Regex("""<$tag\b[^>]*>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</$tag>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(block) ?: return ""
        return decodeXml(r.groupValues[1].trim())
    }
    private fun attrInTag(block: String, tag: String, attr: String, mustContain: String?): String? {
        val tagRe = Regex("""<$tag\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
        for (m in tagRe.findAll(block)) {
            val attrs = m.groupValues[1]
            if (mustContain != null && !Regex(mustContain, RegexOption.IGNORE_CASE).containsMatchIn(attrs)) continue
            val v = Regex("""$attr=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
            if (!v.isNullOrBlank()) return decodeXml(v)
        }
        return null
    }
    private fun decodeXml(s: String): String = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace(Regex("&#(\\d+);")) { runCatching { it.groupValues[1].toInt().toChar().toString() }.getOrDefault(it.value) }
        .trim()

    /**
     * Build the spoken/displayed body for an item from its feed description. Feed descriptions are noisy
     * (promos, "read more", links, cross-sells), so paragraphs are cleaned and relevance-gated against
     * the headline; when nothing survives, the summary is used as a short fallback rather than garbage.
     */
    private fun buildArticleText(title: String, body: String, summary: String): String {
        val main = body.ifBlank { summary }.trim()
        val stripped = main
            .replace(Regex("(?i)continue reading.*?(\\n|$)"), " ")
            .replace(Regex("(?i)(read|learn) more\\s*[:\\-–—]?.*?(\\n|$)"), " ")
            .replace(Regex("(?i)subscribe (to|now|today|for).*?(\\n|$)"), " ")
            .replace(Regex("(?i)the post .{0,120} appeared first on .*"), " ")
            .replace(Regex("https?://\\S+"), " ")
        val titleKeys = keywords(title)
        val paras = stripped.split(Regex("\\n+")).map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
        val kept = paras.filter { p ->
            !BOILERPLATE_RE.containsMatchIn(p) && p.length >= 20 && (keywords(p).any { it in titleKeys } || paras.size == 1)
        }
        var cleaned = kept.joinToString(" ").trim()
        if (cleaned.length < 60) {
            cleaned = summary.replace(Regex("https?://\\S+"), " ").replace(Regex("\\s+"), " ").trim().take(420)
        }
        if (cleaned.isNotEmpty() && BOILERPLATE_RE.containsMatchIn(cleaned) && cleaned.length < 140) cleaned = ""
        val lead = title.trim().removeSuffix(".")
        return if (cleaned.isBlank()) lead + "." else "$lead. $cleaned".take(6000)
    }

    private fun cleanText(htmlOrText: String): String {
        if (htmlOrText.isBlank()) return ""
        var t = htmlOrText
        t = t.replace(Regex("(?is)<!\\[CDATA\\[(.*?)\\]\\]>")) { it.groupValues[1] }
        t = t.replace(Regex("(?is)<script.*?</script>"), " ")
        t = t.replace(Regex("(?is)<style.*?</style>"), " ")
        t = t.replace(Regex("(?is)<(br|p|div|li|h\\d|tr|blockquote)[^>]*/?>"), "\n")
        t = t.replace(Regex("<[^>]+>"), " ")
        t = decodeXml(t)
        t = t.replace('\u00A0', ' ').replace(Regex("[ \\t]+"), " ")
        t = t.replace(Regex(" *\\n *"), "\n").replace(Regex("\\n{3,}"), "\n\n")
        return t.trim()
    }

    private fun parseDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val fmts = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (p in fmts) {
            try {
                val sdf = SimpleDateFormat(p, Locale.ENGLISH)
                if (!p.contains("Z") && !p.contains("X") && !p.contains("z")) sdf.timeZone = TimeZone.getTimeZone("UTC")
                val d = sdf.parse(raw.trim()) ?: continue
                return d.time
            } catch (_: Exception) {}
        }
        return 0L
    }

    private fun parseDuration(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        val t = raw.trim()
        if (t.all { it.isDigit() }) return t.toIntOrNull() ?: 0
        val parts = t.split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0]*3600 + parts[1]*60 + parts[2]
            2 -> parts[0]*60 + parts[1]
            else -> 0
        }
    }

    fun stableId(feedUrl: String, guid: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update((feedUrl.trim() + "|" + guid.trim()).toByteArray())
        return md.digest().joinToString("") { "%02x".format(it) }.take(24)
    }

    fun normalizeUrl(raw: String): String? {
        var u = raw.trim()
        if (u.isBlank()) return null
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        return runCatching { java.net.URI(u).let { if (it.host.isNullOrBlank()) null else it.toString() } }.getOrNull()
    }
    private fun guessName(url: String): String = runCatching { java.net.URI(url).host?.removePrefix("www.") ?: url }.getOrDefault(url).take(40)

    private fun parseFeeds(json: String): List<Feed> = runCatching {
        val arr = JSONArray(json); (0 until arr.length()).mapNotNull { runCatching { arr.getJSONObject(it).toFeed() }.getOrNull() }
    }.getOrDefault(emptyList())
    private fun parseArticles(json: String): List<Article> = runCatching {
        val arr = JSONArray(json); (0 until arr.length()).mapNotNull { runCatching { arr.getJSONObject(it).toArticle() }.getOrNull() }
    }.getOrDefault(emptyList())

    /**
     * Parses OPML (or a plain list of URLs). Group outlines become the feed group, and our exported
     * tricklenetKind/tricklenetLang/tricklenetGroup attributes keep podcasts and languages intact.
     */
    private fun parseOpml(text: String): List<OpmlEntry> {
        val out = mutableListOf<OpmlEntry>()
        fun attr(attrs: String, name: String): String? =
            Regex("""\b$name=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.let { decodeXml(it) }?.trim()
        var currentGroup = "Imported"
        val outlineRe = Regex("""<outline\b([^>]*?)(/?)>""", RegexOption.IGNORE_CASE)
        var lastEnd = 0
        for (m in outlineRe.findAll(text)) {
            val between = text.substring(lastEnd, m.range.first)
            if (between.contains("</outline>", ignoreCase = true)) { currentGroup = "Imported"; lastEnd = m.range.last + 1 }
            val attrs = m.groupValues[1]
            val selfClosing = m.groupValues[2] == "/" || attrs.trimEnd().endsWith("/")
            val url = attr(attrs, "xmlUrl") ?: attr(attrs, "xmlurl")
            if (url == null) {
                val groupName = attr(attrs, "text") ?: attr(attrs, "title")
                if (!groupName.isNullOrBlank()) currentGroup = groupName
            } else if (url.startsWith("http", ignoreCase = true)) {
                val name = attr(attrs, "title") ?: attr(attrs, "text") ?: ""
                val kind = when (attr(attrs, "tricklenetKind")?.lowercase(Locale.US)) {
                    "podcast" -> FeedKind.PODCAST
                    "article" -> FeedKind.ARTICLE
                    else -> {
                        val t = attr(attrs, "type")?.lowercase(Locale.US) ?: ""
                        if (t == "podcast" || t == "audio") FeedKind.PODCAST else FeedKind.ARTICLE
                    }
                }
                val lang = attr(attrs, "tricklenetLang") ?: attr(attrs, "lang") ?: ""
                val group = attr(attrs, "tricklenetGroup") ?: attr(attrs, "category") ?: currentGroup
                out.add(OpmlEntry(name = name, url = url, group = group.ifBlank { "Imported" }, kind = kind, lang = PressLanguages.find(lang)?.code ?: "en"))
            }
            if (!selfClosing && url == null) { /* group outline stays open until </outline> */ }
            lastEnd = m.range.last + 1
        }
        if (out.isEmpty()) {
            text.lineSequence().forEach { line ->
                val l = line.trim()
                if (l.startsWith("http://") || l.startsWith("https://")) out.add(OpmlEntry(name = guessName(l), url = l, group = "Imported"))
            }
        }
        return out
    }

    suspend fun markListened(id: String, listened: Boolean = true) = markListened(listOf(id), listened)

    /** Marks one story or a whole duplicate group (same news from several providers) as listened. */
    suspend fun markListened(ids: Collection<String>, listened: Boolean = true) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val wanted = ids.toSet()
        context.pressDataStore.edit { prefs ->
            val list = parseArticles(prefs[KEY_ARTICLES] ?: "[]").map { if (it.id in wanted) it.copy(listened = listened) else it }
            prefs[KEY_ARTICLES] = JSONArray(list.map { it.toJson() }).toString()
        }
    }
    suspend fun toggleSaved(id: String) = withContext(Dispatchers.IO) {
        context.pressDataStore.edit { prefs ->
            val list = parseArticles(prefs[KEY_ARTICLES] ?: "[]").map { if (it.id == id) it.copy(saved = !it.saved) else it }
            prefs[KEY_ARTICLES] = JSONArray(list.map { it.toJson() }).toString()
        }
    }
    suspend fun saveProgress(p: PlaybackProgress) = context.pressDataStore.edit {
        it[KEY_PROGRESS] = JSONObject().apply { put("articleId", p.articleId); put("sentenceIndex", p.sentenceIndex); put("audioPosMs", p.audioPosMs) }.toString()
    }
    suspend fun setQueue(ids: List<String>) = context.pressDataStore.edit { it[KEY_QUEUE] = JSONArray(ids).toString() }

    private suspend fun removeArticlesForFeed(feedId: String) = context.pressDataStore.edit { prefs ->
        val list = parseArticles(prefs[KEY_ARTICLES] ?: "[]").filterNot { it.feedId == feedId }
        prefs[KEY_ARTICLES] = JSONArray(list.map { it.toJson() }).toString()
    }

    /**
     * World podcast discovery through the iTunes Search API. Queries a few storefronts (US, GB and the
     * storefront matching the user's language) in parallel and de-duplicates by feed URL, so a search
     * for "noticias" or "ニュース" finds shows regardless of which country's catalogue they live in.
     */
    suspend fun searchPodcasts(query: String, lang: String = "en"): List<PodcastHit> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val countries = linkedSetOf("US", "GB", countryForLang(lang))
        val encoded = java.net.URLEncoder.encode(q, "UTF-8")
        val results = countries.map { cc ->
            async {
                runCatching {
                    val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=25&country=$cc&term=$encoded"
                    val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 TARDIS-Press/5.0").build()
                    client.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) return@runCatching emptyList<PodcastHit>()
                        val body = r.body?.string().orEmpty()
                        val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList<PodcastHit>()
                        (0 until arr.length()).mapNotNull { i ->
                            val o = arr.optJSONObject(i) ?: return@mapNotNull null
                            val feed = o.optString("feedUrl").trim()
                            if (feed.isBlank()) return@mapNotNull null
                            PodcastHit(
                                name = o.optString("collectionName").ifBlank { o.optString("trackName") }.trim(),
                                artist = o.optString("artistName").trim(),
                                feedUrl = feed,
                                genre = o.optString("primaryGenreName").trim(),
                                artworkUrl = o.optString("artworkUrl600").ifBlank { o.optString("artworkUrl100") }.trim(),
                                episodes = o.optInt("trackCount", 0),
                                country = o.optString("country").ifBlank { cc },
                            )
                        }
                    }
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
        results.distinctBy { it.feedUrl.lowercase() }.take(30)
    }

    private fun countryForLang(lang: String): String = when (lang.lowercase()) {
        "hi", "ur", "ta", "te", "gu", "ml", "pa", "bn", "mr", "kn" -> "IN"
        "zh", "yue" -> "TW"
        "ja" -> "JP"
        "ko" -> "KR"
        "de" -> "DE"
        "fr" -> "FR"
        "es" -> "ES"
        "pt" -> "BR"
        "it" -> "IT"
        "nl" -> "NL"
        "sv" -> "SE"
        "pl" -> "PL"
        "tr" -> "TR"
        "id" -> "ID"
        "vi" -> "VN"
        "th" -> "TH"
        "he" -> "IL"
        "ar" -> "SA"
        "fa" -> "IR"
        "ru" -> "RU"
        "uk" -> "UA"
        "cs" -> "CZ"
        "el" -> "GR"
        "da" -> "DK"
        "no", "nb" -> "NO"
        "fi" -> "FI"
        "hu" -> "HU"
        "ro" -> "RO"
        "ca" -> "ES"
        "sw" -> "KE"
        "en" -> "US"
        else -> "US"
    }

    /**
     * Streams a podcast episode's audio to app-private storage for offline listening, reporting 0..1
     * progress through [downloadProgress]. Writes to a `.part` file first so an interrupted download
     * never looks complete. Returns the saved [DownloadInfo], or null on failure.
     */
    suspend fun downloadEpisode(article: Article): DownloadInfo? = withContext(Dispatchers.IO) {
        val url = article.audioUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
        val id = article.id
        _downloadProgress.value = _downloadProgress.value + (id to 0f)
        val tmp = File(downloadDir(), "$id.part")
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 TARDIS-Press/5.0").build()
        try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body ?: return@use null
                val total = body.contentLength().takeIf { it > 0 } ?: 0L
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                val ext = guessAudioExt(url, ct)
                val out = File(downloadDir(), "$id.$ext")
                tmp.outputStream().buffered().use { os ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            os.write(buf, 0, n); done += n
                            val pct = if (total > 0) ((done * 100) / total).toInt() else -1
                            if (pct != lastPct) {
                                lastPct = pct
                                _downloadProgress.value = _downloadProgress.value + (id to if (total > 0) (done.toFloat() / total) else 0.5f)
                            }
                        }
                    }
                }
                if (out.exists()) out.delete()
                if (!tmp.renameTo(out)) { tmp.copyTo(out, overwrite = true); tmp.delete() }
                val info = DownloadInfo(
                    articleId = id, file = out.absolutePath, bytes = out.length(), downloadedAt = System.currentTimeMillis(),
                    url = url, title = article.title, feedName = article.feedName, durationSec = article.durationSec,
                )
                val cur = downloadsFlow.first().toMutableMap()
                cur[id] = info
                saveDownloads(cur)
                PressLog.i("downloads", "Downloaded ${article.title.take(60)} (${out.length() / 1024} KB) → ${out.name}")
                info
            }
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            PressLog.i("downloads", "Download failed: ${e.message}")
            null
        } finally {
            _downloadProgress.value = _downloadProgress.value - id
        }
    }

    private fun guessAudioExt(url: String, contentType: String): String {
        val path = runCatching { java.net.URI(url).path }.getOrNull().orEmpty().lowercase()
        val byPath = when {
            path.endsWith(".m4a") -> "m4a"; path.endsWith(".aac") -> "aac"; path.endsWith(".ogg") -> "ogg"
            path.endsWith(".opus") -> "opus"; path.endsWith(".wav") -> "wav"; path.endsWith(".mp3") -> "mp3"; else -> null
        }
        if (byPath != null) return byPath
        return when {
            "mp4" in contentType || "m4a" in contentType -> "m4a"
            "aac" in contentType -> "aac"
            "ogg" in contentType -> "ogg"
            "opus" in contentType -> "opus"
            "wav" in contentType -> "wav"
            else -> "mp3"
        }
    }

    /** Removes a downloaded episode from disk and from the offline index. */
    suspend fun deleteDownload(articleId: String) = withContext(Dispatchers.IO) {
        val cur = downloadsFlow.first()
        cur[articleId]?.file?.takeIf { it.isNotBlank() }?.let { runCatching { File(it).delete() } }
        runCatching { File(downloadDir(), "$articleId.part").delete() }
        val next = cur - articleId
        saveDownloads(next)
        PressLog.i("downloads", "Removed download $articleId")
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        var saved: List<Article> = emptyList()
        context.pressDataStore.edit { prefs ->
            saved = parseArticles(prefs[KEY_ARTICLES] ?: "[]").filter { it.saved }
            prefs[KEY_ARTICLES] = JSONArray(saved.map { it.toJson() }).toString()
        }
        // Drop conditional-GET validators so the next sync re-downloads stories instead of getting 304.
        val feeds = feedsFlow.first().map { it.copy(etag = null, lastModified = null, lastError = null) }
        saveFeeds(feeds)
        val savedUrls = saved.mapNotNull { it.imageUrl?.takeIf { u -> u.isNotBlank() } }.toSet()
        thumbnails.clear(savedUrls)
        thumbnails.prune(savedUrls)
        PressLog.i("cache", "Cache cleared (kept ${saved.size} saved stories; feed validators reset)")
    }
}

data class RefreshReport(val ok: Int, val failed: Int, val added: Int, val bytes: Long, val message: String? = null)
data class ArticleText(
    val title: String,
    val text: String,
    val words: Int,
    val readMins: Int,
    val rawBytes: Long,
    val textBytes: Long,
    val savedPct: Int,
    val ruleMatched: String,
)
