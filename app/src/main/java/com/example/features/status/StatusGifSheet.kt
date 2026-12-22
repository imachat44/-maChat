package com.example.features.status

import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.util.GifStudioUtils
import com.example.core.util.GifTextEffect
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ModalSheetImeBackHandler
import com.example.ui.components.nonDismissingModalSheetProperties
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class StatusGifPickerMode {
    BACKGROUND,
    STICKER
}

data class StatusGifPreset(
    val id: String,
    val label: String,
    val emoji: String,
    val text: String,
    val bgHex: Long,
    val effect: GifTextEffect
)

val STATUS_GIF_PRESETS = listOf(
    StatusGifPreset("kalp", "Kalp", "❤️", "Sevgi", 0xFFE11D48, GifTextEffect.PULSE),
    StatusGifPreset("konfeti", "Kutlama", "🎉", "Kutlama!", 0xFF7C3AED, GifTextEffect.BOUNCE),
    StatusGifPreset("alev", "Ateş", "🔥", "Süper!", 0xFFEA580C, GifTextEffect.PULSE),
    StatusGifPreset("kahkaha", "Gülüş", "😂", "Haha!", 0xFFD97706, GifTextEffect.BOUNCE),
    StatusGifPreset("parilti", "Işıltı", "✨", "Parla!", 0xFF0EA5E9, GifTextEffect.PULSE),
    StatusGifPreset("alkis", "Alkış", "👏", "Bravo!", 0xFF0D9488, GifTextEffect.BOUNCE),
    StatusGifPreset("parti", "Parti", "🥳", "Parti!", 0xFFDB2777, GifTextEffect.PULSE),
    StatusGifPreset("havali", "Havalı", "😎", "Harika", 0xFF1E293B, GifTextEffect.TYPEWRITER),
    StatusGifPreset("kahve", "Kahve", "☕", "Mola", 0xFF78350F, GifTextEffect.PULSE),
    StatusGifPreset("iyigeceler", "İyi Geceler", "🌙", "İyi Geceler", 0xFF1E1B4B, GifTextEffect.TYPEWRITER),
    StatusGifPreset("gunaydin", "Günaydın", "☀️", "Günaydın", 0xFF0284C7, GifTextEffect.BOUNCE),
    StatusGifPreset("roket", "Roket", "🚀", "Haydi!", 0xFF2563EB, GifTextEffect.BOUNCE)
)

object StatusGifCache {
    private val presetCache = ConcurrentHashMap<String, String>()

    fun resolvePresetDataUrl(presetId: String, maxBytes: Int = 22_000): String? {
        val key = "${presetId}_$maxBytes"
        presetCache[key]?.let { return it }
        val preset = STATUS_GIF_PRESETS.firstOrNull { it.id == presetId } ?: return null
        val generated = GifStudioUtils.textToGifDataUrl(
            text = preset.text,
            emoji = preset.emoji,
            effect = preset.effect,
            bgColorInt = preset.bgHex.toInt(),
            textColorInt = AndroidColor.WHITE,
            delayMs = 210,
            maxBytes = maxBytes
        ) ?: return null
        presetCache[key] = generated
        return generated
    }

    fun isAnimatedGifDataUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("data:image/gif", ignoreCase = true) ||
            url.startsWith("preset:", ignoreCase = true)
    }
}

@Composable
fun StatusGifOverlayImage(
    gifValue: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val cleanValue = gifValue.trim()
    val isPreset = cleanValue.startsWith("preset:")
    val presetId = if (isPreset) cleanValue.removePrefix("preset:") else ""
    val presetMeta = remember(presetId) {
        STATUS_GIF_PRESETS.firstOrNull { it.id == presetId }
    }

    var resolvedDataUrl by remember(cleanValue) {
        mutableStateOf(if (isPreset) null else cleanValue)
    }

    LaunchedEffect(cleanValue) {
        if (isPreset) {
            resolvedDataUrl = withContext(Dispatchers.Default) {
                StatusGifCache.resolvePresetDataUrl(presetId, maxBytes = 22_000)
            }
        }
    }

    val model = remember(resolvedDataUrl) {
        resolvedDataUrl?.let { GifStudioUtils.toCoilGifModel(it) }
    }

    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else if (presetMeta != null) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(presetMeta.bgHex)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(presetMeta.emoji, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = presetMeta.text,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

private val STATUS_GIF_BG_COLORS = listOf(
    Color(0xFF1D4ED8),
    Color(0xFF0F766E),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFFEA580C),
    Color(0xFF1E293B)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatusGifPickerSheet(
    mode: StatusGifPickerMode,
    onSelectGif: (overlayValue: String, backgroundDataUrl: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Hazır, 1 = Galeri, 2 = Oluştur
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Galeri GIF state
    var pickedGifUrl by remember { mutableStateOf<String?>(null) }

    // Oluştur state
    var createMode by remember { mutableIntStateOf(0) } // 0 = Yazı, 1 = Fotoğraflar, 2 = Video
    var animText by remember { mutableStateOf("") }
    var animEmoji by remember { mutableStateOf("✨") }
    var animEffect by remember { mutableStateOf(GifTextEffect.PULSE) }
    var animBgIdx by remember { mutableIntStateOf(0) }
    var photoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var generatedMediaGif by remember { mutableStateOf<String?>(null) }

    val targetMaxBytes = if (mode == StatusGifPickerMode.STICKER) 15_000 else 230_000

    val gifFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            errorMessage = null
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    GifStudioUtils.gifUriToDataUrl(context, uri, maxBytes = targetMaxBytes)
                }
                isProcessing = false
                if (encoded != null) {
                    pickedGifUrl = encoded
                } else {
                    errorMessage = "GIF dosyası işlenemedi, daha küçük bir GIF seçin."
                }
            }
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            photoUris = uris
            isProcessing = true
            errorMessage = null
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    GifStudioUtils.photosToGifDataUrl(
                        context = context,
                        uris = uris,
                        delayMs = 420,
                        maxBytes = targetMaxBytes
                    )
                }
                isProcessing = false
                if (encoded != null) generatedMediaGif = encoded
                else errorMessage = "Fotoğraflardan GIF oluşturulamadı."
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessing = true
            errorMessage = null
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    GifStudioUtils.videoUriToGifDataUrl(
                        context = context,
                        uri = uri,
                        frameCount = 7,
                        delayMs = 240,
                        maxBytes = targetMaxBytes
                    )
                }
                isProcessing = false
                if (encoded != null) generatedMediaGif = encoded
                else errorMessage = "Videodan GIF oluşturulamadı."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = nonDismissingModalSheetProperties(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradientIconBadge(
                        icon = Icons.Rounded.GifBox,
                        gradientColors = listOf(Turquoise, PrimaryBlue, PurpleAccent),
                        size = 38.dp,
                        iconSize = 20.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (mode == StatusGifPickerMode.STICKER) "GIF Çıkartması Ekle" else "GIF Durumu Seç",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (mode == StatusGifPickerMode.STICKER) "Durum üzerine hareketli GIF ekle" else "Tam ekran hareketli GIF paylaş",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("status_gif_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Hazır GIF") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Galeriden") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Oluştur") }
                )
            }

            if (isProcessing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GIF hazırlanıyor...", style = MaterialTheme.typography.labelMedium)
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    ) {
                        items(STATUS_GIF_PRESETS, key = { it.id }) { preset ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clickable {
                                        if (mode == StatusGifPickerMode.STICKER) {
                                            val bgPreview = StatusGifCache.resolvePresetDataUrl(preset.id, 22_000).orEmpty()
                                            onSelectGif("preset:${preset.id}", bgPreview)
                                            onDismiss()
                                        } else {
                                            isProcessing = true
                                            scope.launch {
                                                val bgUrl = withContext(Dispatchers.Default) {
                                                    StatusGifCache.resolvePresetDataUrl(preset.id, 180_000)
                                                }
                                                isProcessing = false
                                                if (bgUrl != null) {
                                                    onSelectGif("preset:${preset.id}", bgUrl)
                                                    onDismiss()
                                                } else {
                                                    errorMessage = "GIF oluşturulamadı."
                                                }
                                            }
                                        }
                                    }
                                    .testTag("status_gif_preset_${preset.id}")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    StatusGifOverlayImage(
                                        gifValue = "preset:${preset.id}",
                                        contentDescription = preset.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                    ) {
                                        Text(
                                            text = preset.label,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { gifFilePicker.launch("image/*") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cihazdan GIF veya Görsel Seç")
                        }
                        pickedGifUrl?.let { url ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                StatusGifOverlayImage(
                                    gifValue = url,
                                    contentDescription = "Seçilen GIF",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Button(
                                onClick = {
                                    onSelectGif(url, url)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (mode == StatusGifPickerMode.STICKER) "Çıkartma Olarak Ekle" else "GIF Durumuna Ekle")
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = createMode == 0,
                                onClick = { createMode = 0 },
                                leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Yazı GIF") }
                            )
                            FilterChip(
                                selected = createMode == 1,
                                onClick = { createMode = 1 },
                                leadingIcon = { Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Fotoğraf") }
                            )
                            FilterChip(
                                selected = createMode == 2,
                                onClick = { createMode = 2 },
                                leadingIcon = { Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Video") }
                            )
                        }

                        if (createMode == 0) {
                            OutlinedTextField(
                                value = animText,
                                onValueChange = { animText = it.take(32) },
                                label = { Text("Hareketli GIF yazısı") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("✨", "🎉", "❤️", "🔥", "😂", "👏", "🥳", "🚀").forEach { em ->
                                    FilterChip(
                                        selected = animEmoji == em,
                                        onClick = { animEmoji = em },
                                        label = { Text(em) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GifTextEffect.entries.forEach { eff ->
                                    FilterChip(
                                        selected = animEffect == eff,
                                        onClick = { animEffect = eff },
                                        label = { Text(eff.label) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                STATUS_GIF_BG_COLORS.forEachIndexed { idx, col ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(col)
                                            .border(
                                                width = if (animBgIdx == idx) 2.5.dp else 1.dp,
                                                color = if (animBgIdx == idx) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { animBgIdx = idx }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    isProcessing = true
                                    errorMessage = null
                                    scope.launch {
                                        val encoded = withContext(Dispatchers.Default) {
                                            GifStudioUtils.textToGifDataUrl(
                                                text = animText,
                                                emoji = animEmoji,
                                                effect = animEffect,
                                                bgColorInt = STATUS_GIF_BG_COLORS[animBgIdx].toArgb(),
                                                textColorInt = AndroidColor.WHITE,
                                                delayMs = 200,
                                                maxBytes = targetMaxBytes
                                            )
                                        }
                                        isProcessing = false
                                        if (encoded != null) {
                                            onSelectGif(encoded, encoded)
                                            onDismiss()
                                        } else {
                                            errorMessage = "Yazı veya emoji girin."
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hareketli GIF Oluştur ve Ekle")
                            }
                        } else if (createMode == 1) {
                            OutlinedButton(
                                onClick = {
                                    multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Collections, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (photoUris.isEmpty()) "En fazla 6 fotoğraf seç"
                                    else "${photoUris.size} fotoğraf seçildi • Değiştir"
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Videodan Kısa GIF Oluştur")
                            }
                        }

                        if (createMode != 0 && generatedMediaGif != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                StatusGifOverlayImage(
                                    gifValue = generatedMediaGif!!,
                                    contentDescription = "Oluşturulan GIF",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Button(
                                onClick = {
                                    onSelectGif(generatedMediaGif!!, generatedMediaGif!!)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("GIF'i Kullan")
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }
    }
}
