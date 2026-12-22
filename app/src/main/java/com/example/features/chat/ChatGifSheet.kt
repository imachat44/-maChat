package com.example.features.chat

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.core.util.GifStudioUtils
import com.example.core.util.GifTextEffect
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class GifCreateSource(val label: String) {
    PHOTOS("Fotoğraflardan"),
    TEXT("Hareketli Yazı"),
    VIDEO("Videodan")
}

private val GIF_BG_COLORS = listOf(
    Color(0xFF1D4ED8),
    Color(0xFF0F766E),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFFEA580C),
    Color(0xFF1E293B),
    Color(0xFF047857)
)

private val GIF_EMOJIS = listOf("", "🎉", "❤️", "🔥", "😂", "✨", "👏", "🥳", "😎")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatGifSheet(
    onDismiss: () -> Unit,
    onSendGif: (gifDataUrl: String, caption: String, fileName: String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Send GIF, 1 = Create GIF
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Tab 0: Send existing GIF from device
    var pickedGifDataUrl by remember { mutableStateOf<String?>(null) }
    var sendCaption by rememberSaveable { mutableStateOf("") }

    // Tab 1: Create GIF
    var createSource by rememberSaveable { mutableStateOf(GifCreateSource.PHOTOS) }
    var photoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var photoDelayMs by remember { mutableFloatStateOf(420f) }
    var photoOverlayText by rememberSaveable { mutableStateOf("") }
    var generatedPhotoGifUrl by remember { mutableStateOf<String?>(null) }

    var animText by rememberSaveable { mutableStateOf("") }
    var animEmoji by rememberSaveable { mutableStateOf("🎉") }
    var animEffect by rememberSaveable { mutableStateOf(GifTextEffect.PULSE) }
    var animBgIndex by rememberSaveable { mutableIntStateOf(0) }
    var animLightText by rememberSaveable { mutableStateOf(true) }
    var animTextDelayMs by remember { mutableFloatStateOf(220f) }

    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var videoDelayMs by remember { mutableFloatStateOf(260f) }
    var videoOverlayText by rememberSaveable { mutableStateOf("") }
    var generatedVideoGifUrl by remember { mutableStateOf<String?>(null) }

    val gifFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            errorMessage = null
            isProcessing = true
            scope.launch {
                val dataUrl = withContext(Dispatchers.IO) {
                    GifStudioUtils.gifUriToDataUrl(context, uri)
                }
                isProcessing = false
                if (dataUrl != null) {
                    pickedGifDataUrl = dataUrl
                } else {
                    errorMessage = "Seçilen GIF dosyası okunamadı."
                }
            }
        }
    }

    val galleryMediaAsGifPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            errorMessage = null
            isProcessing = true
            scope.launch {
                val dataUrl = withContext(Dispatchers.IO) {
                    GifStudioUtils.gifUriToDataUrl(context, uri)
                }
                isProcessing = false
                if (dataUrl != null) {
                    pickedGifDataUrl = dataUrl
                } else {
                    errorMessage = "Görsel GIF formatına dönüştürülemedi."
                }
            }
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            photoUris = uris
            generatedPhotoGifUrl = null
            errorMessage = null
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            videoUri = uri
            generatedVideoGifUrl = null
            errorMessage = null
            isProcessing = true
            scope.launch {
                val url = withContext(Dispatchers.IO) {
                    GifStudioUtils.videoUriToGifDataUrl(
                        context = context,
                        uri = uri,
                        delayMs = videoDelayMs.roundToInt(),
                        overlayText = videoOverlayText
                    )
                }
                isProcessing = false
                if (url != null) {
                    generatedVideoGifUrl = url
                } else {
                    errorMessage = "Videodan GIF oluşturulamadı."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        properties = imeAwareModalSheetProperties()
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                GradientIconBadge(
                    icon = Icons.Rounded.GifBox,
                    gradientColors = listOf(PurpleAccent, PrimaryBlue),
                    size = 40.dp,
                    iconSize = 22.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "GIF Stüdyosu",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0; errorMessage = null },
                    text = { Text("GIF Gönder", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Rounded.GifBox, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; errorMessage = null },
                    text = { Text("GIF Oluştur", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { gifFilePicker.launch("image/gif") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gif_pick_file_button")
                    ) {
                        Icon(Icons.Rounded.GifBox, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GIF Dosyası Seç", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            galleryMediaAsGifPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gif_pick_gallery_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeriden Seç", maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        when {
                            isProcessing -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = PrimaryBlue)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("GIF hazırlanıyor...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            pickedGifDataUrl != null -> {
                                val model = remember(pickedGifDataUrl) {
                                    GifStudioUtils.toCoilGifModel(pickedGifDataUrl!!)
                                }
                                AsyncImage(
                                    model = model,
                                    contentDescription = "GIF önizleme",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                            else -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.GifBox,
                                        contentDescription = null,
                                        tint = PrimaryBlue.copy(alpha = 0.65f),
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Cihazınızdan bir GIF veya görsel seçin",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = sendCaption,
                    onValueChange = { if (it.length <= 250) sendCaption = it },
                    label = { Text("Açıklama (isteğe bağlı)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val url = pickedGifDataUrl ?: return@Button
                        onSendGif(url, sendCaption.trim(), "imachat_gif_${System.currentTimeMillis()}.gif")
                    },
                    enabled = pickedGifDataUrl != null && !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("gif_send_existing_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GIF Gönder", fontWeight = FontWeight.Bold)
                }
            } else {
                // Tab 1: Create GIF Studio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = createSource == GifCreateSource.PHOTOS,
                        onClick = { createSource = GifCreateSource.PHOTOS; errorMessage = null },
                        label = { Text(GifCreateSource.PHOTOS.label) },
                        leadingIcon = { Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = createSource == GifCreateSource.TEXT,
                        onClick = { createSource = GifCreateSource.TEXT; errorMessage = null },
                        label = { Text(GifCreateSource.TEXT.label) },
                        leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = createSource == GifCreateSource.VIDEO,
                        onClick = { createSource = GifCreateSource.VIDEO; errorMessage = null },
                        label = { Text(GifCreateSource.VIDEO.label) },
                        leadingIcon = { Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (createSource) {
                    GifCreateSource.PHOTOS -> {
                        OutlinedButton(
                            onClick = {
                                multiPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gif_pick_photos_button")
                        ) {
                            Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (photoUris.isEmpty()) "Fotoğrafları Seç (2-10 adet)"
                                else "${photoUris.size} fotoğraf seçildi • Değiştir"
                            )
                        }

                        if (photoUris.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            var cycleIdx by remember { mutableIntStateOf(0) }
                            LaunchedEffect(photoUris, photoDelayMs) {
                                while (true) {
                                    delay(photoDelayMs.roundToInt().toLong().coerceAtLeast(150L))
                                    if (photoUris.isNotEmpty()) {
                                        cycleIdx = (cycleIdx + 1) % photoUris.size
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    if (generatedPhotoGifUrl != null) {
                                        AsyncImage(
                                            model = GifStudioUtils.toCoilGifModel(generatedPhotoGifUrl!!),
                                            contentDescription = "GIF önizleme",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(174.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                    } else {
                                        AsyncImage(
                                            model = photoUris[cycleIdx % photoUris.size],
                                            contentDescription = "Kare önizleme",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(174.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                        if (photoOverlayText.isNotBlank()) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(bottom = 18.dp)
                                            ) {
                                                Text(
                                                    text = photoOverlayText,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Kare hızı: ${photoDelayMs.roundToInt()} ms",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = photoDelayMs,
                            onValueChange = { photoDelayMs = it; generatedPhotoGifUrl = null },
                            valueRange = 180f..1000f
                        )
                        OutlinedTextField(
                            value = photoOverlayText,
                            onValueChange = { if (it.length <= 40) { photoOverlayText = it; generatedPhotoGifUrl = null } },
                            label = { Text("GIF üzerine yazı (isteğe bağlı)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (photoUris.isEmpty()) return@Button
                                isProcessing = true
                                errorMessage = null
                                scope.launch {
                                    val url = withContext(Dispatchers.IO) {
                                        GifStudioUtils.photosToGifDataUrl(
                                            context = context,
                                            uris = photoUris,
                                            delayMs = photoDelayMs.roundToInt(),
                                            overlayText = photoOverlayText
                                        )
                                    }
                                    isProcessing = false
                                    if (url != null) {
                                        generatedPhotoGifUrl = url
                                        onSendGif(url, photoOverlayText.trim(), "imachat_photos_${System.currentTimeMillis()}.gif")
                                    } else {
                                        errorMessage = "Fotoğraflardan GIF oluşturulamadı."
                                    }
                                }
                            },
                            enabled = photoUris.isNotEmpty() && !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("gif_create_photos_send_button")
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("GIF Oluştur ve Gönder", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    GifCreateSource.TEXT -> {
                        val bgColor = GIF_BG_COLORS[animBgIndex.coerceIn(0, GIF_BG_COLORS.lastIndex)]
                        val textColor = if (animLightText) Color.White else Color(0xFF0F172A)

                        var previewIdx by remember { mutableIntStateOf(0) }
                        LaunchedEffect(animEffect, animTextDelayMs, animText, animEmoji) {
                            while (true) {
                                delay(animTextDelayMs.roundToInt().toLong().coerceAtLeast(120L))
                                previewIdx = (previewIdx + 1) % 8
                            }
                        }

                        val previewBitmap: Bitmap = remember(
                            previewIdx, animText, animEmoji, animEffect, bgColor, textColor
                        ) {
                            GifStudioUtils.renderTextGifFrame(
                                size = 200,
                                frameIndex = previewIdx,
                                totalFrames = 8,
                                text = animText.ifBlank { "Merhaba!" },
                                emoji = animEmoji,
                                effect = animEffect,
                                bgColorInt = bgColor.toArgb(),
                                textColorInt = textColor.toArgb()
                            )
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Hareketli yazı GIF önizlemesi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(176.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = animText,
                            onValueChange = { if (it.length <= 60) animText = it },
                            label = { Text("GIF Yazısı") },
                            placeholder = { Text("Harika bir mesaj yazın...") },
                            maxLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gif_text_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Efekt", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GifTextEffect.entries.forEach { effect ->
                                FilterChip(
                                    selected = animEffect == effect,
                                    onClick = { animEffect = effect },
                                    label = { Text(effect.label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Emoji", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GIF_EMOJIS.forEach { emoji ->
                                val selected = animEmoji == emoji
                                Surface(
                                    onClick = { animEmoji = emoji },
                                    shape = CircleShape,
                                    color = if (selected) PrimaryBlue.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = if (selected) BorderStroke(1.5.dp, PrimaryBlue) else null,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (emoji.isBlank()) "∅" else emoji)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Arka Plan Rengi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GIF_BG_COLORS.forEachIndexed { idx, color ->
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (animBgIndex == idx) 3.dp else 1.dp,
                                            color = if (animBgIndex == idx) Turquoise else Color.White.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        )
                                        .clickable { animBgIndex = idx }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Hız: ${animTextDelayMs.roundToInt()} ms", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = animTextDelayMs,
                            onValueChange = { animTextDelayMs = it },
                            valueRange = 120f..500f
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val textToEncode = animText.trim()
                                if (textToEncode.isEmpty() && animEmoji.isBlank()) return@Button
                                isProcessing = true
                                errorMessage = null
                                scope.launch {
                                    val url = withContext(Dispatchers.IO) {
                                        GifStudioUtils.textToGifDataUrl(
                                            text = textToEncode,
                                            emoji = animEmoji,
                                            effect = animEffect,
                                            bgColorInt = bgColor.toArgb(),
                                            textColorInt = textColor.toArgb(),
                                            delayMs = animTextDelayMs.roundToInt()
                                        )
                                    }
                                    isProcessing = false
                                    if (url != null) {
                                        onSendGif(url, "", "imachat_text_${System.currentTimeMillis()}.gif")
                                    } else {
                                        errorMessage = "Hareketli yazı GIF oluşturulamadı."
                                    }
                                }
                            },
                            enabled = (animText.isNotBlank() || animEmoji.isNotBlank()) && !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("gif_create_text_send_button")
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("GIF Oluştur ve Gönder", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    GifCreateSource.VIDEO -> {
                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gif_pick_video_button")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (videoUri == null) "Video Seç" else "Farklı Video Seç")
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                when {
                                    isProcessing -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = PrimaryBlue)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text("Videodan kareler alınıyor...", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    generatedVideoGifUrl != null -> {
                                        AsyncImage(
                                            model = GifStudioUtils.toCoilGifModel(generatedVideoGifUrl!!),
                                            contentDescription = "Video GIF önizleme",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(8.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "Kısa bir video seçin, otomatik GIF'e dönüşsün",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Kare hızı: ${videoDelayMs.roundToInt()} ms", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = videoDelayMs,
                            onValueChange = { videoDelayMs = it },
                            valueRange = 140f..600f
                        )
                        OutlinedTextField(
                            value = videoOverlayText,
                            onValueChange = { if (it.length <= 40) videoOverlayText = it },
                            label = { Text("GIF üzerine yazı (isteğe bağlı)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val targetUri = videoUri ?: return@Button
                                isProcessing = true
                                errorMessage = null
                                scope.launch {
                                    val url = withContext(Dispatchers.IO) {
                                        GifStudioUtils.videoUriToGifDataUrl(
                                            context = context,
                                            uri = targetUri,
                                            delayMs = videoDelayMs.roundToInt(),
                                            overlayText = videoOverlayText
                                        )
                                    }
                                    isProcessing = false
                                    if (url != null) {
                                        generatedVideoGifUrl = url
                                        onSendGif(url, videoOverlayText.trim(), "imachat_video_${System.currentTimeMillis()}.gif")
                                    } else {
                                        errorMessage = "Videodan GIF oluşturulamadı."
                                    }
                                }
                            },
                            enabled = videoUri != null && !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("gif_create_video_send_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("GIF Oluştur ve Gönder", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
