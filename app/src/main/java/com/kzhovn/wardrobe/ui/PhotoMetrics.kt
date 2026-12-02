package com.kzhovn.wardrobe.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalContext
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.model.BANDS
import com.kzhovn.wardrobe.model.Metrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Each photo's garment shape for the layout, measured once and kept in filesDir/metrics.txt (one line a photo).
 * A photo is never edited in place (a new version gets a new file name), so a file name is a safe key.
 */
object PhotoMetrics {
    private val known = mutableStateMapOf<String, Metrics>()
    private val lock = Mutex()
    private var loaded = false
    private val shapes = HashMap<String, Metrics?>()

    /** The metrics for these items' main photos, filling in as they're measured. */
    @Composable
    fun of(items: Collection<Item>): Map<String, Metrics> {
        val context = LocalContext.current
        val files = items.mapNotNull { it.photos.firstOrNull()?.file }
        LaunchedEffect(files) { ensure(context, files) }
        // Items with no photo are laid out by their type's silhouette.
        return items.mapNotNull { i ->
            val file = i.photos.firstOrNull()?.file
            (if (file != null) known[file] else shapes.getOrPut(i.type) { silhouetteBitmap(i.type)?.let(::measure) })?.let { i.id to it }
        }.toMap()
    }

    private suspend fun ensure(context: Context, files: List<String>) = lock.withLock {
        val store = File(context.filesDir, "metrics.txt")
        if (!loaded) {
            val read = withContext(Dispatchers.IO) { if (store.exists()) store.readLines().mapNotNull(::parse).toMap() else emptyMap() }
            known.putAll(read); loaded = true
        }
        val missing = files.filter { it !in known }
        if (missing.isEmpty()) return@withLock
        val measured = withContext(Dispatchers.IO) {
            missing.mapNotNull { f -> measure(photoFile(context, f))?.let { f to it } }.also { m ->
                store.appendText(m.joinToString("") { (f, x) -> "$f\t${x.ar}\t${x.crop.joinToString(",")}\t${x.profile.joinToString(",")}\n" })
            }
        }
        known.putAll(measured)
    }

    private fun parse(line: String): Pair<String, Metrics>? = runCatching {
        val (f, ar, crop, profile) = line.split('\t')
        f to Metrics(ar.toFloat(), profile.split(',').map(String::toFloat).toFloatArray(), crop.split(',').map(String::toFloat).toFloatArray())
    }.getOrNull()

    /** Crop to the opaque part (a photo without transparency is all garment) and trace its right edge. */
    private fun measure(file: File): Metrics? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 200) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return measure(bmp).also { bmp.recycle() }
    }

    private fun measure(bmp: android.graphics.Bitmap): Metrics? {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        fun solid(x: Int, y: Int) = (px[y * w + x] ushr 24) > 40
        var l = w; var t = h; var r = -1; var b = -1
        for (y in 0 until h) for (x in 0 until w) if (solid(x, y)) { l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y) }
        if (r < 0) return null
        val cw = r - l + 1; val ch = b - t + 1
        val profile = FloatArray(BANDS) { k ->
            var edge = -1
            for (y in t + ch * k / BANDS until t + maxOf(ch * (k + 1) / BANDS, ch * k / BANDS + 1))
                for (x in r downTo l) if (solid(x, y)) { edge = maxOf(edge, x); break }
            if (edge < 0) Float.NaN else (edge - l + 1f) / cw
        }
        return Metrics(ch.toFloat() / cw, profile, floatArrayOf(l.toFloat() / w, t.toFloat() / h, (r + 1f) / w, (b + 1f) / h))
    }
}
