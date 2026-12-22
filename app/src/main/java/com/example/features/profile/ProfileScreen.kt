package com.example.features.profile

import android.widget.Toast
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import com.example.features.chat.ChatLinkUtils
import com.example.ui.theme.PrimaryBlue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatRoom
import com.example.core.model.FollowRelation
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.model.UiState
import com.example.core.model.UserAccount
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.core.util.MediaUtils
import com.example.core.util.ProfilePhotoUtils
import com.example.features.status.StatusAuthorGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.ProfilePhotoViewerDialog
import com.example.ui.components.SkeletonListPlaceholder
import com.example.ui.components.TonalActionIconButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.isOfficialVerifiedUsername
import com.example.ui.components.lazyListScrollbar
import com.example.ui.components.verticalScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise

private enum class ProfileSubScreen {
    MAIN, EDIT, FOLLOW_LISTS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profileViewModel: ProfileViewModel,
    availableChats: List<ChatRoom> = emptyList(),
    onSharePostToChat: (ChatRoom, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onSharePostToUser: (PublicProfile, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onShareProfileToChat: (ChatRoom, PublicProfile, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onShareProfileToUser: (PublicProfile, PublicProfile, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onStartChatWithUser: (PublicProfile) -> Unit,
    onCallUser: ((PublicProfile) -> Unit)? = null,
    onChangeUsernameClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdminPanel: (() -> Unit)? = null,
    onOpenAccountSwitcher: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val accountState by profileViewModel.myAccountState.collectAsStateWithLifecycle()
    val directory by profileViewModel.directoryProfiles.collectAsStateWithLifecycle()
    val followers by profileViewModel.myFollowers.collectAsStateWithLifecycle()
    val following by profileViewModel.myFollowing.collectAsStateWithLifecycle()
    val incomingRequests by profileViewModel.incomingRequests.collectAsStateWithLifecycle()
    val outgoingRequests by profileViewModel.outgoingRequests.collectAsStateWithLifecycle()
    val myPosts by profileViewModel.observePostsForUser(
        targetUid = profileViewModel.currentUserId,
        targetPrivate = false,
        isFollowing = true
    ).collectAsStateWithLifecycle(emptyList())

    val profileContext = LocalContext.current
    val profileScope = rememberCoroutineScope()

    var subScreen by rememberSaveable { mutableStateOf(ProfileSubScreen.MAIN) }
    var followListInitialTab by rememberSaveable { mutableStateOf(0) }
    var inspectedUserUid by rememberSaveable { mutableStateOf<String?>(null) }
    var showOwnerRequestsSheet by rememberSaveable { mutableStateOf(false) }
    var showPostComposer by remember { mutableStateOf(false) }
    var draftPostImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var editingPost by remember { mutableStateOf<ProfilePost?>(null) }
    var showOwnEnlargedPhoto by rememberSaveable { mutableStateOf(false) }
    var showOwnProfileShareSheet by remember { mutableStateOf(false) }
    var ownProfileShareTargetKey by remember { mutableStateOf<String?>(null) }
    var ownProfileShareError by remember { mutableStateOf<String?>(null) }

    val postGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            profileScope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    uris.take(6).mapNotNull { uri ->
                        MediaUtils.compressImageUriToDataUrl(
                            context = profileContext,
                            uri = uri,
                            maxDimension = 640,
                            quality = 70,
                            maxBytes = 75_000
                        )
                    }
                }
                if (encoded.isNotEmpty()) {
                    draftPostImages = encoded
                    editingPost = null
                    showPostComposer = true
                } else {
                    Toast.makeText(profileContext, "Fotoğraf yüklenemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (inspectedUserUid != null) {
        val inspectedProfileState by profileViewModel
            .observePublicProfileState(inspectedUserUid!!)
            .collectAsStateWithLifecycle(UiState.Loading)
        when (val st = inspectedProfileState) {
            is UiState.Loading -> {
                SkeletonListPlaceholder(count = 4, modifier = Modifier.fillMaxSize())
                return
            }
            is UiState.Success -> {
                val target = st.data
                if (target != null && !target.accountFrozen) {
                    OtherUserProfileScreen(
                        target = target,
                        profileViewModel = profileViewModel,
                        isFollowing = following.any { it.targetUid == target.uid },
                        isRequested = outgoingRequests.any { it.toUid == target.uid },
                        myFollowingUids = following.map { it.targetUid }.toSet(),
                        availableChats = availableChats,
                        onSharePostToChat = onSharePostToChat,
                        onSharePostToUser = onSharePostToUser,
                        onShareProfileToChat = onShareProfileToChat,
                        onShareProfileToUser = onShareProfileToUser,
                        onInspectUserProfile = { nextUid -> inspectedUserUid = nextUid },
                        onBack = { inspectedUserUid = null },
                        onMessageClick = {
                            inspectedUserUid = null
                            onStartChatWithUser(target)
                        },
                        onCallClick = onCallUser?.let { cb -> { cb(target) } }
                    )
                } else {
                    UserNotFoundProfileScreen(onBack = { inspectedUserUid = null })
                }
                return
            }
            is UiState.Error -> {
                UserNotFoundProfileScreen(onBack = { inspectedUserUid = null })
                return
            }
        }
    }

    when (subScreen) {
        ProfileSubScreen.EDIT -> {
            val account = (accountState as? UiState.Success)?.data
            if (account != null) {
                EditProfileScreen(
                    account = account,
                    onBack = { subScreen = ProfileSubScreen.MAIN },
                    onChangeUsernameClick = onChangeUsernameClick,
                    onSave = { name, bio, website, isPrivate, photoUrl, photoUrls, coverUrl ->
                        profileViewModel.updateProfile(
                            displayName = name,
                            bio = bio,
                            website = website,
                            city = "",
                            birthDate = "",
                            privateAccount = isPrivate,
                            photoUrl = photoUrl,
                            photoUrls = photoUrls,
                            coverUrl = coverUrl
                        ) { subScreen = ProfileSubScreen.MAIN }
                    }
                )
                return
            }
        }
        ProfileSubScreen.FOLLOW_LISTS -> {
            FollowListsScreen(
                initialTab = followListInitialTab,
                profileViewModel = profileViewModel,
                onBack = { subScreen = ProfileSubScreen.MAIN },
                onUserClick = { uid -> inspectedUserUid = uid }
            )
            return
        }
        ProfileSubScreen.MAIN -> Unit
    }

    if (onBack != null) {
        ImeAwareBackHandler { onBack() }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("own_profile_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                        }
                    }
                },
                title = { Text(strings.profileTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(
                        onClick = { showOwnerRequestsSheet = true },
                        modifier = Modifier.testTag("profile_owner_requests_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (incomingRequests.isNotEmpty()) {
                                    Badge(containerColor = PurpleAccent) {
                                        Text(incomingRequests.size.coerceAtMost(99).toString())
                                    }
                                }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = strings.requests,
                                    tint = if (incomingRequests.isNotEmpty()) PrimaryBlue else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    if (onOpenAccountSwitcher != null) {
                        TonalActionIconButton(
                            icon = Icons.Rounded.SwapHoriz,
                            contentDescription = "Hesap Değiştir",
                            onClick = onOpenAccountSwitcher,
                            tint = PrimaryBlue,
                            modifier = Modifier.testTag("profile_account_switcher_button")
                        )
                    }
                    TonalActionIconButton(
                        icon = Icons.Rounded.SettingsSuggest,
                        contentDescription = strings.settingsTitle,
                        onClick = onOpenSettings,
                        tint = PrimaryBlue,
                        modifier = Modifier.testTag("profile_settings_button")
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    postGalleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.testTag("profile_add_post_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = strings.sharePost
                )
            }
        }
    ) { innerPadding ->
        when (val state = accountState) {
            is UiState.Loading -> SkeletonListPlaceholder(count = 4, modifier = Modifier.padding(innerPadding))
            is UiState.Error -> EmptyStateView(
                icon = Icons.Rounded.PersonSearch,
                title = strings.profileTitle,
                subtitle = state.message,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> {
                val account = state.data
                if (account == null) {
                    SkeletonListPlaceholder(count = 3, modifier = Modifier.padding(innerPadding))
                    return@Scaffold
                }
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScrollbar(scrollState)
                        .verticalScroll(scrollState)
                ) {
                    // Cover + Overlapping Instagram-style Ring Avatar
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp)
                                .background(
                                    Brush.linearGradient(listOf(PrimaryBlue, Turquoise, PurpleAccent))
                                )
                        ) {
                            if (account.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = account.coverUrl,
                                    contentDescription = "Kapak fotoğrafı",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .padding(start = 20.dp)
                                .offset(y = 108.dp)
                                .size(98.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .border(
                                    width = 2.5.dp,
                                    brush = Brush.linearGradient(listOf(Turquoise, PrimaryBlue, PurpleAccent)),
                                    shape = CircleShape
                                )
                                .clickable { showOwnEnlargedPhoto = true }
                                .padding(4.dp)
                                .testTag("own_profile_avatar_zoom_button")
                        ) {
                            UserAvatar(
                                photoUrl = account.photoUrl,
                                displayName = account.displayName,
                                size = 90.dp
                            )
                            val ownPhotosCount = ProfilePhotoUtils.normalizeProfilePhotos(account.photoUrl, account.photoUrls).size
                            if (ownPhotosCount > 1) {
                                Surface(
                                    shape = CircleShape,
                                    color = PrimaryBlue,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.background),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = ownPhotosCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showOwnEnlargedPhoto) {
                        ProfilePhotoViewerDialog(
                            photoUrl = account.photoUrl,
                            displayName = account.displayName,
                            username = account.username,
                            photoUrls = account.photoUrls,
                            onDismiss = { showOwnEnlargedPhoto = false }
                        )
                    }

                    Spacer(modifier = Modifier.height(56.dp))

                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = account.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            VerifiedAccountBadge(
                                username = account.username,
                                iconSize = 22.dp,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (account.privateAccount) PurpleAccent.copy(alpha = 0.14f) else Turquoise.copy(alpha = 0.16f),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (account.privateAccount) Icons.Rounded.Lock else Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = if (account.privateAccount) PurpleAccent else Turquoise,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (account.privateAccount) strings.privateLabel else strings.publicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (account.privateAccount) PurpleAccent else Turquoise
                                    )
                                }
                            }
                        }
                        if (onOpenAccountSwitcher != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenAccountSwitcher() }
                                    .padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = "@${account.username}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PrimaryBlue
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Hesap Değiştir",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "@${account.username}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrimaryBlue
                            )
                        }
                        if (account.bio.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val bioContext = LocalContext.current
                            val linkedBio = ChatLinkUtils.buildLinkedMessageText(
                                text = account.bio,
                                linkColor = PrimaryBlue,
                                clickable = true,
                                onOpenUrl = { url -> ChatLinkUtils.openUrlInBrowser(bioContext, url) }
                            )
                            Text(text = linkedBio, style = MaterialTheme.typography.bodyLarge)
                        }

                        if (account.website.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val websiteContext = LocalContext.current
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AssistChip(
                                    onClick = {
                                        ChatLinkUtils.openUrlInBrowser(websiteContext, account.website)
                                    },
                                    label = { Text(account.website) },
                                    leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatColumn(
                                    count = maxOf(account.followersCount.toInt(), followers.size),
                                    label = strings.followers,
                                    onClick = { followListInitialTab = 0; subScreen = ProfileSubScreen.FOLLOW_LISTS }
                                )
                                StatColumn(
                                    count = maxOf(account.followingCount.toInt(), following.size),
                                    label = strings.following,
                                    onClick = { followListInitialTab = 1; subScreen = ProfileSubScreen.FOLLOW_LISTS }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { subScreen = ProfileSubScreen.EDIT },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.editProfile, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    ownProfileShareError = null
                                    showOwnProfileShareSheet = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_share_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paylaş", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (onOpenAdminPanel != null && isOfficialVerifiedUsername(account.username)) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(
                                onClick = onOpenAdminPanel,
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = PrimaryBlue.copy(alpha = 0.11f)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    PrimaryBlue.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_imachat_admin_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@imachat Yönetim Merkezi",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue
                                        )
                                        Text(
                                            text = "Bakım modu ve uygulama dışı bildirim gönderimi",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    VerifiedAccountBadge(username = account.username, iconSize = 16.dp)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    ProfilePostsSection(
                        posts = myPosts,
                        isOwner = true,
                        isPrivateLocked = false,
                        profileViewModel = profileViewModel,
                        availableChats = availableChats,
                        directoryProfiles = directory,
                        onSharePostToChat = onSharePostToChat,
                        onSharePostToUser = onSharePostToUser,
                        onInspectUserProfile = { targetUid -> inspectedUserUid = targetUid },
                        onAddPostClick = {
                            postGalleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onEditPost = { post ->
                            editingPost = post
                            draftPostImages = post.imageUrls
                            showPostComposer = true
                        },
                        onDeletePost = { post ->
                            profileViewModel.deletePost(post.id)
                        }
                    )
                }
            }
        }
    }

    if (showPostComposer) {
        PostComposerSheet(
            initialImages = draftPostImages,
            editingPost = editingPost,
            onDismiss = {
                showPostComposer = false
                editingPost = null
                draftPostImages = emptyList()
            },
            onSave = { title, description, images, hideLikes, hideComments, hideShares, allowComments, allowShare ->
                val currentEdit = editingPost
                if (currentEdit != null) {
                    profileViewModel.updatePost(
                        postId = currentEdit.id,
                        title = title,
                        description = description,
                        imageUrls = images,
                        hideLikeCount = hideLikes,
                        hideCommentCount = hideComments,
                        hideShareCount = hideShares,
                        allowComments = allowComments,
                        allowShare = allowShare
                    ) {
                        showPostComposer = false
                        editingPost = null
                        draftPostImages = emptyList()
                    }
                } else {
                    profileViewModel.createPost(
                        title = title,
                        description = description,
                        imageUrls = images,
                        hideLikeCount = hideLikes,
                        hideCommentCount = hideComments,
                        hideShareCount = hideShares,
                        allowComments = allowComments,
                        allowShare = allowShare
                    ) {
                        showPostComposer = false
                        draftPostImages = emptyList()
                    }
                }
            },
            onDeleteExisting = { postId ->
                profileViewModel.deletePost(postId) {
                    showPostComposer = false
                    editingPost = null
                    draftPostImages = emptyList()
                }
            }
        )
    }

    if (showOwnProfileShareSheet) {
        val ownAccount = (accountState as? UiState.Success)?.data
        if (ownAccount != null) {
            val ownPublic = remember(ownAccount) {
                PublicProfile(
                    uid = ownAccount.uid.ifBlank { profileViewModel.currentUserId },
                    username = ownAccount.username,
                    usernameLower = ownAccount.username.lowercase(),
                    displayName = ownAccount.displayName.ifBlank { ownAccount.username },
                    bio = ownAccount.bio,
                    photoUrl = ownAccount.photoUrl,
                    coverUrl = ownAccount.coverUrl,
                    website = ownAccount.website,
                    privateAccount = ownAccount.privateAccount,
                    allowMessageWithoutFollow = ownAccount.allowMessageWithoutFollow,
                    onlineNow = ownAccount.onlineNow
                )
            }
            ProfileShareSheet(
                profile = ownPublic,
                currentUserId = profileViewModel.currentUserId,
                chats = availableChats,
                directoryProfiles = directory,
                sendingTargetKey = ownProfileShareTargetKey,
                errorMessage = ownProfileShareError,
                onShareToChat = { room, note ->
                    ownProfileShareError = null
                    ownProfileShareTargetKey = "chat_${room.id}"
                    onShareProfileToChat(room, ownPublic, note) { ok, err ->
                        ownProfileShareTargetKey = null
                        if (ok) {
                            showOwnProfileShareSheet = false
                        } else {
                            ownProfileShareError = err ?: "Profil paylaşılamadı."
                        }
                    }
                },
                onShareToUser = { user, note ->
                    ownProfileShareError = null
                    ownProfileShareTargetKey = "user_${user.uid}"
                    onShareProfileToUser(user, ownPublic, note) { ok, err ->
                        ownProfileShareTargetKey = null
                        if (ok) {
                            showOwnProfileShareSheet = false
                        } else {
                            ownProfileShareError = err ?: "Profil paylaşılamadı."
                        }
                    }
                },
                onDismiss = {
                    if (ownProfileShareTargetKey == null) {
                        ownProfileShareError = null
                        showOwnProfileShareSheet = false
                    }
                }
            )
        }
    }

    if (showOwnerRequestsSheet) {
        ModalBottomSheet(onDismissRequest = { showOwnerRequestsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.requests} (${incomingRequests.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (incomingRequests.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Lock,
                        title = strings.requests,
                        subtitle = "-",
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    val reqListState = rememberLazyListState()
                    LazyColumn(
                        state = reqListState,
                        modifier = Modifier
                            .height(300.dp)
                            .lazyListScrollbar(reqListState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(incomingRequests, key = { it.id }) { req ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        UserAvatar(req.fromPhotoUrl, req.fromDisplayName.ifBlank { req.fromUsername }, size = 44.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(req.fromDisplayName.ifBlank { req.fromUsername }, style = MaterialTheme.typography.titleSmall)
                                                VerifiedAccountBadge(username = req.fromUsername, iconSize = 16.dp)
                                            }
                                            Text("@${req.fromUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = { profileViewModel.respondToRequest(req, true) }) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Turquoise)
                                        }
                                        IconButton(onClick = { profileViewModel.respondToRequest(req, false) }) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun StatColumn(count: Int, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = PrimaryBlue
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileScreen(
    account: UserAccount,
    onBack: () -> Unit,
    onChangeUsernameClick: () -> Unit,
    onSave: (String, String, String, Boolean, String?, List<String>, String?) -> Unit
) {
    ImeAwareBackHandler { onBack() }
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(account.displayName) }
    var bio by remember { mutableStateOf(account.bio) }
    var website by remember { mutableStateOf(account.website) }
    var privateAccount by remember { mutableStateOf(account.privateAccount) }
    var profilePhotos by remember(account.uid, account.photoUrl, account.photoUrls) {
        mutableStateOf(ProfilePhotoUtils.normalizeProfilePhotos(account.photoUrl, account.photoUrls))
    }
    var mainPhotoUrl by remember(account.uid, account.photoUrl, account.photoUrls) {
        mutableStateOf(
            ProfilePhotoUtils.normalizeProfilePhotos(account.photoUrl, account.photoUrls).firstOrNull().orEmpty()
        )
    }
    var pendingPhotoSlotIndex by remember { mutableStateOf<Int?>(null) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }
    var newCoverUrl by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val slotTarget = pendingPhotoSlotIndex
        pendingPhotoSlotIndex = null
        if (uri != null) {
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    MediaUtils.compressImageUriToDataUrl(
                        context = context,
                        uri = uri,
                        maxDimension = 512,
                        quality = 70,
                        maxBytes = 140_000
                    )
                }
                if (compressed != null) {
                    val (updatedList, updatedMain) = ProfilePhotoUtils.addOrReplacePhoto(
                        currentPhotos = profilePhotos,
                        currentMainPhotoUrl = mainPhotoUrl,
                        newPhotoUrl = compressed,
                        replaceIndex = slotTarget
                    )
                    profilePhotos = updatedList
                    mainPhotoUrl = updatedMain
                } else {
                    Toast.makeText(context, "Profil fotoğrafı yüklenemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    MediaUtils.compressImageUriToDataUrl(context, uri, 960)
                }
                if (compressed != null) {
                    newCoverUrl = compressed
                } else {
                    Toast.makeText(context, "Kapak fotoğrafı yüklenemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                title = { Text(strings.editProfile) },
                actions = {
                    TextButton(onClick = {
                        onSave(displayName, bio, website, privateAccount, mainPhotoUrl, profilePhotos, newCoverUrl)
                    }) {
                        Text(strings.save, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(PrimaryBlue, Turquoise)))
                    .clickable {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                contentAlignment = Alignment.Center
            ) {
                val cover = newCoverUrl ?: account.coverUrl
                if (cover.isNotBlank()) {
                    AsyncImage(model = cover, contentDescription = "Kapak", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Surface(color = Color.Black.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kapak Fotoğrafını Değiştir", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            var showEditAvatarPreview by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        UserAvatar(
                            photoUrl = mainPhotoUrl,
                            displayName = displayName,
                            size = 62.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    viewerStartIndex = 0
                                    showEditAvatarPreview = true
                                }
                                .testTag("edit_profile_avatar_zoom_button")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Profil Fotoğrafları (${profilePhotos.size}/${ProfilePhotoUtils.MAX_PROFILE_PHOTOS})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "En fazla 3 fotoğraf ekleyebilirsiniz. Bir tanesi ana profil fotoğrafınız olur.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (profilePhotos.size < ProfilePhotoUtils.MAX_PROFILE_PHOTOS) {
                            OutlinedButton(
                                onClick = {
                                    pendingPhotoSlotIndex = null
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_profile_add_photo_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ekle")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (slot in 0 until ProfilePhotoUtils.MAX_PROFILE_PHOTOS) {
                            val photo = profilePhotos.getOrNull(slot)
                            val isMain = photo != null && (photo == mainPhotoUrl || (mainPhotoUrl.isBlank() && slot == 0))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isMain) 2.dp else 1.dp,
                                    color = if (isMain) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(142.dp)
                                    .testTag("profile_photo_slot_$slot")
                            ) {
                                if (photo != null) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                                .clickable {
                                                    viewerStartIndex = slot
                                                    showEditAvatarPreview = true
                                                }
                                        ) {
                                            AsyncImage(
                                                model = photo,
                                                contentDescription = "Profil fotoğrafı ${slot + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (isMain) {
                                                Surface(
                                                    color = PrimaryBlue,
                                                    shape = RoundedCornerShape(bottomEnd = 10.dp),
                                                    modifier = Modifier.align(Alignment.TopStart)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Star,
                                                            contentDescription = null,
                                                            tint = Color(0xFFFDE047),
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = "Ana",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    val (updatedList, updatedMain) = ProfilePhotoUtils.removePhotoAt(
                                                        currentPhotos = profilePhotos,
                                                        currentMainPhotoUrl = mainPhotoUrl,
                                                        index = slot
                                                    )
                                                    profilePhotos = updatedList
                                                    mainPhotoUrl = updatedMain
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .testTag("profile_photo_remove_$slot")
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.6f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Fotoğrafı kaldır",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isMain) {
                                                Surface(
                                                    onClick = {
                                                        pendingPhotoSlotIndex = slot
                                                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = PrimaryBlue.copy(alpha = 0.12f),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(34.dp)
                                                        .minimumInteractiveComponentSize()
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "Değiştir",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = PrimaryBlue,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            } else {
                                                Surface(
                                                    onClick = {
                                                        val (reordered, promoted) = ProfilePhotoUtils.setMainPhotoAt(
                                                            currentPhotos = profilePhotos,
                                                            index = slot
                                                        )
                                                        profilePhotos = reordered
                                                        mainPhotoUrl = promoted
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = PrimaryBlue.copy(alpha = 0.14f),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(34.dp)
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("profile_photo_set_main_$slot")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "Ana Yap",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = PrimaryBlue,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable {
                                                pendingPhotoSlotIndex = null
                                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = "Fotoğraf ekle",
                                                tint = PrimaryBlue,
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Text(
                                                text = "Foto ${slot + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (showEditAvatarPreview) {
                ProfilePhotoViewerDialog(
                    photoUrl = mainPhotoUrl,
                    displayName = displayName.ifBlank { account.displayName },
                    username = account.username,
                    photoUrls = profilePhotos,
                    initialIndex = viewerStartIndex,
                    onDismiss = { showEditAvatarPreview = false }
                )
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Görünen isim") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                onClick = onChangeUsernameClick,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.username, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("@${account.username}", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(strings.edit, color = PrimaryBlue, style = MaterialTheme.typography.labelLarge)
                }
            }
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Biyografi") },
                maxLines = 3,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Default),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = website,
                onValueChange = { website = it },
                label = { Text("Web sitesi") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gizli Hesap", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Gizli hesaplarda takip istekleri onay gerektirir",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = privateAccount, onCheckedChange = { privateAccount = it })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FollowListsScreen(
    initialTab: Int,
    profileViewModel: ProfileViewModel,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit
) {
    ImeAwareBackHandler { onBack() }
    val strings = LocalAppStrings.current
    var tab by rememberSaveable { mutableStateOf(initialTab.coerceIn(0, 1)) }
    val followers by profileViewModel.myFollowers.collectAsStateWithLifecycle()
    val following by profileViewModel.myFollowing.collectAsStateWithLifecycle()
    val directory by profileViewModel.directoryProfiles.collectAsStateWithLifecycle()
    val activeDirectoryUids = remember(directory) {
        directory.filter { !it.accountFrozen }.map { it.uid }.toSet()
    }
    val visibleFollowers = remember(followers, directory, activeDirectoryUids) {
        if (directory.isEmpty()) followers else followers.filter { it.followerUid in activeDirectoryUids }
    }
    val visibleFollowing = remember(following, directory, activeDirectoryUids) {
        if (directory.isEmpty()) following else following.filter { it.targetUid in activeDirectoryUids }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                title = { Text(strings.connections) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("${strings.followers} (${visibleFollowers.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("${strings.following} (${visibleFollowing.size})") })
            }
            Spacer(modifier = Modifier.height(10.dp))
            when (tab) {
                0 -> if (visibleFollowers.isEmpty()) {
                    EmptyStateView(Icons.Rounded.PersonAdd, strings.followers, "-")
                } else {
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().lazyListScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleFollowers, key = { it.id }) { rel ->
                            Surface(
                                onClick = { onUserClick(rel.followerUid) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    UserAvatar(rel.followerPhotoUrl, rel.followerDisplayName.ifBlank { rel.followerUsername }, size = 44.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(rel.followerDisplayName.ifBlank { rel.followerUsername }, style = MaterialTheme.typography.titleSmall)
                                            VerifiedAccountBadge(username = rel.followerUsername, iconSize = 16.dp)
                                        }
                                        Text("@${rel.followerUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> if (visibleFollowing.isEmpty()) {
                    EmptyStateView(Icons.Rounded.PersonSearch, strings.following, "-")
                } else {
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().lazyListScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleFollowing, key = { it.id }) { rel ->
                            Surface(
                                onClick = { onUserClick(rel.targetUid) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(rel.targetPhotoUrl, rel.targetDisplayName.ifBlank { rel.targetUsername }, size = 44.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(rel.targetDisplayName.ifBlank { rel.targetUsername }, style = MaterialTheme.typography.titleSmall)
                                                VerifiedAccountBadge(username = rel.targetUsername, iconSize = 16.dp)
                                            }
                                            Text("@${rel.targetUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    TextButton(onClick = { profileViewModel.unfollow(rel.targetUid) }) {
                                        Text(strings.unfollow)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserNotFoundProfileScreen(
    onBack: () -> Unit
) {
    ImeAwareBackHandler { onBack() }
    val strings = LocalAppStrings.current
    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("user_not_found_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                title = { Text(strings.profileTitle) }
            )
        },
        modifier = Modifier.testTag("user_not_found_screen")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOff,
                            contentDescription = "Kullanıcı bulunamadı",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = "Kullanıcı bulunamadı",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Bu hesap kapatılmış, dondurulmuş veya kalıcı olarak silinmiş olabilir.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onBack,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.back)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherUserProfileScreen(
    target: PublicProfile,
    profileViewModel: ProfileViewModel,
    isFollowing: Boolean,
    isRequested: Boolean,
    myFollowingUids: Set<String>,
    authorStatusGroup: StatusAuthorGroup? = null,
    availableChats: List<ChatRoom> = emptyList(),
    onSharePostToChat: (ChatRoom, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onSharePostToUser: (PublicProfile, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onShareProfileToChat: (ChatRoom, PublicProfile, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onShareProfileToUser: (PublicProfile, PublicProfile, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onOpenStatusGroup: ((StatusAuthorGroup) -> Unit)? = null,
    onInspectUserProfile: (String) -> Unit = {},
    onBack: () -> Unit,
    onMessageClick: () -> Unit,
    onCallClick: (() -> Unit)? = null
) {
    if (target.accountFrozen) {
        UserNotFoundProfileScreen(onBack = onBack)
        return
    }

    ImeAwareBackHandler { onBack() }
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState()
    val directory by profileViewModel.directoryProfiles.collectAsStateWithLifecycle()
    val targetFollowers by profileViewModel.observeOtherFollowers(target.uid, target.privateAccount)
        .collectAsStateWithLifecycle(emptyList())
    val targetFollowing by profileViewModel.observeOtherFollowing(target.uid)
        .collectAsStateWithLifecycle(emptyList())
    val incomingRequests by profileViewModel.incomingRequests.collectAsStateWithLifecycle()
    val pendingIncomingRequest = remember(incomingRequests, target.uid) {
        incomingRequests.firstOrNull { it.fromUid == target.uid }
    }
    var isRespondingToIncomingRequest by remember(target.uid) { mutableStateOf(false) }
    LaunchedEffect(pendingIncomingRequest?.id) {
        isRespondingToIncomingRequest = false
    }

    val activeDirectoryUids = remember(directory) {
        directory.filter { !it.accountFrozen }.map { it.uid }.toSet()
    }
    val visibleTargetFollowers = remember(targetFollowers, directory, activeDirectoryUids) {
        if (directory.isEmpty()) targetFollowers else targetFollowers.filter { it.followerUid in activeDirectoryUids }
    }
    val visibleTargetFollowing = remember(targetFollowing, directory, activeDirectoryUids) {
        if (directory.isEmpty()) targetFollowing else targetFollowing.filter { it.targetUid in activeDirectoryUids }
    }

    val canViewPosts = !target.privateAccount || isFollowing
    val canInspectFollowLists = !target.privateAccount && isFollowing
    val targetPosts by profileViewModel.observePostsForUser(
        targetUid = target.uid,
        targetPrivate = target.privateAccount,
        isFollowing = isFollowing
    ).collectAsStateWithLifecycle(emptyList())
    val mutualFollowersCount = visibleTargetFollowers.count { it.followerUid in myFollowingUids }

    var showReportDialog by remember { mutableStateOf(false) }
    var showFollowListSheet by remember { mutableStateOf(false) }
    var followListSheetTab by remember { mutableIntStateOf(0) }
    var showOtherEnlargedPhoto by rememberSaveable { mutableStateOf(false) }
    var showOtherAvatarMenu by remember { mutableStateOf(false) }
    var showOtherProfileShareSheet by remember { mutableStateOf(false) }
    var otherProfileShareTargetKey by remember { mutableStateOf<String?>(null) }
    var otherProfileShareError by remember { mutableStateOf<String?>(null) }

    val openFollowListsSheet: (Int) -> Unit = { initialTab ->
        when {
            target.privateAccount -> profileViewModel.showFeedback(
                "Gizli hesapların takipçi ve takip edilen listesi görüntülenemez."
            )
            !isFollowing -> profileViewModel.showFeedback(
                "Takipçileri ve takip edilenleri görmek için bu hesabı takip edin."
            )
            else -> {
                followListSheetTab = initialTab
                showFollowListSheet = true
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("other_profile_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("@${target.username}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        VerifiedAccountBadge(username = target.username, iconSize = 18.dp)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            otherProfileShareError = null
                            showOtherProfileShareSheet = true
                        },
                        modifier = Modifier.testTag("other_profile_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Profili Paylaş")
                    }
                    IconButton(onClick = { profileViewModel.blockUser(target); onBack() }) {
                        Icon(Icons.Rounded.Block, contentDescription = strings.block)
                    }
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Rounded.Flag, contentDescription = strings.report)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(Brush.linearGradient(listOf(PrimaryBlue, Turquoise, PurpleAccent)))
            ) {
                if (target.coverUrl.isNotBlank()) {
                    AsyncImage(model = target.coverUrl, contentDescription = "Kapak", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box {
                        UserAvatar(
                            photoUrl = target.photoUrl,
                            displayName = target.displayName,
                            size = 78.dp,
                            isOnline = target.onlineNow,
                            hasUnseenStory = authorStatusGroup?.hasUnseen == true,
                            hasSeenStory = authorStatusGroup != null && !authorStatusGroup.hasUnseen,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    if (authorStatusGroup != null && onOpenStatusGroup != null) {
                                        showOtherAvatarMenu = true
                                    } else {
                                        showOtherEnlargedPhoto = true
                                    }
                                }
                                .testTag("other_profile_avatar_status_ring")
                        )
                        if (authorStatusGroup != null && onOpenStatusGroup != null) {
                            DropdownMenu(
                                expanded = showOtherAvatarMenu,
                                onDismissRequest = { showOtherAvatarMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Profil Fotoğrafını Büyüt") },
                                    onClick = {
                                        showOtherAvatarMenu = false
                                        showOtherEnlargedPhoto = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Durumları Görüntüle (${authorStatusGroup.stories.size})") },
                                    onClick = {
                                        showOtherAvatarMenu = false
                                        onOpenStatusGroup(authorStatusGroup)
                                    }
                                )
                            }
                        }
                    }
                    if (showOtherEnlargedPhoto) {
                        ProfilePhotoViewerDialog(
                            photoUrl = target.photoUrl,
                            displayName = target.displayName,
                            username = target.username,
                            photoUrls = target.photoUrls,
                            onDismiss = { showOtherEnlargedPhoto = false }
                        )
                    }
                    if (authorStatusGroup != null && onOpenStatusGroup != null) {
                        Surface(
                            onClick = { onOpenStatusGroup(authorStatusGroup) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (authorStatusGroup.hasUnseen) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (authorStatusGroup.hasUnseen) PrimaryBlue.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("other_profile_view_status_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = "Durumları görüntüle",
                                    tint = if (authorStatusGroup.hasUnseen) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${authorStatusGroup.stories.size} aktif durum",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (authorStatusGroup.hasUnseen) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = target.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedAccountBadge(
                        username = target.username,
                        iconSize = 22.dp
                    )
                }
                Text("@${target.username}", style = MaterialTheme.typography.bodyMedium, color = PrimaryBlue)
                if (target.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val bioContext = LocalContext.current
                    val linkedBio = ChatLinkUtils.buildLinkedMessageText(
                        text = target.bio,
                        linkColor = PrimaryBlue,
                        clickable = true,
                        onOpenUrl = { url -> ChatLinkUtils.openUrlInBrowser(bioContext, url) }
                    )
                    Text(text = linkedBio, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatColumn(
                            count = if (canInspectFollowLists) visibleTargetFollowers.size else target.followersCount.toInt(),
                            label = strings.followers,
                            onClick = { openFollowListsSheet(0) }
                        )
                        StatColumn(
                            count = if (canInspectFollowLists) visibleTargetFollowing.size else target.followingCount.toInt(),
                            label = strings.following,
                            onClick = { openFollowListsSheet(1) }
                        )
                        StatColumn(
                            count = mutualFollowersCount,
                            label = "Ortak",
                            onClick = { openFollowListsSheet(0) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (pendingIncomingRequest != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PrimaryBlue.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("other_profile_incoming_request_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryBlue.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${target.displayName.ifBlank { "@${target.username}" }} seni takip etmek istiyor",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Takip isteğini onaylayabilir veya reddedebilirsin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (!isRespondingToIncomingRequest) {
                                            isRespondingToIncomingRequest = true
                                            profileViewModel.respondToRequest(pendingIncomingRequest, true) { ok ->
                                                if (!ok) isRespondingToIncomingRequest = false
                                            }
                                        }
                                    },
                                    enabled = !isRespondingToIncomingRequest,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PrimaryBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("other_profile_accept_request_button")
                                ) {
                                    if (isRespondingToIncomingRequest) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Onayla", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (!isRespondingToIncomingRequest) {
                                            isRespondingToIncomingRequest = true
                                            profileViewModel.respondToRequest(pendingIncomingRequest, false) { ok ->
                                                if (!ok) isRespondingToIncomingRequest = false
                                            }
                                        }
                                    },
                                    enabled = !isRespondingToIncomingRequest,
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("other_profile_reject_request_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reddet", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (isFollowing) profileViewModel.unfollow(target.uid)
                            else profileViewModel.followOrRequest(target)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowing || isRequested) MaterialTheme.colorScheme.surfaceVariant else PrimaryBlue,
                            contentColor = if (isFollowing || isRequested) MaterialTheme.colorScheme.onSurface else Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            when {
                                isFollowing -> strings.unfollow
                                isRequested -> strings.requestedBtn
                                target.privateAccount -> strings.sendFollowRequest
                                else -> strings.follow
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = onMessageClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.sendMessage)
                    }
                    if (onCallClick != null) {
                        Surface(
                            onClick = onCallClick,
                            shape = RoundedCornerShape(14.dp),
                            color = Turquoise.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Turquoise.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("other_profile_call_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Sesli Ara",
                                    tint = Turquoise,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            ProfilePostsSection(
                posts = if (canViewPosts) targetPosts else emptyList(),
                isOwner = false,
                isPrivateLocked = !canViewPosts,
                profileViewModel = profileViewModel,
                availableChats = availableChats,
                directoryProfiles = directory,
                onSharePostToChat = onSharePostToChat,
                onSharePostToUser = onSharePostToUser,
                onInspectUserProfile = onInspectUserProfile,
                onAddPostClick = {},
                onEditPost = {},
                onDeletePost = {}
            )
        }
    }

    if (showFollowListSheet && canInspectFollowLists) {
        OtherUserFollowListsSheet(
            targetUsername = target.username,
            initialTab = followListSheetTab,
            followers = visibleTargetFollowers,
            following = visibleTargetFollowing,
            onSelectUser = { selectedUid ->
                showFollowListSheet = false
                if (selectedUid != profileViewModel.currentUserId) {
                    onInspectUserProfile(selectedUid)
                }
            },
            onDismiss = { showFollowListSheet = false }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("Spam") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text(strings.report) },
            text = {
                Column {
                    ImeDismissOnBackEffect()
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(strings.report) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    profileViewModel.report(target.uid, "USER", reason, "")
                    showReportDialog = false
                }) { Text(strings.send) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showOtherProfileShareSheet) {
        ProfileShareSheet(
            profile = target,
            currentUserId = profileViewModel.currentUserId,
            chats = availableChats,
            directoryProfiles = directory,
            sendingTargetKey = otherProfileShareTargetKey,
            errorMessage = otherProfileShareError,
            onShareToChat = { room, note ->
                otherProfileShareError = null
                otherProfileShareTargetKey = "chat_${room.id}"
                onShareProfileToChat(room, target, note) { ok, err ->
                    otherProfileShareTargetKey = null
                    if (ok) {
                        showOtherProfileShareSheet = false
                    } else {
                        otherProfileShareError = err ?: "Profil paylaşılamadı."
                    }
                }
            },
            onShareToUser = { user, note ->
                otherProfileShareError = null
                otherProfileShareTargetKey = "user_${user.uid}"
                onShareProfileToUser(user, target, note) { ok, err ->
                    otherProfileShareTargetKey = null
                    if (ok) {
                        showOtherProfileShareSheet = false
                    } else {
                        otherProfileShareError = err ?: "Profil paylaşılamadı."
                    }
                }
            },
            onDismiss = {
                if (otherProfileShareTargetKey == null) {
                    otherProfileShareError = null
                    showOtherProfileShareSheet = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OtherUserFollowListsSheet(
    targetUsername: String,
    initialTab: Int,
    followers: List<FollowRelation>,
    following: List<FollowRelation>,
    onSelectUser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "@$targetUsername • ${strings.connections}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.followers} (${followers.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.following} (${following.size})") }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            val listState = rememberLazyListState()
            if (selectedTab == 0) {
                if (followers.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.PersonAdd,
                        title = strings.followers,
                        subtitle = "Henüz aktif takipçi yok.",
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .lazyListScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(followers, key = { it.id }) { rel ->
                            Surface(
                                onClick = { onSelectUser(rel.followerUid) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        rel.followerPhotoUrl,
                                        rel.followerDisplayName.ifBlank { rel.followerUsername },
                                        size = 42.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                rel.followerDisplayName.ifBlank { rel.followerUsername },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            VerifiedAccountBadge(username = rel.followerUsername, iconSize = 15.dp)
                                        }
                                        Text(
                                            "@${rel.followerUsername}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (following.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.PersonSearch,
                        title = strings.following,
                        subtitle = "Henüz takip edilen aktif hesap yok.",
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .lazyListScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(following, key = { it.id }) { rel ->
                            Surface(
                                onClick = { onSelectUser(rel.targetUid) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        rel.targetPhotoUrl,
                                        rel.targetDisplayName.ifBlank { rel.targetUsername },
                                        size = 42.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                rel.targetDisplayName.ifBlank { rel.targetUsername },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            VerifiedAccountBadge(username = rel.targetUsername, iconSize = 15.dp)
                                        }
                                        Text(
                                            "@${rel.targetUsername}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
