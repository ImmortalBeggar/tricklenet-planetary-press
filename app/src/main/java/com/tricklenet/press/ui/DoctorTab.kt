package com.tricklenet.press.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tricklenet.press.data.Article
import com.tricklenet.press.data.Feed
import com.tricklenet.press.data.PressLog
import com.tricklenet.press.data.PressRepository
import com.tricklenet.press.data.PressSettings
import com.tricklenet.press.player.NowPlaying
import com.tricklenet.press.ui.theme.Accent
import com.tricklenet.press.ui.theme.AccentSoft
import com.tricklenet.press.ui.theme.Card2
import com.tricklenet.press.ui.theme.CardBg
import com.tricklenet.press.ui.theme.Danger
import com.tricklenet.press.ui.theme.Good
import com.tricklenet.press.ui.theme.Ink
import com.tricklenet.press.ui.theme.InkDim
import com.tricklenet.press.ui.theme.InkMuted
import com.tricklenet.press.ui.theme.Line
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val logTimeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

/** Doctor tab: diagnostics, feed health and recent logs, modelled on Tricklenet Planetary TV's Doctor. */
@Composable
fun DoctorTab(
    repo: PressRepository,
    settings: PressSettings,
    feeds: List<Feed>,
    articles: List<Article>,
    np: NowPlaying,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val logs by PressLog.entries.collectAsState()
    val downloads by repo.downloadsFlow.collectAsState(initial = emptyMap<String, com.tricklenet.press.data.DownloadInfo>())
    val persistedQueue by repo.queueFlow.collectAsState(initial = emptyList())
    var busy by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf("") }
    var voiceResult by remember { mutableStateOf("") }
    var errorsOnly by remember { mutableStateOf(false) }
    var catalogVer by remember { mutableIntStateOf(0) }
    var network by remember { mutableStateOf(repo.networkSummary()) }
    var statsTick by remember { mutableIntStateOf(0) }
    var probingFeedId by remember { mutableStateOf<String?>(null) }
    var showAllFeeds by remember { mutableStateOf(false) }
    val notifyPerm = remember(statsTick) { repo.notificationPermissionSummary() }

    LaunchedEffect(Unit) {
        catalogVer = repo.catalogVersion()
        PressLog.i("app", "Diagnostics opened")
    }

    val versionName = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    val versionCode = remember {
        runCatching {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        }.getOrDefault(0L)
    }
    val ttsEngines = remember { repo.ttsEngineSummary() }
    val (thumbFiles, thumbBytes) = remember(statsTick, feeds, articles) { repo.thumbnailStats() }
    val enabledFeeds = feeds.count { it.enabled }
    val issueFeeds = feeds.filter { it.lastError != null }
    val neverSynced = feeds.count { it.enabled && it.lastSuccess == 0L && it.lastError == null }
    val savedCount = articles.count { it.saved }
    val fullCount = articles.count { it.fullTextFetched }
    val listenedCount = articles.count { it.listened }
    val withImages = articles.count { !it.imageUrl.isNullOrBlank() }
    val (dlFiles, dlBytes) = remember(statsTick, downloads) { repo.downloadStats() }
    val podcastFeeds = feeds.count { it.kind == com.tricklenet.press.data.FeedKind.PODCAST }
    val queueSize = if (np.article != null && np.queue.isNotEmpty()) np.queue.size else persistedQueue.size
    val mode = settings.playbackMode

    val diagnostics = buildString {
        appendLine("App: Tricklenet Planetary Press $versionName (build $versionCode)")
        appendLine("Package: ${ctx.packageName}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Network: $network")
        appendLine("Data mode: ${settings.dataMode.label} · Wi-Fi-only refresh: ${if (settings.wifiOnlyRefresh) "on" else "off"}")
        appendLine("Thumbnails: ${settings.thumbnailMode.label} · $thumbFiles cached · ${"%.1f".format(Locale.US, thumbBytes / 1024f / 1024f)} MB / 30 MB cap")
        appendLine("Feeds: ${feeds.size} total · $enabledFeeds enabled · ${issueFeeds.size} with issues · $neverSynced not synced yet")
        appendLine("Articles: ${articles.size} cached · $withImages with image URL · $fullCount full-text · $savedCount saved · $listenedCount listened")
        appendLine("Catalog version: $catalogVer · Languages: ${settings.languageCodes.joinToString(",") { c -> com.tricklenet.press.data.PressLanguages.englishName(c) }}")
        appendLine("Podcasts: $podcastFeeds show(s) in library · ${articles.count { !it.audioUrl.isNullOrBlank() }} episodes cached · ${downloads.size} downloaded ($dlFiles files · ${"%.1f".format(Locale.US, dlBytes / 1024f / 1024f)} MB offline)")
        appendLine("Queue: $queueSize item(s) · mode=${mode.label} (${mode.description})")
        appendLine("Notifications: $notifyPerm")
        appendLine("TTS: $ttsEngines")
        appendLine("Playback: ${np.article?.title?.take(70) ?: "(idle)"} · speaking=${np.speaking} · sentence=${np.sentenceIndex}/${np.totalSentences}" + (if (np.isPodcast) " · podcast ${np.podcastPosMs / 1000}s/${np.podcastDurMs / 1000}s" else "") + (np.error?.let { " · error=$it" } ?: ""))
        appendLine("Log file: ${PressLog.persistedFile?.absolutePath ?: "(not attached)"} · ${logs.size} entries in memory")
    }

    // Keep network text reasonably fresh while the tab is open.
    LaunchedEffect(feeds, articles, settings) { network = repo.networkSummary() }

    val visibleLogs = remember(logs, errorsOnly) {
        val list = if (errorsOnly) logs.filter { it.isError } else logs
        list.takeLast(200)
    }

    fun fullReport(): String = buildString {
        appendLine("=== Tricklenet Planetary Press Doctor report ===")
        appendLine(diagnostics)
        if (probeResult.isNotBlank()) appendLine("Probe: $probeResult")
        if (voiceResult.isNotBlank()) appendLine("Voice test: $voiceResult")
        if (issueFeeds.isNotEmpty()) {
            appendLine("Feeds with issues:")
            issueFeeds.forEach { appendLine("  - ${it.name}: ${it.lastError}") }
        }
        appendLine()
        appendLine("--- Recent logs (${logs.size}) ---")
        appendLine(PressLog.formatLines(logs))
    }

    fun copyReport() {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Planetary Press Doctor report", fullReport()))
        scope.launch { PressLog.i("doctor", "Report copied to clipboard") }
    }

    fun shareReport() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Planetary Press Doctor report")
            .putExtra(Intent.EXTRA_TEXT, fullReport())
        runCatching { ctx.startActivity(Intent.createChooser(send, "Share Doctor report")) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("DIAGNOSTICS", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
                Spacer(Modifier.height(6.dp))
                Text("Doctor / Debug", style = MaterialTheme.typography.headlineMedium, color = Ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Use this when sync, thumbnails or playback misbehave. Run diagnostics tests a real feed fetch, copy the report and send it back if you need help.",
                    color = InkDim, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (busy) return@Button
                        scope.launch {
                            busy = true
                            network = repo.networkSummary()
                            catalogVer = repo.catalogVersion()
                            statsTick++
                            PressLog.i("doctor", "Running diagnostics · $network")
                            probeResult = repo.probeFeed(settings)
                            busy = false
                        }
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFF1A1206), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Testing…")
                    } else {
                        Text("Run diagnostics")
                    }
                }
                OutlinedButton(
                    onClick = {
                        voiceResult = "Speaking sample…"
                        runTtsProbe(ctx) { voiceResult = it }
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Test voice", color = Ink) }
                OutlinedButton(onClick = { copyReport() }, shape = RoundedCornerShape(12.dp)) { Text("Copy report", color = Ink) }
                OutlinedButton(onClick = { shareReport() }, shape = RoundedCornerShape(12.dp)) { Text("Share report", color = Ink) }
                OutlinedButton(
                    onClick = {
                        PressLog.clear()
                        probeResult = ""
                        voiceResult = ""
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Clear logs", color = InkDim) }
            }
        }

        if (probeResult.isNotBlank() || voiceResult.isNotBlank()) {
            item {
                DoctorCard("Last probe") {
                    if (probeResult.isNotBlank()) {
                        SelectionContainer {
                            Text(probeResult, color = if (probeResult.contains("FAILED") || probeResult.contains("No feed")) Danger else Good, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    if (voiceResult.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        SelectionContainer {
                            Text(voiceResult, color = if (voiceResult.contains("failed") || voiceResult.contains("timed out")) Danger else Good, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        item {
            DoctorCard("Diagnostics") {
                SelectionContainer {
                    Text(diagnostics, color = InkDim, fontSize = 12.sp, fontFamily = FontFamily.Monospace, lineHeight = 18.sp)
                }
            }
        }

        item {
            DoctorCard("Feed health") {
                val syncedOk = feeds.count { it.enabled && it.lastSuccess > 0L && it.lastError == null }
                val recovered = feeds.count { repo.hadError(it.id) && it.lastError == null && it.lastSuccess > 0L }
                Text(
                    "$syncedOk of $enabledFeeds enabled feeds synced OK · ${issueFeeds.size} with issues · $recovered recently resolved · $neverSynced not synced yet",
                    color = if (issueFeeds.isEmpty()) Good else InkDim, fontSize = 12.sp,
                )
                if (feeds.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    // Issues first, then the most recently synced feeds, so fixed feeds are easy to confirm.
                    val ordered = feeds.sortedWith(
                        compareBy<Feed> { if (it.lastError != null) 0 else if (it.enabled && it.lastSuccess == 0L) 1 else 2 }
                            .thenByDescending { it.lastSuccess },
                    )
                    (if (showAllFeeds) ordered else ordered.take(14)).forEach { f ->
                        val isIssue = f.lastError != null
                        val resolved = !isIssue && f.lastSuccess > 0L && repo.hadError(f.id)
                        val probingThis = probingFeedId == f.id
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    f.name + if (!f.enabled) " (off)" else "",
                                    color = if (f.enabled) Ink else InkMuted,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    when {
                                        isIssue -> "ISSUE"
                                        !f.enabled -> "OFF"
                                        f.lastSuccess > 0L -> if (resolved) "OK · fixed" else "OK"
                                        else -> "NOT SYNCED"
                                    },
                                    color = when {
                                        isIssue -> Danger
                                        f.lastSuccess > 0L && f.enabled -> Good
                                        else -> InkMuted
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                TextButton(
                                    onClick = {
                                        if (probingFeedId != null) return@TextButton
                                        probingFeedId = f.id
                                        scope.launch {
                                            probeResult = "Probing ${f.name}…"
                                            probeResult = repo.probeFeed(settings, f.id)
                                            probingFeedId = null
                                            statsTick++
                                        }
                                    },
                                    enabled = probingFeedId == null,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp),
                                ) {
                                    if (probingThis) CircularProgressIndicator(Modifier.size(12.dp), color = Accent, strokeWidth = 2.dp)
                                    else Text("Probe", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            val detail = buildString {
                                if (isIssue) append("Issue: ${f.lastError}")
                                if (f.lastFetched > 0L) {
                                    if (isNotEmpty()) append(" · ")
                                    append("tried ${timeAgo(f.lastFetched)}")
                                }
                                if (f.lastSuccess > 0L) {
                                    if (isNotEmpty()) append(" · ")
                                    append("last OK ${timeAgo(f.lastSuccess)}")
                                }
                                if (f.bytesFetched > 0L) {
                                    if (isNotEmpty()) append(" · ")
                                    append("${f.bytesFetched / 1024} KB")
                                }
                            }
                            if (detail.isNotBlank()) {
                                Text(detail, color = if (isIssue) Danger else InkMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    if (ordered.size > 14) {
                        TextButton(onClick = { showAllFeeds = !showAllFeeds }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                            Text(
                                if (showAllFeeds) "Show fewer feeds" else "+ ${ordered.size - 14} more feeds — show all",
                                color = Accent, fontSize = 11.sp,
                            )
                        }
                    }
                }
                if (issueFeeds.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tip: open Library to refresh a single feed, or Settings → Clear cached articles, then Sync again.",
                        color = InkMuted, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "\"Recently resolved\" means a feed that failed earlier has since synced successfully. Details also appear in the log below.",
                    color = InkMuted, style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent logs", color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${logs.size} entries", color = InkMuted, style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !errorsOnly,
                    onClick = { errorsOnly = false },
                    label = { Text("All (${logs.size})") },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                )
                FilterChip(
                    selected = errorsOnly,
                    onClick = { errorsOnly = true },
                    label = { Text("Errors (${logs.count { it.isError }})") },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                )
            }
        }

        if (visibleLogs.isEmpty()) {
            item {
                DoctorCard("Log") {
                    Text(
                        if (errorsOnly) "No errors logged yet." else "No logs yet. Sync feeds or play a story, then come back.",
                        color = InkMuted, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        visibleLogs.forEachIndexed { idx, e ->
                            val prev = visibleLogs.getOrNull(idx - 1)
                            if (prev != null && prev.tag != e.tag) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).height(1.dp).background(Line.copy(alpha = 0.5f)))
                            }
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                                Text(logTimeFmt.format(Date(e.time)), color = InkMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(62.dp))
                                Text(
                                    e.tag.uppercase(Locale.US),
                                    color = if (e.isError) Danger else Accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.width(52.dp),
                                )
                                Text(
                                    e.message,
                                    color = if (e.isError) Danger else InkDim,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            DoctorCard("What the logs mean") {
                Text(
                    "SYNC — feed refresh start/end, bytes, failures\n" +
                        "FEED — a specific feed failed (timeout, HTTP code, parse)\n" +
                        "THUMB — thumbnail prefetch / download / decode results\n" +
                        "READER — full-article extraction success or failure\n" +
                        "TTS / PLAY — speech engine readiness, voice test, playback start/errors\n" +
                        "CACHE — cache clearing and saved-story protection",
                    color = InkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 17.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "A 403/410 usually means a link expired; a timeout on many feeds usually means the network is blocking or very slow. Logs are mirrored to app storage (press_log.txt) so they survive a restart — the most recent entries from the previous session are restored when you reopen the app. Clear logs wipes both memory and the file. Use Probe on any feed above to test that single station end to end.",
                    color = InkMuted, style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
private fun DoctorCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Speaks a short sample with a throwaway TTS engine so playback state of the queue is never disturbed. */
private fun runTtsProbe(ctx: Context, onResult: (String) -> Unit) {
    PressLog.i("tts", "Voice test requested")
    var engine: TextToSpeech? = null
    var settled = false
    val main = Handler(Looper.getMainLooper())

    fun finish(msg: String, isError: Boolean) {
        if (settled) return
        settled = true
        main.post {
            onResult(msg)
            if (isError) PressLog.e("tts", msg) else PressLog.i("tts", msg)
            runCatching { engine?.stop(); engine?.shutdown() }
        }
    }

    val watchdog = Runnable {
        if (!settled) finish("Voice test timed out — check TTS engine / voice data", true)
    }
    main.postDelayed(watchdog, 12_000L)

    try {
        engine = TextToSpeech(ctx.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                finish("Voice test failed: TTS init status $status", true)
                return@TextToSpeech
            }
            val t = engine
            if (t == null) { finish("Voice test failed: engine unavailable", true); return@TextToSpeech }
            runCatching { t.language = Locale.US }
            runCatching { t.setSpeechRate(1.0f) }
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { finish("Voice test OK: sample spoken", false) }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { finish("Voice test failed: engine error", true) }
                override fun onError(utteranceId: String?, errorCode: Int) { finish("Voice test failed: engine error $errorCode", true) }
            })
            val r = t.speak("Planetary Press voice check. Your text radio is ready.", TextToSpeech.QUEUE_FLUSH, null, "press-tts-probe")
            if (r != TextToSpeech.SUCCESS) finish("Voice test failed: speak() returned $r", true)
        }
    } catch (e: Exception) {
        finish("Voice test failed: ${e.message ?: e.javaClass.simpleName}", true)
    }
}
