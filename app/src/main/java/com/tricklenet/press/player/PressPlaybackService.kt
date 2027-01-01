package com.tricklenet.press.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.tricklenet.press.MainActivity
import com.tricklenet.press.R
import com.tricklenet.press.data.Article
import com.tricklenet.press.data.PlaybackMode
import com.tricklenet.press.data.PlaybackProgress
import com.tricklenet.press.data.PressLog
import com.tricklenet.press.data.PressRepository
import com.tricklenet.press.data.PressSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

data class NowPlaying(
    val article: Article? = null,
    val speaking: Boolean = false,
    val sentenceIndex: Int = 0,
    val totalSentences: Int = 0,
    val isPodcast: Boolean = false,
    val podcastPosMs: Long = 0L,
    val podcastDurMs: Long = 0L,
    val error: String? = null,
    /** Current queue in play order, and which slot is playing — powers the queue manager sheet. */
    val queue: List<Article> = emptyList(),
    val queueIndex: Int = 0,
    /** Music-player style playback mode (Serial → Repeat one → Loop → Shuffle). */
    val mode: PlaybackMode = PlaybackMode.SERIAL,
)

class PressPlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var repo: PressRepository
    private var tts: TextSpeech? = null
    private var exo: ExoPlayer? = null
    private var queue: List<Article> = emptyList()
    private var queueIndex: Int = 0
    private var settings: PressSettings = PressSettings()
    private var mode: PlaybackMode = PlaybackMode.SERIAL
    private var listenCount = 0
    private var saveJob: Job? = null
    private var pendingStartSentence: Int? = null
    private var wakeLock: PowerManager.WakeLock? = null

    /** Headphones unplugged / Bluetooth disconnected: behave like every audio player and pause. */
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && nowPlaying.value.article != null) {
                PressLog.i("play", "Audio output became noisy (headphones unplugged) — pausing")
                pauseCurrent()
            }
        }
    }

    companion object {
        const val CHANNEL = "press_playback"
        const val NOTIF_ID = 42
        const val ACTION_PLAY = "com.tricklenet.press.PLAY"
        const val ACTION_PAUSE = "com.tricklenet.press.PAUSE"
        const val ACTION_NEXT = "com.tricklenet.press.NEXT"
        const val ACTION_PREV = "com.tricklenet.press.PREV"
        const val ACTION_STOP = "com.tricklenet.press.STOP"
        const val ACTION_TOGGLE = "com.tricklenet.press.TOGGLE"
        const val ACTION_SEEK = "com.tricklenet.press.SEEK"
        const val ACTION_SEEK_TO = "com.tricklenet.press.SEEK_TO"
        const val ACTION_STEP = "com.tricklenet.press.STEP"
        const val ACTION_RELOAD_TEXT = "com.tricklenet.press.RELOAD_TEXT"
        const val ACTION_QUEUE_PLAY = "com.tricklenet.press.QUEUE_PLAY"
        const val ACTION_QUEUE_REMOVE = "com.tricklenet.press.QUEUE_REMOVE"
        const val ACTION_QUEUE_MOVE = "com.tricklenet.press.QUEUE_MOVE"
        const val ACTION_QUEUE_CLEAR = "com.tricklenet.press.QUEUE_CLEAR"
        const val ACTION_QUEUE_ADD = "com.tricklenet.press.QUEUE_ADD"
        const val PODCAST_STEP_MS = 10_000L
        val nowPlaying = MutableStateFlow(NowPlaying())
        val state: StateFlow<NowPlaying> = nowPlaying

        /** How many sentences one skip tap moves: a few for long articles, one for short ones. */
        fun ttsStep(totalSentences: Int): Int = if (totalSentences in 1..6) 1 else 3

        fun play(context: Context, articleIds: List<String>, startId: String? = null, startSentence: Int? = null) {
            // Never start a foreground service for an empty queue: there would be nothing to show or play.
            if (articleIds.isEmpty()) return
            val i = Intent(context, PressPlaybackService::class.java).setAction(ACTION_PLAY)
                .putStringArrayListExtra("queue", ArrayList(articleIds))
                .putExtra("startId", startId)
                .putExtra("startSentence", startSentence ?: -1)
            context.startForegroundServiceCompat(i)
        }
        fun pause(context: Context) = context.startService(Intent(context, PressPlaybackService::class.java).setAction(ACTION_PAUSE))
        fun resume(context: Context) = context.startService(Intent(context, PressPlaybackService::class.java).setAction(ACTION_PLAY))
        fun next(context: Context) = context.startService(Intent(context, PressPlaybackService::class.java).setAction(ACTION_NEXT))
        fun prev(context: Context) = context.startService(Intent(context, PressPlaybackService::class.java).setAction(ACTION_PREV))
        fun stop(context: Context) = context.startService(Intent(context, PressPlaybackService::class.java).setAction(ACTION_STOP))
        fun toggle(context: Context) = context.startService(Intent(context, PressPlaybackService::class.java).setAction(ACTION_TOGGLE))
        fun seekSentence(context: Context, index: Int) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_SEEK).putExtra("sentence", index)
        )
        fun seekPodcast(context: Context, ms: Long) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_SEEK_TO).putExtra("ms", ms)
        )
        /** [direction] is -1 (back) or +1 (forward). TTS moves a few sentences, podcasts move 10 seconds. */
        fun step(context: Context, direction: Int) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_STEP).putExtra("direction", direction)
        )
        fun reloadArticle(context: Context, articleId: String) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_RELOAD_TEXT).putExtra("articleId", articleId)
        )

        // ── Queue manager commands ──────────────────────────────────────────────
        fun queuePlay(context: Context, index: Int) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_QUEUE_PLAY).putExtra("index", index)
        )
        fun queueRemove(context: Context, index: Int) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_QUEUE_REMOVE).putExtra("index", index)
        )
        fun queueMove(context: Context, from: Int, to: Int) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_QUEUE_MOVE).putExtra("from", from).putExtra("to", to)
        )
        fun queueClear(context: Context) = context.startService(
            Intent(context, PressPlaybackService::class.java).setAction(ACTION_QUEUE_CLEAR)
        )
        /** Appends stories to the queue, or inserts them right after the current one when [playNext]. Starts playback if idle. */
        fun queueAdd(context: Context, articleIds: List<String>, playNext: Boolean = false) {
            if (articleIds.isEmpty()) return
            val i = Intent(context, PressPlaybackService::class.java).setAction(ACTION_QUEUE_ADD)
                .putStringArrayListExtra("ids", ArrayList(articleIds))
                .putExtra("playNext", playNext)
            context.startForegroundServiceCompat(i)
        }
    }

    override fun onCreate() {
        super.onCreate()
        PressLog.attach(applicationContext)
        repo = PressRepository(applicationContext)
        tts = TextSpeech(applicationContext)
        createChannel()
        runCatching {
            ContextCompat.registerReceiver(
                this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        exo = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).setUsage(C.USAGE_MEDIA).build(), true
            )
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build().also { p ->
                p.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) { updatePodcastState(isPlaying) }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) onItemCompleted()
                        updatePodcastState(p.isPlaying)
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        PressLog.e("play", "Audio playback error: ${error.errorCodeName} ${error.message}")
                        nowPlaying.value = nowPlaying.value.copy(speaking = false, error = "Audio error: ${error.errorCodeName}")
                        updateNotification()
                    }
                })
            }
        // Keep the service's playback mode glued to the persisted setting so the Stations button and Now Playing agree.
        scope.launch {
            repo.settingsFlow.collect { s ->
                val prev = settings
                settings = s
                mode = s.playbackMode
                if (nowPlaying.value.article != null && nowPlaying.value.mode != s.playbackMode) {
                    nowPlaying.value = nowPlaying.value.copy(mode = s.playbackMode)
                    updateNotification()
                }
                // Apply a voice change immediately to the active TTS story (next utterance picks it up).
                val active = nowPlaying.value.article
                if (active != null && !nowPlaying.value.isPodcast && (
                        prev.ttsUseSystemPitchRate != s.ttsUseSystemPitchRate ||
                            prev.ttsVoices != s.ttsVoices ||
                            prev.speechRate != s.speechRate ||
                            prev.pitch != s.pitch
                        )) {
                    tts?.setConfig(s.speechRate, s.pitch, s.sentencePauseMs, active.lang, s.ttsVoices, s.ttsUseSystemPitchRate)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // Restarted by the system with no command: there is nothing to resume, so do not linger.
            stopAll()
            return START_NOT_STICKY
        }
        var preparing = false
        when (intent.action) {
            ACTION_PLAY -> {
                val ids = intent.getStringArrayListExtra("queue")
                val startIdArg = intent.getStringExtra("startId")
                if (ids.isNullOrEmpty()) {
                    resumeCurrent()
                } else {
                    preparing = true
                    pendingStartSentence = intent.getIntExtra("startSentence", -1).takeIf { it >= 0 }
                    // Enter the foreground immediately; the queue is resolved asynchronously from DataStore.
                    startForeground(NOTIF_ID, buildNotification())
                    scope.launch { startQueue(ids, startIdArg) }
                }
            }
            ACTION_PAUSE -> pauseCurrent()
            ACTION_TOGGLE -> toggleCurrent()
            ACTION_NEXT -> scope.launch { skipNext(repo.settingsFlow.first().playbackMode) }
            ACTION_PREV -> scope.launch { skipPrev(repo.settingsFlow.first().playbackMode) }
            ACTION_STOP -> { stopAll(); return START_NOT_STICKY }
            ACTION_SEEK -> seekSentence(intent.getIntExtra("sentence", 0))
            ACTION_SEEK_TO -> seekPodcast(intent.getLongExtra("ms", 0L))
            ACTION_STEP -> stepPlayback(intent.getIntExtra("direction", 0))
            ACTION_RELOAD_TEXT -> intent.getStringExtra("articleId")?.let { reloadArticleText(it) }
            ACTION_QUEUE_PLAY -> { preparing = true; scope.launch { queuePlay(intent.getIntExtra("index", -1)) } }
            ACTION_QUEUE_REMOVE -> queueRemove(intent.getIntExtra("index", -1))
            ACTION_QUEUE_MOVE -> queueMove(intent.getIntExtra("from", -1), intent.getIntExtra("to", -1))
            ACTION_QUEUE_CLEAR -> {
                scope.launch(Dispatchers.IO) { runCatching { repo.setQueue(emptyList()) } }
                stopAll(); return START_NOT_STICKY
            }
            ACTION_QUEUE_ADD -> {
                val ids = intent.getStringArrayListExtra("ids").orEmpty()
                val playNext = intent.getBooleanExtra("playNext", false)
                if (ids.isNotEmpty()) {
                    preparing = true
                    startForeground(NOTIF_ID, buildNotification())
                    scope.launch { queueAdd(ids, playNext) }
                }
            }
            else -> Unit
        }
        // Commands that arrive with nothing loaded (e.g. after the queue ended) must not leave the service started
        // without a notification — that is what triggers ForegroundServiceDidNotStartInTimeException.
        if (!preparing && nowPlaying.value.article == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!preparing) startForeground(NOTIF_ID, buildNotification())
        return START_STICKY
    }

    private suspend fun startQueue(ids: List<String>, startId: String?) {
        settings = repo.settingsFlow.first()
        mode = settings.playbackMode
        val all = repo.articlesFlow.first().associateBy { it.id }
        queue = ids.mapNotNull { all[it] }
        if (queue.isEmpty()) { stopAll(); return }
        queueIndex = startId?.let { id -> queue.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: 0
        PressLog.i("play", "Queue started · ${queue.size} stories · mode=$mode · ${queue.getOrNull(queueIndex)?.title?.take(80).orEmpty()}")
        listenCount = 0
        val startSentence = pendingStartSentence
        pendingStartSentence = null
        publishQueue()
        playCurrent(resume = startSentence == null, startSentence = startSentence)
    }

    private suspend fun playCurrent(resume: Boolean, startSentence: Int? = null) {
        val article = queue.getOrNull(queueIndex) ?: run { stopAll(); return }
        stopEngines()
        val progress = if (resume) repo.progressFlow.first() else PlaybackProgress()
        val resumeSentence = startSentence ?: if (progress.articleId == article.id) progress.sentenceIndex else 0
        val resumeAudio = if (progress.articleId == article.id) progress.audioPosMs else 0L
        val local = repo.downloadsFlow.first()[article.id]?.let { repo.localDownloadFile(it) }
        nowPlaying.value = NowPlaying(
            article = article, speaking = true, sentenceIndex = resumeSentence, totalSentences = 0,
            isPodcast = !article.audioUrl.isNullOrBlank(), queue = queue, queueIndex = queueIndex, mode = mode,
        )
        acquireWake()
        startForeground(NOTIF_ID, buildNotification())
        if (!article.audioUrl.isNullOrBlank()) {
            playPodcast(article, resumeAudio, local)
        } else {
            playTts(article, resumeSentence)
        }
    }

    private fun playPodcast(article: Article, resumeMs: Long, localFile: java.io.File?) {
        val p = exo ?: return
        // Offline-first: a downloaded episode plays from app storage even with no network at all.
        val uri: Uri = if (localFile != null && localFile.exists()) Uri.fromFile(localFile) else Uri.parse(article.audioUrl)
        val item = MediaItem.Builder().setUri(uri).setMediaId(article.id).build()
        p.setMediaItem(item)
        p.prepare()
        if (resumeMs > 0) p.seekTo(resumeMs)
        p.playWhenReady = true
        nowPlaying.value = nowPlaying.value.copy(isPodcast = true, speaking = true, error = null)
    }

    private fun reloadArticleText(articleId: String) {
        val current = nowPlaying.value.article ?: return
        if (current.id != articleId) return
        scope.launch {
            val fresh = repo.articlesFlow.first().find { it.id == articleId } ?: return@launch
            queue = queue.map { if (it.id == articleId) fresh else it }
            val wasSpeaking = nowPlaying.value.speaking && !nowPlaying.value.isPodcast
            val idx = nowPlaying.value.sentenceIndex
            nowPlaying.value = nowPlaying.value.copy(article = fresh, queue = queue)
            updateNotification()
            if (wasSpeaking) playTts(fresh, idx)
        }
    }

    private fun playTts(article: Article, startSentence: Int) {
        val engine = tts ?: return
        engine.setConfig(
            settings.speechRate, settings.pitch, settings.sentencePauseMs, article.lang,
            settings.ttsVoices, settings.ttsUseSystemPitchRate,
        )
        engine.speakArticle(
            articleId = article.id,
            fullText = article.text.ifBlank { article.title + ". " + article.summary },
            startSentence = startSentence,
            onStart = { idx ->
                nowPlaying.value = nowPlaying.value.copy(speaking = true, sentenceIndex = idx, totalSentences = engine.state.value.totalSentences, isPodcast = false, error = null)
                saveProgress(article.id, idx, 0L)
                updateNotification()
            },
            onComplete = { onItemCompleted() },
            onErr = { msg ->
                PressLog.e("tts", "Speech error: $msg")
                nowPlaying.value = nowPlaying.value.copy(speaking = false, error = msg); updateNotification()
            }
        )
    }

    private fun updatePodcastState(isPlaying: Boolean) {
        val p = exo ?: return
        val a = nowPlaying.value.article ?: return
        if (nowPlaying.value.isPodcast) {
            nowPlaying.value = nowPlaying.value.copy(speaking = isPlaying, podcastPosMs = p.currentPosition.coerceAtLeast(0L), podcastDurMs = p.duration.coerceAtLeast(0L))
            saveProgress(a.id, 0, p.currentPosition.coerceAtLeast(0L))
            updateNotification()
        }
    }

    /** Automatic advance after a story/episode finishes, governed by the active playback mode. */
    private fun onItemCompleted() {
        val done = nowPlaying.value.article
        if (done != null) {
            scope.launch { repo.markListened(done.id, true); repo.saveProgress(PlaybackProgress(done.id, 0, 0L)) }
            listenCount++
            PressLog.i("play", "Finished · ${done.title.take(80)} · ${listenCount}/${settings.stopAfter.coerceAtLeast(0).let { if (it == 0) "∞" else it.toString() }}")
        }
        if (settings.stopAfter > 0 && listenCount >= settings.stopAfter) {
            PressLog.i("play", "Stop-after limit reached (${settings.stopAfter}) — stopping")
            stopAll(); return
        }
        if (!settings.autoAdvance) { nowPlaying.value = nowPlaying.value.copy(speaking = false); releaseWake(); updateNotification(); return }
        if (queue.isEmpty()) { finishQueue(); return }
        when (mode) {
            PlaybackMode.REPEAT_ONE -> {
                PressLog.i("play", "Repeat one · restarting ${done?.title?.take(60).orEmpty()}")
                scope.launch { playCurrent(resume = false) }
            }
            PlaybackMode.REPEAT_ALL, PlaybackMode.SHUFFLE -> {
                val next = nextIndex(mode, automatic = true)
                if (next < 0) finishQueue() else { queueIndex = next; scope.launch { playCurrent(resume = false) } }
            }
            PlaybackMode.SERIAL -> {
                if (queueIndex < queue.lastIndex) { queueIndex++; scope.launch { playCurrent(resume = false) } } else finishQueue()
            }
        }
    }

    private fun finishQueue() {
        nowPlaying.value = nowPlaying.value.copy(speaking = false)
        releaseWake()
        updateNotification()
        stopForeground(STOP_FOREGROUND_DETACH)
    }

    /** Next slot for the given mode; -1 means "no next item, end playback". */
    private fun nextIndex(m: PlaybackMode, automatic: Boolean): Int {
        val n = queue.size
        if (n == 0) return -1
        return when (m) {
            PlaybackMode.SERIAL -> if (queueIndex < n - 1) queueIndex + 1 else -1
            PlaybackMode.REPEAT_ALL -> (queueIndex + 1) % n
            PlaybackMode.SHUFFLE -> randomOtherIndex()
            PlaybackMode.REPEAT_ONE -> if (automatic) queueIndex else if (queueIndex < n - 1) queueIndex + 1 else 0
        }
    }

    private fun randomOtherIndex(): Int {
        val n = queue.size
        if (n <= 1) return 0
        var pick = Random.nextInt(n - 1)
        if (pick >= queueIndex) pick++
        return pick
    }

    private fun pauseCurrent() {
        if (nowPlaying.value.article == null) return
        if (nowPlaying.value.isPodcast) exo?.pause() else tts?.pause()
        nowPlaying.value = nowPlaying.value.copy(speaking = false)
        releaseWake()
        val a = nowPlaying.value.article
        if (a != null) saveProgress(a.id, nowPlaying.value.sentenceIndex, exo?.currentPosition ?: 0L)
        updateNotification()
    }
    private fun toggleCurrent() { if (nowPlaying.value.speaking) pauseCurrent() else resumeCurrent() }
    private fun resumeCurrent() {
        val a = nowPlaying.value.article ?: return
        acquireWake()
        if (nowPlaying.value.isPodcast) { exo?.play() } else {
            scope.launch {
                val prog = repo.progressFlow.first()
                val idx = if (prog.articleId == a.id) prog.sentenceIndex else nowPlaying.value.sentenceIndex
                playTts(a, idx)
            }
        }
    }

    /** Jump to a sentence of the current TTS article (transcript tap, scrubber release, skip). */
    private fun seekSentence(index: Int) {
        val a = nowPlaying.value.article ?: return
        if (nowPlaying.value.isPodcast || !a.audioUrl.isNullOrBlank()) return
        val target = index.coerceAtLeast(0)
        if (nowPlaying.value.speaking) {
            acquireWake()
            playTts(a, target)
        } else {
            // Audio-player semantics: seeking while paused moves the position but does not start playback.
            val total = nowPlaying.value.totalSentences
            val clamped = if (total > 0) target.coerceIn(0, total - 1) else target
            nowPlaying.value = nowPlaying.value.copy(sentenceIndex = clamped)
            saveProgress(a.id, clamped, 0L)
            updateNotification()
        }
    }

    /** Jump to an absolute position in the current podcast episode. */
    private fun seekPodcast(ms: Long) {
        val p = exo ?: return
        val a = nowPlaying.value.article ?: return
        if (!nowPlaying.value.isPodcast) return
        val dur = p.duration
        val target = if (dur > 0) ms.coerceIn(0L, dur) else ms.coerceAtLeast(0L)
        p.seekTo(target)
        nowPlaying.value = nowPlaying.value.copy(podcastPosMs = target)
        saveProgress(a.id, 0, target)
        updateNotification()
    }

    /** Rewind/forward a few sentences for TTS, or 10 seconds for podcasts. */
    private fun stepPlayback(direction: Int) {
        if (direction == 0) return
        val a = nowPlaying.value.article ?: return
        if (nowPlaying.value.isPodcast) {
            val p = exo ?: return
            seekPodcast(p.currentPosition + direction * PODCAST_STEP_MS)
        } else {
            val total = nowPlaying.value.totalSentences
            val lastIndex = (total - 1).coerceAtLeast(0)
            val target = (nowPlaying.value.sentenceIndex + direction * ttsStep(total)).coerceIn(0, lastIndex)
            seekSentence(target)
        }
    }

    private fun skipNext(m: PlaybackMode) {
        if (nowPlaying.value.article == null) return
        val next = nextIndex(m, automatic = false)
        if (next >= 0 && next != queueIndex) { queueIndex = next; scope.launch { playCurrent(false) } } else onItemCompleted()
    }
    private fun skipPrev(m: PlaybackMode) {
        if (nowPlaying.value.article == null) return
        if (nowPlaying.value.isPodcast && (exo?.currentPosition ?: 0L) > 3000) { exo?.seekTo(0); return }
        if (nowPlaying.value.sentenceIndex > 1 && !nowPlaying.value.isPodcast) {
            val a = nowPlaying.value.article ?: return
            val back = (nowPlaying.value.sentenceIndex - ttsStep(nowPlaying.value.totalSentences)).coerceAtLeast(0)
            acquireWake()
            playTts(a, back); return
        }
        if (queue.isEmpty()) return
        val prev = when (m) {
            PlaybackMode.SHUFFLE -> if (queue.size > 1) randomOtherIndex() else 0
            PlaybackMode.REPEAT_ALL, PlaybackMode.REPEAT_ONE -> (queueIndex - 1 + queue.size) % queue.size
            PlaybackMode.SERIAL -> queueIndex - 1
        }
        if (prev >= 0 && prev != queueIndex) { queueIndex = prev; scope.launch { playCurrent(false) } }
    }

    // ── Queue manager ───────────────────────────────────────────────────────────
    private fun publishQueue() {
        nowPlaying.value = nowPlaying.value.copy(queue = queue, queueIndex = queueIndex, mode = mode)
        persistQueue()
    }
    private fun persistQueue() {
        val ids = queue.map { it.id }
        scope.launch(Dispatchers.IO) { runCatching { repo.setQueue(ids) } }
    }

    private suspend fun queuePlay(index: Int) {
        if (index !in queue.indices) { if (nowPlaying.value.article == null) stopAll(); return }
        queueIndex = index
        publishQueue()
        playCurrent(resume = false)
    }

    private fun queueRemove(index: Int) {
        if (index !in queue.indices) return
        val removedCurrent = index == queueIndex
        val wasPlaying = nowPlaying.value.speaking
        queue = queue.filterIndexed { i, _ -> i != index }
        if (queue.isEmpty()) { stopAll(); return }
        queueIndex = when {
            index < queueIndex -> queueIndex - 1
            index == queueIndex -> queueIndex.coerceAtMost(queue.lastIndex)
            else -> queueIndex
        }
        publishQueue()
        if (removedCurrent) {
            if (wasPlaying) scope.launch { playCurrent(resume = false) } else {
                val next = queue[queueIndex]
                scope.launch {
                    val progress = repo.progressFlow.first()
                    val idx = if (progress.articleId == next.id) progress.sentenceIndex else 0
                    nowPlaying.value = nowPlaying.value.copy(article = next, isPodcast = !next.audioUrl.isNullOrBlank(), sentenceIndex = idx, totalSentences = 0, speaking = false)
                    updateNotification()
                }
            }
        }
    }

    private fun queueMove(from: Int, to: Int) {
        if (from !in queue.indices || to !in queue.indices || from == to) return
        val currentId = queue.getOrNull(queueIndex)?.id
        val list = queue.toMutableList()
        val item = list.removeAt(from)
        list.add(to, item)
        queue = list
        queueIndex = queue.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: queueIndex
        publishQueue()
    }

    private suspend fun queueAdd(ids: List<String>, playNext: Boolean) {
        val all = repo.articlesFlow.first().associateBy { it.id }
        val additions = ids.mapNotNull { all[it] }
        if (additions.isEmpty()) { if (nowPlaying.value.article == null) stopAll(); return }
        if (queue.isEmpty() || nowPlaying.value.article == null) {
            // Nothing playing: the added items become the queue and playback starts with the first one.
            startQueue(additions.map { it.id }, additions.first().id)
            return
        }
        val existing = queue.map { it.id }.toSet()
        val fresh = additions.filter { it.id !in existing }
        if (fresh.isEmpty()) return
        queue = if (playNext) {
            val insertAt = (queueIndex + 1).coerceIn(0, queue.size)
            queue.toMutableList().apply { addAll(insertAt, fresh) }
        } else queue + fresh
        PressLog.i("play", "Queue updated · +${fresh.size} (${if (playNext) "play next" else "append"}) · ${queue.size} total")
        publishQueue()
    }

    private fun acquireWake() {
        val pm = getSystemService(PowerManager::class.java) ?: return
        val wl = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Press:playback").apply { setReferenceCounted(false) }.also { wakeLock = it }
        runCatching { if (!wl.isHeld) wl.acquire(3 * 60 * 60 * 1000L) }
    }
    private fun releaseWake() { runCatching { wakeLock?.takeIf { it.isHeld }?.release() } }

    private fun stopEngines() { tts?.pause(); exo?.stop(); exo?.clearMediaItems() }
    private fun stopAll() {
        if (nowPlaying.value.article != null) PressLog.i("play", "Playback stopped")
        stopEngines(); releaseWake(); nowPlaying.value = NowPlaying(article = null, mode = mode); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }

    private fun saveProgress(articleId: String, sentence: Int, audioMs: Long) {
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) { repo.saveProgress(PlaybackProgress(articleId, sentence, audioMs)) }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val a = nowPlaying.value.article
        val title = a?.title ?: "Planetary Press"
        val modeTag = if (mode == PlaybackMode.SERIAL) "" else " • ${mode.label}"
        val text = when {
            a == null -> "Getting stories ready…"
            nowPlaying.value.isPodcast -> a.feedName + modeTag
            nowPlaying.value.totalSentences > 0 -> "${a.feedName} • ${nowPlaying.value.sentenceIndex + 1}/${nowPlaying.value.totalSentences}$modeTag"
            else -> a.feedName + modeTag
        }
        val openIntent = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val toggleAction = if (nowPlaying.value.speaking) action(ACTION_PAUSE, "Pause", 1) else action(ACTION_PLAY, "Play", 1)
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(nowPlaying.value.speaking)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(action(ACTION_PREV, "Prev", 2))
            .addAction(toggleAction)
            .addAction(action(ACTION_NEXT, "Next", 3))
            .addAction(action(ACTION_STOP, "Stop", 4))
        return b.build()
    }

    private fun action(act: String, label: String, req: Int): NotificationCompat.Action {
        val pi = PendingIntent.getService(this, req, Intent(this, PressPlaybackService::class.java).setAction(act), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Action.Builder(0, label, pi).build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, "Playback", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Text-to-speech and podcast playback"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        stopEngines(); releaseWake()
        runCatching { unregisterReceiver(noisyReceiver) }
        tts?.shutdown(); exo?.release(); scope.cancel(); super.onDestroy()
    }
}

private fun Context.startForegroundServiceCompat(intent: Intent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
}
