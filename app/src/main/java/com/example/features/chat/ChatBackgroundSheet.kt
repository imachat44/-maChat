package com.example.features.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.util.ChatBackgroundConfig
import com.example.core.util.ChatBackgroundMode
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private data class BackgroundColorPreset(
    val label: String,
    val primaryArgb: Long,
    val secondaryArgb: Long
)

private val curatedColorPresets = listOf(
    BackgroundColorPreset("Buz Mavisi", 0xFFE6F0FF, 0xFFD2E4FF),
    BackgroundColorPreset("Turkuaz Esinti", 0xFFE0F7FA, 0xFFC4ECF3),
    BackgroundColorPreset("Nane Yeşili", 0xFFE6F6EE, 0xFFCCEADF),
    BackgroundColorPreset("Lavanta", 0xFFF1ECFF, 0xFFE2D7FF),
    BackgroundColorPreset("Şeftali", 0xFFFFEFE6, 0xFFFFDDC8),
    BackgroundColorPreset("Sıcak Kum", 0xFFF6F1E7, 0xFFEAE0CC),
    BackgroundColorPreset("Gül Kurusu", 0xFFFBE9EE, 0xFFF2D4DD),
    BackgroundColorPreset("Gece Mavisi", 0xFF0F1B2D, 0xFF1A3050),
    BackgroundColorPreset("Derin Okyanus", 0xFF0D2538, 0xFF144259),
    BackgroundColorPreset("Orman Yeşili", 0xFF0F261F, 0xFF1B4437),
    BackgroundColorPreset("Koyu Mor", 0xFF1E1433, 0xFF342158),
    BackgroundColorPreset("Antrasit", 0xFF1A1D24, 0xFF282D38)
)

@Composable
fun ChatBackgroundLayer(
    config: ChatBackgroundConfig,
    presetWallpaper: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasValidPhoto = config.mode == ChatBackgroundMode.IMAGE &&
        config.imagePath.isNotBlank() &&
        File(config.imagePath).exists()

    Box(modifier = modifier) {
        when {
            hasValidPhoto -> {
                val file = remember(config.imagePath) { File(config.imagePath) }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(file)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Sohbet arka plan fotoğrafı",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = config.overlayDim.coerceIn(0f, 0.65f)))
                )
            }
            config.mode == ChatBackgroundMode.COLOR && config.colorArgb != 0L -> {
                val top = Color(config.colorArgb.toInt())
                val bottom = if (config.secondaryColorArgb != 0L) {
                    Color(config.secondaryColorArgb.toInt())
                } else {
                    top
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(top, bottom)))
                )
            }
            else -> {
                val defaultBrush = when (presetWallpaper) {
                    "OCEAN" -> Brush.verticalGradient(listOf(PrimaryBlue.copy(alpha = 0.08f), Turquoise.copy(alpha = 0.14f)))
                    "MINT" -> Brush.verticalGradient(listOf(Turquoise.copy(alpha = 0.12f), MaterialTheme.colorScheme.background))
                    "AURORA" -> Brush.verticalGradient(listOf(PurpleAccent.copy(alpha = 0.10f), Turquoise.copy(alpha = 0.10f)))
                    else -> Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(defaultBrush)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatBackgroundPickerSheet(
    title: String,
    currentConfig: ChatBackgroundConfig,
    presetWallpaper: String,
    onSelectColor: (Long, Long) -> Unit,
    onSelectImageUri: (Uri) -> Unit,
    onUpdateOverlayDim: (Float) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    var showCustomSliders by remember { mutableStateOf(false) }
    var customHue by remember { mutableFloatStateOf(210f) }
    var customSaturation by remember { mutableFloatStateOf(0.35f) }
    var customLightness by remember { mutableFloatStateOf(0.88f) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onSelectImageUri(uri)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = PrimaryBlue.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            tint = PrimaryBlue
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Renk seçin veya galeriden fotoğraf yükleyin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            // Live mini preview of bubbles over selected background
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ChatBackgroundLayer(
                        config = currentConfig,
                        presetWallpaper = presetWallpaper,
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
                            shape = RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp),
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = "Merhaba! Arka plan nasıl görünüyor?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Surface(
                                color = PrimaryBlue,
                                shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp),
                                shadowElevation = 2.dp
                            ) {
                                Text(
                                    text = "Harika! Çok net okunuyor.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Photo Upload Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Arka Plan Fotoğrafı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (currentConfig.mode == ChatBackgroundMode.IMAGE) {
                                    "Özel fotoğraf etkin"
                                } else {
                                    "Galerinizden bir fotoğraf seçip yükleyin"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("chat_bg_upload_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (currentConfig.mode == ChatBackgroundMode.IMAGE) "Değiştir" else "Fotoğraf Seç")
                        }
                    }

                    AnimatedVisibility(visible = currentConfig.mode == ChatBackgroundMode.IMAGE) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Fotoğraf Karartma (Okunabilirlik)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "%${(currentConfig.overlayDim * 100f).roundToInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                            }
                            Slider(
                                value = currentConfig.overlayDim,
                                onValueChange = { onUpdateOverlayDim(it) },
                                valueRange = 0f..0.65f,
                                colors = SliderDefaults.colors(
                                    thumbColor = PrimaryBlue,
                                    activeTrackColor = PrimaryBlue
                                )
                            )
                        }
                    }
                }
            }

            // Color Palette Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ColorLens,
                                contentDescription = null,
                                tint = Turquoise,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Arka Plan Renkleri",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = { showCustomSliders = !showCustomSliders },
                            modifier = Modifier.testTag("chat_bg_custom_color_toggle")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showCustomSliders) "Gizle" else "Özel Renk")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        curatedColorPresets.forEach { preset ->
                            val isSelected = currentConfig.mode == ChatBackgroundMode.COLOR &&
                                currentConfig.colorArgb == preset.primaryArgb
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectColor(preset.primaryArgb, preset.secondaryArgb)
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(preset.primaryArgb.toInt()),
                                                    Color(preset.secondaryArgb.toInt())
                                                )
                                            )
                                        )
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = preset.label,
                                            tint = if (Color(preset.primaryArgb.toInt()).red > 0.6f) Color.Black else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showCustomSliders) {
                        val previewCustomColor = remember(customHue, customSaturation, customLightness) {
                            Color.hsl(customHue, customSaturation, customLightness)
                        }
                        val secondaryCustomColor = remember(customHue, customSaturation, customLightness) {
                            Color.hsl(
                                hue = (customHue + 12f) % 360f,
                                saturation = (customSaturation * 1.05f).coerceIn(0f, 1f),
                                lightness = (customLightness - 0.05f).coerceIn(0.08f, 0.96f)
                            )
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Text("Ton", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = customHue,
                                onValueChange = { customHue = it },
                                valueRange = 0f..360f
                            )
                            Text("Canlılık", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = customSaturation,
                                onValueChange = { customSaturation = it },
                                valueRange = 0f..1f
                            )
                            Text("Parlaklık", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = customLightness,
                                onValueChange = { customLightness = it },
                                valueRange = 0.08f..0.96f
                            )
                            Button(
                                onClick = {
                                    val pArgb = previewCustomColor.toArgb().toLong() and 0xFFFFFFFFL
                                    val sArgb = secondaryCustomColor.toArgb().toLong() and 0xFFFFFFFFL
                                    onSelectColor(pArgb, sArgb)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_bg_apply_custom_color_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(previewCustomColor)
                                        .border(1.dp, Color.White, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Bu Özel Rengi Uygula")
                            }
                        }
                    }
                }
            }

            if (currentConfig.mode != ChatBackgroundMode.DEFAULT) {
                OutlinedButton(
                    onClick = onResetDefault,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_bg_reset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Varsayılan Arka Plana Sıfırla")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
