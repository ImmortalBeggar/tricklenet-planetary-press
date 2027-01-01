package com.tricklenet.press.ui

import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.tricklenet.press.data.Article
import com.tricklenet.press.data.DownloadInfo
import com.tricklenet.press.data.FeedKind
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
    var refreshBusy by remember { mutableStateOf(false) }
    var refreshMsg by remember { mutableStateOf<String?>(null) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(refreshMsg) { refreshMsg?.let { snackbar.showSnackbar(it) } }
    LaunchedEffect(importMsg) { importMsg?.let { snackbar.showSnackbar(it) } }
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
    // Keep the selected chip valid when the shortlist changes in Settings.
    LaunchedEffect(settings.languages) {
        if (selectedLang != "ALL" && selectedLang !in settings.languageCodes) selectedLang = "ALL"
    }
    // Note: enabling the bundled world feeds for a newly shortlisted language happens in the Settings tab
    // change handler below (not on app launch), so feeds a user disabled by hand are never re-enabled behind their back.
    val filteredArticles = articles.filter { a ->
        val f = feedById[a.feedId]
        val groupOk = selectedGroup == "All" || f?.group == selectedGroup
        val langOk = selectedLang == "ALL" || a.lang.equals(selectedLang, true) || f?.lang.equals(selectedLang, true)
        val q = searchQuery.trim().lowercase()
        val searchOk = q.isBlank() || listOf(a.title, a.summary, a.feedName, f?.group.orEmpty()).any { it.contains(q, true) } || (f?.tags?.any { it.contains(q, true) } == true)
        groupOk && langOk && searchOk
    }.sortedByDescending { if (it.published > 0) it.published else it.fetchedAt }

    fun playStation(random: Boolean = false) {
        val ids = filteredArticles.filter { !it.listened }.map { it.id }
            .ifEmpty { filteredArticles.map { it.id } }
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
    val activeQueue = if (serviceActive) np.queue else persistedQueue.mapNotNull { id -> articles.find { it.id == id } }
    val currentQueueId = if (serviceActive) np.article?.id else null
    val queueCount = activeQueue.size

    fun playArticle(article: Article, queue: List<Article> = articles.sortedByDescending { it.published }, startSentence: Int? = null) {
        PressPlaybackService.play(ctx, queue.map { it.id }, article.id, startSentence)
        readerArticleId = null; tab = Tab.NOW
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

    val groups = listOf("All") + feeds.map { it.group }.distinct()
    val visibleArticles = filteredArticles
    val unreadCount = articles.count { !it.listened }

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
        Box(modifier = Modifier.fillMaxSize().padding(inner).background(Bg)) {
            when (tab) {
                Tab.STATIONS -> StationsTab(
                    groups, selectedGroup, { selectedGroup = it },
                    languages = languageCodes, selectedLang = selectedLang, onSelectLang = { selectedLang = it },
                    query = searchQuery, onQueryChange = { searchQuery = it },
                    articles = visibleArticles, feeds = feeds,
                    repo = repo, settings = settings,
                    refreshBusy = refreshBusy, refreshMsg = refreshMsg,
                    onRefresh = { refreshAll() },
                    onPlayStation = { playStation(false) },
                    onCycleMode = { cycleMode() },
                    mode = settings.playbackMode,
                    onOpen = { openReader(it) },
                    onPlay = { playArticle(it, visibleArticles) },
                    onSave = { scope.launch { repo.toggleSaved(it.id) } },
                    onOpenPodcasts = { tab = Tab.PODCASTS },
                    actions = storyActions,
                    downloads = downloads,
                    downloadProgress = downloadProgress,
                )
                Tab.PODCASTS -> PodcastsTab(
                    allArticles = articles, feeds = feeds,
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
                    feeds, articles,
                    repo, settings,
                    onPlay = { playArticle(it, articles.filter { a -> a.saved || a.feedId == it.feedId }.sortedByDescending { a -> a.published }) },
                    onOpen = { openReader(it) },
                    onSave = { scope.launch { repo.toggleSaved(it.id) } },
                    onAdd = { showAddFeed = true },
                    onImport = { opml -> scope.launch { val n = runCatching { repo.importOpml(opml) }.getOrDefault(0); importMsg = "Imported $n feeds"; refreshAll() } },
                    onExport = {
                        scope.launch {
                            val opml = repo.exportOpml()
                            val send = Intent(Intent.ACTION_SEND).setType("text/xml").putExtra(Intent.EXTRA_TEXT, opml)
                            ctx.startActivity(Intent.createChooser(send, "Export OPML"))
                        }
                    },
                    onExportTxt = { a -> shareExport(ctx, a, "txt", "text/plain", repo.exportTxt(a).toByteArray(Charsets.UTF_8)) },
                    onExportEpub = { a -> shareExport(ctx, a, "epub", "application/epub+zip", repo.exportEpub(a)) },
                    onRemoveFeed = { scope.launch { repo.removeFeed(it.id) } },
                    onRefreshFeed = { f -> scope.launch { refreshBusy = true; val r = repo.refreshFeed(f.id, true); refreshBusy = false; refreshMsg = if (r.failed == 0) "Updated ${f.name}" else "Failed: ${r.message}" } },
                    onToggleFeed = { f, en -> scope.launch { repo.toggleFeed(f.id, en) } },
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
                        val added = s.languageCodes.filter { it !in settings.languageCodes }
                        scope.launch {
                            repo.saveSettings(s)
                            if (added.isNotEmpty()) {
                                val n = runCatching { repo.enableLanguageFeeds(added) }.getOrDefault(0)
                                if (n > 0) {
                                    refreshMsg = "Switched on $n built-in feed(s) for ${added.joinToString(", ") { c -> PressLanguages.englishName(c) }} — tap Sync feeds"
                                    com.tricklenet.press.data.PressLog.i("catalog", "Language shortlist added ${added.joinToString(",")} → enabled $n feed(s)")
                                }
                            }
                        }
                    },
                    onClear = { scope.launch { repo.clearCache(); refreshMsg = "Cache cleared (saved items kept)" } },
                    onMergeCatalog = { scope.launch { val changed = repo.mergeCatalog(); refreshMsg = if (changed) "Catalog updated" else "Catalog already up to date" } },
                )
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
                Column {
                    OutlinedTextField(value = addName, onValueChange = { addName = it }, label = { Text("Name (optional)") }, singleLine = true, colors = fieldColors())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = addUrl, onValueChange = { addUrl = it }, label = { Text("Feed or site URL") }, singleLine = true, colors = fieldColors())
                    Spacer(Modifier.height(8.dp))
                    Text("Paste an RSS/Atom URL. You can also share a link to Planetary Press from your browser.", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val ok = repo.addFeed(addName, addUrl, FeedKind.ARTICLE)
                            if (ok) {
                                showAddFeed = false; addUrl = ""; addName = ""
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
