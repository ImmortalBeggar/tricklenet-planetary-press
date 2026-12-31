package com.tricklenet.press.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Diagnostic log ring shared across data layer, playback and UI.
 * Entries are mirrored to a small file (filesDir/press_log.txt) so a crash or restart does not lose the
 * evidence Doctor needs. attach() is called from the Activity and playback service and is idempotent.
 */
object PressLog {
    data class Entry(val time: Long, val tag: String, val message: String, val isError: Boolean = false)

    private const val MAX_ENTRIES = 300
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val fileFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    private var logFile: File? = null
    private var writer = Executors.newSingleThreadExecutor { r -> Thread(r, "press-log").apply { isDaemon = true } }
    private val lineRegex = Regex("""^(\d\d)-(\d\d) (\d\d):(\d\d):(\d\d) \[([^\]]+)\]( ERROR)? (.*)$""")

    /** Loads the previous session's log once and starts mirroring new entries. Safe to call repeatedly. */
    @Synchronized
    fun attach(context: Context) {
        if (logFile != null) return
        val f = File(context.applicationContext.filesDir, "press_log.txt")
        logFile = f
        runCatching {
            if (f.exists()) {
                val loaded = f.readLines().takeLast(MAX_ENTRIES).mapNotNull { parseFileLine(it) }
                if (loaded.isNotEmpty()) {
                    val merged = (loaded + _entries.value).takeLast(MAX_ENTRIES)
                    _entries.value = merged
                }
            }
        }
        persist()
    }

    @Synchronized
    fun i(tag: String, message: String) = add(tag, message, false)
    @Synchronized
    fun e(tag: String, message: String, error: Throwable? = null) {
        val suffix = error?.message?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        add(tag, message + suffix, true)
    }

    private fun add(tag: String, message: String, isError: Boolean) {
        val next = _entries.value + Entry(System.currentTimeMillis(), tag, message.take(500), isError)
        _entries.value = if (next.size > MAX_ENTRIES) next.takeLast(MAX_ENTRIES) else next
        persist()
    }

    fun clear() {
        _entries.value = emptyList()
        persist()
    }

    @Synchronized
    fun formatLines(entries: List<Entry> = _entries.value): String =
        if (entries.isEmpty()) "(no logs yet)"
        else entries.joinToString("\n") { e -> "${timeFmt.format(Date(e.time))} [${e.tag}]${if (e.isError) " ERROR" else ""} ${e.message}" }

    /** True when entries were loaded from a previous session (useful for Doctor's header). */
    val persistedFile: File? get() = logFile

    private fun persist() {
        val file = logFile ?: return
        val text = _entries.value.joinToString("\n") { e ->
            "${fileFmt.format(Date(e.time))} [${e.tag}]${if (e.isError) " ERROR" else ""} ${e.message}"
        }
        runCatching { writer.execute { runCatching { file.writeText(text) } } }
    }

    /** Parses "MM-dd HH:mm:ss [tag] ERROR message" back into an Entry dated in the current year. */
    private fun parseFileLine(line: String): Entry? {
        val m = lineRegex.matchEntire(line) ?: return null
        val (month, day, hh, mm, ss, tag, err, msg) = m.destructured
        return runCatching {
            val cal = Calendar.getInstance().apply {
                set(Calendar.MONTH, month.toInt() - 1)
                set(Calendar.DAY_OF_MONTH, day.toInt())
                set(Calendar.HOUR_OF_DAY, hh.toInt())
                set(Calendar.MINUTE, mm.toInt())
                set(Calendar.SECOND, ss.toInt())
                set(Calendar.MILLISECOND, 0)
            }
            // Entries written around New Year can appear in the future for the current year — roll back one year.
            if (cal.timeInMillis > System.currentTimeMillis() + 86_400_000L) cal.add(Calendar.YEAR, -1)
            Entry(cal.timeInMillis, tag, msg, err.isNotBlank())
        }.getOrNull()
    }
}
