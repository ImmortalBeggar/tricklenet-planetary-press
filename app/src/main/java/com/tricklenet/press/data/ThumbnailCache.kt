package com.tricklenet.press.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/**
 * Tiny, bounded disk cache for story thumbnails (~320 px, tens of KB each).
 * The cache lives in filesDir so the OS cannot silently evict offline story art.
 */
class ThumbnailCache(private val context: Context, private val client: OkHttpClient) {
    private val dir: File get() = File(context.filesDir, "thumbs").apply { mkdirs() }
    private val maxBytes = 30L * 1024 * 1024
    private val maxDownloadBytes = 900 * 1024

    private fun key(url: String): String = MessageDigest.getInstance("SHA-1")
        .digest(url.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    fun cachedFile(url: String?): File? {
        val u = url?.takeIf { it.isNotBlank() } ?: return null
        val f = File(dir, key(u) + ".img")
        if (f.exists() && f.length() > 0) {
            f.setLastModified(System.currentTimeMillis())
            return f
        }
        return null
    }

    suspend fun load(url: String): File? = withContext(Dispatchers.IO) {
        val clean = url.trim()
        if (clean.isBlank()) return@withContext null
        cachedFile(clean)?.let { return@withContext it }
        val req = Request.Builder().url(clean)
            .header("User-Agent", "Mozilla/5.0 TARDIS-Press/4.0")
            .header("Accept", "image/webp,image/jpeg,image/png,image/*;q=0.8,*/*;q=0.5")
            .build()
        val bytes = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body ?: return@use null
                if (body.contentLength() > maxDownloadBytes) return@use null
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                resp.body!!.byteStream().use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        out.write(buf, 0, n)
                        if (out.size() > maxDownloadBytes) return@use null
                    }
                }
                out.toByteArray()
            }
        }.getOrNull() ?: return@withContext null

        val file = runCatching { encodeThumb(bytes, clean) }.getOrNull() ?: return@withContext null
        file.setLastModified(System.currentTimeMillis())
        file
    }

    private fun encodeThumb(bytes: ByteArray, url: String): File? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 320) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val longest = maxOf(decoded.width, decoded.height)
        val scaled = if (longest > 320) {
            val ratio = 320f / longest
            val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also { if (it !== decoded) decoded.recycle() }
        } else decoded
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.JPEG
        val ok = scaled.compress(format, 78, out)
        scaled.recycle()
        if (!ok || out.size() == 0) return null

        val target = File(dir, key(url) + ".img")
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeBytes(out.toByteArray())
        if (!tmp.renameTo(target)) {
            target.writeBytes(out.toByteArray())
            tmp.delete()
        }
        return target
    }

    /** Evict least-recently-used files, never touching thumbnails referenced by saved stories. */
    fun prune(protectedUrls: Set<String>) {
        val protectedKeys = protectedUrls.mapNotNull { it.takeIf { u -> u.isNotBlank() }?.let { u -> key(u) } }.toSet()
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            val k = f.nameWithoutExtension
            if (k in protectedKeys) continue
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    fun clear(protectedUrls: Set<String>) {
        val protectedKeys = protectedUrls.mapNotNull { it.takeIf { u -> u.isNotBlank() }?.let { u -> key(u) } }.toSet()
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.nameWithoutExtension !in protectedKeys) f.delete()
        }
    }
}
