package com.tricklenet.press.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tricklenet.press.BuildConfig
import com.tricklenet.press.data.AppUpdater
import com.tricklenet.press.data.Article
import com.tricklenet.press.data.DataMode
import com.tricklenet.press.data.DownloadInfo
import com.tricklenet.press.data.Feed
import com.tricklenet.press.data.FeedKind
import com.tricklenet.press.data.NewsGroup
import com.tricklenet.press.data.NewsGrouper
import com.tricklenet.press.data.PlaybackMode
import com.tricklenet.press.data.PodcastHit
import com.tricklenet.press.data.PressLanguages
import com.tricklenet.press.data.PressRepository
import com.tricklenet.press.data.PressSettings
import com.tricklenet.press.data.ThemeMode
import com.tricklenet.press.data.ThumbnailMode
import com.tricklenet.press.player.NowPlaying
import com.tricklenet.press.player.TtsVoiceCatalog
import com.tricklenet.press.player.TtsVoiceOption
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.tricklenet.press.ui.theme.Accent
import com.tricklenet.press.ui.theme.AccentSoft
import com.tricklenet.press.ui.theme.Bg
import com.tricklenet.press.ui.theme.Bg2
import com.tricklenet.press.ui.theme.Card2
import com.tricklenet.press.ui.theme.CardBg
import com.tricklenet.press.ui.theme.Danger
import com.tricklenet.press.ui.theme.Good
import com.tricklenet.press.ui.theme.Ink
import com.tricklenet.press.ui.theme.InkDim
import com.tricklenet.press.ui.theme.InkMuted
import com.tricklenet.press.ui.theme.Line
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

fun timeAgo(ts: Long): String {
    if (ts <= 0) return "just now"
    val diff = System.currentTimeMillis() - ts
    val m = TimeUnit.MILLISECONDS.toMinutes(diff)
    val h = TimeUnit.MILLISECONDS.toHours(diff)
    val d = TimeUnit.MILLISECONDS.toDays(diff)
    return when {
        m < 1 -> "now"
        m < 60 -> "${m}m ago"
        h < 24 -> "${h}h ago"
        d < 7 -> "${d}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink, unfocusedTextColor = Ink,
    focusedBorderColor = Accent, unfocusedBorderColor = Line,
    focusedLabelColor = Accent, unfocusedLabelColor = InkMuted,
    cursorColor = Accent, focusedContainerColor = Card2, unfocusedContainerColor = Card2,
)

@Composable
private fun Modifier.pressFeedback(interaction: MutableInteractionSource, pressedScale: Float = 0.97f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, label = "press-scale")
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (pressed) 0.86f else 1f
    }
}

/** How many stories/episodes/feeds are revealed per "Show more" tap (TARDIS-style incremental lists). */
private const val PAGE_SIZE = 30

fun formatMs(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(Locale.US, total / 60, total % 60)
}

/**
 * Audio-player style scrubber: drag to any sentence (TTS) or time position (podcast), labels update live
 * while dragging, and the seek is committed on release.
 */
@Composable
fun PlayerScrubber(
    isPodcast: Boolean,
    position: Float,
    duration: Float,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Accent,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val maxV = duration.coerceAtLeast(0f)
    val cur = (drag ?: position).coerceIn(0f, if (maxV > 0f) maxV else 0f)
    val frac = if (maxV > 0f) (cur / maxV).coerceIn(0f, 1f) else 0f
    val usable = enabled && maxV > 0f
    Column(modifier.fillMaxWidth()) {
        Slider(
            value = frac,
            enabled = usable,
            onValueChange = { f -> drag = f * maxV },
            onValueChangeFinished = {
                val v = drag
                drag = null
                if (v != null && usable) onSeek(v.coerceIn(0f, maxV))
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Line,
                disabledThumbColor = InkMuted, disabledActiveTrackColor = InkMuted, disabledInactiveTrackColor = Line,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            val totalInt = maxV.toInt()
            val curInt = cur.toInt()
            val left = when {
                !usable -> "—"
                isPodcast -> formatMs(cur.toLong())
                else -> "Sentence ${(curInt + 1).coerceIn(1, (totalInt + 1).coerceAtLeast(1))} of ${totalInt + 1}"
            }
            val right = when {
                !usable -> "—"
                isPodcast -> formatMs(maxV.toLong())
                else -> "${(maxV - cur).toInt().coerceAtLeast(0)} left"
            }
            Text(left, color = InkMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(right, color = InkMuted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Tiny draggable progress bar for the mini player (no 48 dp slider touch target stealing height). */
@Composable
fun MiniSeekBar(fraction: Float, enabled: Boolean, onSeek: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = (drag ?: fraction).coerceIn(0f, 1f)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(22.dp).padding(horizontal = 10.dp)
            .then(if (enabled) Modifier.pointerInput(Unit) {
                detectTapGestures { off -> if (size.width > 0) onSeek((off.x / size.width).coerceIn(0f, 1f)) }
            } else Modifier)
            .then(if (enabled) Modifier.pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off -> if (size.width > 0) drag = (off.x / size.width).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ -> if (size.width > 0) drag = (change.position.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { val v = drag; drag = null; if (v != null) onSeek(v) },
                    onDragCancel = { drag = null },
                )
            } else Modifier)
    ) {
        val trackW = maxWidth
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)).background(Line))
        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(shown).height(3.dp).clip(RoundedCornerShape(999.dp)).background(Accent))
        Box(Modifier.align(Alignment.CenterStart).offset(x = (trackW * shown - 5.dp).coerceAtLeast((-5).dp)).size(10.dp).clip(CircleShape).background(Accent))
    }
}

/** Extra per-story actions shared by every list (share, offline download, queue). */
data class StoryActions(
    val onShare: (Article) -> Unit = {},
    val onDownload: (Article) -> Unit = {},
    val onDeleteDownload: (Article) -> Unit = {},
    val onAddToQueue: (Article) -> Unit = {},
    val onPlayNext: (Article) -> Unit = {},
)

fun playbackModeIcon(mode: PlaybackMode): ImageVector = when (mode) {
    PlaybackMode.SERIAL -> Icons.Rounded.PlaylistPlay
    PlaybackMode.REPEAT_ONE -> Icons.Rounded.RepeatOne
    PlaybackMode.REPEAT_ALL -> Icons.Rounded.Repeat
    PlaybackMode.SHUFFLE -> Icons.Rounded.Shuffle
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
fun NowPlayingMini(
    np: NowPlaying,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit = {},
    onSeekSentence: (Int) -> Unit = {},
    onSeekPodcast: (Long) -> Unit = {},
    onCycleMode: () -> Unit = {},
) {
    val a = np.article ?: return
    val miniInteraction = remember { MutableInteractionSource() }
    val ttsTotal = np.totalSentences.coerceAtLeast(0)
    val seekable = if (np.isPodcast) np.podcastDurMs > 0L else ttsTotal > 1
    val fraction = when {
        np.isPodcast && np.podcastDurMs > 0L -> (np.podcastPosMs.toFloat() / np.podcastDurMs).coerceIn(0f, 1f)
        !np.isPodcast && ttsTotal > 0 -> ((np.sentenceIndex + 0.5f) / ttsTotal).coerceIn(0f, 1f)
        else -> 0f
    }
    Surface(color = CardBg, tonalElevation = 0.dp, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth().pressFeedback(miniInteraction, 0.99f).clickable(interactionSource = miniInteraction, indication = LocalIndication.current) { onOpen() }) {
        Column {
            if (seekable) {
                MiniSeekBar(fraction = fraction, enabled = true) { f ->
                    if (np.isPodcast) onSeekPodcast((f * np.podcastDurMs).toLong())
                    else onSeekSentence((f * ttsTotal).toInt().coerceIn(0, (ttsTotal - 1).coerceAtLeast(0)))
                }
            } else {
                Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
            }
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, bottom = 8.dp, top = if (seekable) 0.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
                    Icon(if (np.isPodcast) Icons.Rounded.Podcasts else Icons.Rounded.GraphicEq, null, tint = Accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.title, color = Ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = when {
                        np.isPodcast && np.podcastDurMs > 0 -> "${if (np.speaking) "Playing" else "Paused"} • ${formatMs(np.podcastPosMs)} / ${formatMs(np.podcastDurMs)}"
                        np.speaking && ttsTotal > 0 -> "Reading ${np.sentenceIndex + 1}/$ttsTotal • ${a.feedName}"
                        np.speaking -> "Reading now • ${a.feedName}"
                        else -> "Paused • ${a.feedName}"
                    }
                    Text(sub, color = InkMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onCycleMode, modifier = Modifier.size(36.dp)) {
                    Icon(playbackModeIcon(np.mode), "Playback mode: ${np.mode.label}", tint = if (np.mode == PlaybackMode.SERIAL) InkMuted else Accent, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onToggle) { Icon(if (np.speaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Accent) }
                IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.SkipNext, "Next", tint = InkDim) }
                IconButton(onClick = onStop, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Stop, "Stop", tint = InkDim, modifier = Modifier.size(19.dp)) }
            }
        }
    }
}

/** "News & articles" / "Podcasts" switch shared by the Stations and Podcasts pages. */
@Composable
fun BrowseModeChips(podcastsSelected: Boolean, onSelectNews: () -> Unit, onSelectPodcasts: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = !podcastsSelected, onClick = onSelectNews,
            label = { Text("News & articles") },
            leadingIcon = { Icon(Icons.Rounded.RssFeed, null, modifier = Modifier.size(16.dp)) },
            colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent, selectedLeadingIconColor = Accent, iconColor = InkMuted),
            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = !podcastsSelected, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)),
        )
        FilterChip(
            selected = podcastsSelected, onClick = onSelectPodcasts,
            label = { Text("Podcasts") },
            leadingIcon = { Icon(Icons.Rounded.Podcasts, null, modifier = Modifier.size(16.dp)) },
            colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent, selectedLeadingIconColor = Accent, iconColor = InkMuted),
            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = podcastsSelected, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)),
        )
    }
}

/** "Showing X of Y" + "Show more" row at the end of a paginated list. */
@Composable
fun LoadMoreRow(shown: Int, total: Int, unit: String, onMore: () -> Unit) {
    if (total <= 0) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Showing ${shown.coerceAtMost(total)} of $total $unit", color = InkMuted, style = MaterialTheme.typography.labelSmall)
        if (shown < total) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onMore, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Add, null, tint = Accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Show ${(total - shown).coerceAtMost(PAGE_SIZE)} more", color = Ink)
            }
        }
    }
}

/** Language filter chips: "All" plus the user's shortlist from Settings → Languages. */
@Composable
fun LanguageChipRow(languages: List<String>, selectedLang: String, onSelectLang: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Language, null, tint = Accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (listOf("ALL") + languages).forEach { code ->
                FilterChip(
                    selected = selectedLang == code, onClick = { onSelectLang(code) },
                    label = { Text(PressLanguages.chipLabel(code)) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedLang == code, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)),
                )
            }
        }
    }
}

@Composable
fun StationsTab(
    groups: List<String>, selectedGroup: String, onSelectGroup: (String) -> Unit,
    languages: List<String>, selectedLang: String, onSelectLang: (String) -> Unit,
    query: String, onQueryChange: (String) -> Unit,
    articles: List<Article>, feeds: List<Feed>,
    articleGroups: List<NewsGroup> = emptyList(),
    repo: PressRepository, settings: PressSettings,
    refreshBusy: Boolean, refreshMsg: String?,
    onRefresh: () -> Unit, onPlayStation: () -> Unit, onCycleMode: () -> Unit,
    mode: PlaybackMode = PlaybackMode.SERIAL,
    onOpen: (Article) -> Unit, onPlay: (Article) -> Unit, onSave: (Article) -> Unit,
    onOpenPodcasts: () -> Unit,
    actions: StoryActions = StoryActions(),
    downloads: Map<String, DownloadInfo> = emptyMap(),
    downloadProgress: Map<String, Float> = emptyMap(),
) {
    var visibleCount by remember { mutableIntStateOf(PAGE_SIZE) }
    var expandedGroups by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(selectedGroup, selectedLang, query) { visibleCount = PAGE_SIZE; expandedGroups = emptySet() }
    val feedById = remember(feeds) { feeds.associateBy { it.id } }
    // One entry per news item per language; extra providers stay collapsed under the primary story.
    val displayGroups = remember(articleGroups, articles) {
        if (articleGroups.isNotEmpty()) articleGroups else articles.map { NewsGroup(it) }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Bg2, Color.Transparent))).padding(horizontal = 20.dp, vertical = 18.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("TRICKLENET", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Planetary Press", style = MaterialTheme.typography.headlineLarge, color = Ink)
                            Spacer(Modifier.height(4.dp))
                            Text("A text radio for a noisy, slow world.", style = MaterialTheme.typography.bodyMedium, color = InkDim)
                        }
                        IconButton(onClick = onRefresh, enabled = !refreshBusy) {
                            if (refreshBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.Sync, "Sync", tint = Accent)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BrowseModeChips(podcastsSelected = false, onSelectNews = {}, onSelectPodcasts = onOpenPodcasts)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onPlayStation, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Tune in", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
                            Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(18.dp), tint = InkDim); Spacer(Modifier.width(6.dp)); Text("Sync feeds", color = InkDim)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = query, onValueChange = onQueryChange,
                        label = { Text("Search headlines, tags, stations") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = InkMuted, modifier = Modifier.size(18.dp)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(),
                    )
                    Spacer(Modifier.height(8.dp))
                    LanguageChipRow(languages = languages, selectedLang = selectedLang, onSelectLang = onSelectLang)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onCycleMode,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (mode == PlaybackMode.SERIAL) Line else Accent.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(playbackModeIcon(mode), null, tint = if (mode == PlaybackMode.SERIAL) InkDim else Accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mode: ${mode.label}", color = if (mode == PlaybackMode.SERIAL) InkDim else Accent, style = MaterialTheme.typography.labelMedium)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(mode.description, color = InkMuted, style = MaterialTheme.typography.labelSmall)
                            Text("Shortlist in Settings → Languages", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    AnimatedVisibility(visible = refreshMsg != null) {
                        Text(refreshMsg ?: "", color = InkMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { g ->
                    val selected = g == selectedGroup
                    FilterChip(
                        selected = selected, onClick = { onSelectGroup(g) },
                        label = { Text(g) },
                        colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent)
                    , border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)))
                }
            }
        }
        item {
            val reports = displayGroups.sumOf { it.size }
            SectionHeader(
                "Latest dispatches",
                if (reports > displayGroups.size) "${displayGroups.size} stories · $reports reports grouped" else "${displayGroups.size} stories",
            )
        }
        if (displayGroups.isEmpty()) {
            item {
                EmptyCard(
                    "No stories here yet",
                    if (selectedLang != "ALL") "Nothing cached for ${PressLanguages.englishName(selectedLang)} yet. Tap Sync feeds — or open Settings → Languages to add the language, which switches on its built-in feeds. Podcast episodes live on the Podcasts page."
                    else "Tap Sync feeds to fetch the latest headlines. Works best when you sync once on Wi-Fi, then listen offline on slow networks. Podcast episodes live on the Podcasts page."
                )
            }
        } else {
            items(displayGroups.take(visibleCount), key = { it.primary.id }) { group ->
                val article = group.primary
                val expanded = article.id in expandedGroups
                Column {
                    ArticleCard(
                        article = article, feed = feedById[article.feedId], repo = repo, settings = settings,
                        onOpen = { onOpen(article) }, onPlay = { onPlay(article) }, onSave = { onSave(article) },
                        download = downloads[article.id], downloadProgress = downloadProgress[article.id],
                        onDownload = { actions.onDownload(article) }, onDeleteDownload = { actions.onDeleteDownload(article) },
                        onShare = { actions.onShare(article) }, onAddToQueue = { actions.onAddToQueue(article) },
                    )
                    if (group.size > 1) {
                        val others = group.duplicates
                        val names = others.map { it.feedName.ifBlank { feedById[it.feedId]?.name ?: "Another provider" } }.distinct()
                        val barInteraction = remember(article.id) { MutableInteractionSource() }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentSoft.copy(alpha = 0.55f))
                                .pressFeedback(barInteraction, 0.98f)
                                .clickable(interactionSource = barInteraction, indication = LocalIndication.current) {
                                    expandedGroups = if (expanded) expandedGroups - article.id else expandedGroups + article.id
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Language, null, tint = Accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (expanded) "Also covered by ${others.size} other provider${if (others.size == 1) "" else "s"} — tap to hide"
                                    else "Also covered by ${others.size} other provider${if (others.size == 1) "" else "s"} — tap to show",
                                    color = Accent, style = MaterialTheme.typography.labelMedium,
                                )
                                Text(names.joinToString(" · "), color = InkMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, if (expanded) "Hide other reports" else "Show other reports", tint = Accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (group.size > 1 && expanded) {
                        group.duplicates.forEach { dup ->
                            ArticleCard(
                                article = dup, feed = feedById[dup.feedId], repo = repo, settings = settings,
                                onOpen = { onOpen(dup) }, onPlay = { onPlay(dup) }, onSave = { onSave(dup) },
                                download = downloads[dup.id], downloadProgress = downloadProgress[dup.id],
                                onDownload = { actions.onDownload(dup) }, onDeleteDownload = { actions.onDeleteDownload(dup) },
                                onShare = { actions.onShare(dup) }, onAddToQueue = { actions.onAddToQueue(dup) },
                            )
                        }
                    }
                }
            }
            item { LoadMoreRow(shown = visibleCount, total = displayGroups.size, unit = "stories") { visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(displayGroups.size) } }
        }
    }
}

/**
 * Separate Podcasts browse/search page: shows episodes from podcast feeds and audio-enclosure articles,
 * with its own search box, language chips, show filter, "Play latest" and incremental "Show more" paging.
 */
/**
 * Podcast shelf: every podcast show in the library (bundled world shows + custom feeds) is listed even
 * before its episodes are cached, with one-tap switch-on/sync, world-wide show search (iTunes directory),
 * direct RSS add, episode search, language chips, "Play latest" and incremental "Show more" paging.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PodcastsTab(
    allArticles: List<Article>, feeds: List<Feed>,
    repo: PressRepository, settings: PressSettings,
    languages: List<String>, selectedLang: String, onSelectLang: (String) -> Unit,
    refreshBusy: Boolean, refreshMsg: String?,
    onRefresh: () -> Unit, onOpenNews: () -> Unit,
    onPlay: (Article, List<Article>) -> Unit, onPlayAll: (List<Article>) -> Unit,
    onOpen: (Article) -> Unit, onSave: (Article) -> Unit,
    onRefreshFeed: (Feed) -> Unit = {},
    onRemoveFeed: (Feed) -> Unit = {},
    actions: StoryActions = StoryActions(),
    downloads: Map<String, DownloadInfo> = emptyMap(),
    downloadProgress: Map<String, Float> = emptyMap(),
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedShow by remember { mutableStateOf("All shows") }
    var visibleCount by remember { mutableIntStateOf(PAGE_SIZE) }
    var showSearch by remember { mutableStateOf(false) }
    var shelfMsg by remember { mutableStateOf<String?>(null) }
    var busyFeedId by remember { mutableStateOf<String?>(null) }
    val feedById = remember(feeds) { feeds.associateBy { it.id } }
    val podcastFeeds = remember(feeds, allArticles) {
        feeds.filter { f -> f.kind == FeedKind.PODCAST || f.group.equals("Podcasts", true) || f.group.equals("My podcasts", true) || allArticles.any { it.feedId == f.id && !it.audioUrl.isNullOrBlank() } }
    }
    val podcastFeedIds = remember(podcastFeeds) { podcastFeeds.map { it.id }.toSet() }
    val episodeCounts = remember(allArticles, podcastFeeds) {
        allArticles.filter { a -> a.feedId in podcastFeedIds && !a.audioUrl.isNullOrBlank() }.groupingBy { it.feedId }.eachCount()
    }
    val q = query.trim().lowercase()
    // Strict language contract: built-in shows and episodes outside the shortlist never appear.
    val allowedLangs = remember(languages) { languages.map { it.lowercase().take(2) }.toSet() }
    fun shortlisted(f: Feed?, a: Article? = null): Boolean {
        if (f != null) return f.isCustom || f.lang.lowercase().take(2) in allowedLangs
        val code = a?.lang?.lowercase()?.take(2) ?: return false
        return code in allowedLangs
    }
    val podcasts = allArticles.filter { a ->
        val f = feedById[a.feedId]
        val isPodcast = !a.audioUrl.isNullOrBlank() || a.feedId in podcastFeedIds || f?.kind == FeedKind.PODCAST
        val langOk = selectedLang == "ALL" || a.lang.equals(selectedLang, true) || f?.lang.equals(selectedLang, true)
        val showOk = selectedShow == "All shows" || a.feedName == selectedShow || a.feedId == selectedShow
        val searchOk = q.isBlank() || listOf(a.title, a.summary, a.feedName, a.author).any { it.contains(q, true) } || (f?.tags?.any { it.contains(q, true) } == true)
        isPodcast && shortlisted(f, a) && (f == null || f.enabled) && langOk && showOk && searchOk
    }.sortedByDescending { if (it.published > 0) it.published else it.fetchedAt }
    val shelfFeeds = remember(podcastFeeds, selectedLang, episodeCounts, feeds, allowedLangs) {
        podcastFeeds.filter { shortlisted(it) && (selectedLang == "ALL" || it.lang.equals(selectedLang, true)) }
            .sortedWith(compareByDescending<Feed> { it.enabled }.thenByDescending { episodeCounts[it.id] ?: 0 }.thenBy { it.name })
    }
    val showNames = remember(shelfFeeds) { shelfFeeds.map { it.name }.distinct() }
    LaunchedEffect(selectedLang, selectedShow, query) { visibleCount = PAGE_SIZE }
    LaunchedEffect(showNames) { if (selectedShow != "All shows" && selectedShow !in showNames) selectedShow = "All shows" }

    fun enableAndSync(feed: Feed) {
        if (busyFeedId != null) return
        busyFeedId = feed.id
        shelfMsg = "Switching on ${feed.name} and fetching episodes…"
        scope.launch {
            if (!feed.enabled) runCatching { repo.toggleFeed(feed.id, true) }
            val r = runCatching { repo.refreshFeed(feed.id, true) }.getOrNull()
            busyFeedId = null
            shelfMsg = when {
                r == null -> "Could not fetch ${feed.name}: network error"
                r.ok > 0 && r.added > 0 -> "${feed.name}: ${r.added} episode(s) fetched"
                r.ok > 0 -> "${feed.name} updated"
                else -> "Could not fetch ${feed.name}: ${r.message ?: "network error"}"
            }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Bg2, Color.Transparent))).padding(horizontal = 20.dp, vertical = 18.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("TRICKLENET", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Podcast shelf", style = MaterialTheme.typography.headlineLarge, color = Ink)
                            Spacer(Modifier.height(4.dp))
                            Text("World shows in the same queue as your news. Switch a show on, or search the world's podcast directory.", style = MaterialTheme.typography.bodyMedium, color = InkDim)
                        }
                        IconButton(onClick = onRefresh, enabled = !refreshBusy) {
                            if (refreshBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.Sync, "Sync", tint = Accent)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BrowseModeChips(podcastsSelected = true, onSelectNews = onOpenNews, onSelectPodcasts = {})
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showSearch = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Public, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Find podcasts", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { if (podcasts.isNotEmpty()) onPlayAll(podcasts) },
                            enabled = podcasts.isNotEmpty(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.5f)),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Play latest")
                        }
                        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
                            Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(18.dp), tint = InkDim); Spacer(Modifier.width(6.dp)); Text("Sync feeds", color = InkDim)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text("Search episodes, shows, hosts") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = InkMuted, modifier = Modifier.size(18.dp)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(),
                    )
                    Spacer(Modifier.height(8.dp))
                    LanguageChipRow(languages = languages, selectedLang = selectedLang, onSelectLang = onSelectLang)
                    if (shelfMsg != null || refreshMsg != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(shelfMsg ?: refreshMsg ?: "", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Podcast shows", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
                    Text("${shelfFeeds.size} shows · ${shelfFeeds.count { it.enabled }} on", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                }
                Spacer(Modifier.height(6.dp))
                if (shelfFeeds.isEmpty()) {
                    Text("No podcast shows for this language filter. Tap Find podcasts to search the world's directory.", color = InkMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                } else {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        shelfFeeds.forEach { f ->
                            val enabled = f.enabled
                            val count = episodeCounts[f.id] ?: 0
                            val busy = busyFeedId == f.id
                            val selected = selectedShow == f.name
                            val cardInteraction = remember(f.id) { MutableInteractionSource() }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (selected) AccentSoft else Card2),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.width(172.dp).pressFeedback(cardInteraction, 0.97f).clickable(interactionSource = cardInteraction, indication = LocalIndication.current) {
                                    if (!enabled) enableAndSync(f) else selectedShow = if (selected) "All shows" else f.name
                                },
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Podcasts, null, tint = if (enabled) Accent else InkMuted, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(PressLanguages.chipLabel(f.lang), style = MaterialTheme.typography.labelSmall, color = if (enabled) Accent else InkMuted)
                                        Spacer(Modifier.weight(1f))
                                        when {
                                            busy -> CircularProgressIndicator(Modifier.size(14.dp), color = Accent, strokeWidth = 2.dp)
                                            f.lastError != null -> Icon(Icons.Rounded.ErrorOutline, "Sync issue", tint = Danger, modifier = Modifier.size(15.dp))
                                            enabled -> Icon(Icons.Rounded.CheckCircle, "On", tint = Good, modifier = Modifier.size(15.dp))
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.Rounded.Close,
                                            if (f.isCustom) "Remove ${f.name}" else "Remove ${f.name} from shelf",
                                            tint = InkMuted,
                                            modifier = Modifier.size(15.dp).clip(RoundedCornerShape(6.dp)).clickable { onRemoveFeed(f) },
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(f.name, color = Ink, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        when {
                                            busy -> "Fetching episodes…"
                                            !enabled && count > 0 -> "$count episode(s) · Off · tap to switch on"
                                            !enabled -> "Off · tap to switch on"
                                            count > 0 -> "$count episode(s) cached"
                                            f.lastError != null -> "Issue: ${f.lastError}"
                                            else -> "On · tap Sync feeds to fetch"
                                        },
                                        color = if (enabled && f.lastError != null && !busy) Danger else InkMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showNames.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf("All shows") + showNames).forEach { show ->
                            val selected = show == selectedShow
                            FilterChip(
                                selected = selected, onClick = { selectedShow = show },
                                label = { Text(show, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)),
                            )
                        }
                    }
                }
            }
        }
        item { SectionHeader("Latest episodes", "${podcasts.size} episodes") }
        if (podcasts.isEmpty()) {
            item {
                EmptyCard(
                    "No podcast episodes cached yet",
                    if (q.isNotBlank() || selectedShow != "All shows" || selectedLang != "ALL") "No episodes match this search/filter. Try All shows or All languages — or switch on more shows above."
                    else "Tap a show above to switch it on and fetch its episodes, or tap Find podcasts to search the world's directory and add any show by name or RSS URL."
                )
            }
        } else {
            items(podcasts.take(visibleCount), key = { it.id }) { article ->
                ArticleCard(
                    article = article, feed = feedById[article.feedId], repo = repo, settings = settings,
                    onOpen = { onOpen(article) }, onPlay = { onPlay(article, podcasts) }, onSave = { onSave(article) },
                    download = downloads[article.id], downloadProgress = downloadProgress[article.id],
                    onDownload = { actions.onDownload(article) }, onDeleteDownload = { actions.onDeleteDownload(article) },
                    onShare = { actions.onShare(article) }, onAddToQueue = { actions.onAddToQueue(article) },
                )
            }
            item { LoadMoreRow(shown = visibleCount, total = podcasts.size, unit = "episodes") { visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(podcasts.size) } }
        }
    }
    if (showSearch) {
        PodcastSearchDialog(
            repo = repo,
            initialLang = selectedLang,
            onDismiss = { showSearch = false },
            onAdded = { m -> shelfMsg = m },
        )
    }
}

/**
 * World-wide podcast show search backed by the iTunes Search API, with a direct RSS URL field.
 * Adding a show creates a PODCAST feed in the "Podcasts" group, refreshes it once and closes nothing —
 * users can add several shows in one visit.
 */
@Composable
fun PodcastSearchDialog(
    repo: PressRepository,
    initialLang: String,
    onDismiss: () -> Unit,
    onAdded: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<PodcastHit>?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    val lang = if (initialLang == "ALL") "en" else initialLang
    val addedUrls = remember { mutableSetOf<String>() }

    fun addFeed(name: String, feedUrl: String, key: String) {
        if (adding != null) return
        adding = key
        msg = null
        scope.launch {
            val ok = runCatching { repo.addFeed(name, feedUrl, FeedKind.PODCAST, "Podcasts") }.getOrDefault(false)
            if (!ok) {
                adding = null
                msg = "Already in your library, or that URL is not a valid feed address."
                return@launch
            }
            addedUrls.add(key)
            val norm = repo.normalizeUrl(feedUrl)
            val feed = runCatching { repo.feedsFlow.first().firstOrNull { it.url == norm } }.getOrNull()
            val text = if (feed != null) {
                val r = runCatching { repo.refreshFeed(feed.id, true) }.getOrNull()
                when {
                    r == null -> "Added ${feed.name} — sync it from the shelf"
                    r.ok > 0 -> "Added ${feed.name} · ${r.added} episode(s) fetched"
                    else -> "Added ${feed.name}, but fetching failed: ${r.message ?: "network error"}"
                }
            } else "Added."
            adding = null
            msg = text
            onAdded(text)
        }
    }
    fun runSearch() {
        val term = q.trim()
        if (term.length < 2) { msg = "Type at least 2 letters to search shows."; return }
        if (searching) return
        searching = true; msg = null
        scope.launch {
            val res = runCatching { repo.searchPodcasts(term, lang) }.getOrElse { emptyList() }
            results = res
            searching = false
            if (res.isEmpty()) msg = "No shows found for \"$term\". Check your connection, try another spelling, or paste the show's RSS URL above."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Find podcasts", color = Ink) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text("Search the world's podcast directory by show name or topic, then add any show to your shelf. Results prefer ${PressLanguages.englishName(lang)} (the language chip selected on the Podcasts page).", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = q, onValueChange = { q = it },
                        label = { Text("Show name or topic") }, singleLine = true,
                        modifier = Modifier.weight(1f), colors = fieldColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    )
                    Button(
                        onClick = { runSearch() }, enabled = !searching,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (searching) CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFF1A1206), strokeWidth = 2.dp)
                        else Text("Search", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("…or paste an RSS feed URL") }, singleLine = true, modifier = Modifier.weight(1f), colors = fieldColors())
                    OutlinedButton(onClick = { addFeed("", url, "url:${url.trim()}") }, enabled = url.isNotBlank() && adding == null, shape = RoundedCornerShape(12.dp)) {
                        if (adding == "url:${url.trim()}") CircularProgressIndicator(Modifier.size(14.dp), color = Accent, strokeWidth = 2.dp)
                        else Text("Add URL", color = Ink)
                    }
                }
                if (msg != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(msg ?: "", color = InkDim, style = MaterialTheme.typography.bodySmall)
                }
                val res = results
                if (res != null && res.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("${res.size} SHOWS FOUND", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 1.sp)
                    res.forEach { hit ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(hit.name.ifBlank { hit.feedUrl }, color = Ink, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val meta = listOf(hit.artist, hit.genre, if (hit.episodes > 0) "${hit.episodes} eps" else "", hit.country).filter { it.isNotBlank() }.joinToString(" · ")
                                if (meta.isNotBlank()) Text(meta, color = InkMuted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            val key = hit.feedUrl
                            val done = key in addedUrls
                            TextButton(onClick = { addFeed(hit.name, hit.feedUrl, key) }, enabled = adding == null && !done, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                when {
                                    adding == key -> CircularProgressIndicator(Modifier.size(14.dp), color = Accent, strokeWidth = 2.dp)
                                    done -> Text("Added ✓", color = Good, style = MaterialTheme.typography.labelMedium)
                                    else -> Text("Add", color = Accent, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        HorizontalDivider(color = Line)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = Accent) } },
    )
}

@Composable
fun SectionHeader(title: String, meta: String = "") {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = InkMuted)
    }
}

@Composable
fun EmptyCard(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(20.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.RssFeed, null, tint = Accent, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = InkDim)
        }
    }
}

@Composable
fun StoryThumbnail(
    article: Article,
    repo: PressRepository,
    settings: PressSettings,
    modifier: Modifier = Modifier,
    corner: Dp = 14.dp,
) {
    if (article.imageUrl.isNullOrBlank() || settings.thumbnailMode == ThumbnailMode.OFF) return
    val allowMetered = settings.thumbnailMode == ThumbnailMode.ALWAYS
    var file by remember(article.imageUrl) { mutableStateOf(repo.thumbnails.cachedFile(article.imageUrl)) }
    LaunchedEffect(article.imageUrl, settings.thumbnailMode) {
        if (file == null && settings.thumbnailMode != ThumbnailMode.OFF) {
            file = runCatching { repo.loadThumbnail(article, allowMetered) }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(corner)
    Box(
        modifier.clip(shape).background(Brush.linearGradient(listOf(Color(0xFF24435B), Color(0xFF0D1B2A)))),
        contentAlignment = Alignment.Center,
    ) {
        val f = file
        if (f != null && f.exists()) {
            AsyncImage(model = f, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.AutoMirrored.Rounded.Article, null, tint = Accent.copy(alpha = 0.65f), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun ArticleCard(
    article: Article, feed: Feed?, repo: PressRepository, settings: PressSettings,
    onOpen: () -> Unit, onPlay: () -> Unit, onSave: () -> Unit,
    download: DownloadInfo? = null,
    downloadProgress: Float? = null,
    onDownload: () -> Unit = {},
    onDeleteDownload: () -> Unit = {},
    onShare: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
) {
    val showThumb = settings.thumbnailMode != ThumbnailMode.OFF && !article.imageUrl.isNullOrBlank()
    val cardInteraction = remember { MutableInteractionSource() }
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()
            .pressFeedback(cardInteraction, 0.985f)
            .clickable(interactionSource = cardInteraction, indication = LocalIndication.current) { onOpen() }
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                if (showThumb) {
                    StoryThumbnail(article, repo, settings, Modifier.width(104.dp).height(78.dp))
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val tag = feed?.group ?: "Feed"
                        Text(tag.uppercase(), style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 1.sp, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(3.dp).clip(CircleShape).background(InkMuted))
                        Spacer(Modifier.width(8.dp))
                        Text(article.feedName, style = MaterialTheme.typography.labelSmall, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(timeAgo(article.published.takeIf { it > 0 } ?: article.fetchedAt), style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(article.title, style = if (showThumb) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, color = if (article.listened) InkDim else Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (article.summary.isNotBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(article.summary, style = MaterialTheme.typography.bodySmall, color = InkDim, maxLines = if (showThumb) 2 else 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (article.listened || article.fullTextFetched || download != null || article.durationSec > 0) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (article.listened) StatusPill("Listened", Good)
                    if (article.fullTextFetched) StatusPill("Full article saved", Accent)
                    if (download != null) StatusPill("Offline", Good)
                    if (article.durationSec > 0) Text(formatMs(article.durationSec * 1000L), style = MaterialTheme.typography.labelSmall, color = InkMuted)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = if (article.listened) Card2 else AccentSoft, contentColor = Accent), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), shape = RoundedCornerShape(12.dp)) {
                    Icon(if (article.audioUrl != null) Icons.Rounded.Podcasts else Icons.Rounded.Headphones, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (article.audioUrl != null) "Play" else "Listen", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(6.dp))
                OutlinedButton(onClick = onOpen, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
                    Icon(Icons.AutoMirrored.Rounded.Article, null, tint = Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (article.fullTextFetched) "Read full" else "Read", style = MaterialTheme.typography.labelLarge, color = Ink)
                }
                Spacer(Modifier.weight(1f))
                if (!article.audioUrl.isNullOrBlank()) {
                    when {
                        download != null -> IconButton(onClick = onDeleteDownload, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.DownloadDone, "Downloaded — tap to remove", tint = Good, modifier = Modifier.size(21.dp))
                        }
                        downloadProgress != null -> Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(progress = { downloadProgress.coerceIn(0f, 1f) }, modifier = Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
                        }
                        else -> IconButton(onClick = onDownload, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Download, "Download for offline", tint = Accent, modifier = Modifier.size(21.dp))
                        }
                    }
                }
                IconButton(onClick = onAddToQueue, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.QueueMusic, "Add to queue", tint = InkMuted, modifier = Modifier.size(21.dp)) }
                IconButton(onClick = onShare, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.Share, "Share", tint = InkMuted, modifier = Modifier.size(19.dp)) }
                IconButton(onClick = onSave, modifier = Modifier.size(38.dp)) { Icon(if (article.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Save", tint = if (article.saved) Accent else InkMuted, modifier = Modifier.size(21.dp)) }
            }
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Box(Modifier.background(color.copy(alpha = 0.14f), RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall)
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowTab(
    np: NowPlaying, article: Article?,
    onToggle: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit, onStop: () -> Unit,
    onSave: (Article) -> Unit, onSeek: (Int) -> Unit, onOpenLink: (Article) -> Unit,
    fetchingFull: Boolean = false, onFetchFull: (Article) -> Unit = {},
    onPlayThis: (Article) -> Unit = {},
    onOpenReader: (Article) -> Unit = {},
    onSeekPodcast: (Long) -> Unit = {},
    onStep: (Int) -> Unit = {},
    download: DownloadInfo? = null,
    downloadProgress: Float? = null,
    queueSize: Int = 0,
    onShare: (Article) -> Unit = {},
    onDownload: (Article) -> Unit = {},
    onDeleteDownload: (Article) -> Unit = {},
    onAddToQueue: (Article) -> Unit = {},
    onPlayNext: (Article) -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onCycleMode: () -> Unit = {},
) {
    val a = article ?: np.article
    val isCurrent = np.article?.id == a?.id
    val isPlaying = isCurrent && np.speaking
    if (a == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            Text("The reading desk", style = MaterialTheme.typography.headlineMedium, color = Ink)
            Spacer(Modifier.height(16.dp))
            EmptyCard("Nothing playing", "Pick a station and tap Tune in, or open any story and press Listen.")
        }
        return
    }
    val fullBody = a.text.ifBlank { a.summary }
    val sentences = remember(a.text, a.summary, a.title) {
        com.tricklenet.press.player.TextSpeech.splitSentences(a.text.ifBlank { a.summary }.ifBlank { a.title })
    }
    val listState = rememberLazyListState()
    val active = if (isCurrent && !np.isPodcast) np.sentenceIndex else -1
    // Item map: 0 title, 1 player card, 2 actions, 3 preview, 4 transcript header, 5+ sentences.
    LaunchedEffect(active, a.id, sentences.size) {
        if (active in sentences.indices) {
            runCatching { listState.animateScrollToItem(5 + active) }
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
                Spacer(Modifier.height(6.dp))
                Text("The reading desk", style = MaterialTheme.typography.headlineMedium, color = Ink)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.feedName.uppercase(), style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                        if (a.saved) Icon(Icons.Rounded.Bookmark, null, tint = Accent, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(a.title, style = MaterialTheme.typography.headlineSmall, color = Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (a.author.isNotBlank()) { Text(a.author, style = MaterialTheme.typography.bodySmall, color = InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)); Spacer(Modifier.width(10.dp)) }
                        Text(timeAgo(a.published.takeIf { it > 0 } ?: a.fetchedAt), style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                    Spacer(Modifier.height(16.dp))
                    val status = when {
                        isCurrent && np.error != null -> np.error
                        isCurrent && np.speaking && np.isPodcast -> "Playing podcast"
                        isCurrent && np.speaking -> "Reading sentence ${(np.sentenceIndex + 1).coerceAtLeast(1)} of ${np.totalSentences.coerceAtLeast(1)}"
                        isCurrent -> "Paused"
                        else -> "Ready to listen"
                    }
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = if (isCurrent && np.error != null) Danger else InkDim)
                    Spacer(Modifier.height(10.dp))
                    if (isCurrent) {
                        val ttsTotal = np.totalSentences.coerceAtLeast(0)
                        val isPod = np.isPodcast
                        PlayerScrubber(
                            isPodcast = isPod,
                            position = if (isPod) np.podcastPosMs.toFloat() else np.sentenceIndex.toFloat(),
                            duration = if (isPod) np.podcastDurMs.toFloat() else (ttsTotal - 1).coerceAtLeast(0).toFloat(),
                            enabled = if (isPod) np.podcastDurMs > 0L else ttsTotal > 1,
                            onSeek = { v -> if (isPod) onSeekPodcast(v.toLong()) else onSeek(v.toInt().coerceIn(0, (ttsTotal - 1).coerceAtLeast(0))) },
                        )
                    } else {
                        LinearProgressIndicator(progress = { 0f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)), color = Accent, trackColor = Line)
                    }
                    Spacer(Modifier.height(8.dp))
                    val playInteraction = remember { MutableInteractionSource() }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPrev) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Ink, modifier = Modifier.size(28.dp)) }
                        IconButton(onClick = { onStep(-1) }, enabled = isCurrent) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.FastRewind, "Rewind", tint = if (isCurrent) Ink else InkMuted, modifier = Modifier.size(26.dp))
                                Text(if (isCurrent && np.isPodcast) "10s" else "Sentences", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Box(
                            Modifier.size(64.dp).pressFeedback(playInteraction, 0.9f).clip(CircleShape).background(if (isPlaying) Accent else AccentSoft)
                                .clickable(interactionSource = playInteraction, indication = LocalIndication.current) { if (isCurrent) onToggle() else onPlayThis(a) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (isPlaying) "Pause" else "Play",
                                tint = if (isPlaying) Color(0xFF1A1206) else Accent,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        IconButton(onClick = { onStep(1) }, enabled = isCurrent) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.FastForward, "Forward", tint = if (isCurrent) Ink else InkMuted, modifier = Modifier.size(26.dp))
                                Text(if (isCurrent && np.isPodcast) "10s" else "Sentences", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, "Next", tint = Ink, modifier = Modifier.size(28.dp)) }
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.Center) {
                        TextButton(onClick = onStop) { Icon(Icons.Rounded.Stop, null, tint = InkMuted, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Stop", color = InkMuted) }
                        TextButton(onClick = onCycleMode) {
                            Icon(playbackModeIcon(np.mode), null, tint = if (np.mode == PlaybackMode.SERIAL) InkDim else Accent, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Mode: ${np.mode.label}", color = if (np.mode == PlaybackMode.SERIAL) InkDim else Accent, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = onOpenQueue) {
                            Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Queue ($queueSize)", color = Accent, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text(np.mode.description, style = MaterialTheme.typography.labelSmall, color = InkMuted, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        item {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSave(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                        Icon(if (a.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, tint = Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp)); Text(if (a.saved) "Saved" else "Save", color = InkDim)
                    }
                    Button(
                        onClick = { onOpenReader(a) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentSoft, contentColor = Accent),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Article, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("Open reader", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(onClick = { onShare(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                        Icon(Icons.Rounded.Share, null, tint = Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp)); Text("Share", color = InkDim)
                    }
                    if (!a.audioUrl.isNullOrBlank()) {
                        when {
                            download != null -> OutlinedButton(onClick = { onDeleteDownload(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                Icon(Icons.Rounded.DownloadDone, null, tint = Good, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp)); Text("Downloaded ✓", color = Good)
                            }
                            downloadProgress != null -> OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                CircularProgressIndicator(progress = { downloadProgress.coerceIn(0f, 1f) }, modifier = Modifier.size(15.dp), color = Accent, strokeWidth = 2.dp)
                                Spacer(Modifier.width(5.dp)); Text("Downloading ${(downloadProgress * 100).toInt()}%", color = InkDim)
                            }
                            else -> OutlinedButton(onClick = { onDownload(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                Icon(Icons.Rounded.Download, null, tint = Accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp)); Text("Download", color = InkDim)
                            }
                        }
                    }
                    if (!isCurrent) {
                        OutlinedButton(onClick = { onAddToQueue(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp)); Text("Add to queue", color = InkDim)
                        }
                    }
                }
                if (a.link.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onFetchFull(a) }, enabled = !fetchingFull, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            if (fetchingFull) CircularProgressIndicator(Modifier.size(14.dp), color = Accent, strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.CloudDownload, null, tint = Accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp)); Text(if (a.fullTextFetched) "Refresh text" else "Fetch full text", color = InkDim)
                        }
                        OutlinedButton(onClick = { onOpenLink(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = InkDim, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp)); Text("Original", color = InkDim)
                        }
                        OutlinedButton(onClick = { onPlayNext(a) }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp)); Text("Play next", color = InkDim)
                        }
                    }
                }
                if (a.fullTextFetched || download != null) {
                    Spacer(Modifier.height(8.dp))
                    if (a.fullTextFetched) Text(
                        "Reader mode · ${a.words} words · ${a.readMins} min read · ${a.savedPct}% less data (cached offline)",
                        color = InkMuted, style = MaterialTheme.typography.bodySmall,
                    )
                    if (download != null) Text("Downloaded for offline listening · ${formatBytes(download.bytes)}", color = Good, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (a.fullTextFetched) "Article" else "Feed summary", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onOpenReader(a) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text(if (a.fullTextFetched) "Read full article" else "Open reader", color = Accent, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Card2), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp)) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)) {
                        Text(fullBody.ifBlank { "No text yet for this story." }, color = InkDim, style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Live transcript", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
                Text(if (isCurrent) "Tap a sentence to jump" else "Tap a sentence to play from here", style = MaterialTheme.typography.labelSmall, color = InkMuted)
            }
        }
        if (sentences.isEmpty()) {
            item { EmptyCard("No text extracted", "Sync this feed or tap Fetch full text to read the source article.") }
        } else {
            itemsIndexed(sentences) { idx, sentence ->
                val isActive = idx == active
                val sentenceInteraction = remember(sentence) { MutableInteractionSource() }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .pressFeedback(sentenceInteraction, 0.985f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isActive) AccentSoft else Card2)
                        .clickable(interactionSource = sentenceInteraction, indication = LocalIndication.current) { onSeek(idx) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        "%02d".format(idx + 1),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) Accent else InkMuted,
                        modifier = Modifier.padding(top = 4.dp, end = 12.dp),
                    )
                    Text(
                        sentence,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isActive) Ink else InkDim,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        lineHeight = 26.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun ReaderScreen(
    article: Article,
    np: NowPlaying,
    repo: PressRepository,
    settings: PressSettings,
    fetchingFull: Boolean,
    message: String? = null,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onPlayThis: () -> Unit,
    onToggle: () -> Unit,
    onFetchFull: () -> Unit,
    onOpenLink: () -> Unit,
    onExportTxt: () -> Unit,
    onExportEpub: () -> Unit,
    onStep: (Int) -> Unit = {},
    onSeekPodcast: (Long) -> Unit = {},
    onSeekSentence: (Int) -> Unit = {},
    download: DownloadInfo? = null,
    downloadProgress: Float? = null,
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDeleteDownload: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onPlayNext: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val isCurrent = np.article?.id == article.id
    val isPlaying = isCurrent && np.speaking
    var mode by remember(article.id) { mutableStateOf(if (article.fullTextFetched) 1 else 0) }
    LaunchedEffect(article.fullTextFetched) { if (article.fullTextFetched) mode = 1 }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Ink) }
            Column(Modifier.weight(1f)) {
                Text("READER", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
                Text(article.feedName, style = MaterialTheme.typography.bodySmall, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, "Share", tint = Ink) }
            IconButton(onClick = onSave) { Icon(if (article.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Save", tint = if (article.saved) Accent else InkMuted) }
        }
        HorizontalDivider(color = Line)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) {
            if (settings.thumbnailMode != ThumbnailMode.OFF && !article.imageUrl.isNullOrBlank()) {
                StoryThumbnail(article, repo, settings, Modifier.fillMaxWidth().height(170.dp), corner = 20.dp)
                Spacer(Modifier.height(14.dp))
            }
            Text(article.title, style = MaterialTheme.typography.headlineMedium, color = Ink)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (article.author.isNotBlank()) {
                    Text(article.author, style = MaterialTheme.typography.bodySmall, color = InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(10.dp))
                }
                Text(timeAgo(article.published.takeIf { it > 0 } ?: article.fetchedAt), style = MaterialTheme.typography.bodySmall, color = InkMuted)
            }
            if (isCurrent) {
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        np.error != null -> np.error
                        isPlaying && np.isPodcast -> "Playing podcast"
                        isPlaying -> "Reading sentence ${(np.sentenceIndex + 1).coerceAtLeast(1)} of ${np.totalSentences.coerceAtLeast(1)}"
                        else -> "Paused"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (np.error != null) Danger else Accent,
                )
                Spacer(Modifier.height(6.dp))
                val ttsTotal = np.totalSentences.coerceAtLeast(0)
                PlayerScrubber(
                    isPodcast = np.isPodcast,
                    position = if (np.isPodcast) np.podcastPosMs.toFloat() else np.sentenceIndex.toFloat(),
                    duration = if (np.isPodcast) np.podcastDurMs.toFloat() else (ttsTotal - 1).coerceAtLeast(0).toFloat(),
                    enabled = if (np.isPodcast) np.podcastDurMs > 0L else ttsTotal > 1,
                    onSeek = { v -> if (np.isPodcast) onSeekPodcast(v.toLong()) else onSeekSentence(v.toInt().coerceIn(0, (ttsTotal - 1).coerceAtLeast(0))) },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onStep(-1) }) {
                        Icon(Icons.Rounded.FastRewind, null, tint = InkDim, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (np.isPodcast) "Back 10s" else "Back", color = InkDim, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = { onStep(1) }) {
                        Icon(Icons.Rounded.FastForward, null, tint = InkDim, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (np.isPodcast) "Forward 10s" else "Forward", color = InkDim, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { if (isCurrent) onToggle() else onPlayThis() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlaying) Accent else AccentSoft,
                        contentColor = if (isPlaying) Color(0xFF1A1206) else Accent,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            isPlaying -> "Pause"
                            isCurrent -> "Resume"
                            article.audioUrl != null -> "Play episode"
                            else -> "Listen"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(onClick = onSave, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Icon(if (article.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, tint = Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (article.saved) "Saved" else "Save", color = InkDim)
                }
                IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, "Share", tint = InkDim) }
            }
            if (article.audioUrl != null || article.link.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (article.audioUrl != null) {
                        when {
                            download != null -> OutlinedButton(onClick = onDeleteDownload, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                                Icon(Icons.Rounded.DownloadDone, null, tint = Good, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Downloaded · ${formatBytes(download.bytes)} ✓", color = Good, style = MaterialTheme.typography.labelLarge)
                            }
                            downloadProgress != null -> OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                                CircularProgressIndicator(progress = { downloadProgress.coerceIn(0f, 1f) }, modifier = Modifier.size(15.dp), color = Accent, strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("Downloading ${(downloadProgress * 100).toInt()}%", color = InkDim, style = MaterialTheme.typography.labelLarge)
                            }
                            else -> OutlinedButton(onClick = onDownload, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                                Icon(Icons.Rounded.Download, null, tint = Accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download episode", color = InkDim, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    OutlinedButton(onClick = onAddToQueue, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add to queue", color = InkDim, style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(onClick = onPlayNext, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play next", color = InkDim, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (article.link.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onFetchFull,
                        enabled = !fetchingFull,
                        colors = ButtonDefaults.buttonColors(containerColor = Card2, contentColor = Accent),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (fetchingFull) CircularProgressIndicator(Modifier.size(15.dp), color = Accent, strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (article.fullTextFetched) "Refresh article" else "Fetch article", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(onClick = onOpenLink, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = InkDim, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Original", color = InkDim, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (article.fullTextFetched) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Reader mode · ${article.words} words · ${article.readMins} min read · ${article.savedPct}% less data (cached offline)",
                    color = InkMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(message, color = InkDim, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    label = { Text("Summary") },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    label = { Text(if (article.fullTextFetched) "Full article ✓" else "Full article") },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                )
                Spacer(Modifier.weight(1f))
                if (article.fullTextFetched) StatusPill("Cached", Good)
            }
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Card2), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    if (mode == 0) {
                        val summaryBody = article.summary.ifBlank { article.text }.ifBlank { "No summary available for this story." }
                        SelectionContainer { Text(summaryBody, color = Ink, style = MaterialTheme.typography.bodyLarge, lineHeight = 26.sp) }
                    } else if (article.fullTextFetched) {
                        SelectionContainer {
                            Text(
                                article.text.ifBlank { article.summary }.ifBlank { "No text available for this story." },
                                color = Ink,
                                style = MaterialTheme.typography.bodyLarge,
                                lineHeight = 27.sp,
                            )
                        }
                    } else {
                        Text("Full article not fetched yet", style = MaterialTheme.typography.titleMedium, color = Ink)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Tap Fetch article to download the page once, extract the readable text, and keep it cached offline for reading and listening.",
                            color = InkDim,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onFetchFull,
                            enabled = !fetchingFull && article.link.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (fetchingFull) CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFF1A1206), strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (fetchingFull) "Fetching…" else "Fetch full article now", fontWeight = FontWeight.Bold)
                        }
                        if (article.text.isNotBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Text("Feed text", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 1.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(article.text, color = InkDim, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onExportTxt) { Text("Export .txt", color = Accent, style = MaterialTheme.typography.labelMedium) }
                TextButton(onClick = onExportEpub) { Text("Export .epub", color = Accent, style = MaterialTheme.typography.labelMedium) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun LibraryTab(
    feeds: List<Feed>, articles: List<Article>,
    repo: PressRepository, settings: PressSettings,
    onPlay: (Article) -> Unit, onOpen: (Article) -> Unit, onSave: (Article) -> Unit,
    onAdd: () -> Unit, onImport: (String) -> Unit, onExport: () -> Unit,
    onExportTxt: (Article) -> Unit, onExportEpub: (Article) -> Unit,
    onRemoveFeed: (Feed) -> Unit, onRefreshFeed: (Feed) -> Unit, onToggleFeed: (Feed, Boolean) -> Unit,
    refreshBusy: Boolean,
    actions: StoryActions = StoryActions(),
    downloads: Map<String, DownloadInfo> = emptyMap(),
    downloadProgress: Map<String, Float> = emptyMap(),
    onDeleteDownload: (Article) -> Unit = {},
    onOpenQueue: () -> Unit = {},
    queueCount: Int = 0,
    mode: PlaybackMode = PlaybackMode.SERIAL,
    onCycleMode: () -> Unit = {},
) {
    val ctx = LocalContext.current
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) } // 0 saved 1 downloads 2 feeds
    var savedVisible by remember { mutableIntStateOf(PAGE_SIZE) }
    val saved = articles.filter { it.saved }.sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }
    val downloadsSorted = remember(downloads) { downloads.values.sortedByDescending { it.downloadedAt } }
    val totalBytes = remember(downloads, downloadProgress) { downloads.values.sumOf { it.bytes } }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text("LIBRARY", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            Text("Your stations & saved stories", style = MaterialTheme.typography.headlineMedium, color = Ink)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onOpenQueue, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (queueCount > 0) Accent.copy(alpha = 0.5f) else Line)) {
                    Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp)); Text("Queue ($queueCount)", color = if (queueCount > 0) Accent else InkDim, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onCycleMode, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (mode == PlaybackMode.SERIAL) Line else Accent.copy(alpha = 0.5f))) {
                    Icon(playbackModeIcon(mode), null, tint = if (mode == PlaybackMode.SERIAL) InkDim else Accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp)); Text("Mode: ${mode.label}", color = if (mode == PlaybackMode.SERIAL) InkDim else Accent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab==0, onClick = { tab=0 }, label = { Text("Saved (${saved.size})") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentSoft, selectedLabelColor = Accent, containerColor = Card2, labelColor = InkDim))
            FilterChip(selected = tab==1, onClick = { tab=1 }, label = { Text("Downloads (${downloadsSorted.size})") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentSoft, selectedLabelColor = Accent, containerColor = Card2, labelColor = InkDim))
            FilterChip(selected = tab==2, onClick = { tab=2 }, label = { Text("Feeds (${feeds.size})") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentSoft, selectedLabelColor = Accent, containerColor = Card2, labelColor = InkDim))
        }
        Spacer(Modifier.height(8.dp))
        if (tab == 0) {
            if (saved.isEmpty()) { EmptyCard("No saved stories", "Tap the bookmark on any story to keep it here for offline reading/listening.") }
            else LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(saved.take(savedVisible), key = { it.id }) { article ->
                    Column {
                        ArticleCard(
                            article, feeds.find { it.id == article.feedId }, repo = repo, settings = settings,
                            onOpen = { onOpen(article) }, onPlay = { onPlay(article) }, onSave = { onSave(article) },
                            download = downloads[article.id], downloadProgress = downloadProgress[article.id],
                            onDownload = { actions.onDownload(article) }, onDeleteDownload = { actions.onDeleteDownload(article) },
                            onShare = { actions.onShare(article) }, onAddToQueue = { actions.onAddToQueue(article) },
                        )
                        Row(Modifier.padding(horizontal = 28.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onExportTxt(article) }) { Text("Export .txt", color = Accent, style = MaterialTheme.typography.labelMedium) }
                            TextButton(onClick = { onExportEpub(article) }) { Text("Export .epub", color = Accent, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
                item { LoadMoreRow(shown = savedVisible, total = saved.size, unit = "saved stories") { savedVisible = (savedVisible + PAGE_SIZE).coerceAtMost(saved.size) } }
            }
        } else if (tab == 1) {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Text(
                        if (downloadsSorted.isEmpty()) "Downloaded podcast episodes live here and play with no network at all."
                        else "${downloadsSorted.size} episode(s) offline · ${formatBytes(totalBytes)} used" + if (downloadProgress.isNotEmpty()) " · ${downloadProgress.size} downloading…" else "",
                        color = InkMuted, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
                if (downloadsSorted.isEmpty()) {
                    item { EmptyCard("No downloads yet", "Tap the download icon on any podcast episode (in Podcasts or Now Playing) to keep it on this device for offline listening.") }
                } else {
                    items(downloadsSorted, key = { it.articleId }) { info ->
                        val article = articles.find { it.id == info.articleId }
                        val progress = downloadProgress[info.articleId]
                        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.DownloadDone, null, tint = Good, modifier = Modifier.size(19.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(info.title.ifBlank { "Episode" }, color = Ink, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        val meta = listOf(
                                            info.feedName,
                                            formatBytes(info.bytes),
                                            if (info.durationSec > 0) formatMs(info.durationSec * 1000L) else "",
                                            if (info.downloadedAt > 0) "saved ${timeAgo(info.downloadedAt)}" else "",
                                        ).filter { it.isNotBlank() }.joinToString(" · ")
                                        Text(meta, color = InkMuted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { if (article != null) onPlay(article) },
                                        enabled = article != null,
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentSoft, contentColor = Accent),
                                        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Play offline", style = MaterialTheme.typography.labelLarge)
                                    }
                                    OutlinedButton(
                                        onClick = { if (article != null) onOpen(article) },
                                        enabled = article != null,
                                        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    ) { Text("Open", color = InkDim, style = MaterialTheme.typography.labelMedium) }
                                    OutlinedButton(
                                        onClick = { if (article != null) actions.onAddToQueue(article) },
                                        enabled = article != null,
                                        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    ) {
                                        Icon(Icons.Rounded.QueueMusic, null, tint = Accent, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Queue", color = InkDim, style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (article != null) actions.onDeleteDownload(article)
                                            else onDeleteDownload(Article(id = info.articleId, feedId = "", feedName = info.feedName, title = info.title, link = ""))
                                        },
                                        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Danger.copy(alpha = 0.4f)),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, null, tint = Danger, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Delete", color = Danger, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (progress != null && progress >= 0f) {
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, color = Accent, trackColor = Card2, modifier = Modifier.fillMaxWidth())
                                }
                                if (article == null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("The story text is no longer cached — the audio still plays offline. Sync the show to bring back its card.", color = InkMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAdd, shape = RoundedCornerShape(12.dp)) { Icon(Icons.Rounded.Add, null, tint = Accent); Spacer(Modifier.width(4.dp)); Text("Add", color = InkDim) }
                OutlinedButton(onClick = { showImport = true }, shape = RoundedCornerShape(12.dp)) { Icon(Icons.Rounded.FileDownload, null, tint = InkDim); Spacer(Modifier.width(4.dp)); Text("Import", color = InkDim) }
                OutlinedButton(onClick = onExport, shape = RoundedCornerShape(12.dp)) { Icon(Icons.Rounded.FileUpload, null, tint = InkDim); Spacer(Modifier.width(4.dp)); Text("Export", color = InkDim) }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(feeds, key = { it.id }) { feed ->
                    FeedRow(feed, onRefresh = { onRefreshFeed(feed) }, onRemove = { onRemoveFeed(feed) }, onToggle = { onToggleFeed(feed, it) }, busy = refreshBusy)
                }
            }
        }
    }
    if (showImport) {
        androidx.compose.material3.AlertDialog(onDismissRequest = { showImport = false }, containerColor = CardBg,
            title = { Text("Import OPML", color = Ink) },
            text = { Column {
                Text("Paste OPML XML or one feed URL per line.", color = InkDim, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = importText, onValueChange = { importText = it }, modifier = Modifier.fillMaxWidth().height(180.dp), colors = fieldColors(), label = { Text("OPML / URLs") })
            } },
            confirmButton = { Button(onClick = { onImport(importText); showImport = false; importText = "" }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206))) { Text("Import") } },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text("Cancel", color = InkDim) } }
        )
    }
}

@Composable
fun FeedRow(feed: Feed, onRefresh: () -> Unit, onRemove: () -> Unit, onToggle: (Boolean) -> Unit, busy: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
                Icon(if (feed.kind == com.tricklenet.press.data.FeedKind.PODCAST) Icons.Rounded.Podcasts else Icons.Rounded.RssFeed, null, tint = Accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(feed.name, color = Ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val status = when {
                    feed.lastError != null -> "Issue: ${feed.lastError}"
                    feed.lastSuccess > 0 -> "Synced ${timeAgo(feed.lastSuccess)}"
                    else -> "Not synced yet"
                }
                Text(status, color = if (feed.lastError != null) Danger else InkMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(feed.group, color = InkMuted, style = MaterialTheme.typography.labelSmall)
            }
            Switch(checked = feed.enabled, onCheckedChange = onToggle, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1A1206), checkedTrackColor = Accent))
            IconButton(onClick = onRefresh, enabled = !busy) { Icon(Icons.Rounded.Refresh, "Refresh", tint = InkDim) }
            IconButton(onClick = onRemove) { Icon(Icons.Rounded.DeleteOutline, "Remove", tint = InkMuted) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(settings: PressSettings, onChange: (PressSettings) -> Unit, onClear: () -> Unit, onMergeCatalog: () -> Unit, onCheckForUpdates: () -> Unit = {}) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("SETTINGS", style = MaterialTheme.typography.labelSmall, color = Accent, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text("Tuned for slow networks", style = MaterialTheme.typography.headlineMedium, color = Ink)
        Spacer(Modifier.height(18.dp))

        SettingsCard("Data mode") {
            Text("Controls how much is fetched. Nano is best for 2G/unstable links.", color = InkDim, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            DataMode.entries.forEach { mode ->
                val selected = settings.dataMode == mode
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) AccentSoft else Color.Transparent).clickable { onChange(settings.copy(dataMode = mode)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(mode.label, color = if (selected) Accent else Ink, style = MaterialTheme.typography.titleSmall)
                        Text(when(mode){ DataMode.NANO -> "Text only, small sync, best for 2G"; DataMode.LEAN -> "Small sync, cached thumbnails on Wi-Fi"; DataMode.RICH -> "Larger sync and thumbnails on Wi-Fi" }, color = InkMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Accent)
                }
            }
        }

        SettingsCard("Story thumbnails") {
            Text("Tiny ~320 px previews are cached offline with the text (30 MB cap; saved stories protected).", color = InkDim, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThumbnailMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.thumbnailMode == mode,
                        onClick = { onChange(settings.copy(thumbnailMode = mode)) },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                when (settings.thumbnailMode) {
                    ThumbnailMode.OFF -> "Thumbnails are hidden and never downloaded."
                    ThumbnailMode.WIFI_ONLY -> "Downloads tiny previews on Wi-Fi and reuses them offline / on mobile data."
                    ThumbnailMode.ALWAYS -> "Downloads tiny previews on any network (still downscaled and cached)."
                },
                color = InkMuted, style = MaterialTheme.typography.bodySmall,
            )
        }

        SettingsCard("Languages") {
            var showAllLangs by remember { mutableStateOf(false) }
            val shortlist = settings.languageCodes
            fun toggleLanguage(code: String) {
                val cur = shortlist
                val next = if (code in cur) cur - code else cur + code
                if (next.isEmpty()) return // keep at least one language on the shortlist
                onChange(settings.copy(languages = PressLanguages.normalizeList(next)))
            }
            Text(
                "Your shortlist strictly controls what Planetary Press shows and fetches. Adding a language switches on its built-in feeds from the bundled catalog (134 feeds across 45 languages); removing a language switches those feeds off, stops syncing them and hides their stories and shows (saved stories are kept). Custom feeds you added yourself are never affected.",
                color = InkDim, style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            Text("On your shortlist (${shortlist.size})", color = Ink, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shortlist.forEach { code ->
                    FilterChip(
                        selected = true, onClick = { toggleLanguage(code) },
                        label = { Text(PressLanguages.chipLabel(code)) },
                        leadingIcon = { Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(15.dp)) },
                        colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent, selectedLeadingIconColor = Accent),
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = true, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showAllLangs = !showAllLangs }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                    Icon(if (showAllLangs) Icons.Rounded.CheckCircle else Icons.Rounded.Add, null, tint = Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (showAllLangs) "Hide language list" else "Add languages (${PressLanguages.all.size} available)", color = Accent, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (showAllLangs) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PressLanguages.all.forEach { lang ->
                        val selected = lang.code in shortlist
                        FilterChip(
                            selected = selected, onClick = { toggleLanguage(lang.code) },
                            label = { Text(if (selected) "${lang.native} ✓" else lang.native) },
                            colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Line, selectedBorderColor = Accent.copy(alpha = 0.4f)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { onChange(settings.copy(languages = PressLanguages.defaultShortlist)) }, shape = RoundedCornerShape(12.dp)) {
                    Text("Reset to English, हिन्दी, বাংলা, ਪੰਜਾਬੀ", color = InkDim, style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "TTS uses the story's language automatically. If your phone's speech engine lacks a voice for a language, Planetary Press falls back to the device language and logs it on the Doctor tab.",
                color = InkMuted, style = MaterialTheme.typography.bodySmall,
            )
        }

        SettingsCard("Listening") {
            var showAdvanced by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card2.copy(alpha = 0.6f))
                    .clickable { showAdvanced = !showAdvanced }.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (showAdvanced) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Voice & speech settings", color = Ink, style = MaterialTheme.typography.titleSmall)
                    Text(voiceSettingsSummary(settings), color = InkMuted, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Rounded.GraphicEq, null, tint = Accent, modifier = Modifier.size(18.dp))
            }
            AnimatedVisibility(visible = showAdvanced) {
                VoiceAdvancedPanel(settings, onChange)
            }
            Spacer(Modifier.height(10.dp))
            RowToggle("Auto-advance to next story", settings.autoAdvance) { onChange(settings.copy(autoAdvance = it)) }
            Spacer(Modifier.height(8.dp))
            Text("Stop after this many stories", color = InkDim, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Never", 1 to "1", 3 to "3", 5 to "5", 10 to "10").forEach { (n, label) ->
                    FilterChip(
                        selected = settings.stopAfter == n,
                        onClick = { onChange(settings.copy(stopAfter = n)) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                    )
                }
            }
        }

        SettingsCard("Appearance") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(selected = settings.themeMode == m, onClick = { onChange(settings.copy(themeMode = m)) }, label = { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentSoft, selectedLabelColor = Accent, containerColor = Card2, labelColor = InkDim))
                }
            }
        }

        SettingsCard("Feeds & storage") {
            RowToggle("Refresh feeds only on Wi-Fi", settings.wifiOnlyRefresh) { onChange(settings.copy(wifiOnlyRefresh = it)) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onMergeCatalog, shape = RoundedCornerShape(12.dp)) { Text("Restore built-in catalog", color = InkDim) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onClear, shape = RoundedCornerShape(12.dp)) { Text("Clear cached articles (keep saved)", color = InkDim) }
        }

        SettingsCard("Updates") {
            Text("Installed version: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", color = Ink, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                "Checks GitHub Releases on launch and opens a banner when a newer version is found. Nothing installs silently: Planetary Press downloads the signed release APK to Downloads and opens Android's installer.",
                color = InkDim, style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onCheckForUpdates,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Check for updates", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(AppUpdater.RELEASES_URL)))
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Releases", color = InkDim) }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Upgrading: install the newer signed release APK over this build (do not uninstall first — that erases feeds and settings). Debug and release builds use different signing keys, so switching between them requires uninstalling and resets app data.",
                color = InkMuted, style = MaterialTheme.typography.bodySmall,
            )
        }

        SettingsCard("Support the project") {
            val uriHandler = LocalUriHandler.current
            Text(
                "If you like my work, support it with a star ⭐ on GitHub — and I'd be even happier if you can help improve the project 😁. Your comments and direction help me stay motivated 🤔.",
                color = InkDim, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { uriHandler.openUri(AppUpdater.REPO_URL) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF1A1206)),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Star on GitHub ⭐", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { uriHandler.openUri("${AppUpdater.REPO_URL}/issues") },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Share ideas", color = InkDim) }
            }
        }

        SettingsCard("About") {
            Text("Tricklenet Planetary Press", color = Ink, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("A low-network text radio by Gorky Abrol (Immortal Beggar). Reads RSS/news like a radio station using your phone's built-in TTS.", color = InkDim, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text("v1.5.4 · Natural Android system voice by default: Planetary Press follows your phone's own Text-to-speech voice, speech rate and pitch instead of overriding them, keeps the voice stable per language (no automatic female/male switching), and offers an optional exact device-voice pin per shortlisted language plus a shortcut to Android's Text-to-speech settings. Includes v1.5.3's GitHub update checker, update dialog, broadcast banner, Updates card and star request; v1.5.2's collapsible advanced voice panel; v1.5.1's strict language shortlist, source management and same-story grouping; v1.5.0's world podcast shelf, search, Share, downloads, queue manager and playback modes; and v1.4.0's 134 bundled feeds across 45 languages plus the Doctor tab.", color = InkMuted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(4.dp))
            Text("Sister app to Tricklenet Planetary Radio & Tricklenet Planetary TV.", color = InkMuted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(90.dp))
    }
}

private fun voiceSettingsSummary(settings: PressSettings): String {
    val pinned = settings.ttsVoices.size
    val voice = if (pinned == 0) "Android system voice" else "$pinned pinned language voice${if (pinned == 1) "" else "s"}"
    val pace = if (settings.ttsUseSystemPitchRate) "system speed & pitch" else "app speed ${"%.2f".format(settings.speechRate)}x · pitch ${"%.2f".format(settings.pitch)}"
    return "$voice · $pace"
}

/**
 * Collapsible voice controls. By default Planetary Press never overrides Android's own voice,
 * speed or pitch — it calls setLanguage() and lets the system TTS engine pick its default voice
 * (the same voice configured in Android Settings → Accessibility → Text-to-speech output).
 * Pinning an exact device voice is opt-in per language, so the voice can never drift on its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceAdvancedPanel(settings: PressSettings, onChange: (PressSettings) -> Unit) {
    val ctx = LocalContext.current
    val shortlist = settings.languageCodes
    var selectedLang by remember { mutableStateOf(shortlist.firstOrNull() ?: "en") }
    LaunchedEffect(shortlist) {
        if (selectedLang !in shortlist) selectedLang = shortlist.firstOrNull() ?: "en"
    }
    var rate by remember { mutableStateOf(settings.speechRate) }
    var pitch by remember { mutableStateOf(settings.pitch) }
    var pause by remember { mutableStateOf(settings.sentencePauseMs) }
    LaunchedEffect(settings.speechRate) { rate = settings.speechRate }
    LaunchedEffect(settings.pitch) { pitch = settings.pitch }
    LaunchedEffect(settings.sentencePauseMs) { pause = settings.sentencePauseMs }
    var voices by remember { mutableStateOf<List<TtsVoiceOption>?>(null) }

    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text("Voice", color = Ink, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Card2.copy(alpha = 0.5f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Android system voice", color = Ink, style = MaterialTheme.typography.labelMedium)
                Text(
                    "Recommended. Uses the default voice, speed and pitch from your phone's Text-to-speech settings, so each device sounds natural and the voice stays consistent.",
                    color = InkMuted, style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text("Active", color = Good, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                runCatching { ctx.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS")) }
                    .onFailure { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS)) } }
            },
            shape = RoundedCornerShape(12.dp),
        ) { Text("Open Android Text-to-speech settings", color = InkDim) }
        Spacer(Modifier.height(4.dp))
        Text(
            "Change engine, language, voice, speech rate or pitch there — Planetary Press follows those settings for every story.",
            color = InkMuted, style = MaterialTheme.typography.bodySmall,
        )

        Spacer(Modifier.height(10.dp))
        RowToggle("Use Android's speech rate & pitch", settings.ttsUseSystemPitchRate) { onChange(settings.copy(ttsUseSystemPitchRate = it)) }
        if (!settings.ttsUseSystemPitchRate) {
            Spacer(Modifier.height(4.dp))
            Text("App reading speed: ${"%.2f".format(rate)}x", color = Ink, style = MaterialTheme.typography.bodySmall)
            Slider(
                value = rate, onValueChange = { rate = it },
                onValueChangeFinished = { onChange(settings.copy(speechRate = rate)) },
                valueRange = 0.6f..1.8f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
            )
            Text("App pitch: ${"%.2f".format(pitch)}", color = Ink, style = MaterialTheme.typography.bodySmall)
            Slider(
                value = pitch, onValueChange = { pitch = it },
                onValueChangeFinished = { onChange(settings.copy(pitch = pitch)) },
                valueRange = 0.8f..1.3f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
            )
        }

        Spacer(Modifier.height(10.dp))
        Text("Pinned device voice per language (optional)", color = Ink, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            shortlist.forEach { code ->
                FilterChip(
                    selected = selectedLang == code,
                    onClick = { selectedLang = code },
                    label = { Text(PressLanguages.chipLabel(code)) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = Card2, selectedContainerColor = AccentSoft, labelColor = InkDim, selectedLabelColor = Accent),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val loaded = voices
        if (loaded == null) {
            LaunchedEffect(selectedLang) {
                if (voices == null) voices = runCatching { TtsVoiceCatalog.list(ctx) }.getOrDefault(emptyList())
            }
            Text("Loading device voices…", color = InkMuted, style = MaterialTheme.typography.bodySmall)
        } else {
            val langVoices = loaded.filter { it.language.equals(selectedLang, true) }
            val pinned = settings.ttsVoices[selectedLang]
            VoiceOptionRow(
                title = "Android system default",
                subtitle = "Follows your phone's TTS settings for ${PressLanguages.englishName(selectedLang)} — recommended",
                selected = pinned.isNullOrBlank(),
                onClick = { onChange(settings.copy(ttsVoices = settings.ttsVoices - selectedLang)) },
            )
            if (langVoices.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "No selectable ${PressLanguages.englishName(selectedLang)} voices reported by this engine. Android Settings → Text-to-speech → Install voice data may add more.",
                    color = InkMuted, style = MaterialTheme.typography.bodySmall,
                )
            } else {
                langVoices.forEach { v ->
                    VoiceOptionRow(
                        title = "${genderLabel(v.gender)} · ${v.localeTag} · ${if (v.requiresNetwork) "Network" else "Offline"} voice",
                        subtitle = "${v.name} · quality ${v.quality}",
                        selected = pinned == v.name,
                        onClick = { onChange(settings.copy(ttsVoices = settings.ttsVoices + (selectedLang to v.name))) },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Leave this on Android system default unless you want a specific voice. A pinned voice is only used for stories in that language and is stored by exact voice name; if it disappears from the device, Planetary Press falls back to the Android system default voice.",
            color = InkMuted, style = MaterialTheme.typography.bodySmall,
        )

        Spacer(Modifier.height(10.dp))
        Text("Pause between sentences: $pause ms", color = Ink, style = MaterialTheme.typography.bodySmall)
        Slider(
            value = pause.toFloat(), onValueChange = { pause = it.toInt() },
            onValueChangeFinished = { onChange(settings.copy(sentencePauseMs = pause)) },
            valueRange = 0f..1200f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
        )
        Text("Keep at 0 ms to let the TTS engine use its own natural pauses.", color = InkMuted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun genderLabel(gender: String?): String = when (gender) {
    "female" -> "Female"
    "male" -> "Male"
    else -> "Voice"
}

@Composable
private fun VoiceOptionRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) AccentSoft else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (selected) Accent else Ink, style = MaterialTheme.typography.labelMedium)
            Text(subtitle, color = InkMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun RowToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = InkDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1A1206), checkedTrackColor = Accent))
    }
}


/**
 * Queue manager sheet: reorder, remove, jump to any item or clear the playback queue.
 * Works both while the service is playing (live queue) and when idle (the persisted queue).
 */
@Composable
fun QueueManagerDialog(
    queue: List<Article>,
    currentId: String?,
    mode: PlaybackMode,
    serviceActive: Boolean,
    onPlay: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onClear: () -> Unit,
    onCycleMode: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.QueueMusic, null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Playback queue", color = Ink)
                    Text(
                        if (queue.isEmpty()) "Empty" else "${queue.size} item(s)" + if (serviceActive) " · playing now" else " · up next",
                        color = InkMuted, style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 440.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCycleMode, shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (mode == PlaybackMode.SERIAL) Line else Accent.copy(alpha = 0.5f)),
                    ) {
                        Icon(playbackModeIcon(mode), null, tint = if (mode == PlaybackMode.SERIAL) InkDim else Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(mode.label, color = if (mode == PlaybackMode.SERIAL) InkDim else Accent, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(mode.description, color = InkMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                if (queue.isEmpty()) {
                    Text("Nothing queued. Use the queue icon on any story or episode to add it here — items you add while stopped start playing right away.", color = InkMuted, style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        queue.forEachIndexed { index, item ->
                            val isCurrent = item.id == currentId
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape).background(if (isCurrent) Accent else Card2),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isCurrent && serviceActive) Icon(Icons.Rounded.GraphicEq, null, tint = Color(0xFF1A1206), modifier = Modifier.size(14.dp))
                                    else Text("${index + 1}", color = if (isCurrent) Color(0xFF1A1206) else InkDim, style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { onPlay(index) }.padding(vertical = 2.dp)
                                ) {
                                    Text(item.title, color = if (isCurrent) Accent else Ink, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val meta = listOf(item.feedName, if (!item.audioUrl.isNullOrBlank()) "Podcast" else "Read aloud", if (item.durationSec > 0) formatMs(item.durationSec * 1000L) else "").filter { it.isNotBlank() }.joinToString(" · ")
                                    Text(meta, color = InkMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onMove(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = if (index > 0) InkDim else Line, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onMove(index, index + 1) }, enabled = index < queue.lastIndex, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, "Move down", tint = if (index < queue.lastIndex) InkDim else Line, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onRemove(index) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Close, "Remove from queue", tint = InkMuted, modifier = Modifier.size(17.dp))
                                }
                            }
                            HorizontalDivider(color = Line)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = Accent) } },
        dismissButton = {
            if (queue.isNotEmpty()) TextButton(onClick = onClear) { Text("Clear queue", color = Danger) }
        },
    )
}
