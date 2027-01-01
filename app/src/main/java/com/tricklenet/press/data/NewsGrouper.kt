package com.tricklenet.press.data

import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** One story in the Stations feed plus every other provider's report of the same news item. */
data class NewsGroup(
    val primary: Article,
    val duplicates: List<Article> = emptyList(),
) {
    val size: Int get() = 1 + duplicates.size
    val all: List<Article> get() = listOf(primary) + duplicates
    fun contains(id: String): Boolean = primary.id == id || duplicates.any { it.id == id }
}

/**
 * Collapses the same news story reported by several providers into a single entry per language.
 *
 * Stories are matched across different feeds only (never within one feed) when they share a canonical
 * link, an identical headline, or a sufficiently similar headline (token Jaccard, with a character
 * bigram fallback for languages written without spaces). The head of each group prefers unread,
 * saved and illustrated reports, then the newest.
 */
object NewsGrouper {
    private val TITLE_STOP = setOf(
        "the", "a", "an", "and", "or", "but", "of", "to", "in", "on", "for", "at", "by", "with", "from", "as", "is", "are",
        "was", "were", "be", "been", "has", "have", "had", "will", "would", "can", "could", "may", "might", "this", "that",
        "these", "those", "it", "its", "he", "she", "they", "we", "you", "his", "her", "their", "our", "your", "not", "no",
        "after", "before", "over", "under", "into", "out", "up", "down", "about", "says", "say", "said", "new", "live",
        "video", "photos", "watch", "update", "updates", "breaking", "news", "today", "now", "report", "reports",
        "के", "की", "का", "को", "से", "में", "पर", "यह", "वह", "और", "भी", "तो", "हो", "था", "थी", "थे", "एक", "इस", "उस",
        "को", "ने", "लिए", "साथ", "बाद", "दौरान", "जब", "कि", "रहे", "रही", "रहा", "हुआ", "हुई", "हुए",
        "de", "la", "el", "en", "y", "a", "los", "las", "del", "por", "para", "con", "una", "un", "se", "al",
        "le", "les", "des", "du", "et", "au", "aux", "une", "pour", "dans", "sur", "par", "est", "avec",
        "der", "die", "das", "und", "den", "dem", "des", "ein", "eine", "mit", "von", "zu", "auf", "für", "ist",
        "il", "lo", "gli", "di", "che", "per", "con", "da", "in", "su", "non", "una", "un",
        "o", "os", "as", "do", "da", "dos", "das", "em", "no", "na", "por", "para", "com", "uma", "um", "que",
        "в", "на", "и", "с", "по", "из", "за", "от", "до", "что", "как", "это", "для", "при", "об", "не", "на",
        "في", "من", "على", "إلى", "الى", "عن", "مع", "هذا", "هذه", "التي", "الذي", "أن", "ان", "كان", "بعد", "قبل",
    )
    private val TRACKING = Regex("^(utm_\\w+|fbclid|gclid|dclid|igshid|mc_cid|mc_eid|ref|ref_src|ref_url|cmpid|oc|smid|partner|via|src|source)$", RegexOption.IGNORE_CASE)

    fun canonicalLink(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return runCatching {
            val uri = java.net.URI(trimmed)
            val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.")?.removePrefix("m.")?.removePrefix("amp.") ?: ""
            val path = (uri.rawPath ?: "").trimEnd('/').removeSuffix("/amp").removePrefix("/amp")
            val query = (uri.rawQuery ?: "").split('&').filter { it.isNotBlank() && !TRACKING.matches(it.substringBefore('=')) }
                .sorted().joinToString("&")
            host + path + if (query.isNotEmpty()) "?$query" else ""
        }.getOrDefault(trimmed.lowercase(Locale.US).removePrefix("https://").removePrefix("http://"))
    }

    fun normalizeTitle(raw: String): String {
        val ascii = runCatching {
            val nfd = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            nfd.replace(Regex("\\p{M}+"), "")
        }.getOrDefault(raw.lowercase(Locale.ROOT))
        return ascii.replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }

    private data class Profile(val lang: String, val feedId: String, val link: String, val normTitle: String, val tokens: Set<String>, val bigrams: Set<String>)

    private fun profile(a: Article): Profile {
        val norm = normalizeTitle(a.title)
        val tokens = norm.split(' ').filter { it.length > 1 && it !in TITLE_STOP && !it.all { c -> c.isDigit() } }.toSet()
        val compact = norm.replace(" ", "")
        val bigrams = if (compact.length >= 3) (0 until compact.length - 1).map { compact.substring(it, it + 2) }.toSet() else emptySet()
        return Profile(a.lang.lowercase(Locale.US).take(2).ifBlank { "en" }, a.feedId, canonicalLink(a.link), norm, tokens, bigrams)
    }

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val small = if (a.size <= b.size) a else b
        val large = if (a.size <= b.size) b else a
        var shared = 0
        for (x in small) if (x in large) shared++
        if (shared == 0) return 0.0
        return shared.toDouble() / (small.size + large.size - shared).toDouble()
    }

    private fun similar(p: Profile, q: Profile): Boolean {
        if (p.lang != q.lang) return false
        if (p.link.isNotEmpty() && p.link == q.link) return true
        if (p.feedId == q.feedId) return false
        if (p.normTitle.isNotEmpty() && p.normTitle == q.normTitle) return true
        // Token similarity works for spaced scripts; require at least two meaningful shared words.
        val sharedTokens = p.tokens.count { it in q.tokens }
        if (sharedTokens >= 2 && p.tokens.size >= 2 && q.tokens.size >= 2) {
            val j = sharedTokens.toDouble() / (p.tokens.size + q.tokens.size - sharedTokens).toDouble()
            if (j >= 0.5) return true
        }
        // Character-bigram fallback for CJK / Thai / short headlines without spaces.
        if ((p.tokens.size < 2 || q.tokens.size < 2) && p.bigrams.size >= 4 && q.bigrams.size >= 4) {
            val j = jaccard(p.bigrams, q.bigrams)
            val ratio = min(p.normTitle.length, q.normTitle.length).toDouble() / max(1, max(p.normTitle.length, q.normTitle.length))
            if (j >= 0.62 && ratio >= 0.6) return true
        }
        return false
    }

    // Head of a group: unread first, then saved, then illustrated, then newest.
    private val primaryComparator = compareBy<Article> { it.listened }.thenBy { !it.saved }
        .thenBy { it.imageUrl.isNullOrBlank() }
        .thenByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }

    /**
     * Groups [articles] into one entry per news item per language. Feed order inside a group and
     * group order follow the primary story's recency.
     */
    fun group(articles: List<Article>): List<NewsGroup> {
        val nonPodcasts = articles.filter { it.audioUrl.isNullOrBlank() }
        val podcasts = articles.filterNot { it.audioUrl.isNullOrBlank() }
        val clusters = ArrayList<MutableList<Article>>()
        val profiles = ArrayList<MutableList<Profile>>()
        for (a in nonPodcasts.sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }) {
            val p = profile(a)
            var best = -1
            var bestScore = -1.0
            for (i in clusters.indices) {
                val members = profiles[i]
                var matched = false
                var score = 0.0
                for (q in members) {
                    if (!similar(p, q)) continue
                    // Same-provider reports never merge on headline similarity; identical links always do.
                    if (p.feedId == q.feedId && !(p.link.isNotEmpty() && p.link == q.link)) continue
                    matched = true
                    score = max(score, if (p.link.isNotEmpty() && p.link == q.link) 1.0 else max(jaccard(p.tokens, q.tokens), jaccard(p.bigrams, q.bigrams)))
                }
                if (matched && score > bestScore) { bestScore = score; best = i }
            }
            if (best >= 0) {
                clusters[best].add(a); profiles[best].add(p)
            } else {
                clusters.add(mutableListOf(a)); profiles.add(mutableListOf(p))
            }
        }
        val groups = clusters.map { members ->
            val sorted = members.sortedWith(primaryComparator)
            NewsGroup(primary = sorted.first(), duplicates = sorted.drop(1).sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt })
        }
        val ordered = groups.sortedByDescending { it.primary.published.takeIf { p -> p > 0 } ?: it.primary.fetchedAt }
        if (podcasts.isEmpty()) return ordered
        return ordered + podcasts.sortedByDescending { it.published.takeIf { p -> p > 0 } ?: it.fetchedAt }.map { NewsGroup(it) }
    }
}
