package com.kzhovn.wardrobe.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.data.Photo
import com.kzhovn.wardrobe.data.PhotoEdits
import com.kzhovn.wardrobe.model.dominantColours
import com.kzhovn.wardrobe.model.tilt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The photo pipeline (docs/requirements.md, Photos): the original is never touched; [PhotoEdits] say how to make
 * the shown file from it (background removed, subjects and brush strokes erased, straightened, brightened),
 * and the result is written to a new file each time.
 */
object PhotoPipeline {
    private const val MAX = 1600
    private const val SEGMENT_MAX = 1024

    /** A subject ML Kit found: its box in the photo and its mask over that box. */
    class Subject(val x: Int, val y: Int, val w: Int, val h: Int, val mask: FloatArray)

    /** An original, decoded and segmented once. [foreground] is null when segmentation isn't available yet. */
    class Prepared(val src: Bitmap, val foreground: FloatArray?, val subjects: List<Subject>)

    private val cache = object : LinkedHashMap<String, Prepared>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Prepared>) = size > 3
    }

    /** Copies a picked photo into the photos folder; returns its file name. */
    suspend fun importUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val name = "${UUID.randomUUID()}.jpg"
        context.contentResolver.openInputStream(uri)!!.use { input -> photoFile(context, name).outputStream().use { input.copyTo(it) } }
        name
    }

    fun newPhotoFile(context: Context): Pair<String, File> = "${UUID.randomUUID()}.jpg".let { it to photoFile(context, it).also { f -> f.parentFile?.mkdirs() } }

    suspend fun prepare(context: Context, original: String): Prepared = synchronized(cache) { cache[original] } ?: withContext(Dispatchers.Default) {
        val src = decode(photoFile(context, original))
        val segmented = runCatching { segment(src) }.getOrNull()
        Prepared(src, segmented?.first, segmented?.second.orEmpty()).also { synchronized(cache) { cache[original] = it } }
    }

    private fun decode(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX) sample *= 2
        var bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("Can't read ${file.name}")
        val scale = MAX.toFloat() / maxOf(bmp.width, bmp.height)
        val rotation = when (runCatching { ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90; ExifInterface.ORIENTATION_ROTATE_180 -> 180; ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        if (scale < 1 || rotation != 0) {
            val m = Matrix().apply { if (scale < 1) postScale(scale, scale); postRotate(rotation.toFloat()) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        return bmp.copy(Bitmap.Config.ARGB_8888, true)
    }

    /**
     * Masks at the photo's size. The segmenter gets a smaller, opaque copy (it crashed natively on the full-size
     * transparent one), and its masks are scaled back up.
     */
    private suspend fun segment(src: Bitmap): Pair<FloatArray, List<Subject>> {
        val k = minOf(1f, SEGMENT_MAX.toFloat() / maxOf(src.width, src.height))
        val sw = (src.width * k).toInt() / 2 * 2; val sh = (src.height * k).toInt() / 2 * 2
        val small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(small).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(src, null, android.graphics.Rect(0, 0, sw, sh), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        val options = SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask()
            .enableMultipleSubjects(SubjectSegmenterOptions.SubjectResultOptions.Builder().enableConfidenceMask().build()).build()
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            val result = segmenter.process(InputImage.fromBitmap(small, 0)).await()
            val fgSmall = FloatArray(sw * sh).also { result.foregroundConfidenceMask!!.get(it) }
            val fx = sw.toFloat() / src.width; val fy = sh.toFloat() / src.height
            val fg = FloatArray(src.width * src.height) { i ->
                fgSmall[minOf(sh - 1, ((i / src.width) * fy).toInt()) * sw + minOf(sw - 1, ((i % src.width) * fx).toInt())]
            }
            val subjects = result.subjects.map { s ->
                val m = FloatArray(s.width * s.height).also { s.confidenceMask!!.get(it) }
                val x0 = (s.startX / fx).toInt(); val y0 = (s.startY / fy).toInt()
                val w = minOf(src.width - x0, (s.width / fx).toInt()); val h = minOf(src.height - y0, (s.height / fy).toInt())
                Subject(x0, y0, w, h, FloatArray(w * h) { i ->
                    m[minOf(s.height - 1, ((i / w) * fy).toInt()) * s.width + minOf(s.width - 1, ((i % w) * fx).toInt())]
                })
            }
            return fg to subjects
        } finally {
            segmenter.close()
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
    }

    /** How opaque each pixel stays, 0..1. */
    private fun alpha(p: Prepared, e: PhotoEdits, brush: Bitmap?): FloatArray {
        val w = p.src.width; val h = p.src.height
        val a = FloatArray(w * h) { i -> if (e.background && p.foreground != null) ((p.foreground[i] - 0.3f) / 0.4f).coerceIn(0f, 1f) else 1f }
        for (k in e.erased) {
            val s = p.subjects.getOrNull(k) ?: continue
            for (y in 0 until s.h) for (x in 0 until s.w) {
                val i = (s.y + y) * w + s.x + x
                if (i in a.indices) a[i] *= 1 - ((s.mask[y * s.w + x] - 0.3f) / 0.4f).coerceIn(0f, 1f)
            }
        }
        if (brush != null && brush.width == w && brush.height == h) {
            val b = IntArray(w * h).also { brush.getPixels(it, 0, w, 0, 0, w, h) }
            for (i in a.indices) a[i] *= 1 - (b[i] ushr 24) / 255f
        }
        return a
    }

    /**
     * Makes the edited photo. [forErase]: unturned and uncropped, so a finger on it lands on the original's pixels.
     */
    fun render(p: Prepared, e: PhotoEdits, brush: Bitmap?, forErase: Boolean = false): Bitmap {
        val w = p.src.width; val h = p.src.height
        val a = alpha(p, e, brush)
        val px = IntArray(w * h).also { p.src.getPixels(it, 0, w, 0, 0, w, h) }
        if (e.brighten) brighten(px, a)
        // Keeps the photo's own transparency (an imported cut-out) on top of ours.
        for (i in px.indices) px[i] = (px[i] and 0xffffff) or ((a[i] * (px[i] ushr 24)).toInt() shl 24)
        var out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).apply { setHasAlpha(true) }
        if (forErase) return out
        if (e.straighten) {
            val angle = tilt(a, w, h)
            if (angle != 0.0) out = Bitmap.createBitmap(out, 0, 0, w, h, Matrix().apply { postRotate(angle.toFloat()) }, true)
        }
        return if (e.background && p.foreground != null) cropToGarment(out) else out
    }

    /** Grey-world white balance and a stretch of the garment's brightness to its 1st–99th percentile. */
    private fun brighten(px: IntArray, a: FloatArray) {
        val on = px.indices.filter { a[it] > 0.5f }.ifEmpty { return }
        val mean = DoubleArray(3)
        for (i in on) for (c in 0..2) mean[c] += (px[i] shr (16 - 8 * c) and 255).toDouble()
        for (c in 0..2) mean[c] /= on.size
        val grey = mean.average()
        val gain = DoubleArray(3) { c -> if (mean[c] > 1) (grey / mean[c]).coerceIn(0.8, 1.25) else 1.0 }
        val lum = on.map { i -> (0..2).sumOf { c -> (px[i] shr (16 - 8 * c) and 255) * gain[c] } / 3 }.sorted()
        val lo = lum[lum.size / 100]; val hi = lum[lum.size * 99 / 100].coerceAtLeast(lo + 1)
        for (i in px.indices) {
            var rgb = 0
            for (c in 0..2) {
                val v = ((px[i] shr (16 - 8 * c) and 255) * gain[c] - lo) * 255 / (hi - lo)
                rgb = rgb or (v.toInt().coerceIn(0, 255) shl (16 - 8 * c))
            }
            px[i] = (px[i] and 0xff000000.toInt()) or rgb
        }
    }

    private fun cropToGarment(bmp: Bitmap): Bitmap {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        var l = w; var t = h; var r = -1; var b = -1
        for (y in 0 until h) for (x in 0 until w) if ((px[y * w + x] ushr 24) > 40) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y }
        if (r < 0) return bmp
        val pad = maxOf(r - l, b - t) / 50
        l = maxOf(0, l - pad); t = maxOf(0, t - pad); r = minOf(w - 1, r + pad); b = minOf(h - 1, b + pad)
        return Bitmap.createBitmap(bmp, l, t, r - l + 1, b - t + 1)
    }

    /** The main colours of what's left of the photo. */
    fun colours(bmp: Bitmap): List<Colour> {
        val px = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
        return dominantColours(px.filter { (it ushr 24) > 200 }.map { it and 0xffffff }.toIntArray())
    }

    fun loadBrush(context: Context, name: String?): Bitmap? = name?.let { BitmapFactory.decodeFile(photoFile(context, it).path) }
        ?.copy(Bitmap.Config.ARGB_8888, true)

    suspend fun saveBitmap(context: Context, bmp: Bitmap, suffix: String = ".png"): String = withContext(Dispatchers.IO) {
        val name = "${UUID.randomUUID()}$suffix"
        photoFile(context, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        name
    }

    /** Segmentation isn't there yet: Google Play services downloads the model the first time it's asked for. */
    class ModelNotReady : Exception("Background removal is still downloading; try again in a minute")

    /** Applies [edits] to [original] and writes the result: the new photo and its colours. Nothing is written on failure. */
    suspend fun process(context: Context, original: String, edits: PhotoEdits): Pair<Photo, List<Colour>> {
        val p = prepare(context, original)
        if (edits.background && p.foreground == null) {
            synchronized(cache) { cache.remove(original) }   // segment again next time
            throw ModelNotReady()
        }
        val (bmp, colours) = withContext(Dispatchers.Default) {
            render(p, edits, loadBrush(context, edits.brush)).let { it to colours(it) }
        }
        return Photo(saveBitmap(context, bmp), original = original, edits = edits) to colours
    }
}
