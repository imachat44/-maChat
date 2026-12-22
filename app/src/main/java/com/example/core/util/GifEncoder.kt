package com.example.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

enum class GifTextEffect(val label: String) {
    PULSE("Nabız"),
    TYPEWRITER("Daktilo"),
    BOUNCE("Zıplama")
}

object GifStudioUtils {

    private const val DEFAULT_MAX_BYTES = 240_000

    /**
     * 256-entry fixed RGB+Gray palette:
     * Indices 0..215: 6x6x6 RGB cube (0, 51, 102, 153, 204, 255)
     * Indices 216..255: 40 extra grayscale shades for smooth gradients/text.
     */
    private val PALETTE_RGB: ByteArray by lazy {
        val bytes = ByteArray(256 * 3)
        var idx = 0
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    bytes[idx++] = (r * 51).toByte()
                    bytes[idx++] = (g * 51).toByte()
                    bytes[idx++] = (b * 51).toByte()
                }
            }
        }
        for (i in 0 until 40) {
            val v = ((i * 255) / 39).coerceIn(0, 255).toByte()
            bytes[idx++] = v
            bytes[idx++] = v
            bytes[idx++] = v
        }
        bytes
    }

    private fun nearestPaletteIndex(argb: Int): Int {
        val a = (argb ushr 24) and 0xFF
        if (a < 64) return 255 // treat transparent as white
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF

        val ri = (r * 5 + 127) / 255
        val gi = (g * 5 + 127) / 255
        val bi = (b * 5 + 127) / 255
        val cubeIdx = ri * 36 + gi * 6 + bi
        val dr = r - ri * 51
        val dg = g - gi * 51
        val db = b - bi * 51
        val cubeDist = dr * dr + dg * dg + db * db

        val maxDiff = maxOf(abs(r - g), abs(g - b), abs(r - b))
        if (maxDiff < 18) {
            val avg = (r + g + b) / 3
            val grayStep = ((avg * 39 + 127) / 255).coerceIn(0, 39)
            val gv = (grayStep * 255) / 39
            val gr = r - gv
            val gg = g - gv
            val gb = b - gv
            val grayDist = gr * gr + gg * gg + gb * gb
            if (grayDist < cubeDist) {
                return 216 + grayStep
            }
        }
        return cubeIdx
    }

    fun encodeFramesToDataUrl(
        frames: List<Bitmap>,
        delayMs: Int = 350,
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String? {
        if (frames.isEmpty()) return null
        val sanitizedDelay = delayMs.coerceIn(60, 3000)

        var workingFrames = frames
        var scaleFactor = 1f
        var stepLimit = frames.size

        repeat(6) { attempt ->
            val targetList = if (scaleFactor < 0.99f || workingFrames.size > stepLimit) {
                val subset = if (workingFrames.size > stepLimit) {
                    val stride = workingFrames.size.toFloat() / stepLimit.toFloat()
                    List(stepLimit) { i ->
                        workingFrames[(i * stride).toInt().coerceIn(0, workingFrames.lastIndex)]
                    }
                } else {
                    workingFrames
                }
                subset.map { bmp ->
                    val w = (bmp.width * scaleFactor).roundToInt().coerceAtLeast(48)
                    val h = (bmp.height * scaleFactor).roundToInt().coerceAtLeast(48)
                    if (w == bmp.width && h == bmp.height) bmp
                    else Bitmap.createScaledBitmap(bmp, w, h, true)
                }
            } else {
                workingFrames
            }

            val encoded = encodeGif89aBytes(targetList, sanitizedDelay)
            if (targetList !== workingFrames) {
                targetList.forEachIndexed { idx, bmp ->
                    if (bmp !in workingFrames) bmp.recycle()
                }
            }
            if (encoded != null && encoded.size <= maxBytes) {
                val b64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
                return "data:image/gif;base64,$b64"
            }

            scaleFactor *= 0.80f
            if (attempt >= 1 && stepLimit > 5) {
                stepLimit = (stepLimit * 3 / 4).coerceAtLeast(4)
            }
        }
        return null
    }

    private fun encodeGif89aBytes(frames: List<Bitmap>, delayMs: Int): ByteArray? {
        if (frames.isEmpty()) return null
        val width = frames.first().width.coerceIn(1, 512)
        val height = frames.first().height.coerceIn(1, 512)
        val delayCs = (delayMs / 10).coerceIn(4, 65000)

        val out = ByteArrayOutputStream(64 * 1024)
        // Header: GIF89a
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical Screen Descriptor
        writeShortLE(out, width)
        writeShortLE(out, height)
        out.write(0xF7) // Global Color Table flag = 1, 8-bit res, size=7 (256 colors)
        out.write(0x00) // Background color index
        out.write(0x00) // Pixel aspect ratio
        // Global Color Table (256 * 3 bytes)
        out.write(PALETTE_RGB)

        // Netscape 2.0 Application Extension for infinite loop
        out.write(0x21)
        out.write(0xFF)
        out.write(0x0B)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(0x03)
        out.write(0x01)
        writeShortLE(out, 0) // loop forever
        out.write(0x00)

        val pixels = IntArray(width * height)
        val indexed = ByteArray(width * height)

        for (rawFrame in frames) {
            val frame = if (rawFrame.width != width || rawFrame.height != height) {
                Bitmap.createScaledBitmap(rawFrame, width, height, true)
            } else {
                rawFrame
            }
            frame.getPixels(pixels, 0, width, 0, 0, width, height)
            for (i in pixels.indices) {
                indexed[i] = nearestPaletteIndex(pixels[i]).toByte()
            }
            if (frame !== rawFrame) frame.recycle()

            // Graphic Control Extension
            out.write(0x21)
            out.write(0xF9)
            out.write(0x04)
            out.write(0x04) // disposal = 1 (do not dispose / overwrite)
            writeShortLE(out, delayCs)
            out.write(0x00) // transparent color index
            out.write(0x00)

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(out, 0)
            writeShortLE(out, 0)
            writeShortLE(out, width)
            writeShortLE(out, height)
            out.write(0x00) // no local color table

            // LZW Compressed Image Data (minCodeSize = 8)
            writeLzwImageData(out, indexed, minCodeSize = 8)
        }

        // GIF Trailer
        out.write(0x3B)
        return out.toByteArray()
    }

    private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeLzwImageData(out: ByteArrayOutputStream, indexedPixels: ByteArray, minCodeSize: Int) {
        out.write(minCodeSize)
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1
        var codeSize = minCodeSize + 1
        var nextCode = eoiCode + 1

        val dict = HashMap<Int, Int>(4096)
        val subBlock = ByteArray(255)
        var subBlockLen = 0
        var curAccum = 0
        var curBits = 0

        fun flushSubBlock() {
            if (subBlockLen > 0) {
                out.write(subBlockLen)
                out.write(subBlock, 0, subBlockLen)
                subBlockLen = 0
            }
        }

        fun pushByte(b: Int) {
            subBlock[subBlockLen++] = b.toByte()
            if (subBlockLen == 255) {
                flushSubBlock()
            }
        }

        fun emitCode(code: Int, bits: Int) {
            curAccum = curAccum or (code shl curBits)
            curBits += bits
            while (curBits >= 8) {
                pushByte(curAccum and 0xFF)
                curAccum = curAccum ushr 8
                curBits -= 8
            }
        }

        emitCode(clearCode, codeSize)
        if (indexedPixels.isEmpty()) {
            emitCode(eoiCode, codeSize)
        } else {
            var prefix = indexedPixels[0].toInt() and 0xFF
            for (i in 1 until indexedPixels.size) {
                val k = indexedPixels[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                val existing = dict[key]
                if (existing != null) {
                    prefix = existing
                } else {
                    emitCode(prefix, codeSize)
                    if (nextCode < 4096) {
                        dict[key] = nextCode
                        nextCode++
                        if (nextCode > (1 shl codeSize) && codeSize < 12) {
                            codeSize++
                        }
                    } else {
                        emitCode(clearCode, codeSize)
                        dict.clear()
                        codeSize = minCodeSize + 1
                        nextCode = eoiCode + 1
                    }
                    prefix = k
                }
            }
            emitCode(prefix, codeSize)
            emitCode(eoiCode, codeSize)
        }

        if (curBits > 0) {
            pushByte(curAccum and 0xFF)
        }
        flushSubBlock()
        out.write(0x00) // Block terminator
    }

    fun gifUriToDataUrl(
        context: Context,
        uri: Uri,
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val isGifHeader = rawBytes.size >= 6 &&
                rawBytes[0] == 'G'.code.toByte() &&
                rawBytes[1] == 'I'.code.toByte() &&
                rawBytes[2] == 'F'.code.toByte() &&
                rawBytes[3] == '8'.code.toByte()

            if (isGifHeader && rawBytes.size <= maxBytes) {
                val b64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                return "data:image/gif;base64,$b64"
            }

            if (isGifHeader) {
                // Re-encode large GIFs at compact dimensions so Firestore limit (350KB) holds cleanly
                val extracted = extractGifFramesViaMovie(rawBytes, maxDimension = 190, maxFrames = 8)
                if (extracted.isNotEmpty()) {
                    val result = encodeFramesToDataUrl(extracted.map { it.first }, delayMs = extracted.first().second, maxBytes = maxBytes)
                    extracted.forEach { it.first.recycle() }
                    if (result != null) return result
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val drawable = ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri))
                    if (drawable is AnimatedImageDrawable) {
                        val w = drawable.intrinsicWidth.coerceIn(96, 190)
                        val h = drawable.intrinsicHeight.coerceIn(96, 190)
                        drawable.setBounds(0, 0, w, h)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val c = Canvas(bmp)
                        drawable.draw(c)
                        val url = encodeFramesToDataUrl(listOf(bmp), delayMs = 250, maxBytes = maxBytes)
                        bmp.recycle()
                        return url
                    }
                }
            }

            // Static image picked as GIF -> create a crisp 2-frame pulse GIF
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
            val base = scaleToMaxDimension(decoded, 200)
            if (base !== decoded) decoded.recycle()
            val frame2 = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888).apply {
                val c = Canvas(this)
                c.scale(1.04f, 1.04f, base.width / 2f, base.height / 2f)
                c.drawBitmap(base, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            val result = encodeFramesToDataUrl(listOf(base, frame2), delayMs = 450, maxBytes = maxBytes)
            base.recycle()
            frame2.recycle()
            result
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun extractGifFramesViaMovie(
        bytes: ByteArray,
        maxDimension: Int,
        maxFrames: Int
    ): List<Pair<Bitmap, Int>> {
        return try {
            val movie = Movie.decodeByteArray(bytes, 0, bytes.size) ?: return emptyList()
            val w0 = movie.width().coerceAtLeast(1)
            val h0 = movie.height().coerceAtLeast(1)
            val scale = minOf(1f, maxDimension.toFloat() / maxOf(w0, h0).toFloat())
            val targetW = (w0 * scale).roundToInt().coerceAtLeast(64)
            val targetH = (h0 * scale).roundToInt().coerceAtLeast(64)
            val duration = movie.duration().coerceAtLeast(800)
            val frameCount = maxFrames.coerceIn(2, 10)
            val delayMs = (duration / frameCount).coerceIn(80, 600)

            List(frameCount) { idx ->
                val timeMs = (idx * duration) / frameCount
                movie.setTime(timeMs)
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(android.graphics.Color.WHITE)
                canvas.scale(targetW.toFloat() / w0.toFloat(), targetH.toFloat() / h0.toFloat())
                movie.draw(canvas, 0f, 0f)
                bmp to delayMs
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun photosToGifDataUrl(
        context: Context,
        uris: List<Uri>,
        delayMs: Int = 450,
        overlayText: String = "",
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String? {
        if (uris.isEmpty()) return null
        val bitmaps = mutableListOf<Bitmap>()
        return try {
            val targetSize = 216
            uris.take(10).forEachIndexed { idx, uri ->
                val stream = context.contentResolver.openInputStream(uri) ?: return@forEachIndexed
                val raw = stream.use { BitmapFactory.decodeStream(it) } ?: return@forEachIndexed
                val frame = centerCropSquare(raw, targetSize)
                if (raw !== frame) raw.recycle()
                if (overlayText.isNotBlank()) {
                    drawCaptionBadge(frame, overlayText.trim(), idx, uris.size)
                }
                bitmaps.add(frame)
            }
            if (bitmaps.isEmpty()) null
            else encodeFramesToDataUrl(bitmaps, delayMs = delayMs, maxBytes = maxBytes)
        } catch (_: Exception) {
            null
        } finally {
            bitmaps.forEach { it.recycle() }
        }
    }

    fun videoUriToGifDataUrl(
        context: Context,
        uri: Uri,
        frameCount: Int = 8,
        delayMs: Int = 260,
        overlayText: String = "",
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String? {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(500L)
                ?: 3000L
            val clipDurationMs = minOf(durationMs, 8_000L)
            val count = frameCount.coerceIn(4, 10)
            for (i in 0 until count) {
                val timeUs = ((clipDurationMs * i) / count) * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
                val scaled = scaleToMaxDimension(raw, 210)
                if (raw !== scaled) raw.recycle()
                if (overlayText.isNotBlank()) {
                    drawCaptionBadge(scaled, overlayText.trim(), i, count)
                }
                frames.add(scaled)
            }
            if (frames.isEmpty()) null
            else encodeFramesToDataUrl(frames, delayMs = delayMs, maxBytes = maxBytes)
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
            frames.forEach { it.recycle() }
        }
    }

    fun textToGifDataUrl(
        text: String,
        emoji: String,
        effect: GifTextEffect,
        bgColorInt: Int,
        textColorInt: Int,
        delayMs: Int = 200,
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String? {
        val cleanText = text.trim()
        if (cleanText.isEmpty() && emoji.isBlank()) return null
        val size = 216
        val frameCount = when (effect) {
            GifTextEffect.TYPEWRITER -> (cleanText.length.coerceIn(4, 12) + 2).coerceAtMost(12)
            else -> 8
        }
        val frames = MutableList(frameCount) { idx ->
            renderTextGifFrame(
                size = size,
                frameIndex = idx,
                totalFrames = frameCount,
                text = cleanText,
                emoji = emoji,
                effect = effect,
                bgColorInt = bgColorInt,
                textColorInt = textColorInt
            )
        }
        return try {
            encodeFramesToDataUrl(frames, delayMs = delayMs, maxBytes = maxBytes)
        } finally {
            frames.forEach { it.recycle() }
        }
    }

    fun renderTextGifFrame(
        size: Int,
        frameIndex: Int,
        totalFrames: Int,
        text: String,
        emoji: String,
        effect: GifTextEffect,
        bgColorInt: Int,
        textColorInt: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(bgColorInt)

        val phase = (frameIndex.toFloat() / totalFrames.coerceAtLeast(1).toFloat()) * (2f * Math.PI.toFloat())
        val wave = sin(phase)

        // Subtle decorative accent circles
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(size * 0.16f, size * (0.20f + 0.04f * wave), size * 0.18f, accentPaint)
        canvas.drawCircle(size * 0.86f, size * (0.82f - 0.04f * wave), size * 0.22f, accentPaint)

        val visibleText = when (effect) {
            GifTextEffect.TYPEWRITER -> {
                if (text.isEmpty()) ""
                else if (frameIndex >= totalFrames - 2) text
                else {
                    val chars = (((frameIndex + 1).toFloat() / (totalFrames - 2).coerceAtLeast(1).toFloat()) * text.length)
                        .roundToInt()
                        .coerceIn(1, text.length)
                    text.substring(0, chars)
                }
            }
            else -> text
        }

        val scale = when (effect) {
            GifTextEffect.PULSE -> 1f + 0.09f * wave
            else -> 1f
        }
        val offsetY = when (effect) {
            GifTextEffect.BOUNCE -> -abs(wave) * (size * 0.09f)
            else -> 0f
        }

        canvas.save()
        canvas.translate(size / 2f, size / 2f + offsetY)
        canvas.scale(scale, scale)
        canvas.translate(-size / 2f, -size / 2f)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColorInt
            textSize = when {
                text.length <= 10 -> size * 0.15f
                text.length <= 24 -> size * 0.125f
                else -> size * 0.105f
            }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val fullDisplay = buildString {
            if (emoji.isNotBlank()) {
                append(emoji)
                if (visibleText.isNotBlank()) append("\n")
            }
            append(visibleText)
        }

        val textWidth = (size * 0.84f).toInt().coerceAtLeast(32)
        val layout = StaticLayout.Builder
            .obtain(fullDisplay, 0, fullDisplay.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(2f, 1.08f)
            .build()

        canvas.save()
        val top = ((size - layout.height) / 2f).coerceAtLeast(size * 0.08f)
        canvas.translate((size - textWidth) / 2f, top)
        layout.draw(canvas)
        canvas.restore()

        canvas.restore()
        return bmp
    }

    private fun drawCaptionBadge(bitmap: Bitmap, caption: String, frameIdx: Int, total: Int) {
        val canvas = Canvas(bitmap)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(175, 12, 18, 32)
        }
        val txtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = bitmap.height * 0.095f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val barHeight = bitmap.height * 0.20f
        val top = bitmap.height - barHeight - (bitmap.height * 0.05f)
        val rect = Rect(
            (bitmap.width * 0.08f).toInt(),
            top.toInt(),
            (bitmap.width * 0.92f).toInt(),
            (top + barHeight).toInt()
        )
        canvas.drawRoundRect(
            rect.left.toFloat(),
            rect.top.toFloat(),
            rect.right.toFloat(),
            rect.bottom.toFloat(),
            16f,
            16f,
            pillPaint
        )
        val display = if (caption.length > 22) caption.take(21) + "…" else caption
        val baseline = rect.centerY() - ((txtPaint.descent() + txtPaint.ascent()) / 2f)
        canvas.drawText(display, rect.centerX().toFloat(), baseline, txtPaint)
    }

    private fun centerCropSquare(src: Bitmap, targetSize: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, x, y, side, side)
        val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        if (cropped !== scaled) cropped.recycle()
        return scaled
    }

    private fun scaleToMaxDimension(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val scale = minOf(1f, maxDim.toFloat() / maxOf(w, h).toFloat())
        val tw = (w * scale).roundToInt().coerceAtLeast(48)
        val th = (h * scale).roundToInt().coerceAtLeast(48)
        return if (tw == w && th == h) src else Bitmap.createScaledBitmap(src, tw, th, true)
    }

    fun toCoilGifModel(mediaUrl: String): Any {
        if (mediaUrl.startsWith("data:image/gif;base64,", ignoreCase = true)) {
            return try {
                val b64 = mediaUrl.substringAfter("base64,", "")
                Base64.decode(b64, Base64.DEFAULT)
            } catch (_: Exception) {
                mediaUrl
            }
        }
        return mediaUrl
    }
}
