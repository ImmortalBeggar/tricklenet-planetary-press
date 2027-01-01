package com.tricklenet.press.ui

import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.tricklenet.press.BuildConfig
import com.tricklenet.press.data.AppUpdater
import com.tricklenet.press.data.Article
import com.tricklenet.press.data.DownloadInfo
import com.tricklenet.press.data.FeedKind
import com.tricklenet.press.data.NewsGrouper
import com.tricklenet.press.data.PlaybackMode
import com.tricklenet.press.data.PressLanguages
import com.tricklenet.press.data.PressRepository
import com.tricklenet.press.data.PressSettings
import com.tricklenet.press.data.RefreshReport
import com.tricklenet.press.player.NowPlaying
import com.tricklenet.press.player.PressPlaybackService
import com.tricklenet.press.ui.theme.Accent
import com.tricklenet.press.ui.theme.AccentSoft
import com.tricklenet.press.ui.theme.Bg
import com.tricklenet.press.ui.theme.Card2
import com.tricklenet.press.ui.theme.CardBg
import com.tricklenet.press.ui.theme.Ink
import com.tricklenet.press.ui.theme.InkDim
import com.tricklenet.press.ui.theme.InkMuted
import kotlinx.coroutines.launch

private enum class Tab(val label: String) {
    STATIONS("Stations"), PODCASTS("Podcasts"), NOW("Now"), LIBRARY("Library"), DOCTOR("Doctor"), SETTINGS("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PressApp(repo: PressRepository, initialAddUrl: String?, onConsumedAddUrl: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val settings by repo.settingsFlow.collectAsState(initial = PressSettings())
    val feeds by repo.feedsFlow.collectAsState(initial = emptyList())
    val articles by repo.articlesFlow.collectAsState(initial = emptyList())
    val np by PressPlaybackService.state.collectAsState(initial = NowPlaying())
    val downloads by repo.downloadsFlow.collectAsState(initial = emptyMap<String, DownloadInfo>())
    val downloadProgress by repo.downloadProgress.collectAsState(initial = emptyMap<String, Float>())
    val persistedQueue by repo.queueFlow.collectAsState(initial = emptyList())

    var tab by remember { mutableStateOf(Tab.STATIONS) }
    var showQueue by remember { mutableStateOf(false) }
    var selectedGroup by remember { mutableStateOf("All") }
    var selectedLang by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var fetchingFull by remember { mutableStateOf(false) }
    var readerArticleId by remember { mutableStateOf<String?>(null) }
    var showAddFeed by remember { mutableStateOf(false) }
    var addUrl by remember { mutableStateOf("") }
    var addName by remember { mutableStateOf("") }
    var addKind by remember { mutableStateOf(FeedKind.ARTICLE) }
    var addLang by remember { mutableStateOf("en") }
    var refreshBusy by remember { mutableStateOf(false) }
    var refreshMsg by remember { mutableStateOf<String?>(null) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val updater = remember { AppUpdater(ctx.applicationContext) }
    var availableUpdate by remember { mutableStateOf<AppUpdater.UpdateInfo?>(null) }
    var broadcast by remember { mutableStateOf<AppUpdater.BroadcastMessage?>(null) }

    LaunchedEffect(refreshMsg) { refreshMsg?.let { snackbar.showSnackbar(it) } }
    LaunchedEffect(importMsg) { importMsg?.let { snackbar.showSnackbar(it) } }
    // Silent low-cost check on launch: GitHub latest release + optional broadcast banner. Failures are ignored.
    LaunchedEffect(Unit) {
        updater.checkForUpdate().onSuccess { info -> if (info != null) availableUpdate = info }
        updater.fetchBroadcast().onSuccess { msg -> if (msg != null) broadcast = msg }
    }

    availableUpdate?.let { info ->
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("Update v${info.versionName} available") },
            text = {
                Text(
                    info.notes.ifBlank {
                        "A new version of Tricklenet Planetary Press is ready to download to your Downloads folder and install."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (info.apkUrl != null) {
                            updater.downloadAndInstall(info)
                            scope.launch { snackbar.showSnackbar("Downloading v${info.versionName} to Downloads…") }
                        } else {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl)))
                            }
                        }
                        availableUpdate = null
                    },
                ) { Text(if (info.apkUrl != null) "Download & Install" else "Open Release") }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) { Text("Later") }
            },
        )
    }
    LaunchedEffect(initialAddUrl) {
        if (!initialAddUrl.isNullOrBlank()) {
            addUrl = initialAddUrl; addName = ""; showAddFeed = true; onConsumedAddUrl()
        }
    }

    fun refreshAll() {
        if (refreshBusy) return
        scope.launch {
            refreshBusy = true
            refreshMsg = "Syncing feeds…"
            // User-initiated sync always performs a full fetch (no stale 304 after cache clears).
            val r = runCatching { repo.refreshAll(force = true) }.getOrElse { RefreshReport(0, 1, 0, 0, it.message) }
            refreshBusy = false
            refreshMsg = when {
                r.ok == 0 && r.failed > 0 -> "Sync failed: ${r.message ?: "check connection"}"
                r.ok == 0 -> "Nothing to sync: ${r.message ?: "no enabled feeds"}"
                else -> "Synced ${r.ok} feeds, ${r.added} new" + if (r.failed > 0) ", ${r.failed} failed" else ""
            }
        }
    }

    val feedById = feeds.associateBy { it.id }
    val languageCodes = settings.languageCodes
    val allowedLangs = languageCodes.toSet()
    // Keep the selected chip valid when the shortlist changes in Settings.
    LaunchedEffect(settings.languages) {
        if (selectedLang != "ALL" && selectedLang !in settings.languageCodes) selectedLang = "ALL"
    }
    // Strict language rule: only stories from shortlisted languages (or the user's own custom feeds) are
    // visible; built-in feeds for removed languages are also switched off and never fetched.
    fun articleAllowed(a: Article): Boolean {
        val f = feedById[a.feedId]
        return if (f != null) !f.dismissed && f.enabled && (f.isCustom || f.lang.lowercase().take(2) in allowedLangs)
        else a.lang.lowercase().take(2) in allowedLangs
    }
    val visibleFeeds = feeds.filter { !it.dismissed && (it.isCustom || it.lang.lowercase().take(2) in allowedLangs) }
    val eligibleArticles = articles.filter { articleAllowed(it) }
    // Stations carries news stories; podcast episodes live on the Podcasts page.
    val filteredArticles = eligibleArticles.filter { a ->
        if (!a.audioUrl.isNullOrBlank()) return@filter false
        val f = feedById[a.feedId]
        val groupOk = selectedGroup == "All" || f?.group == selectedGroup
        val langOk = selectedLang == "ALL" || a.lang.equals(selectedLang, true) || f?.lang.equals(selectedLang, true)
        val q = searchQuery.trim().lowercase()
        val searchOk = q.isBlank() || listOf(a.title, a.summary, a.feedName, f?.group.orEmpty()).any { it.contains(q, true) } || (f?.tags?.any { it.contains(q, true) } == true)
        groupOk && langOk && searchOk
    }.sortedByDescending { if (it.published > 0) it.published else it.fetchedAt }
    // Same news from several providers collapses into one entry per language (duplicates on demand).
    val groupedArticles = remember(filteredArticles) { NewsGrouper.group(filteredArticles) }
    val visibleArticles = groupedArticles.map { it.primary }

    fun playStation(random: Boolean = false) {
        val ids = visibleArticles.filter { !it.listened }.map { it.id }
            .ifEmpty { visibleArticles.map { it.id } }
        if (ids.isNotEmpty()) {
            // Shuffle mode picks a random first story; every other mode starts from the top of the queue.
            val start = if (random) ids.random() else ids.first()
            PressPlaybackService.play(ctx, ids, start)
            readerArticleId = null; tab = Tab.NOW
        } else {
            refreshMsg = "No articles match — sync or change filter"
        }
    }

    /** Music-player style mode cycle: Serial → Repeat one → Loop → Shuffle → Serial. Persisted + read by the service. */
    fun cycleMode() {
        val nextMode = settings.playbackMode.next()
        scope.launch {
            runCatching { repo.updateSettings { it.copy(playbackMode = nextMode) } }
            refreshMsg = "Playback mode: ${nextMode.label} — ${nextMode.description}"
        }
    }

    fun shareArticle(a: Article) {
        val body = buildString {
            append(a.title.trim())
            if (a.link.isNotBlank()) { append("\n"); append(a.link) }
        }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, a.title)
            .putExtra(Intent.EXTRA_TEXT, body)
        runCatching { ctx.startActivity(Intent.createChooser(send, "Share story")) }
            .onFailure { refreshMsg = "No app available to share" }
    }

    fun downloadEpisode(a: Article) {
        scope.launch {
            refreshMsg = "Downloading ${a.title.take(50)}…"
            val info = runCatching { repo.downloadEpisode(a) }.getOrNull()
            refreshMsg = if (info != null) "Saved offline: ${a.title.take(50)} (${formatBytes(info.bytes)})"
            else "Download failed — check connection and try again"
        }
    }

    fun removeDownload(a: Article) {
        scope.launch {
            runCatching { repo.deleteDownload(a.id) }
            refreshMsg = "Download removed"
        }
    }

    fun addToQueue(a: Article, playNext: Boolean = false) {
        val idle = np.article == null
        PressPlaybackService.queueAdd(ctx, listOf(a.id), playNext)
        refreshMsg = when {
            playNext -> "Playing next: ${a.title.take(50)}"
            idle -> "Starting: ${a.title.take(50)}"
            else -> "Added to queue: ${a.title.take(50)}"
        }
        if (idle) { readerArticleId = null; tab = Tab.NOW }
    }

    val storyActions = StoryActions(
        onShare = { shareArticle(it) },
        onDownload = { downloadEpisode(it) },
        onDeleteDownload = { removeDownload(it) },
        onAddToQueue = { addToQueue(it, false) },
        onPlayNext = { addToQueue(it, true) },
    )

    // Live queue while playback is running; otherwise the persisted queue resolved from cached stories.
    val serviceActive = np.article != null && np.queue.isNotEmpty()
    val activeQueue = if (serviceActive) np.queue else persistedQueue.mapNotNull { id -> articles.find { it.id == id } }.filter { articleAllowed(it) || it.saved }
    val currentQueueId = if (serviceActive) np.article?.id else null
    val queueCount = activeQueue.size

    fun playArticle(article: Article, queue: List<Article> = articles.sortedByDescending { it.published }, startSentence: Int? = null) {
        PressPlaybackService.play(ctx, queue.map { it.id }, article.id, startSentence)
        readerArticleId = null; tab = Tab.NOW
    }

    /** Plays a station story; when it is part of a duplicate group, the whole group counts as covered. */
    fun playGroupedArticle(a: Article) {
        val group = groupedArticles.firstOrNull { it.contains(a.id) }
        if (group == null) { playArticle(a, visibleArticles); return }
        if (group.size > 1) {
            val others = group.duplicates.filter { it.id != a.id }.map { it.id }
            if (others.isNotEmpty()) scope.launch { runCatching { repo.markListened(others, true) } }
        }
        val queue = groupedArticles.map { g -> if (g.contains(a.id)) a else g.primary }
        playArticle(a, queue)
    }

    fun openReader(article: Article) {
        refreshMsg = null
        readerArticleId = article.id
    }

    fun openExternal(article: Article) {
        if (article.link.isBlank()) { refreshMsg = "No source link for this story"; return }
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.link))) }
            .onFailure { refreshMsg = "No browser found to open the original page" }
    }

    fun fetchFullText(article: Article, onDone: (Article) -> Unit = {}) {
        if (fetchingFull || article.link.isBlank()) return
        scope.launch {
            fetchingFull = true
            refreshMsg = null
            val res = runCatching { repo.fetchArticleText(article.link) }.getOrNull()
            fetchingFull = false
            if (res == null) {
                com.tricklenet.press.data.PressLog.e("reader", "Full-text fetch failed for ${article.title.take(80)}")
                refreshMsg = "Could not extract full article (offline or unsupported page)"
            } else {
                repo.saveArticleText(article.id, res)
                PressPlaybackService.reloadArticle(ctx, article.id)
                com.tricklenet.press.data.PressLog.i("reader", "Fetched full text · ${res.words} words · ${res.savedPct}% less · ${res.ruleMatched}")
                refreshMsg = "Reader mode: ${res.words} words, ${res.savedPct}% less data (${res.ruleMatched})"
                onDone(article)
            }
        }
    }

    // Always show the live repository copy so save/refresh/fetch changes update the UI immediately.
    val readerArticle = readerArticleId?.let { id -> articles.find { it.id == id } }

    val groups = listOf("All") + visibleFeeds.map { it.group }.distinct()
    LaunchedEffect(groups) {
        if (selectedGroup != "All" && selectedGroup !in groups) selectedGroup = "All"
    }
    val unreadCount = visibleArticles.count { !it.listened }

    if (readerArticle != null) {
        ReaderScreen(
            article = readerArticle,
            np = np,
            repo = repo,
            settings = settings,
            fetchingFull = fetchingFull,
            message = refreshMsg,
            onBack = { readerArticleId = null },
            onSave = { scope.launch { repo.toggleSaved(readerArticle.id) } },
            onPlayThis = { playArticle(readerArticle) },
            onToggle = { PressPlaybackService.toggle(ctx) },
            onFetchFull = { fetchFullText(readerArticle) },
            onOpenLink = { openExternal(readerArticle) },
            onExportTxt = { shareExport(ctx, readerArticle, "txt", "text/plain", repo.exportTxt(readerArticle).toByteArray(Charsets.UTF_8)) },
            onExportEpub = { shareExport(ctx, readerArticle, "epub", "application/epub+zip", repo.exportEpub(readerArticle)) },
            onStep = { dir -> PressPlaybackService.step(ctx, dir) },
            onSeekPodcast = { ms -> PressPlaybackService.seekPodcast(ctx, ms) },
            onSeekSentence = { idx -> PressPlaybackService.seekSentence(ctx, idx) },
            download = downloads[readerArticle.id],
            downloadProgress = downloadProgress[readerArticle.id],
            onShare = { shareArticle(readerArticle) },
            onDownload = { downloadEpisode(readerArticle) },
            onDeleteDownload = { removeDownload(readerArticle) },
            onAddToQueue = { addToQueue(readerArticle, false) },
            onPlayNext = { addToQueue(readerArticle, true) },
        )
        return
    }

    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column(modifier = Modifier.background(Bg)) {
                NowPlayingMini(
                    np = np,
                    onOpen = { readerArticleId = null; tab = Tab.NOW },
                    onToggle = { PressPlaybackService.toggle(ctx) },
                    onNext = { PressPlaybackService.next(ctx) },
                    onStop = { PressPlaybackService.stop(ctx) },
                    onSeekSentence = { idx -> PressPlaybackService.seekSentence(ctx, idx) },
                    onSeekPodcast = { ms -> PressPlaybackService.seekPodcast(ctx, ms) },
                    onCycleMode = { cycleMode() },
                )
                NavigationBar(containerColor = Bg, tonalElevation = 0.dp) {
                    val items = listOf(
                        Tab.STATIONS to Icons.Rounded.Home,
                        Tab.PODCASTS to Icons.Rounded.Podcasts,
                        Tab.NOW to Icons.Rounded.GraphicEq,
                        Tab.LIBRARY to Icons.AutoMirrored.Rounded.LibraryBooks,
                        Tab.DOCTOR to Icons.Rounded.MonitorHeart,
                        Tab.SETTINGS to Icons.Rounded.Settings,
                    )
                    items.forEach { (t, icon) ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = {
                                if (t == Tab.STATIONS && unreadCount > 0) {
                                    BadgedBox(badge = { Badge(containerColor = Accent) { Text(unreadCount.coerceAtMost(99).toString()) } }) {
                                        Icon(icon, t.label)
                                    }
                                } else Icon(icon, t.label)
                            },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent, selectedTextColor = Accent,
                                indicatorColor = AccentSoft, unselectedIconColor = InkMuted,
                                unselectedTextColor = InkMuted,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        Column(modifier = Modifier.fillMaxSize().padding(inner).background(Bg)) {
            // Broadcast banner (mirrors Tricklenet Planetary Radio): dismissible, fetched once on launch.
            broadcast?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    color = CardBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Accent.copy(alpha = 0.4f)),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (msg.title.isNotBlank()) {
                                Text(msg.title, style = MaterialTheme.typography.labelLarge, color = Accent)
                            }
                            if (msg.message.isNotBlank()) {
                                Text(msg.message, style = MaterialTheme.typography.bodySmall, color = InkDim)
                            }
                        }
                        if (msg.ctaUrl.isNotBlank()) {
                            TextButton(onClick = {
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(msg.ctaUrl))) }
                            }) { Text(msg.ctaLabel.ifBlank { "Open" }, color = Accent) }
                        }
                        IconButton(onClick = { broadcast = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = InkMuted)
                        }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                Tab.STATIONS -> StationsTab(
                    groups, selectedGroup, { selectedGroup = it },
                    languages = languageCodes, selectedLang = selectedLang, onSelectLang = { selectedLang = it },
                    query = searchQuery, onQueryChange = { searchQuery = it },
                    articles = visibleArticles, feeds = feeds,
                    articleGroups = groupedArticles,
                    repo = repo, settings = settings,
                    refreshBusy = refreshBusy, refreshMsg = refreshMsg,
                    onRefresh = { refreshAll() },
                    onPlayStation = { playStation(false) },
                    onCycleMode = { cycleMode() },
                    mode = settings.playbackMode,
                    onOpen = { openReader(it) },
                    onPlay = { playGroupedArticle(it) },
                    onSave = { scope.launch { repo.toggleSaved(it.id) } },
                    onOpenPodcasts = { tab = Tab.PODCASTS },
                    actions = storyActions,
                    downloads = downloads,
                    downloadProgress = downloadProgress,
                )
                Tab.PODCASTS -> PodcastsTab(
                    allArticles = articles, feeds = visibleFeeds,
                    repo = repo, settings = settings,
                    languages = languageCodes, selectedLang = selectedLang, onSelectLang = { selectedLang = it },
                    refreshBusy = refreshBusy, refreshMsg = refreshMsg,
                    onRefresh = { refreshAll() },
                    onOpenNews = { tab = Tab.STATIONS },
                    onPlay = { a, queue -> playArticle(a, queue) },
                    onPlayAll = { queue ->
                        if (queue.isNotEmpty()) {
                            PressPlaybackService.play(ctx, queue.map { it.id }, queue.first().id)
                            readerArticleId = null; tab = Tab.NOW
                        }
                    },
                    onOpen = { openReader(it) },
                    onSave = { scope.launch { repo.toggleSaved(it.id) } },
                    onRefreshFeed = { f ->
                        scope.launch {
                            refreshMsg = "Fetching ${f.name}…"
                            val r = runCatching { repo.refreshFeed(f.id, true) }.getOrNull()
                            refreshMsg = when {
                                r == null -> "Could not fetch ${f.name}"
                                r.ok > 0 -> "Updated ${f.name} · ${r.added} new episode(s)"
                                else -> "Could not fetch ${f.name}: ${r.message ?: "network error"}"
                            }
                        }
                    },
                    onRemoveFeed = { f ->
                        scope.launch {
                            runCatching { repo.removeFeed(f.id) }
                            refreshMsg = "Removed ${f.name} from your shelf"
                        }
                    },
                    actions = storyActions,
                    downloads = downloads,
                    downloadProgress = downloadProgress,
                )
                Tab.NOW -> NowTab(
                    np, np.article,
                    onToggle = { PressPlaybackService.toggle(ctx) },
                    onPrev = { PressPlaybackService.prev(ctx) },
                    onNext = { PressPlaybackService.next(ctx) },
                    onStop = { PressPlaybackService.stop(ctx) },
                    onSave = { a -> scope.launch { repo.toggleSaved(a.id) } },
                    onSeek = { idx -> PressPlaybackService.seekSentence(ctx, idx) },
                    onOpenLink = { a -> openExternal(a) },
                    fetchingFull = fetchingFull,
                    onPlayThis = { a -> playArticle(a, visibleArticles) },
                    onFetchFull = { a -> fetchFullText(a) },
                    onOpenReader = { a -> openReader(a) },
                    onSeekPodcast = { ms -> PressPlaybackService.seekPodcast(ctx, ms) },
                    onStep = { dir -> PressPlaybackService.step(ctx, dir) },
                    download = np.article?.let { downloads[it.id] },
                    downloadProgress = np.article?.let { downloadProgress[it.id] },
                    queueSize = queueCount,
                    onShare = { a -> shareArticle(a) },
                    onDownload = { a -> downloadEpisode(a) },
                    onDeleteDownload = { a -> removeDownload(a) },
                    onAddToQueue = { a -> addToQueue(a, false) },
                    onPlayNext = { a -> addToQueue(a, true) },
                    onOpenQueue = { showQueue = true },
                    onCycleMode = { cycleMode() },
                )
                Tab.LIBRARY -> LibraryTab(
                    visibleFeeds, articles.filter { articleAllowed(it) || it.saved },
                    repo, settings,
                    onPlay = { playArticle(it, articles.filter { a -> a.saved || a.feedId == it.feedId }.sortedByDescending { a -> a.published }) },
                    onOpen = { openReader(it) },
                    onSave = { scope.launch { repo.toggleSaved(it.id) } },
                    onAdd = { showAddFeed = true },
                    onImport = { opml ->
                        scope.launch {
                            val added = runCatching { repo.importOpml(opml) }.getOrDefault(0)
                            if (added > 0) { refreshMsg = "Imported $added feed(s) — syncing…"; refreshAll() }
                            else refreshMsg = "Nothing new to import (already in your library, or no valid feed URLs)"
                        }
                    },
                    onExport = {
                        scope.launch {
                            val opml = repo.exportOpml()
                            val send = Intent(Intent.ACTION_SEND).setType("text/xml").putExtra(Intent.EXTRA_TEXT, opml)
                            ctx.startActivity(Intent.createChooser(send, "Export OPML"))
                        }
                    },
                    onExportTxt = { a -> shareExport(ctx, a, "txt", "text/plain", repo.exportTxt(a).toByteArray(Charsets.UTF_8)) },
                    onExportEpub = { a -> shareExport(ctx, a, "epub", "application/epub+zip", repo.exportEpub(a)) },
                    onRemoveFeed = { f -> scope.launch { runCatching { repo.removeFeed(f.id) }; refreshMsg = "Removed ${f.name} from your list" } },
                    onRefreshFeed = { f -> scope.launch { refreshBusy = true; val r = repo.refreshFeed(f.id, true); refreshBusy = false; refreshMsg = if (r.failed == 0) "Updated ${f.name}" else "Failed: ${r.message}" } },
                    onToggleFeed = { f, en ->
                        scope.launch {
                            if (en && !f.isCustom && f.lang.lowercase().take(2) !in allowedLangs) {
                                refreshMsg = "Add ${PressLanguages.englishName(f.lang)} to your language shortlist in Settings → Languages to switch this feed on"
                            } else repo.toggleFeed(f.id, en)
                        }
                    },
                    refreshBusy = refreshBusy,
                    actions = storyActions,
                    downloads = downloads,
                    downloadProgress = downloadProgress,
                    onDeleteDownload = { a -> removeDownload(a) },
                    onOpenQueue = { showQueue = true },
                    queueCount = queueCount,
                    mode = settings.playbackMode,
                    onCycleMode = { cycleMode() },
                )
                Tab.DOCTOR -> DoctorTab(
                    repo = repo,
                    settings = settings,
                    feeds = feeds,
                    articles = articles,
                    np = np,
                )
                Tab.SETTINGS -> SettingsTab(
                    settings,
                    onChange = { s ->
                        scope.launch {
                            val r = runCatching { repo.saveSettingsAndApplyLanguages(s) }
                                .getOrElse { PressRepository.LanguageChangeReport() }
                            val added = r.added
                            val removed = r.removed
                            if (added.isNotEmpty() || removed.isNotEmpty()) {
                                val parts = buildList {
                                    if (added.isNotEmpty()) add("Added ${added.joinToString(", ") { c -> PressLanguages.englishName(c) }} · switched on ${r.enabled} feed(s)")
                                    if (removed.isNotEmpty()) add("Removed ${removed.joinToString(", ") { c -> PressLanguages.englishName(c) }} · switched off ${r.disabled} feed(s), dropped ${r.purged} cached stor${if (r.purged == 1) "y" else "ies"}")
                                }
                                refreshMsg = parts.joinToString(" · ") + if (added.isNotEmpty()) " — tap Sync feeds" else ""
                                com.tricklenet.press.data.PressLog.i("catalog", "Language shortlist changed · ${parts.joinToString(" · ")}")
                            }
                        }
                    },
                    onClear = { scope.launch { repo.clearCache(); refreshMsg = "Cache cleared (saved items kept)" } },
                    onMergeCatalog = { scope.launch { val changed = repo.mergeCatalog(restoreRemoved = true); refreshMsg = if (changed) "Built-in catalog restored" else "Catalog already up to date" } },
                    onCheckForUpdates = {
                        scope.launch {
                            refreshMsg = "Checking for updates…"
                            updater.checkForUpdate()
                                .onSuccess { info ->
                                    if (info != null) {
                                        availableUpdate = info
                                        refreshMsg = "Update v${info.versionName} available"
                                    } else refreshMsg = "You are up to date (v${BuildConfig.VERSION_NAME})."
                                }
                                .onFailure { err -> refreshMsg = "Update check failed: ${err.message ?: "network error"}" }
                        }
                    },
                )
            }
            }
        }
    }

    if (showQueue) {
        QueueManagerDialog(
            queue = activeQueue,
            currentId = currentQueueId,
            mode = settings.playbackMode,
            serviceActive = serviceActive,
            onPlay = { index ->
                showQueue = false
                if (serviceActive) {
                    PressPlaybackService.queuePlay(ctx, index)
                    readerArticleId = null; tab = Tab.NOW
                } else {
                    val ids = persistedQueue
                    val id = activeQueue.getOrNull(index)?.id ?: ids.getOrNull(index)
                    if (!ids.isNullOrEmpty() && id != null) {
                        PressPlaybackService.play(ctx, ids, id)
                        readerArticleId = null; tab = Tab.NOW
                    }
                }
            },
            onRemove = { index ->
                if (serviceActive) PressPlaybackService.queueRemove(ctx, index)
                else {
                    val list = activeQueue.toMutableList()
                    if (index in list.indices) {
                        list.removeAt(index)
                        scope.launch { repo.setQueue(list.map { it.id }); refreshMsg = "Removed from queue" }
                    }
                }
            },
            onMove = { from, to ->
                if (serviceActive) PressPlaybackService.queueMove(ctx, from, to)
                else {
                    val list = activeQueue.toMutableList()
                    if (from in list.indices && to in list.indices && from != to) {
                        val item = list.removeAt(from); list.add(to, item)
                        scope.launch { repo.setQueue(list.map { it.id }) }
                    }
                }
            },
            onClear = {
                showQueue = false
                if (serviceActive) PressPlaybackService.queueClear(ctx)
                else scope.launch { repo.setQueue(emptyList()); refreshMsg = "Queue cleared" }
            },
            onCycleMode = { cycleMode() },
            onDismiss = { showQueue = false },
        )
    }

    if (showAddFeed) {
        AlertDialog(
            onDismissRequest = { showAddFeed = false },
            containerColor = CardBg,
            title = { Text("Add a feed", color = Ink) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = addName, onValueChange = { addName = it }, label = { Text("Name (optional)") }, singleLine = true, colors = fieldColors())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = addUrl, onValueChange = { addUrl = it }, label = { Text("Feed or site URL") }, singleLine = true, colors = fieldColors())
                    Spacer(Modifier.height(10.dp))
                    Text("Type", color = InkDim, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FeedKind.entries.forEach { k ->
                            FilterChip(
                                selected = addKind == k, onClick = { addKind = k },
                                label = { Text(if (k == FeedKind.PODCAST) "Podcast" else "News / article") },
                                colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Language: ${PressLanguages.englishName(addLang)}", color = InkDim, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PressLanguages.all.forEach { lang ->
                            FilterChip(
                                selected = addLang == lang.code, onClick = { addLang = lang.code },
                                label = { Text(lang.native) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Paste an RSS/Atom feed URL (news or podcast). You can also share a link to Planetary Press from your browser.", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val group = if (addKind == FeedKind.PODCAST) "Podcasts" else "My feeds"
                            val ok = repo.addFeed(addName, addUrl, addKind, group, addLang)
                            if (ok) {
                                showAddFeed = false; addUrl = ""; addName = ""; addKind = FeedKind.ARTICLE; addLang = "en"
                                refreshMsg = "Feed added"; refreshAll()
                            } else refreshMsg = "Could not add feed (check URL / duplicate)"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddFeed = false }) { Text("Cancel", color = InkDim) } },
        )
    }
}

private fun shareExport(ctx: android.content.Context, a: Article, ext: String, mime: String, bytes: ByteArray) {
    val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "Press").apply { mkdirs() }
    val safe = a.title.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }.trim().take(60).ifBlank { "story" }
    val file = File(dir, "$safe.$ext")
    file.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, a.title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, "Export .$ext"))
}
