package com.example.features.chat

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatMessage
import com.example.core.model.MessageType
import com.example.core.util.DateFormatUtils
import com.example.core.util.LocationHelper
import com.example.core.util.LocationSearchResult
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LocationShareMode {
    CURRENT, LIVE, SEARCH
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocationPickerSheet(
    onDismiss: () -> Unit,
    onShareLocation: (
        latitude: Double,
        longitude: Double,
        title: String,
        address: String,
        isLive: Boolean,
        durationMinutes: Int?
    ) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(LocationShareMode.CURRENT) }
    // null = Süresiz (Unlimited), otherwise minutes (15, 60, 480)
    var selectedDurationMinutes by remember { mutableStateOf<Int?>(null) }

    var hasPermission by remember { mutableStateOf(LocationHelper.hasLocationPermission(context)) }
    var isLoadingDeviceLoc by remember { mutableStateOf(false) }
    var deviceLocation by remember { mutableStateOf<LocationSearchResult?>(null) }
    var deviceLocationError by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<LocationSearchResult>>(emptyList()) }
    var selectedSearchPlace by remember { mutableStateOf<LocationSearchResult?>(null) }
    var searchError by remember { mutableStateOf<String?>(null) }

    fun fetchDeviceLocation() {
        scope.launch {
            isLoadingDeviceLoc = true
            deviceLocationError = null
            val res = LocationHelper.getCurrentLocation(context)
            deviceLocation = res
            if (res == null) {
                deviceLocationError = "Konum alınamadı. Konum servisinin açık olduğundan emin olun veya 'Konum Ara' sekmesini kullanın."
            }
            isLoadingDeviceLoc = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            LocationHelper.hasLocationPermission(context)
        hasPermission = granted
        if (granted) {
            fetchDeviceLocation()
        }
    }

    LaunchedEffect(mode, hasPermission) {
        if ((mode == LocationShareMode.CURRENT || mode == LocationShareMode.LIVE) &&
            hasPermission &&
            deviceLocation == null &&
            !isLoadingDeviceLoc
        ) {
            fetchDeviceLocation()
        }
        if (mode == LocationShareMode.LIVE && selectedDurationMinutes == null) {
            selectedDurationMinutes = 60
        }
    }

    LaunchedEffect(searchQuery, mode) {
        if (mode != LocationShareMode.SEARCH) return@LaunchedEffect
        val trimmed = searchQuery.trim()
        if (trimmed.length < 2) {
            searchResults = emptyList()
            searchError = null
            return@LaunchedEffect
        }
        delay(350L)
        isSearching = true
        searchError = null
        val list = LocationHelper.searchLocations(context, trimmed)
        searchResults = list
        if (list.isEmpty()) {
            searchError = "Eşleşen konum bulunamadı."
        }
        isSearching = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        properties = imeAwareModalSheetProperties()
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            Text(
                text = strings.shareLocation,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Mode selector row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LocationModePill(
                    selected = mode == LocationShareMode.CURRENT,
                    icon = Icons.Rounded.MyLocation,
                    label = strings.currentLocation,
                    onClick = { mode = LocationShareMode.CURRENT },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("location_mode_current")
                )
                LocationModePill(
                    selected = mode == LocationShareMode.LIVE,
                    icon = Icons.Rounded.ShareLocation,
                    label = strings.liveLocation,
                    onClick = { mode = LocationShareMode.LIVE },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("location_mode_live")
                )
                LocationModePill(
                    selected = mode == LocationShareMode.SEARCH,
                    icon = Icons.Rounded.TravelExplore,
                    label = strings.searchLocation,
                    onClick = { mode = LocationShareMode.SEARCH },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("location_mode_search")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (mode == LocationShareMode.CURRENT || mode == LocationShareMode.LIVE) {
                if (!hasPermission) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Konumunuzu paylaşmak için konum izni gerekli.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("request_location_permission_button")
                            ) {
                                Text("Konum İzni Ver")
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (mode == LocationShareMode.LIVE) {
                                                    Turquoise.copy(alpha = 0.16f)
                                                } else {
                                                    PrimaryBlue.copy(alpha = 0.14f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (mode == LocationShareMode.LIVE) {
                                                Icons.Rounded.ShareLocation
                                            } else {
                                                Icons.Rounded.MyLocation
                                            },
                                            contentDescription = null,
                                            tint = if (mode == LocationShareMode.LIVE) Turquoise else PrimaryBlue
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isLoadingDeviceLoc) {
                                                "Konum alınıyor..."
                                            } else {
                                                deviceLocation?.title ?: if (mode == LocationShareMode.LIVE) {
                                                    strings.liveLocation
                                                } else {
                                                    strings.currentLocation
                                                }
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = deviceLocation?.address ?: deviceLocationError ?: ""
                                        if (sub.isNotBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (deviceLocationError != null && deviceLocation == null) {
                                                    ErrorRed
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (isLoadingDeviceLoc) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    IconButton(onClick = { fetchDeviceLocation() }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Konumu Yenile",
                                            tint = PrimaryBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchLocationHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                searchResults = emptyList()
                                selectedSearchPlace = null
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.close)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_location_input")
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (isSearching) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Konumlar aranıyor...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (searchError != null && searchResults.isEmpty()) {
                    Text(
                        text = searchError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                if (searchResults.isNotEmpty()) {
                    val searchListState = rememberLazyListState()
                    LazyColumn(
                        state = searchListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                            .lazyListScrollbar(searchListState),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(searchResults) { place ->
                            val isSelected = selectedSearchPlace == place
                            Surface(
                                onClick = { selectedSearchPlace = place },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    PrimaryBlue.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = if (isSelected) BorderStroke(1.2.dp, PrimaryBlue) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = if (isSelected) PrimaryBlue else Turquoise,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = place.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = place.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.locationDuration,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            val durationOptions: List<Pair<Int?, String>> = listOf(
                null to strings.durationUnlimited,
                15 to strings.duration15Min,
                60 to strings.duration1Hour,
                480 to strings.duration8Hours
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                durationOptions.forEach { (mins, label) ->
                    val selected = selectedDurationMinutes == mins
                    FilterChip(
                        selected = selected,
                        onClick = { selectedDurationMinutes = mins },
                        label = { Text(label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mins == null) Icons.Rounded.AllInclusive else Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue.copy(alpha = 0.16f),
                            selectedLabelColor = PrimaryBlue,
                            selectedLeadingIconColor = PrimaryBlue
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val chosenPlace = when (mode) {
                LocationShareMode.SEARCH -> selectedSearchPlace
                LocationShareMode.CURRENT, LocationShareMode.LIVE -> deviceLocation
            }
            val isLive = mode == LocationShareMode.LIVE

            Button(
                onClick = {
                    val loc = chosenPlace ?: return@Button
                    val title = if (isLive) strings.liveLocation else loc.title
                    onShareLocation(
                        loc.latitude,
                        loc.longitude,
                        title,
                        loc.address,
                        isLive,
                        selectedDurationMinutes
                    )
                    onDismiss()
                },
                enabled = chosenPlace != null,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_location_confirm_button")
            ) {
                Icon(
                    imageVector = if (isLive) Icons.Rounded.ShareLocation else Icons.Rounded.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.shareLocation, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun LocationModePill(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            PrimaryBlue.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.4.dp else 0.8.dp,
            color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.height(64.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LocationMessageCard(
    message: ChatMessage,
    isMine: Boolean,
    contentColor: Color,
    onOpenMap: (Double, Double, String) -> Unit,
    onStopLiveLocation: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val expiresAtMs = message.locationExpiresAt?.toDate()?.time
    LaunchedEffect(message.id, expiresAtMs, message.locationActive) {
        if (expiresAtMs != null && message.locationActive) {
            while (nowMs < expiresAtMs) {
                delay(20_000L)
                nowMs = System.currentTimeMillis()
            }
        }
    }

    val isExpired = expiresAtMs != null && nowMs >= expiresAtMs
    val isLiveCurrentlyActive = message.locationLive && message.locationActive && !isExpired
    val remainingMin = expiresAtMs?.let { ((it - nowMs) / 60_000L).coerceAtLeast(0L) }
    val lat = message.locationLat
    val lng = message.locationLng

    Column(modifier = Modifier.fillMaxWidth()) {
        // Stylized mini-map header card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isDark) Color(0xFF132238) else Color(0xFFE7F2FE),
            border = BorderStroke(
                width = 1.dp,
                color = if (isLiveCurrentlyActive) Turquoise.copy(alpha = 0.7f) else contentColor.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(138.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = !isExpired && lat != null && lng != null) {
                    if (lat != null && lng != null) {
                        onOpenMap(lat, lng, message.locationTitle.ifBlank { strings.location })
                    }
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val mapBg = if (isDark) Color(0xFF102033) else Color(0xFFEAF4FF)
                val gridColor = if (isDark) Color.White.copy(alpha = 0.08f) else PrimaryBlue.copy(alpha = 0.10f)
                val roadColor = if (isDark) Color(0xFF213A58) else Color.White

                val pulseTransition = rememberInfiniteTransition(label = "live_loc_pulse")
                val pulseRadius by pulseTransition.animateFloat(
                    initialValue = 18f,
                    targetValue = 52f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulse_radius"
                )
                val pulseAlpha by pulseTransition.animateFloat(
                    initialValue = 0.45f,
                    targetValue = 0.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulse_alpha"
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(mapBg)
                    val step = size.width / 6f
                    var x = 0f
                    while (x < size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                        y += step
                    }
                    // Diagonal stylized avenues
                    drawLine(
                        color = roadColor,
                        start = Offset(0f, size.height * 0.72f),
                        end = Offset(size.width, size.height * 0.25f),
                        strokeWidth = 10f
                    )
                    drawLine(
                        color = roadColor,
                        start = Offset(size.width * 0.22f, 0f),
                        end = Offset(size.width * 0.68f, size.height),
                        strokeWidth = 7f
                    )

                    val center = Offset(size.width / 2f, size.height / 2f)
                    if (isLiveCurrentlyActive) {
                        drawCircle(
                            color = Turquoise.copy(alpha = pulseAlpha),
                            radius = pulseRadius,
                            center = center
                        )
                    }
                    drawCircle(
                        color = if (isExpired) Color.Gray else if (message.locationLive) Turquoise else PrimaryBlue,
                        radius = 16f,
                        center = center
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 6f,
                        center = center
                    )
                }

                // Status badge top-start
                val badgeText = when {
                    isExpired -> strings.locationExpired
                    isLiveCurrentlyActive -> if (remainingMin != null) {
                        "CANLI • ${remainingMin} dk"
                    } else {
                        "CANLI • ${strings.durationUnlimited}"
                    }
                    message.locationLive -> "Canlı konum sona erdi"
                    remainingMin != null -> "Süreli • ${remainingMin} dk"
                    else -> strings.durationUnlimited
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isExpired || (message.locationLive && !message.locationActive) -> Color.Black.copy(alpha = 0.62f)
                        isLiveCurrentlyActive -> Turquoise
                        else -> PrimaryBlue
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (!isExpired && lat != null && lng != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.52f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = strings.openInMaps,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = strings.openInMaps,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = message.locationTitle.ifBlank { strings.location },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
        if (!isExpired && message.locationAddress.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = message.locationAddress,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else if (isExpired) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = strings.locationExpired,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.72f)
            )
        }

        if (isMine && message.locationLive && isLiveCurrentlyActive) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onStopLiveLocation,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOff,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.stopSharing, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesSheet(
    starredMessages: List<ChatMessage>,
    resolveSenderPhoto: (String) -> String?,
    onDismiss: () -> Unit,
    onJumpToMessage: (ChatMessage) -> Unit,
    onUnstarMessage: (ChatMessage) -> Unit
) {
    val strings = LocalAppStrings.current
    val listState = rememberLazyListState()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${strings.starredMessages} (${starredMessages.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (starredMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.StarOutline,
                        title = strings.starredMessages,
                        subtitle = strings.noStarredMessages
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .lazyListScrollbar(listState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(starredMessages.asReversed(), key = { it.id }) { msg ->
                        val preview = when {
                            msg.deletedForEveryone -> "Bu mesaj silindi"
                            msg.text.isNotBlank() -> msg.text
                            msg.messageType == MessageType.IMAGE.name -> "📷 Fotoğraf"
                            msg.messageType == MessageType.VIDEO.name -> "🎥 Video"
                            msg.messageType == MessageType.AUDIO.name -> "🎤 Sesli mesaj"
                            msg.messageType == MessageType.FILE.name -> "📎 ${msg.mediaName.ifBlank { "Dosya" }}"
                            msg.messageType == MessageType.POLL.name -> "📊 ${msg.pollQuestion}"
                            msg.messageType == MessageType.LOCATION.name -> "📍 ${msg.locationTitle.ifBlank { strings.location }}"
                            msg.messageType == MessageType.GIF.name -> "🎞️ GIF"
                            msg.messageType == MessageType.STATUS_SHARE.name -> "📖 Paylaşılan durum"
                            msg.messageType == MessageType.STATUS_REPLY.name -> "💬 Durum yanıtı"
                            msg.messageType == MessageType.POST_SHARE.name -> "🖼️ Paylaşılan gönderi"
                            msg.messageType == MessageType.PROFILE_SHARE.name -> "👤 Paylaşılan profil"
                            msg.messageType == MessageType.CALL.name -> "📞 ${msg.text.ifBlank { "Sesli arama" }}"
                            else -> ""
                        }
                        Surface(
                            onClick = { onJumpToMessage(msg) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    photoUrl = resolveSenderPhoto(msg.senderId),
                                    displayName = msg.senderName,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = DateFormatUtils.formatChatListTime(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = preview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onUnstarMessage(msg) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = strings.unstarMessage,
                                        tint = Color(0xFFF59E0B)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(strings.close)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
