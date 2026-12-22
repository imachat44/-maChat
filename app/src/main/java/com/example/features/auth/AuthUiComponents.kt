package com.example.features.auth

import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.ui.components.ImaChatLogo
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import com.example.ui.theme.WarningAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class AuthLocalizedCopy(
    val loginWelcomeTitle: String,
    val registerWelcomeTitle: String,
    val pillInstantChat: String,
    val pillVideoCall: String,
    val pillGroupChat: String,
    val noAccountPrompt: String,
    val hasAccountPrompt: String,
    val strengthWeak: String,
    val strengthMedium: String,
    val strengthStrong: String,
    val ruleLength: String,
    val ruleLetter: String,
    val ruleDigit: String,
    val ruleMatch: String,
    val securityBadge: String,
    val savedAccountsTitle: String,
    val savedAccountsSubtitle: (Int) -> String,
    val removeAccountDesc: String
)

internal fun authLocalizedCopy(language: AppLanguage): AuthLocalizedCopy = when (language) {
    AppLanguage.EN -> AuthLocalizedCopy(
        loginWelcomeTitle = "Welcome Back",
        registerWelcomeTitle = "Join İmaChat",
        pillInstantChat = "Instant Chat",
        pillVideoCall = "Video Calls",
        pillGroupChat = "Group Rooms",
        noAccountPrompt = "New here?",
        hasAccountPrompt = "Already have an account?",
        strengthWeak = "Weak",
        strengthMedium = "Fair",
        strengthStrong = "Strong",
        ruleLength = "8+ chars",
        ruleLetter = "Letter",
        ruleDigit = "Number",
        ruleMatch = "Match",
        securityBadge = "Protected with Firebase authentication",
        savedAccountsTitle = "Saved Accounts",
        savedAccountsSubtitle = { "Up to $it profiles can be saved on this device" },
        removeAccountDesc = "Remove account from list"
    )
    AppLanguage.DE -> AuthLocalizedCopy(
        loginWelcomeTitle = "Willkommen zurück",
        registerWelcomeTitle = "Bei İmaChat starten",
        pillInstantChat = "Sofort-Chat",
        pillVideoCall = "Videoanrufe",
        pillGroupChat = "Gruppen",
        noAccountPrompt = "Neu hier?",
        hasAccountPrompt = "Schon ein Konto?",
        strengthWeak = "Schwach",
        strengthMedium = "Mittel",
        strengthStrong = "Stark",
        ruleLength = "8+ Zeichen",
        ruleLetter = "Buchstabe",
        ruleDigit = "Zahl",
        ruleMatch = "Gleich",
        securityBadge = "Geschützt durch Firebase-Anmeldung",
        savedAccountsTitle = "Gespeicherte Konten",
        savedAccountsSubtitle = { "Bis zu $it Profile auf diesem Gerät" },
        removeAccountDesc = "Konto entfernen"
    )
    AppLanguage.FR -> AuthLocalizedCopy(
        loginWelcomeTitle = "Bon retour",
        registerWelcomeTitle = "Rejoindre İmaChat",
        pillInstantChat = "Chat direct",
        pillVideoCall = "Appels vidéo",
        pillGroupChat = "Groupes",
        noAccountPrompt = "Nouveau ici ?",
        hasAccountPrompt = "Déjà un compte ?",
        strengthWeak = "Faible",
        strengthMedium = "Moyen",
        strengthStrong = "Fort",
        ruleLength = "8+ car.",
        ruleLetter = "Lettre",
        ruleDigit = "Chiffre",
        ruleMatch = "Identique",
        securityBadge = "Protégé par l'authentification Firebase",
        savedAccountsTitle = "Comptes enregistrés",
        savedAccountsSubtitle = { "Jusqu'à $it profils sur cet appareil" },
        removeAccountDesc = "Retirer le compte"
    )
    AppLanguage.ES -> AuthLocalizedCopy(
        loginWelcomeTitle = "Bienvenido de nuevo",
        registerWelcomeTitle = "Únete a İmaChat",
        pillInstantChat = "Chat real",
        pillVideoCall = "Videollamada",
        pillGroupChat = "Grupos",
        noAccountPrompt = "¿Nuevo aquí?",
        hasAccountPrompt = "¿Ya tienes cuenta?",
        strengthWeak = "Débil",
        strengthMedium = "Media",
        strengthStrong = "Fuerte",
        ruleLength = "8+ car.",
        ruleLetter = "Letra",
        ruleDigit = "Número",
        ruleMatch = "Coincide",
        securityBadge = "Protegido con autenticación Firebase",
        savedAccountsTitle = "Cuentas guardadas",
        savedAccountsSubtitle = { "Hasta $it perfiles en este dispositivo" },
        removeAccountDesc = "Quitar cuenta"
    )
    AppLanguage.AR -> AuthLocalizedCopy(
        loginWelcomeTitle = "مرحباً بعودتك",
        registerWelcomeTitle = "انضم إلى İmaChat",
        pillInstantChat = "دردشة فورية",
        pillVideoCall = "مكالمات فيديو",
        pillGroupChat = "مجموعات",
        noAccountPrompt = "جديد هنا؟",
        hasAccountPrompt = "لديك حساب بالفعل؟",
        strengthWeak = "ضعيفة",
        strengthMedium = "متوسطة",
        strengthStrong = "قوية",
        ruleLength = "+8 أحرف",
        ruleLetter = "حرف",
        ruleDigit = "رقم",
        ruleMatch = "مطابقة",
        securityBadge = "محمي بمصادقة Firebase",
        savedAccountsTitle = "الحسابات المحفوظة",
        savedAccountsSubtitle = { "يمكن حفظ حتى $it ملفات شخصية" },
        removeAccountDesc = "إزالة الحساب"
    )
    AppLanguage.KU -> AuthLocalizedCopy(
        loginWelcomeTitle = "Bi xêr hatî",
        registerWelcomeTitle = "Tevlî İmaChat bibe",
        pillInstantChat = "Sohbeta bilez",
        pillVideoCall = "Vîdyo",
        pillGroupChat = "Kom",
        noAccountPrompt = "Hesabê te tune?",
        hasAccountPrompt = "Hesabê te heye?",
        strengthWeak = "Lawaz",
        strengthMedium = "Navîn",
        strengthStrong = "Xurt",
        ruleLength = "8+ tîp",
        ruleLetter = "Tîp",
        ruleDigit = "Hejmar",
        ruleMatch = "Wekhev",
        securityBadge = "Bi Firebase hatiye parastin",
        savedAccountsTitle = "Hesabên Tomarkirî",
        savedAccountsSubtitle = { "Herî zêde $it profîl tên tomarkirin" },
        removeAccountDesc = "Hesabê jê bibe"
    )
    else -> AuthLocalizedCopy(
        loginWelcomeTitle = "Tekrar Hoş Geldin",
        registerWelcomeTitle = "İmaChat'e Katıl",
        pillInstantChat = "Anlık Sohbet",
        pillVideoCall = "Görüntülü Arama",
        pillGroupChat = "Grup Odaları",
        noAccountPrompt = "Hesabın yok mu?",
        hasAccountPrompt = "Zaten hesabın var mı?",
        strengthWeak = "Zayıf",
        strengthMedium = "Orta",
        strengthStrong = "Güçlü",
        ruleLength = "8+ karakter",
        ruleLetter = "Harf",
        ruleDigit = "Rakam",
        ruleMatch = "Eşleşme",
        securityBadge = "Firebase kimlik doğrulama ile korunur",
        savedAccountsTitle = "Kayıtlı Hesaplar",
        savedAccountsSubtitle = { "Bu cihazda en fazla $it profil kaydedilebilir" },
        removeAccountDesc = "Hesabı listeden kaldır"
    )
}

internal fun isValidAuthUsername(raw: String): Boolean {
    val cleaned = raw.trim().removePrefix("@").trim()
    if (cleaned.length !in 3..30) return false
    if (cleaned == "." || cleaned == ".." || (cleaned.startsWith("__") && cleaned.endsWith("__"))) return false
    return cleaned.all { ch ->
        ch == '_' ||
            ch == '.' ||
            ch.isLetterOrDigit() ||
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt()
    }
}

internal fun isValidAuthEmail(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
}

@Composable
internal fun AuthAuroraHeroBackdrop(
    modifier: Modifier = Modifier,
    bottomFadeColor: Color = MaterialTheme.colorScheme.background,
    showCurveCut: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val infiniteTransition = rememberInfiniteTransition(label = "auth_aurora")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_pulse"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Deep brand gradient foundation for razor-sharp contrast in light & dark modes
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    DeepNavy,
                    PrimaryBlueDark,
                    Color(0xFF1B3568)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Animated radial aurora blobs
        val orb1Center = Offset(
            x = w * (0.18f + 0.08f * cos(drift)),
            y = h * (0.24f + 0.06f * sin(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.52f), Color.Transparent),
                center = orb1Center,
                radius = w * 0.58f * pulse
            ),
            radius = w * 0.58f * pulse,
            center = orb1Center
        )

        val orb2Center = Offset(
            x = w * (0.86f - 0.09f * sin(drift)),
            y = h * (0.28f + 0.08f * cos(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = 0.55f), Color.Transparent),
                center = orb2Center,
                radius = w * 0.54f
            ),
            radius = w * 0.54f,
            center = orb2Center
        )

        val orb3Center = Offset(
            x = w * (0.52f + 0.12f * sin(drift * 0.8f)),
            y = h * (0.72f - 0.05f * cos(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.45f), Color.Transparent),
                center = orb3Center,
                radius = w * 0.62f * pulse
            ),
            radius = w * 0.62f * pulse,
            center = orb3Center
        )

        // Subtle concentric ambient signal rings
        val ringCenter = Offset(w * 0.5f, h * 0.44f)
        val baseRadius = minOf(w, h) * 0.24f
        listOf(1.0f, 1.48f, 2.0f).forEachIndexed { idx, factor ->
            drawCircle(
                color = Color.White.copy(alpha = (0.09f - idx * 0.022f).coerceAtLeast(0.02f)),
                radius = baseRadius * factor * (if (idx == 0) pulse else 1f),
                center = ringCenter,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Delicate ambient sparkle dots
        val dotPositions = listOf(
            0.12f to 0.18f,
            0.24f to 0.58f,
            0.78f to 0.16f,
            0.88f to 0.52f,
            0.35f to 0.12f,
            0.66f to 0.64f
        )
        dotPositions.forEachIndexed { idx, (fx, fy) ->
            val offsetY = sin(drift + idx * 1.1f) * 6.dp.toPx()
            drawCircle(
                color = Color.White.copy(alpha = 0.26f),
                radius = (2.2f + (idx % 2) * 1.3f).dp.toPx(),
                center = Offset(w * fx, h * fy + offsetY)
            )
        }

        // Soft curved bottom cutout blending smoothly into the main scaffold background
        if (showCurveCut) {
            val curveHeight = 42.dp.toPx()
            val path = Path().apply {
                moveTo(0f, h - curveHeight * 0.55f)
                quadraticTo(w * 0.5f, h + curveHeight * 0.6f, w, h - curveHeight * 0.55f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = path, color = bottomFadeColor)
        }
    }
}

@Composable
internal fun AuthGlowEmblem(
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "emblem_glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.56f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size + 26.dp)
                .clip(RoundedCornerShape((size + 26.dp) * 0.31f))
                .background(
                    Brush.radialGradient(
                        listOf(
                            Turquoise.copy(alpha = glowAlpha),
                            PurpleAccent.copy(alpha = glowAlpha * 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(size + 10.dp)
                .clip(RoundedCornerShape((size + 10.dp) * 0.30f))
                .background(Color.White.copy(alpha = 0.14f))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.12f)
                        )
                    ),
                    shape = RoundedCornerShape((size + 10.dp) * 0.30f)
                ),
            contentAlignment = Alignment.Center
        ) {
            ImaChatLogo(size = size)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuthFeatureHighlightsRow(
    copy: AuthLocalizedCopy,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AuthGlassFeaturePill(
            icon = Icons.Rounded.Bolt,
            label = copy.pillInstantChat
        )
        AuthGlassFeaturePill(
            icon = Icons.Rounded.Videocam,
            label = copy.pillVideoCall
        )
        AuthGlassFeaturePill(
            icon = Icons.Rounded.Groups,
            label = copy.pillGroupChat
        )
    }
}

@Composable
private fun AuthGlassFeaturePill(
    icon: ImageVector,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AuthModeSegmentedSwitch(
    isRegisterMode: Boolean,
    loginLabel: String,
    registerLabel: String,
    onSelectLogin: () -> Unit,
    onSelectRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(4.dp)
    ) {
        val segmentWidth = maxWidth / 2
        val indicatorOffset by animateDpAsState(
            targetValue = if (isRegisterMode) segmentWidth else 0.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "auth_tab_indicator"
        )

        // Sliding gradient pill indicator
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = PrimaryBlue.copy(alpha = 0.35f),
                    spotColor = PrimaryBlue.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        if (isRegisterMode) {
                            listOf(PrimaryBlue, PurpleAccent)
                        } else {
                            listOf(PrimaryBlue, Turquoise)
                        }
                    )
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            AuthSwitchSegment(
                label = loginLabel,
                icon = Icons.AutoMirrored.Rounded.Login,
                selected = !isRegisterMode,
                onClick = onSelectLogin,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auth_tab_login")
            )
            AuthSwitchSegment(
                label = registerLabel,
                icon = Icons.Rounded.PersonAdd,
                selected = isRegisterMode,
                onClick = onSelectRegister,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auth_tab_register")
            )
        }
    }
}

@Composable
private fun AuthSwitchSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "auth_tab_color"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AuthStyledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isValidIndicator: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var isFocused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val idleTint = MaterialTheme.colorScheme.onSurfaceVariant
    val iconTint by animateColorAsState(
        targetValue = when {
            isFocused -> primary
            isValidIndicator -> OnlineGreen
            else -> idleTint
        },
        animationSpec = tween(180),
        label = "auth_field_icon_tint"
    )

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = supportingText?.let { text -> { Text(text) } },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = when {
            trailingContent != null -> trailingContent
            isValidIndicator -> {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnlineGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            else -> null
        },
        visualTransformation = visualTransformation,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
            focusedLabelColor = primary,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
            focusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
    )
}

@Composable
internal fun AuthGradientSubmitButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !isLoading) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "cta_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .scale(scale)
            .shadow(
                elevation = if (isLoading) 2.dp else 8.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = gradientColors.first().copy(alpha = 0.45f),
                spotColor = gradientColors.last().copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isLoading) {
                    Brush.horizontalGradient(gradientColors.map { it.copy(alpha = 0.72f) })
                } else {
                    Brush.horizontalGradient(gradientColors)
                }
            )
            .clickable(
                enabled = !isLoading,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Color.White,
                strokeWidth = 2.6.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun AuthFeedbackBanner(
    message: String?,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
        modifier = modifier
    ) {
        val accent = if (isError) MaterialTheme.colorScheme.error else Turquoise
        val container = accent.copy(alpha = if (isError) 0.12f else 0.16f)
        Surface(
            color = container,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircleOutline,
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun PasswordStrengthMeter(
    password: String,
    confirmPassword: String,
    copy: AuthLocalizedCopy,
    modifier: Modifier = Modifier
) {
    val hasLength = password.length >= 8
    val hasLetter = password.any { it.isLetter() }
    val hasDigit = password.any { it.isDigit() }
    val matches = confirmPassword.isNotEmpty() && password == confirmPassword
    val score = listOf(hasLength, hasLetter, hasDigit, matches).count { it }

    val meterColor by animateColorAsState(
        targetValue = when {
            score <= 1 -> MaterialTheme.colorScheme.error
            score == 2 -> WarningAmber
            score == 3 -> PrimaryBlue
            else -> OnlineGreen
        },
        animationSpec = tween(220),
        label = "strength_color"
    )
    val label = when {
        score <= 1 -> copy.strengthWeak
        score <= 3 -> copy.strengthMedium
        else -> copy.strengthStrong
    }

    AnimatedVisibility(
        visible = password.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(4) { index ->
                    val segColor by animateColorAsState(
                        targetValue = if (index < score) meterColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        animationSpec = tween(220),
                        label = "strength_seg_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(segColor)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = meterColor,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RequirementChip(label = copy.ruleLength, met = hasLength, modifier = Modifier.weight(1f))
                RequirementChip(label = copy.ruleLetter, met = hasLetter, modifier = Modifier.weight(1f))
                RequirementChip(label = copy.ruleDigit, met = hasDigit, modifier = Modifier.weight(1f))
                RequirementChip(label = copy.ruleMatch, met = matches, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RequirementChip(
    label: String,
    met: Boolean,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (met) OnlineGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        animationSpec = tween(180),
        label = "req_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (met) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "req_fg"
    )
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (met) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = if (met) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
