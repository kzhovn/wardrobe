package com.kzhovn.wardrobe.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.components.containers.NormalizedKeypoint
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.interactivesegmenter.InteractiveSegmenter
import com.google.mediapipe.tasks.vision.interactivesegmenter.InteractiveSegmenterOptions
import com.google.mediapipe.tasks.vision.interactivesegmenter.Stroke
import com.kzhovn.wardrobe.data.Colour
import com.kzhovn.wardrobe.data.Photo
import com.kzhovn.wardrobe.data.PhotoEdits
import com.kzhovn.wardrobe.data.Spot
import com.kzhovn.wardrobe.model.dominantColours
import com.kzhovn.wardrobe.model.tilt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * The photo pipeline (docs/requirements.md, Photos): the original is never touched; [PhotoEdits] say how to make
 * the shown file from it (background removed, tapped things and brush strokes erased, straightened, brightened),
 * and the result is written to a new file each time.
 */
object PhotoPipeline {
    private const val MAX = 1600
    private const val SEGMENT_MAX = 1024

    /**
     * An original, decoded once, with the masks found on it so far (by the spot they were found at). [foreground]
     * is what's at the centre: the garment.
     */
    class Prepared(val src: Bitmap, private val find: (Spot) -> FloatArray) {
        private val masks = HashMap<Spot, FloatArray>()
        fun mask(at: Spot): FloatArray = synchronized(masks) { masks.getOrPut(at) { find(at) } }
        val foreground get() = mask(CENTRE)
    }

    private val CENTRE = Spot(0.5f, 0.5f)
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
        val small = segmentCopy(src)
        val app = context.applicationContext
        Prepared(src) { at -> segment(app, small, at, src.width, src.height) }.also { synchronized(cache) { cache[original] = it } }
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

    // MediaPipe's interactive segmenter on the CPU: ML Kit's subject segmentation crashed natively (in Play services'
    // GPU code) on the Pixel 6a. One instance; it segments whatever is at a given spot.
    private var segmenter: InteractiveSegmenter? = null

    /** The segmenter gets a smaller, opaque copy; its masks are scaled back up to the photo. */
    private fun segmentCopy(src: Bitmap): Bitmap {
        val k = minOf(1f, SEGMENT_MAX.toFloat() / maxOf(src.width, src.height))
        val sw = (src.width * k).toInt(); val sh = (src.height * k).toInt()
        return Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888).also {
            android.graphics.Canvas(it).apply {
                drawColor(android.graphics.Color.WHITE)
                drawBitmap(src, null, android.graphics.Rect(0, 0, sw, sh), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            }
        }
    }

    private fun segment(context: Context, small: Bitmap, at: Spot, width: Int, height: Int): FloatArray = synchronized(this) {
        val seg = segmenter ?: InteractiveSegmenter.createFromOptions(context, InteractiveSegmenterOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("interactive_segmentation.task").setDelegate(Delegate.CPU).build())
            .build()).also { segmenter = it }
        seg.setImage(BitmapImageBuilder(small).build())
        val stroke = Stroke.builder().setBrushMode(Stroke.BrushMode.POSITIVE)
            .setPoints(listOf(NormalizedKeypoint.create(at.x, at.y))).setCompleted(true).build()
        val result = seg.segment(listOf(stroke))
        val mw = result.width; val mh = result.height
        val m = FloatArray(mw * mh).also { ByteBufferExtractor.extract(result).asFloatBuffer().get(it) }
        result.close()
        FloatArray(width * height) { i -> m[minOf(mh - 1, (i / width) * mh / height) * mw + minOf(mw - 1, (i % width) * mw / width)] }
    }

    /** How opaque each pixel stays, 0..1. */
    private fun alpha(p: Prepared, e: PhotoEdits, brush: Bitmap?): FloatArray {
        val w = p.src.width; val h = p.src.height
        fun opaque(m: Float) = ((m - 0.3f) / 0.4f).coerceIn(0f, 1f)
        val fg = if (e.background) p.foreground else null
        val a = FloatArray(w * h) { i -> fg?.let { opaque(it[i]) } ?: 1f }
        for (spot in e.erased) {
            val m = p.mask(spot)
            // Erasing cuts further into the soft edge than keeping does, so no faint outline is left behind.
            for (i in a.indices) a[i] *= 1 - ((m[i] - 0.1f) / 0.3f).coerceIn(0f, 1f)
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
        return if (e.background) cropToGarment(out) else out
    }

    /**
     * A light touch: white balance from the brightest pixels (at most 8% per channel, so a teal coat stays teal) and
     * brightness lifted until the garment's highlights reach near white (at most 25%). No contrast stretch.
     */
    private fun brighten(px: IntArray, a: FloatArray) {
        val on = px.indices.filter { a[it] > 0.5f }.ifEmpty { return }
        fun ch(p: Int, c: Int) = (p shr (16 - 8 * c) and 255).toDouble()
        val top = DoubleArray(3) { c -> on.map { ch(px[it], c) }.sorted()[on.size * 99 / 100] }
        val white = top.average()
        val gain = DoubleArray(3) { c -> if (top[c] > 1) (white / top[c]).coerceIn(0.92, 1.08) else 1.0 }
        val lift = (240 / (top.indices.maxOf { top[it] * gain[it] }).coerceAtLeast(1.0)).coerceIn(1.0, 1.25)
        for (i in px.indices) {
            var rgb = 0
            for (c in 0..2) rgb = rgb or ((ch(px[i], c) * gain[c] * lift).toInt().coerceIn(0, 255) shl (16 - 8 * c))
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

    /** Applies [edits] to [original] and writes the result: the new photo and its colours. Nothing is written on failure. */
    suspend fun process(context: Context, original: String, edits: PhotoEdits): Pair<Photo, List<Colour>> {
        val p = prepare(context, original)
        val (bmp, colours) = withContext(Dispatchers.Default) {
            render(p, edits, loadBrush(context, edits.brush)).let { it to colours(it) }
        }
        return Photo(saveBitmap(context, bmp), original = original, edits = edits) to colours
    }
}
