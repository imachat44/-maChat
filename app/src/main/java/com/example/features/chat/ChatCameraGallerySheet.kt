package com.example.features.chat

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.util.MediaUtils
import com.example.ui.theme.PrimaryBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class LocalGalleryItem(
    val id: String,
    val uri: Uri,
    val isVideo: Boolean,
    val durationSec: Long,
    val addedAtMs: Long,
    val displayName: String
)

enum class CameraGalleryFilter(val label: String) {
    ALL("Tümü"),
    PHOTOS("Fotoğraf"),
    VIDEOS("Video")
}

object CameraRecentMediaStore {
    private const val DIR_NAME = "camera_recent_media"
    private const val MAX_ITEMS = 60

    private val videoThumbCache = object : LruCache<String, Bitmap>(24) {}

    private fun recentDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun saveFromFile(context: Context, sourceFile: File, isVideo: Boolean): LocalGalleryItem? {
        return runCatching {
            val ext = if (isVideo) "mp4" else "jpg"
            val prefix = if (isVideo) "vid" else "img"
            val target = File(recentDir(context), "${prefix}_${System.currentTimeMillis()}.$ext")
            sourceFile.copyTo(target, overwrite = true)
            pruneOldFiles(context)
            val dur = if (isVideo) MediaUtils.extractVideoDurationSec(context, Uri.fromFile(target)) else 0L
            LocalGalleryItem(
                id = target.absolutePath,
                uri = Uri.fromFile(target),
                isVideo = isVideo,
                durationSec = dur,
                addedAtMs = target.lastModified(),
                displayName = if (isVideo) "Kamera Videosu" else "Kamera Fotoğrafı"
            )
        }.getOrNull()
    }

    fun saveFromUri(context: Context, uri: Uri, isVideoHint: Boolean? = null): LocalGalleryItem? {
        return runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
            val isVideo = isVideoHint ?: (mime.startsWith("video/") ||
                uri.toString().endsWith(".mp4", ignoreCase = true) ||
                uri.toString().endsWith(".mov", ignoreCase = true) ||
                uri.toString().endsWith(".webm", ignoreCase = true))
            val ext = if (isVideo) "mp4" else "jpg"
            val prefix = if (isVideo) "vid" else "img"
            val target = File(recentDir(context), "${prefix}_${System.currentTimeMillis()}_${(Math.random() * 9999).toInt()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (!target.exists() || target.length() == 0L) {
                target.delete()
                return null
            }
            pruneOldFiles(context)
            val dur = if (isVideo) MediaUtils.extractVideoDurationSec(context, Uri.fromFile(target)) else 0L
            LocalGalleryItem(
                id = target.absolutePath,
                uri = Uri.fromFile(target),
                isVideo = isVideo,
                durationSec = dur,
                addedAtMs = target.lastModified(),
                displayName = if (isVideo) "Video" else "Fotoğraf"
            )
        }.getOrNull()
    }

    fun loadAccessibleMedia(context: Context): List<LocalGalleryItem> {
        val items = mutableListOf<LocalGalleryItem>()
        val seenKeys = mutableSetOf<String>()

        // 1) App-private recent media (captured in-app or previously picked via Photo Picker)
        val dir = recentDir(context)
        dir.listFiles()?.filter { it.isFile && it.length() > 0L }?.forEach { file ->
            val lower = file.name.lowercase(Locale.ROOT)
            val isVideo = lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".webm")
            val dur = if (isVideo) MediaUtils.extractVideoDurationSec(context, Uri.fromFile(file)) else 0L
            if (seenKeys.add(file.absolutePath)) {
                items.add(
                    LocalGalleryItem(
                        id = file.absolutePath,
                        uri = Uri.fromFile(file),
                        isVideo = isVideo,
                        durationSec = dur,
                        addedAtMs = file.lastModified(),
                        displayName = if (isVideo) "Video" else "Fotoğraf"
                    )
                )
            }
        }

        // 2) MediaStore items owned by this app (API 29+, zero broad storage permission required)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            queryOwnedMediaStore(
                context = context,
                collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                isVideo = false,
                out = items,
                seenKeys = seenKeys
            )
            queryOwnedMediaStore(
                context = context,
                collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                isVideo = true,
                out = items,
                seenKeys = seenKeys
            )
        }

        return items.sortedByDescending { it.addedAtMs }
    }

    private fun queryOwnedMediaStore(
        context: Context,
        collection: Uri,
        isVideo: Boolean,
        out: MutableList<LocalGalleryItem>,
        seenKeys: MutableSet<String>
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATE_ADDED)
            if (isVideo) add(MediaStore.Video.VideoColumns.DURATION)
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?",
                arrayOf(context.packageName),
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val durCol = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1
                var count = 0
                while (cursor.moveToNext() && count < 40) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val key = contentUri.toString()
                    if (!seenKeys.add(key)) continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val dateMs = if (dateCol >= 0) cursor.getLong(dateCol) * 1000L else 0L
                    val durSec = if (durCol >= 0) (cursor.getLong(durCol) / 1000L).coerceAtLeast(0L) else 0L
                    out.add(
                        LocalGalleryItem(
                            id = key,
                            uri = contentUri,
                            isVideo = isVideo,
                            durationSec = durSec,
                            addedAtMs = dateMs,
                            displayName = name.ifBlank { if (isVideo) "Video" else "Fotoğraf" }
                        )
                    )
                    count++
                }
            }
        }
    }

    fun getVideoThumbnail(context: Context, uri: Uri): Bitmap? {
        val key = uri.toString()
        videoThumbCache.get(key)?.let { return it }
        val bmp = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(250_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull() ?: return null

        val maxDim = 256
        val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height)
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * ratio).toInt().coerceAtLeast(1),
                (bmp.height * ratio).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== bmp) bmp.recycle() }
        } else {
            bmp
        }
        videoThumbCache.put(key, scaled)
        return scaled
    }

    private fun pruneOldFiles(context: Context) {
        val files = recentDir(context).listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > MAX_ITEMS) {
            files.drop(MAX_ITEMS).forEach { runCatching { it.delete() } }
        }
    }
}

@Composable
fun GalleryThumbnailTile(
    item: LocalGalleryItem,
    selectionOrder: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoThumb by remember(item.id, item.isVideo) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.id, item.isVideo) {
        if (item.isVideo) {
            videoThumb = withContext(Dispatchers.IO) {
                CameraRecentMediaStore.getVideoThumbnail(context, item.uri)
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1F242D))
            .then(
                if (selectionOrder != null) {
                    Modifier.border(2.5.dp, PrimaryBlue, RoundedCornerShape(10.dp))
                } else {
                    Modifier.border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                }
            )
            .clickable(onClick = onClick)
            .testTag("camera_gallery_item_${item.id.hashCode()}")
    ) {
        if (item.isVideo) {
            val bmp = videoThumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF28303D)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            // Duration badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = formatCameraDuration(item.durationSec),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.uri)
                    .size(256)
                    .crossfade(true)
                    .build(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (selectionOrder != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PrimaryBlue.copy(alpha = 0.22f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(PrimaryBlue)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = selectionOrder.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun CameraCollapsedGalleryStrip(
    items: List<LocalGalleryItem>,
    selectedIds: List<String>,
    onToggleSelect: (LocalGalleryItem) -> Unit,
    onOpenDevicePicker: () -> Unit,
    onExpand: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragStopped: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState(onDragDelta),
                onDragStopped = { onDragStopped() }
            )
    ) {
        // Drag handle pill + expand hint
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onExpand)
                .padding(top = 6.dp, bottom = 6.dp)
                .testTag("camera_gallery_drag_handle"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.72f))
                )
                Spacer(modifier = Modifier.height(2.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Galeriyi aç",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Compact horizontal thumbnail strip (no large preview)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            item(key = "open_device_gallery_tile") {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenDevicePicker)
                        .testTag("camera_open_device_gallery_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Cihaz Galerisi",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Galeri",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            items(items.take(20), key = { it.id }) { media ->
                val idx = selectedIds.indexOf(media.id).takeIf { it >= 0 }?.plus(1)
                GalleryThumbnailTile(
                    item = media,
                    selectionOrder = idx,
                    onClick = { onToggleSelect(media) },
                    modifier = Modifier.size(62.dp)
                )
            }
        }
    }
}

@Composable
fun CameraExpandedGalleryPanel(
    items: List<LocalGalleryItem>,
    selectedIds: List<String>,
    filter: CameraGalleryFilter,
    caption: String,
    isSending: Boolean,
    onFilterChange: (CameraGalleryFilter) -> Unit,
    onCaptionChange: (String) -> Unit,
    onToggleSelect: (LocalGalleryItem) -> Unit,
    onClearSelection: () -> Unit,
    onOpenDevicePicker: () -> Unit,
    onCollapse: () -> Unit,
    onSendSelected: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragStopped: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredItems = remember(items, filter) {
        when (filter) {
            CameraGalleryFilter.ALL -> items
            CameraGalleryFilter.PHOTOS -> items.filter { !it.isVideo }
            CameraGalleryFilter.VIDEOS -> items.filter { it.isVideo }
        }
    }

    Surface(
        color = Color(0xFF0E1218),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Draggable header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState(onDragDelta),
                        onDragStopped = { onDragStopped() }
                    )
                    .padding(top = 10.dp, bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.35f))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier.testTag("camera_gallery_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Kameraya dön",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedIds.isNotEmpty()) "${selectedIds.size} öğe seçildi" else "Galeri",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filteredItems.size} fotoğraf ve video",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (selectedIds.isNotEmpty()) {
                        IconButton(onClick = onClearSelection) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Seçimi temizle",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenDevicePicker,
                        shape = RoundedCornerShape(20.dp),
                        color = PrimaryBlue.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("camera_sheet_device_gallery_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = Color(0xFF8AB4FF),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tüm Galeri",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Filter tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraGalleryFilter.entries.forEach { tab ->
                    val selected = filter == tab
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(tab) },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = when (tab) {
                            CameraGalleryFilter.PHOTOS -> {
                                {
                                    Icon(
                                        Icons.Rounded.Image,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            CameraGalleryFilter.VIDEOS -> {
                                {
                                    Icon(
                                        Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            CameraGalleryFilter.ALL -> null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.White.copy(alpha = 0.08f),
                            labelColor = Color.White.copy(alpha = 0.85f),
                            iconColor = Color.White.copy(alpha = 0.85f),
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        border = null,
                        modifier = Modifier.testTag("camera_gallery_filter_${tab.name.lowercase(Locale.ROOT)}")
                    )
                }
            }

            // Grid or empty state
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (filteredItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Henüz kayıtlı medya yok",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Kamerayla çektiğiniz veya galeriden seçtiğiniz fotoğraf ve videolar burada görünür.",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onOpenDevicePicker,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("camera_empty_pick_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Galeriden Seç", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredItems, key = { it.id }) { media ->
                            val idx = selectedIds.indexOf(media.id).takeIf { it >= 0 }?.plus(1)
                            GalleryThumbnailTile(
                                item = media,
                                selectionOrder = idx,
                                onClick = { onToggleSelect(media) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            )
                        }
                    }
                }
            }

            // Selection send bar
            AnimatedVisibility(
                visible = selectedIds.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    color = Color(0xFF171D26),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (caption.isEmpty()) {
                                    Text(
                                        text = "Açıklama ekle...",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                BasicTextField(
                                    value = caption,
                                    onValueChange = onCaptionChange,
                                    maxLines = 3,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                    cursorBrush = SolidColor(PrimaryBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("camera_gallery_caption_input")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = onSendSelected,
                            enabled = !isSending,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("camera_gallery_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Gönder",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSending) "..." else "Gönder (${selectedIds.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatCameraDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.getDefault(), "%d:%02d", mins, secs)
}
