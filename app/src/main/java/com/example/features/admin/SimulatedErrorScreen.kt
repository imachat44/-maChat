package com.example.features.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.ErrorModeConfig
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent

internal data class SimulatedHttpError(
    val code: Int,
    val statusText: String,
    val title: String,
    val description: String,
    val endpoint: String,
    val icon: ImageVector
)

internal val SimulatedHttpErrors = listOf(
    SimulatedHttpError(
        code = 404,
        statusText = "HTTP 404 Not Found",
        title = "Sayfa Bulunamadı",
        description = "Ulaşmaya çalıştığınız özellik sunucuda bulunamadı veya geçici olarak kaldırıldı.",
        endpoint = "/api/v1/resource",
        icon = Icons.Rounded.SearchOff
    ),
    SimulatedHttpError(
        code = 500,
        statusText = "HTTP 500 Internal Server Error",
        title = "Sunucu Hatası Oluştu",
        description = "Sunucu isteğinizi işlerken beklenmeyen bir iç hata ile karşılaştı.",
        endpoint = "/api/v1/dispatch",
        icon = Icons.Rounded.ReportProblem
    ),
    SimulatedHttpError(
        code = 503,
        statusText = "HTTP 503 Service Unavailable",
        title = "Hizmet Kullanılamıyor",
        description = "Bu uygulama özelliği şu anda yanıt vermiyor. Lütfen daha sonra tekrar deneyin.",
        endpoint = "/api/v1/gateway",
        icon = Icons.Rounded.CloudOff
    ),
    SimulatedHttpError(
        code = 403,
        statusText = "HTTP 403 Forbidden",
        title = "Erişim Reddedildi",
        description = "Bu içeriğe erişim şu anda engellendi. İstek sunucu tarafından reddedildi.",
        endpoint = "/api/v1/secure",
        icon = Icons.Rounded.Block
    ),
    SimulatedHttpError(
        code = 502,
        statusText = "HTTP 502 Bad Gateway",
        title = "Ağ Geçidi Hatası",
        description = "Uygulama sunucusu ile bağlantı kurulurken geçersiz bir yanıt alındı.",
        endpoint = "/api/v1/upstream",
        icon = Icons.Rounded.ErrorOutline
    )
)

internal fun simulatedHttpErrorFor(
    featureKey: String,
    attemptIndex: Int,
    defaultCode: Int = 404
): SimulatedHttpError {
    val startIdx = SimulatedHttpErrors.indexOfFirst { it.code == defaultCode }.takeIf { it >= 0 } ?: 0
    val featureOffset = when (featureKey) {
        "Sohbetler" -> 0
        "Durum" -> 1
        "Kanallar" -> 2
        "Profil" -> 3
        "Bildirimler" -> 4
        else -> 0
    }
    val idx = (startIdx + featureOffset + attemptIndex).mod(SimulatedHttpErrors.size)
    return SimulatedHttpErrors[idx]
}

@Composable
fun SimulatedErrorScreen(
    config: ErrorModeConfig,
    featureLabel: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var retryAttempt by remember(featureLabel) { mutableIntStateOf(0) }
    val error = remember(featureLabel, retryAttempt, config.errorCode) {
        simulatedHttpErrorFor(
            featureKey = featureLabel,
            attemptIndex = retryAttempt,
            defaultCode = config.errorCode
        )
    }

    val normalizedPath = remember(featureLabel, error.endpoint) {
        val slug = featureLabel.lowercase()
            .replace("ı", "i")
            .replace("ö", "o")
            .replace("ü", "u")
            .replace("ş", "s")
            .replace("ğ", "g")
            .replace("ç", "c")
            .replace(" ", "_")
        "${error.endpoint}/$slug"
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("simulated_error_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(ErrorRed, Color(0xFFF97316), PurpleAccent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = error.icon,
                        contentDescription = error.statusText,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ErrorRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = error.code.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ErrorRed,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (retryAttempt == 0 && error.code == config.errorCode && config.title.isNotBlank()) {
                        config.title
                    } else {
                        "${error.code} · ${error.title}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (retryAttempt == 0 && error.code == config.errorCode && config.message.isNotBlank()) {
                        config.message
                    } else {
                        error.description
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ErrorDetailLine(label = "Durum", value = error.statusText, isError = true)
                        ErrorDetailLine(label = "Modül", value = featureLabel)
                        ErrorDetailLine(label = "Yol", value = normalizedPath)
                        ErrorDetailLine(label = "Deneme", value = "#${retryAttempt + 1}")
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = { retryAttempt += 1 },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("simulated_error_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tekrar Dene",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("simulated_error_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Hesaptan Çıkış Yap",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorDetailLine(
    label: String,
    value: String,
    isError: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isError) FontWeight.Bold else FontWeight.Medium,
            color = if (isError) ErrorRed else MaterialTheme.colorScheme.onSurface
        )
    }
}
