package dev.ruka.keyline.data.news

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import dev.ruka.keyline.update.HttpsFetch
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Semaphore
import org.json.JSONObject

/**
 * Downscaled story photos. Network and decode run on the caller thread, which must not be the main thread.
 * Pages that omit a feed image are checked once for og:image, then remembered.
 */
object StoryImages {
    private val gate = Semaphore(2)
    private val memory = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun load(context: Context, imageUrl: String?, pageUrl: String, targetPx: Int): Bitmap? {
        val direct = imageUrl?.takeIf { it.startsWith("https://") }
        val resolved = direct ?: rememberedPageImage(context, pageUrl) ?: fetchPageImage(context, pageUrl)
        if (resolved.isNullOrBlank() || !resolved.startsWith("https://")) return null
        val key = "$resolved@$targetPx"
        memory.get(key)?.let { return it }
        val disk = File(dir(context), sha(key) + ".jpg")
        if (disk.exists()) {
            decode(disk.readBytes(), targetPx)?.let { bitmap ->
                memory.put(key, bitmap)
                return bitmap
            }
        }
        val bytes = fetchBytes(resolved, 3_500_000L) ?: return null
        val bitmap = decode(bytes, targetPx) ?: return null
        runCatching {
            disk.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out) }
            trim(dir(context))
        }
        memory.put(key, bitmap)
        return bitmap
    }

    private fun fetchPageImage(context: Context, pageUrl: String): String? {
        if (!pageUrl.startsWith("https://")) return null
        val cache = readOg(context)
        val hit = cache.optJSONObject(pageUrl)
        if (hit != null && System.currentTimeMillis() - hit.optLong("at") < OG_MAX_AGE) {
            return hit.optString("image").ifBlank { null }
        }
        val html = fetchBytes(pageUrl, 180_000L)?.toString(Charsets.UTF_8) ?: return null
        val image = ogImage(html)?.takeIf { it.startsWith("https://") }.orEmpty()
        cache.put(pageUrl, JSONObject().put("image", image).put("at", System.currentTimeMillis()))
        while (cache.length() > 80) {
            cache.remove(cache.keys().asSequence().first())
        }
        runCatching { File(dir(context), "og.json").writeText(cache.toString()) }
        return image.ifBlank { null }
    }

    private fun rememberedPageImage(context: Context, pageUrl: String): String? {
        val hit = readOg(context).optJSONObject(pageUrl) ?: return null
        if (System.currentTimeMillis() - hit.optLong("at") >= OG_MAX_AGE) return null
        return hit.optString("image").ifBlank { "" }
    }

    private fun readOg(context: Context): JSONObject = runCatching {
        JSONObject(File(dir(context), "og.json").readText())
    }.getOrDefault(JSONObject())

    private fun fetchBytes(url: String, maxBytes: Long): ByteArray? {
        for (agent in AGENTS) {
            val bytes = runCatching {
                gate.withPermitBlocking {
                    HttpsFetch.bytes(url, maxBytes, agent, 6_000, 8_000)
                }
            }
            bytes.getOrNull()?.let { return it }
            val message = bytes.exceptionOrNull()?.message.orEmpty()
            if (!message.contains("http 403") && !message.contains("http 401")) return null
        }
        return null
    }

    private fun decode(bytes: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = sampleSize(bounds.outWidth, targetPx.coerceAtLeast(1))
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun sampleSize(width: Int, target: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= target) sample *= 2
        return sample
    }

    private fun ogImage(html: String): String? {
        val patterns = listOf(
            "(?is)<meta[^>]+property\\s*=\\s*['\"]og:image['\"][^>]+content\\s*=\\s*['\"]([^'\"]+)['\"]",
            "(?is)<meta[^>]+content\\s*=\\s*['\"]([^'\"]+)['\"][^>]+property\\s*=\\s*['\"]og:image['\"]",
            "(?is)<meta[^>]+name\\s*=\\s*['\"]twitter:image['\"][^>]+content\\s*=\\s*['\"]([^'\"]+)['\"]",
        )
        for (pattern in patterns) {
            val match = Regex(pattern).find(html) ?: continue
            val raw = match.groupValues[1].trim().replace("&amp;", "&")
            if (raw.startsWith("https://")) return raw
        }
        return null
    }

    private fun dir(context: Context): File = File(context.cacheDir, "story-images").apply { mkdirs() }

    private fun trim(folder: File) {
        val files = folder.listFiles()?.filter { it.extension == "jpg" } ?: return
        if (files.size <= 80) return
        files.sortedBy { it.lastModified() }.take(files.size - 80).forEach { it.delete() }
    }

    private fun sha(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun <T> Semaphore.withPermitBlocking(block: () -> T): T {
        acquire()
        try {
            return block()
        } finally {
            release()
        }
    }

    private val AGENTS = listOf(
        "Righetta/0.6.2 (+https://github.com/matsei-ruka/righetta)",
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
    )

    private const val OG_MAX_AGE = 12L * 60L * 60L * 1000L
}
