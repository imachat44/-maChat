package com.example.core.util

import android.content.ContentValues
import androidx.core.content.FileProvider
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import com.google.firebase.Timestamp
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GalleryMediaSpec(
    val displayName: String,
    val mimeType: String,
    val extension: String
)

object MediaUtils {

    private val galleryHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun compressImageUriToDataUrl(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        quality: Int = 72,
        maxBytes: Int = 210_000
    ): String? {
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        var working: Bitmap? = null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                val targetWindow = maxDimension * 2
                while ((boundsOpts.outWidth / sampleSize) > targetWindow ||
                    (boundsOpts.outHeight / sampleSize) > targetWindow
                ) {
                    sampleSize *= 2
                }
            }

            decoded = decodeSampledBitmap(context, uri, sampleSize)
                ?: return null

            val exifRotation = readExifRotationDegrees(context, uri)
            oriented = if (exifRotation != 0f) {
                val matrix = Matrix().apply { postRotate(exifRotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            } else {
                decoded
            }
            if (oriented !== decoded) {
                decoded.recycle()
                decoded = null
            }

            val w = oriented.width.coerceAtLeast(1)
            val h = oriented.height.coerceAtLeast(1)
            val scale = minOf(1f, maxDimension.toFloat() / maxOf(w, h).toFloat())
            working = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    oriented,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                oriented
            }
            if (working !== oriented) {
                oriented.recycle()
                oriented = null
            }

            val outputStream = ByteArrayOutputStream()
            var q = quality
            working.compress(Bitmap.CompressFormat.JPEG, q, outputStream)
            while (outputStream.size() > maxBytes && q > 25) {
                outputStream.reset()
                q -= 10
                working.compress(Bitmap.CompressFormat.JPEG, q, outputStream)
            }

            var downscaleAttempts = 0
            while (outputStream.size() > maxBytes && downscaleAttempts < 8) {
                val cur = working ?: break
                val nextW = (cur.width * 0.78f).toInt().coerceAtLeast(64)
                val nextH = (cur.height * 0.78f).toInt().coerceAtLeast(64)
                if (nextW == cur.width && nextH == cur.height) break
                val smaller = Bitmap.createScaledBitmap(cur, nextW, nextH, true)
                if (smaller !== cur) {
                    cur.recycle()
                }
                working = smaller
                outputStream.reset()
                smaller.compress(Bitmap.CompressFormat.JPEG, q.coerceAtLeast(30), outputStream)
                downscaleAttempts++
            }

            val bytes = outputStream.toByteArray()
            if (bytes.isEmpty()) return null
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Throwable) {
            null
        } finally {
            try {
                working?.recycle()
            } catch (_: Throwable) {
            }
            try {
                oriented?.recycle()
            } catch (_: Throwable) {
            }
            try {
                decoded?.recycle()
            } catch (_: Throwable) {
            }
        }
    }

    fun decodeOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1440
    ): Bitmap? {
        var decoded: Bitmap? = null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                val targetWindow = maxDimension * 2
                while ((boundsOpts.outWidth / sampleSize) > targetWindow ||
                    (boundsOpts.outHeight / sampleSize) > targetWindow
                ) {
                    sampleSize *= 2
                }
            }
            decoded = decodeSampledBitmap(context, uri, sampleSize) ?: return null
            val exifRotation = readExifRotationDegrees(context, uri)
            val oriented = if (exifRotation != 0f) {
                val matrix = Matrix().apply { postRotate(exifRotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            } else {
                decoded
            }
            if (oriented !== decoded) {
                decoded.recycle()
                decoded = null
            }
            val w = oriented.width.coerceAtLeast(1)
            val h = oriented.height.coerceAtLeast(1)
            val scale = minOf(1f, maxDimension.toFloat() / maxOf(w, h).toFloat())
            if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(
                    oriented,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== oriented) {
                    oriented.recycle()
                }
                scaled
            } else {
                oriented
            }
        } catch (_: Throwable) {
            try {
                decoded?.recycle()
            } catch (_: Throwable) {
            }
            null
        }
    }

    fun compressBitmapToDataUrl(
        source: Bitmap,
        maxDimension: Int = 960,
        quality: Int = 78,
        maxBytes: Int = 210_000
    ): String? {
        var working: Bitmap? = null
        return try {
            if (source.isRecycled) return null
            val w = source.width.coerceAtLeast(1)
            val h = source.height.coerceAtLeast(1)
            val scale = minOf(1f, maxDimension.toFloat() / maxOf(w, h).toFloat())
            working = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    source,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
            val outputStream = ByteArrayOutputStream()
            var q = quality
            working?.compress(Bitmap.CompressFormat.JPEG, q, outputStream)
            while (outputStream.size() > maxBytes && q > 25) {
                outputStream.reset()
                q -= 10
                working?.compress(Bitmap.CompressFormat.JPEG, q, outputStream)
            }
            var downscaleAttempts = 0
            while (outputStream.size() > maxBytes && downscaleAttempts < 3) {
                val cur = working ?: break
                val nextW = (cur.width * 0.78f).toInt().coerceAtLeast(64)
                val nextH = (cur.height * 0.78f).toInt().coerceAtLeast(64)
                val smaller = Bitmap.createScaledBitmap(cur, nextW, nextH, true)
                if (smaller !== cur) cur.recycle()
                working = smaller
                outputStream.reset()
                smaller.compress(Bitmap.CompressFormat.JPEG, q.coerceAtLeast(35), outputStream)
                downscaleAttempts++
            }
            val bytes = outputStream.toByteArray()
            if (bytes.isEmpty()) return null
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Throwable) {
            null
        } finally {
            try {
                if (working !== source) working?.recycle()
            } catch (_: Throwable) {
            }
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, initialSampleSize: Int): Bitmap? {
        var sample = initialSampleSize.coerceAtLeast(1)
        val configs = listOf(Bitmap.Config.ARGB_8888, Bitmap.Config.RGB_565)
        for (config in configs) {
            repeat(3) {
                try {
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = config
                    }
                    val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                    if (bmp != null) return bmp
                } catch (_: OutOfMemoryError) {
                    sample *= 2
                } catch (_: Throwable) {
                    return null
                }
            }
        }
        return null
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Throwable) {
            0f
        }
    }

    fun copyMediaToAppCache(context: Context, uri: Uri, prefix: String): Pair<String, String>? {
        return try {
            val name = queryFileName(context, uri) ?: "${prefix}_${System.currentTimeMillis()}"
            val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(context.filesDir, "media_${System.currentTimeMillis()}_$safeName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            destFile.toURI().toString() to name
        } catch (_: Throwable) {
            null
        }
    }

    fun queryFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private val videoFrameCache = LruCache<String, Bitmap>(24)

    fun encodeVideoFileToDataUrlIfSmall(file: File, maxBytes: Int = 240_000): String? {
        return try {
            if (!file.exists() || file.length() <= 0L || file.length() > maxBytes) return null
            val bytes = file.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:video/mp4;base64,$b64"
        } catch (_: Throwable) {
            null
        }
    }

    fun extractVideoDurationSec(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            if (ms > 0L) ((ms + 500L) / 1000L).coerceAtLeast(1L) else 0L
        } catch (_: Throwable) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun resolvePlayableVideoUri(context: Context, mediaUrl: String): Uri? {
        if (mediaUrl.isBlank()) return null
        return try {
            when {
                mediaUrl.startsWith("data:video") -> {
                    val b64 = mediaUrl.substringAfter("base64,", "")
                    if (b64.isBlank()) return null
                    val cacheFile = File(context.cacheDir, "chat_vid_${mediaUrl.hashCode()}.mp4")
                    if (!cacheFile.exists() || cacheFile.length() == 0L) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        cacheFile.writeBytes(bytes)
                    }
                    Uri.fromFile(cacheFile)
                }
                mediaUrl.startsWith("/") -> Uri.fromFile(File(mediaUrl))
                else -> Uri.parse(mediaUrl)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun loadVideoFrameBitmap(context: Context, mediaUrl: String): Bitmap? {
        if (mediaUrl.isBlank()) return null
        videoFrameCache.get(mediaUrl)?.takeIf { !it.isRecycled }?.let { return it }

        val retriever = MediaMetadataRetriever()
        return try {
            when {
                mediaUrl.startsWith("data:video") -> {
                    val playable = resolvePlayableVideoUri(context, mediaUrl) ?: return null
                    val path = playable.path ?: return null
                    retriever.setDataSource(path)
                }
                mediaUrl.startsWith("file://") -> {
                    val path = Uri.parse(mediaUrl).path ?: return null
                    if (!File(path).exists()) return null
                    retriever.setDataSource(path)
                }
                mediaUrl.startsWith("/") -> {
                    if (!File(mediaUrl).exists()) return null
                    retriever.setDataSource(mediaUrl)
                }
                mediaUrl.startsWith("content://") -> {
                    retriever.setDataSource(context, Uri.parse(mediaUrl))
                }
                mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://") -> {
                    retriever.setDataSource(mediaUrl, emptyMap())
                }
                else -> return null
            }

            val raw = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
                ?: return null

            val maxDim = 640f
            val w = raw.width.coerceAtLeast(1)
            val h = raw.height.coerceAtLeast(1)
            val scale = minOf(1f, maxDim / maxOf(w, h).toFloat())
            val finalBmp = if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
            videoFrameCache.put(mediaUrl, finalBmp)
            finalBmp
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun encodeAudioFileToDataUrl(file: File): String? {
        return try {
            val bytes = file.readBytes()
            if (bytes.size > 240_000) return null
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:audio/mp4;base64,$b64"
        } catch (_: Exception) {
            null
        }
    }

    fun parseDataUrlHeaderAndPayload(mediaUrl: String): Pair<String?, String>? {
        val trimmed = mediaUrl.trim()
        if (!trimmed.startsWith("data:", ignoreCase = true)) return null
        val commaIndex = trimmed.indexOf(',')
        if (commaIndex <= 5 || commaIndex >= trimmed.length - 1) return null
        val header = trimmed.substring(5, commaIndex)
        val mime = header.substringBefore(';').trim().lowercase(Locale.ROOT).takeIf { it.contains('/') }
        val payload = trimmed.substring(commaIndex + 1).trim()
        return if (payload.isEmpty()) null else mime to payload
    }

    fun resolveGalleryMediaSpec(
        mediaUrl: String,
        isVideo: Boolean,
        suggestedName: String = "",
        headerContentType: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): GalleryMediaSpec {
        val dataMime = parseDataUrlHeaderAndPayload(mediaUrl)?.first
        val cleanContentType = headerContentType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.startsWith("image/") || it.startsWith("video/") }

        val urlExtension = mediaUrl
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('/', "")
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
            .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }

        val nameExtension = suggestedName
            .trim()
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
            .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }

        val mimeFromExt = when (nameExtension ?: urlExtension) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            else -> null
        }

        val mimeType = when {
            dataMime != null -> dataMime
            cleanContentType != null -> cleanContentType
            mimeFromExt != null -> mimeFromExt
            isVideo -> "video/mp4"
            else -> "image/jpeg"
        }

        val extension = when (mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/jpeg", "image/jpg" -> "jpg"
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "video/x-matroska" -> "mkv"
            "video/mp4" -> "mp4"
            else -> if (isVideo) "mp4" else "jpg"
        }

        val baseRaw = suggestedName
            .trim()
            .substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('_')
        val prefix = if (isVideo) "ImaChat_Video" else "ImaChat_Foto"
        val baseName = if (baseRaw.isNotBlank()) baseRaw.take(48) else "${prefix}_$nowMillis"
        return GalleryMediaSpec(
            displayName = "$baseName.$extension",
            mimeType = mimeType,
            extension = extension
        )
    }

    fun saveChatMediaToGallery(
        context: Context,
        mediaUrl: String,
        isVideo: Boolean,
        suggestedName: String = ""
    ): Result<String> {
        val trimmed = mediaUrl.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("İndirilecek medya bulunamadı."))
        }
        return try {
            var httpResponse: okhttp3.Response? = null
            var headerContentType: String? = null
            val inputStream: InputStream = when {
                trimmed.startsWith("data:", ignoreCase = true) -> {
                    val (_, payload) = parseDataUrlHeaderAndPayload(trimmed)
                        ?: return Result.failure(IllegalArgumentException("Medya verisi geçersiz."))
                    val bytes = Base64.decode(payload, Base64.DEFAULT)
                    if (bytes.isEmpty()) {
                        return Result.failure(IllegalStateException("Medya verisi boş."))
                    }
                    ByteArrayInputStream(bytes)
                }
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> {
                    val request = Request.Builder().url(trimmed).build()
                    val response = galleryHttpClient.newCall(request).execute()
                    if (!response.isSuccessful) {
                        response.close()
                        return Result.failure(IllegalStateException("Medya indirilemedi (${response.code})."))
                    }
                    val body = response.body
                    if (body == null) {
                        response.close()
                        return Result.failure(IllegalStateException("Medya içeriği boş."))
                    }
                    headerContentType = response.header("Content-Type")
                    httpResponse = response
                    body.byteStream()
                }
                trimmed.startsWith("file://", ignoreCase = true) -> {
                    val path = Uri.parse(trimmed).path
                        ?: return Result.failure(IllegalArgumentException("Dosya yolu okunamadı."))
                    val file = File(path)
                    if (!file.exists()) {
                        return Result.failure(IllegalStateException("Medya dosyası cihazda bulunamadı."))
                    }
                    FileInputStream(file)
                }
                trimmed.startsWith("/") -> {
                    val file = File(trimmed)
                    if (!file.exists()) {
                        return Result.failure(IllegalStateException("Medya dosyası cihazda bulunamadı."))
                    }
                    FileInputStream(file)
                }
                trimmed.startsWith("content://", ignoreCase = true) -> {
                    val uri = Uri.parse(trimmed)
                    headerContentType = context.contentResolver.getType(uri)
                    context.contentResolver.openInputStream(uri)
                        ?: return Result.failure(IllegalStateException("Medya içeriği açılamadı."))
                }
                else -> {
                    return Result.failure(IllegalArgumentException("Desteklenmeyen medya adresi."))
                }
            }

            val spec = resolveGalleryMediaSpec(
                mediaUrl = trimmed,
                isVideo = isVideo,
                suggestedName = suggestedName,
                headerContentType = headerContentType
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val collection = if (isVideo) {
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    }
                    val relativeDir = if (isVideo) {
                        "${Environment.DIRECTORY_MOVIES}/İmaChat"
                    } else {
                        "${Environment.DIRECTORY_PICTURES}/İmaChat"
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, spec.displayName)
                        put(MediaStore.MediaColumns.MIME_TYPE, spec.mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val itemUri = resolver.insert(collection, values)
                        ?: return Result.failure(IllegalStateException("Galeri kaydı oluşturulamadı."))
                    try {
                        val copiedBytes = inputStream.use { input ->
                            resolver.openOutputStream(itemUri)?.use { output ->
                                input.copyTo(output)
                            } ?: throw IllegalStateException("Galeriye yazılamadı.")
                        }
                        if (copiedBytes <= 0L) {
                            throw IllegalStateException("Boş medya dosyası kaydedilemedi.")
                        }
                        val doneValues = ContentValues().apply {
                            put(MediaStore.MediaColumns.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, doneValues, null, null)
                        Result.success(spec.displayName)
                    } catch (e: Throwable) {
                        runCatching { resolver.delete(itemUri, null, null) }
                        throw e
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val rootDir = Environment.getExternalStoragePublicDirectory(
                        if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                    )
                    val targetDir = File(rootDir, "İmaChat").apply { mkdirs() }
                    val targetFile = File(targetDir, spec.displayName)
                    val copiedBytes = inputStream.use { input ->
                        targetFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (copiedBytes <= 0L) {
                        targetFile.delete()
                        return Result.failure(IllegalStateException("Boş medya dosyası kaydedilemedi."))
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(targetFile.absolutePath),
                        arrayOf(spec.mimeType),
                        null
                    )
                    Result.success(spec.displayName)
                }
            } finally {
                runCatching { httpResponse?.close() }
            }
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun encodeFileToDataUrl(file: File, mimeType: String = "application/octet-stream"): String? {
        return try {
            if (!file.exists() || file.length() <= 0L) return null
            if (file.length() > 220_000L) return null
            val bytes = file.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val safeMime = mimeType.ifBlank { "application/octet-stream" }
            "data:$safeMime;base64,$b64"
        } catch (_: Throwable) {
            null
        }
    }

    fun guessMimeFromName(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".txt") -> "text/plain"
            lower.endsWith(".csv") -> "text/csv"
            lower.endsWith(".json") -> "application/json"
            lower.endsWith(".zip") -> "application/zip"
            lower.endsWith(".doc") -> "application/msword"
            lower.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            lower.endsWith(".xls") -> "application/vnd.ms-excel"
            lower.endsWith(".xlsx") -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            lower.endsWith(".ppt") -> "application/vnd.ms-powerpoint"
            lower.endsWith(".pptx") -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            lower.endsWith(".apk") -> "application/vnd.android.package-archive"
            lower.endsWith(".mp3") -> "audio/mpeg"
            lower.endsWith(".m4a") -> "audio/mp4"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".mp4") -> "video/mp4"
            else -> "application/octet-stream"
        }
    }

    fun downloadAndOpenChatFile(
        context: Context,
        mediaUrl: String,
        suggestedName: String = "dosya"
    ): Result<Unit> {
        val trimmed = mediaUrl.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Dosya adresi boş."))
        }
        return try {
            val displayName = suggestedName.ifBlank { "dosya" }.replace(Regex("[^a-zA-Z0-9._\\-\\u00C0-\\u024F ]"), "_")
            val cacheDir = File(context.cacheDir, "shared_files").apply { mkdirs() }
            val hasExt = displayName.contains('.')
            val safeName = if (hasExt) displayName else {
                val ext = when {
                    trimmed.startsWith("data:", ignoreCase = true) -> {
                        val mime = parseDataUrlHeaderAndPayload(trimmed)?.first.orEmpty()
                        when {
                            mime.contains("pdf") -> ".pdf"
                            mime.startsWith("text/") -> ".txt"
                            mime.contains("zip") -> ".zip"
                            mime.startsWith("image/") -> ".jpg"
                            mime.startsWith("audio/") -> ".m4a"
                            mime.startsWith("video/") -> ".mp4"
                            else -> ".bin"
                        }
                    }
                    else -> ".bin"
                }
                displayName + ext
            }
            val outFile = File(cacheDir, "${System.currentTimeMillis()}_$safeName")

            when {
                trimmed.startsWith("data:", ignoreCase = true) -> {
                    val parsed = parseDataUrlHeaderAndPayload(trimmed)
                        ?: return Result.failure(IllegalArgumentException("Dosya verisi geçersiz."))
                    val bytes = Base64.decode(parsed.second, Base64.DEFAULT)
                    if (bytes.isEmpty()) return Result.failure(IllegalStateException("Dosya içeriği boş."))
                    outFile.writeBytes(bytes)
                }
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> {
                    val request = Request.Builder().url(trimmed).build()
                    galleryHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            return Result.failure(IllegalStateException("Dosya indirilemedi (${response.code})."))
                        }
                        val body = response.body
                            ?: return Result.failure(IllegalStateException("Dosya içeriği boş."))
                        outFile.outputStream().use { output ->
                            body.byteStream().use { input -> input.copyTo(output) }
                        }
                    }
                    if (!outFile.exists() || outFile.length() <= 0L) {
                        return Result.failure(IllegalStateException("Dosya indirilemedi."))
                    }
                }
                trimmed.startsWith("file://", ignoreCase = true) || trimmed.startsWith("/") -> {
                    val path = if (trimmed.startsWith("file://")) Uri.parse(trimmed).path else trimmed
                    if (path.isNullOrBlank()) {
                        return Result.failure(IllegalArgumentException("Dosya yolu okunamadı."))
                    }
                    val src = File(path)
                    if (!src.exists() || src.length() <= 0L) {
                        return Result.failure(IllegalStateException("Dosya bu cihazda bulunamadı."))
                    }
                    src.copyTo(outFile, overwrite = true)
                }
                else -> return Result.failure(IllegalArgumentException("Desteklenmeyen dosya adresi."))
            }

            val mime = guessMimeFromName(outFile.name)
            val authority = context.packageName + ".fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, outFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                val resInfoList = context.packageManager.queryIntentActivities(intent, 0)
                for (resolveInfo in resInfoList) {
                    val packageName = resolveInfo.activityInfo?.packageName ?: continue
                    context.grantUriPermission(packageName, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } catch (_: Throwable) {
            }
            try {
                context.startActivity(Intent.createChooser(intent, "Dosyayı aç"))
            } catch (_: Throwable) {
                context.startActivity(intent)
            }
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

}

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64000)
            mr.setAudioSamplingRate(22050)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            startedAtMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            stopAndRelease()
            false
        }
    }

    fun stopRecording(): Pair<File, Long>? {
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(1L)
            val file = outputFile ?: return null
            if (!file.exists()) return null
            file to durationSec
        } catch (_: Exception) {
            stopAndRelease()
            null
        }
    }

    fun stopAndRelease() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }
}

class VoicePlayerHelper(private val context: Context) {
    private var player: MediaPlayer? = null
    private var currentKey: String? = null

    fun togglePlay(
        key: String,
        mediaUrl: String,
        onCompletion: () -> Unit,
        onError: () -> Unit
    ): Boolean {
        if (currentKey == key && player?.isPlaying == true) {
            stop()
            return false
        }
        stop()
        return try {
            val playablePath = if (mediaUrl.startsWith("data:audio")) {
                val b64 = mediaUrl.substringAfter("base64,", "")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val temp = File(context.cacheDir, "play_${key.hashCode()}.m4a")
                temp.writeBytes(bytes)
                temp.absolutePath
            } else if (mediaUrl.startsWith("file:")) {
                Uri.parse(mediaUrl).path ?: mediaUrl
            } else {
                mediaUrl
            }
            val mp = MediaPlayer().apply {
                setDataSource(playablePath)
                setOnCompletionListener {
                    stop()
                    onCompletion()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError()
                    true
                }
                prepare()
                start()
            }
            player = mp
            currentKey = key
            true
        } catch (_: Exception) {
            stop()
            onError()
            false
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        currentKey = null
    }
}

object DateFormatUtils {
    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val timeFmt = SimpleDateFormat("HH:mm", trLocale)
    private val dayFmt = SimpleDateFormat("d MMM", trLocale)
    private val fullDateFmt = SimpleDateFormat("d MMMM yyyy", trLocale)

    fun formatMessageTime(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return ""
        return timeFmt.format(date)
    }

    fun formatChatListTime(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return ""
        val cal = Calendar.getInstance()
        val msgCal = Calendar.getInstance().apply { time = date }
        return when {
            cal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR) -> timeFmt.format(date)
            cal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) - msgCal.get(Calendar.DAY_OF_YEAR) == 1 -> "Dün"
            else -> dayFmt.format(date)
        }
    }

    fun formatDateSeparator(ts: Timestamp?): String {
        val date = ts?.toDate() ?: Date()
        val cal = Calendar.getInstance()
        val msgCal = Calendar.getInstance().apply { time = date }
        return when {
            cal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR) -> "Bugün"
            cal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) - msgCal.get(Calendar.DAY_OF_YEAR) == 1 -> "Dün"
            else -> fullDateFmt.format(date)
        }
    }

    fun formatLastSeen(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return "yakın zamanda görüldü"
        return "son görülme ${formatChatListTime(ts)} ${timeFmt.format(date)}"
    }

    fun formatDuration(sec: Long): String {
        val mins = sec / 60
        val rem = sec % 60
        return String.format(Locale.US, "%d:%02d", mins, rem)
    }

    fun formatFullDateTime(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return "Henüz kaydedilmedi"
        return "${formatChatListTime(ts).let { if (it == timeFmt.format(date)) "Bugün" else it }}, ${timeFmt.format(date)}"
    }
}
