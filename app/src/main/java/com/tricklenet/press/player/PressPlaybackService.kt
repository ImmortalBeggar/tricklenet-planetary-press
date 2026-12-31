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
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.tricklenet.press.MainActivity
import com.tricklenet.press.R
import com.tricklenet.press.data.Article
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

data class NowPlaying(
    val article: Article? = null,
    val speaking: Boolean = false,
    val sentenceIndex: Int = 0,
    val totalSentences: Int = 0,
    val isPodcast: Boolean = false,
    val podcastPosMs: Long = 0L,
    val podcastDurMs: Long = 0L,
    val error: String? = null,
)

class PressPlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var repo: PressRepository
    private var tts: TextSpeech? = null
    private var exo: ExoPlayer? = null
    private var queue: List<Article> = emptyList()
    private var queueIndex: Int = 0
    private var settings: PressSettings = PressSettings()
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
                })
            }
        scope.launch { settings = repo.settingsFlow.first() }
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
            ACTION_NEXT -> skipNext()
            ACTION_PREV -> skipPrev()
            ACTION_STOP -> { stopAll(); return START_NOT_STICKY }
            ACTION_SEEK -> seekSentence(intent.getIntExtra("sentence", 0))
            ACTION_SEEK_TO -> seekPodcast(intent.getLongExtra("ms", 0L))
            ACTION_STEP -> stepPlayback(intent.getIntExtra("direction", 0))
            ACTION_RELOAD_TEXT -> intent.getStringExtra("articleId")?.let { reloadArticleText(it) }
            else -> Unit
        }
        // Commands that arrive with nothing loaded (e.g. after the queue ended) must not leave the service started
        // without a notification — that is what triggers ForegroundServiceDidNotStartInTimeException.
        if (!preparing && nowPlaying.value.article == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, buildNotification())
        return START_STICKY
    }

    private suspend fun startQueue(ids: List<String>, startId: String?) {
        settings = repo.settingsFlow.first()
        val all = repo.articlesFlow.first().associateBy { it.id }
        queue = ids.mapNotNull { all[it] }
        if (queue.isEmpty()) { stopAll(); return }
        queueIndex = startId?.let { id -> queue.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: 0
        PressLog.i("play", "Queue started · ${queue.size} stories · ${queue.getOrNull(queueIndex)?.title?.take(80).orEmpty()}")
        listenCount = 0
        val startSentence = pendingStartSentence
        pendingStartSentence = null
        playCurrent(resume = startSentence == null, startSentence = startSentence)
    }

    private suspend fun playCurrent(resume: Boolean, startSentence: Int? = null) {
        val article = queue.getOrNull(queueIndex) ?: run { stopAll(); return }
        stopEngines()
        val progress = if (resume) repo.progressFlow.first() else PlaybackProgress()
        val resumeSentence = startSentence ?: if (progress.articleId == article.id) progress.sentenceIndex else 0
        val resumeAudio = if (progress.articleId == article.id) progress.audioPosMs else 0L
        nowPlaying.value = NowPlaying(article = article, speaking = true, sentenceIndex = resumeSentence, totalSentences = 0, isPodcast = !article.audioUrl.isNullOrBlank())
        acquireWake()
        startForeground(NOTIF_ID, buildNotification())
        if (!article.audioUrl.isNullOrBlank()) {
            playPodcast(article, resumeAudio)
        } else {
            playTts(article, resumeSentence)
        }
    }

    private fun playPodcast(article: Article, resumeMs: Long) {
        val p = exo ?: return
        val item = MediaItem.Builder().setUri(article.audioUrl).setMediaId(article.id).build()
        p.setMediaItem(item)
        p.prepare()
        if (resumeMs > 0) p.seekTo(resumeMs)
        p.playWhenReady = true
        nowPlaying.value = nowPlaying.value.copy(isPodcast = true, speaking = true)
    }

    private fun reloadArticleText(articleId: String) {
        val current = nowPlaying.value.article ?: return
        if (current.id != articleId) return
        scope.launch {
            val fresh = repo.articlesFlow.first().find { it.id == articleId } ?: return@launch
            queue = queue.map { if (it.id == articleId) fresh else it }
            val wasSpeaking = nowPlaying.value.speaking && !nowPlaying.value.isPodcast
            val idx = nowPlaying.value.sentenceIndex
            nowPlaying.value = nowPlaying.value.copy(article = fresh)
            updateNotification()
            if (wasSpeaking) playTts(fresh, idx)
        }
    }

    private fun playTts(article: Article, startSentence: Int) {
        val engine = tts ?: return
        engine.setConfig(settings.speechRate, settings.pitch, settings.sentencePauseMs, article.lang)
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
        if (queueIndex < queue.lastIndex) {
            queueIndex++
            scope.launch { playCurrent(resume = false) }
        } else {
            nowPlaying.value = nowPlaying.value.copy(speaking = false)
            releaseWake()
            updateNotification()
            stopForeground(STOP_FOREGROUND_DETACH)
        }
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

    private fun skipNext() {
        if (nowPlaying.value.article == null) return
        if (queueIndex < queue.lastIndex) { queueIndex++; scope.launch { playCurrent(false) } } else onItemCompleted()
    }
    private fun skipPrev() {
        if (nowPlaying.value.article == null) return
        if (nowPlaying.value.isPodcast && (exo?.currentPosition ?: 0L) > 3000) { exo?.seekTo(0); return }
        if (nowPlaying.value.sentenceIndex > 1 && !nowPlaying.value.isPodcast) {
            val a = nowPlaying.value.article ?: return
            val back = (nowPlaying.value.sentenceIndex - ttsStep(nowPlaying.value.totalSentences)).coerceAtLeast(0)
            acquireWake()
            playTts(a, back); return
        }
        if (queueIndex > 0) { queueIndex--; scope.launch { playCurrent(false) } }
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
        stopEngines(); releaseWake(); nowPlaying.value = NowPlaying(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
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
        val text = when {
            a == null -> "Getting stories ready…"
            nowPlaying.value.isPodcast -> a.feedName
            nowPlaying.value.totalSentences > 0 -> "${a.feedName} • ${nowPlaying.value.sentenceIndex + 1}/${nowPlaying.value.totalSentences}"
            else -> a.feedName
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
