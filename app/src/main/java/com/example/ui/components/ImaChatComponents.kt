package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.Channel
import com.example.core.model.isOfficialImaChatChannel
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import com.example.ui.theme.VerifiedBlueDark
import com.example.ui.theme.VerifiedBlueLight
import java.util.Locale as JavaLocale

@Composable
fun ImaChatLogo(
    size: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Turquoise, PrimaryBlue, PurpleAccent)
                )
            )
            .padding(2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape((size - 5.dp) * 0.27f),
            shadowElevation = 4.dp,
            color = Color.Transparent
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Turquoise, PrimaryBlue, PurpleAccent)
                        )
                    )
                    .padding(size * 0.10f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_owl_fg),
                    contentDescription = "İmaChat Logosu",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun ImaChatHeaderLogo(
    modifier: Modifier = Modifier
) {
    val celebrationBadge = androidx.compose.runtime.remember(
        com.example.features.chat.rememberTodaySpecialDayKey()
    ) {
        com.example.core.util.SpecialDayResolver.todayHeaderBadge()
    }
    val ringColors = if (celebrationBadge?.second == com.example.core.util.SpecialDayKind.NEW_YEAR) {
        listOf(
            com.example.ui.theme.SnowIcePrimaryLight,
            com.example.ui.theme.NewYearGoldDark,
            com.example.ui.theme.SnowFrostCyanLight
        )
    } else {
        listOf(Turquoise, PrimaryBlue, PurpleAccent)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(
                    width = if (celebrationBadge != null) 2.dp else 1.5.dp,
                    brush = Brush.linearGradient(ringColors),
                    shape = CircleShape
                )
                .padding(1.5.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Turquoise, PrimaryBlue, PurpleAccent)
                    )
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_owl_fg),
                contentDescription = "İmaChat",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "İmaChat",
            style = MaterialTheme.typography.headlineSmall.merge(
                TextStyle(
                    brush = Brush.linearGradient(
                        if (celebrationBadge != null) {
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        } else {
                            listOf(PrimaryBlue, Turquoise, PurpleAccent)
                        }
                    )
                )
            ),
            fontWeight = FontWeight.ExtraBold
        )
        if (celebrationBadge != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(
                    0.8.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ),
                modifier = Modifier.testTag("header_celebration_badge")
            ) {
                Text(
                    text = celebrationBadge.first,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun GradientIconBadge(
    icon: ImageVector,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp = 14.dp,
    contentDescription: String? = null
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(gradientColors))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.24f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

fun isOfficialVerifiedUsername(username: String?): Boolean {
    val normalized = username
        ?.trim()
        ?.removePrefix("@")
        ?.lowercase(JavaLocale.ROOT)
        ?: return false
    return normalized == "imachat"
}

@Composable
fun VerifiedAccountBadge(
    username: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    forceDarkSurface: Boolean = false
) {
    if (!isOfficialVerifiedUsername(username)) return

    val strings = LocalAppStrings.current
    val isDark = forceDarkSurface || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val badgeBlue = if (isDark) VerifiedBlueDark else VerifiedBlueLight
    val pillBackground = if (isDark) {
        VerifiedBlueDark.copy(alpha = 0.18f)
    } else {
        VerifiedBlueLight.copy(alpha = 0.12f)
    }
    var expanded by rememberSaveable(username) { mutableStateOf(false) }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 3.dp, vertical = 2.dp)
            .testTag("verified_official_badge"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Verified,
            contentDescription = strings.verifiedOfficialAccount,
            tint = badgeBlue,
            modifier = Modifier.size(iconSize)
        )
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(5.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = pillBackground
                ) {
                    Text(
                        text = strings.verifiedOfficialAccount,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeBlue,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelAvatar(
    channel: Channel?,
    size: Dp = 48.dp,
    overridePhotoUrl: String? = null,
    modifier: Modifier = Modifier
) {
    val effectivePhoto = overridePhotoUrl ?: channel?.photoUrl.orEmpty()
    if (effectivePhoto.isBlank() && channel?.isOfficialImaChatChannel() == true) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Turquoise, PrimaryBlue, PurpleAccent)
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(Turquoise, PrimaryBlue)),
                    shape = CircleShape
                )
                .padding((size * 0.13f).coerceAtLeast(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_owl_fg),
                contentDescription = channel.name.ifBlank { "İmaChat Kanalı" },
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        UserAvatar(
            photoUrl = effectivePhoto,
            displayName = channel?.name?.ifBlank { "K" } ?: "K",
            size = size,
            modifier = modifier
        )
    }
}

@Composable
fun TonalActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

fun Modifier.verticalScrollbar(
    scrollState: ScrollState,
    width: Dp = 4.dp,
    color: Color = PrimaryBlue
): Modifier = composed {
    val alpha by animateFloatAsState(
        targetValue = if (scrollState.isScrollInProgress) 0.85f else if (scrollState.maxValue > 0) 0.36f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "vertical_scrollbar_alpha"
    )
    drawWithContent {
        drawContent()
        val maxScroll = scrollState.maxValue.toFloat()
        if (maxScroll > 0f && alpha > 0.01f) {
            val viewHeight = size.height
            val contentHeight = viewHeight + maxScroll
            val barWidth = width.toPx()
            val trackPadding = 3.dp.toPx()
            val maxThumbHeight = viewHeight * 0.65f
            if (viewHeight <= 16f || maxThumbHeight <= 4f) return@drawWithContent
            val minThumbHeight = 32.dp.toPx().coerceAtMost(maxThumbHeight)
            val thumbHeight = ((viewHeight / contentHeight) * viewHeight).coerceIn(minThumbHeight, maxThumbHeight)
            val progress = (scrollState.value / maxScroll).coerceIn(0f, 1f)
            val thumbTop = (progress * (viewHeight - thumbHeight)).coerceIn(0f, (viewHeight - thumbHeight).coerceAtLeast(0f))
            val x = size.width - barWidth - trackPadding
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            drawRoundRect(
                color = color.copy(alpha = alpha * 0.20f),
                topLeft = Offset(x, 4.dp.toPx()),
                size = Size(barWidth, (viewHeight - 8.dp.toPx()).coerceAtLeast(0f)),
                cornerRadius = radius
            )
            drawRoundRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(x, thumbTop),
                size = Size(barWidth, thumbHeight),
                cornerRadius = radius
            )
        }
    }
}

fun Modifier.lazyListScrollbar(
    listState: LazyListState,
    width: Dp = 4.dp,
    color: Color = PrimaryBlue
): Modifier = composed {
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    val alpha by animateFloatAsState(
        targetValue = if (listState.isScrollInProgress) 0.85f else if (canScroll) 0.36f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "lazy_scrollbar_alpha"
    )
    drawWithContent {
        drawContent()
        val layoutInfo = listState.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        val visibleItems = layoutInfo.visibleItemsInfo
        if (totalItems > 0 && visibleItems.isNotEmpty() && canScroll && alpha > 0.01f) {
            val viewHeight = size.height
            val barWidth = width.toPx()
            val trackPadding = 3.dp.toPx()
            val maxThumbHeight = viewHeight * 0.65f
            if (viewHeight <= 16f || maxThumbHeight <= 4f) return@drawWithContent
            val avgItemHeight = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
            val estimatedTotalHeight = (avgItemHeight * totalItems).coerceAtLeast(viewHeight + 1f)
            val minThumbHeight = 32.dp.toPx().coerceAtMost(maxThumbHeight)
            val thumbHeight = ((viewHeight / estimatedTotalHeight) * viewHeight).coerceIn(minThumbHeight, maxThumbHeight)

            val firstIdx = listState.firstVisibleItemIndex.toFloat()
            val firstOffsetFraction = if (visibleItems.first().size > 0) {
                listState.firstVisibleItemScrollOffset.toFloat() / visibleItems.first().size.toFloat()
            } else 0f
            val visibleCount = visibleItems.size.toFloat()
            val maxIndex = (totalItems - visibleCount).coerceAtLeast(1f)
            val progress = ((firstIdx + firstOffsetFraction) / maxIndex).coerceIn(0f, 1f)
            val thumbTop = (progress * (viewHeight - thumbHeight)).coerceIn(0f, (viewHeight - thumbHeight).coerceAtLeast(0f))
            val x = size.width - barWidth - trackPadding
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            drawRoundRect(
                color = color.copy(alpha = alpha * 0.20f),
                topLeft = Offset(x, 4.dp.toPx()),
                size = Size(barWidth, (viewHeight - 8.dp.toPx()).coerceAtLeast(0f)),
                cornerRadius = radius
            )
            drawRoundRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(x, thumbTop),
                size = Size(barWidth, thumbHeight),
                cornerRadius = radius
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    currentLanguage: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIconBadge(
                    icon = Icons.Rounded.Language,
                    gradientColors = listOf(PrimaryBlue, Turquoise),
                    size = 38.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(strings.chooseLanguage, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AppLanguage.entries) { lang ->
                    val selected = lang == currentLanguage
                    Surface(
                        onClick = {
                            onSelect(lang)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(lang.flagEmoji, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = lang.nativeName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = com.example.ui.theme.PlusJakartaSansFamily
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (lang == AppLanguage.MICE) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "MİCE",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = com.example.ui.theme.MiceFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun UserAvatar(
    photoUrl: String?,
    displayName: String,
    size: Dp = 48.dp,
    isOnline: Boolean = false,
    hasUnseenStory: Boolean = false,
    hasSeenStory: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initials = displayName
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase(JavaLocale.getDefault()) }
        .ifEmpty { "İ" }

    val hasAnyStoryRing = hasUnseenStory || hasSeenStory
    val ringModifier = when {
        hasUnseenStory -> Modifier
            .border(
                width = 3.dp,
                brush = Brush.linearGradient(
                    listOf(Color(0xFF00E5FF), Color(0xFF10B981), PurpleAccent, Color(0xFFF43F5E))
                ),
                shape = CircleShape
            )
            .padding(3.5.dp)
        hasSeenStory -> Modifier
            .border(
                width = 2.2.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
                shape = CircleShape
            )
            .padding(3.5.dp)
        else -> Modifier
    }

    Box(modifier = modifier.size(size + if (hasAnyStoryRing) 6.dp else 0.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(ringModifier)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            PrimaryBlue.copy(alpha = 0.88f),
                            Turquoise.copy(alpha = 0.92f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "$displayName profil fotoğrafı",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.28f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(OnlineGreen)
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            PrimaryBlue.copy(alpha = 0.16f),
                            Turquoise.copy(alpha = 0.18f),
                            PurpleAccent.copy(alpha = 0.16f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            GradientIconBadge(
                icon = icon,
                gradientColors = listOf(PrimaryBlue, Turquoise, PurpleAccent),
                size = 64.dp,
                iconSize = 32.dp,
                cornerRadius = 20.dp
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onActionClick,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun SkeletonListPlaceholder(count: Int = 5, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        repeat(count) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}
