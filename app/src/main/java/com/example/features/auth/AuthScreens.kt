package com.example.features.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.verticalScrollbar
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val strings = LocalAppStrings.current
    val logoScale = remember { Animatable(0.32f) }
    val logoAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleScale = remember { Animatable(0.90f) }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
        }
        logoScale.animateTo(
            targetValue = 1.07f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
        launch {
            titleAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        }
        launch {
            titleScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
        delay(550)
        onFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AuthAuroraHeroBackdrop(
            modifier = Modifier.fillMaxSize(),
            showCurveCut = false
        )
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthGlowEmblem(
                size = 116.dp,
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .scale(titleScale.value)
                    .alpha(titleAlpha.value)
            )
        }
    }
}

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    savedAccounts: List<SavedAccountEntry> = emptyList(),
    currentLanguage: AppLanguage = AppLanguage.TR,
    onSelectLanguage: (AppLanguage) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val copy = remember(currentLanguage) { authLocalizedCopy(currentLanguage) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var showForgotDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
                .imePadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Full-bleed atmospheric aurora hero header layered behind the overlapping form card
            Box(modifier = Modifier.fillMaxWidth()) {
                AuthAuroraHeroBackdrop(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(396.dp),
                    bottomFadeColor = MaterialTheme.colorScheme.background,
                    showCurveCut = true
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Top bar: brand pulse chip + glass language selector pill
                    Row(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(Turquoise, RoundedCornerShape(50))
                                )
                                Text(
                                    text = strings.appName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            onClick = { showLanguageSheet = true },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.testTag("auth_language_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Language,
                                    contentDescription = strings.language,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${currentLanguage.flagEmoji} ${currentLanguage.nativeName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    AuthGlowEmblem(size = 74.dp)

                    Spacer(modifier = Modifier.height(10.dp))

                    AnimatedContent(
                        targetState = isRegisterMode,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically { it / 4 }) togetherWith
                                (fadeOut(tween(150)) + slideOutVertically { -it / 4 })
                        },
                        label = "auth_hero_title"
                    ) { register ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (register) copy.registerWelcomeTitle else copy.loginWelcomeTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (register) strings.registerSubtitle else strings.loginSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.86f),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 360.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    AuthFeatureHighlightsRow(
                        copy = copy,
                        modifier = Modifier.widthIn(max = 460.dp)
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Overlapping elevated form card sits cleanly over the curved hero bottom edge
                    Column(
                        modifier = Modifier
                            .widthIn(max = 500.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                PrimaryBlue.copy(alpha = 0.24f),
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        AuthModeSegmentedSwitch(
                            isRegisterMode = isRegisterMode,
                            loginLabel = strings.login,
                            registerLabel = strings.register,
                            onSelectLogin = {
                                isRegisterMode = false
                                viewModel.clearMessages()
                            },
                            onSelectRegister = {
                                isRegisterMode = true
                                viewModel.clearMessages()
                            }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        AuthFeedbackBanner(
                            message = state.errorMessage,
                            isError = true,
                            onDismiss = { viewModel.clearMessages() }
                        )
                        AuthFeedbackBanner(
                            message = state.infoMessage,
                            isError = false,
                            onDismiss = { viewModel.clearMessages() }
                        )

                        AnimatedContent(
                            targetState = isRegisterMode,
                            transitionSpec = {
                                val direction = if (targetState) 1 else -1
                                (fadeIn(tween(220)) + slideInHorizontally { it / 5 * direction }) togetherWith
                                    (fadeOut(tween(150)) + slideOutHorizontally { -it / 5 * direction })
                            },
                            label = "auth_form"
                        ) { register ->
                            if (register) {
                                RegisterForm(
                                    copy = copy,
                                    isLoading = state.isLoading,
                                    onSubmit = { username, email, password, confirm ->
                                        viewModel.register(username, email, password, confirm)
                                    },
                                    onSwitchToLogin = {
                                        isRegisterMode = false
                                        viewModel.clearMessages()
                                    }
                                )
                            } else {
                                LoginForm(
                                    copy = copy,
                                    isLoading = state.isLoading,
                                    onSubmit = { identifier, password ->
                                        viewModel.login(identifier, password)
                                    },
                                    onForgotPassword = { showForgotDialog = true },
                                    onSwitchToRegister = {
                                        isRegisterMode = true
                                        viewModel.clearMessages()
                                    }
                                )
                            }
                        }
                    }
                }

                if (!isRegisterMode && savedAccounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    SavedAccountsSection(
                        copy = copy,
                        accounts = savedAccounts,
                        isLoading = state.isLoading,
                        switchingAccountUid = state.switchingAccountUid,
                        onSelectAccount = { viewModel.switchToSavedAccount(it) },
                        onRemoveAccount = { viewModel.removeSavedAccount(it.uid) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Subtle trust reassurance footer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                        Text(
                            text = copy.securityBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
    }

    if (showForgotDialog) {
        var resetIdentifier by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text(strings.forgotPassword) },
            text = {
                Column {
                    ImeDismissOnBackEffect()
                    Text(
                        strings.forgotPasswordDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = resetIdentifier,
                        onValueChange = { resetIdentifier = it },
                        label = { Text(strings.emailOrUsername) },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forgot_password_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendPasswordReset(resetIdentifier)
                        showForgotDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text(strings.send, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            currentLanguage = currentLanguage,
            onSelect = onSelectLanguage,
            onDismiss = { showLanguageSheet = false }
        )
    }

    val promptTarget = state.passwordPromptTarget
    if (promptTarget != null) {
        SavedAccountPasswordDialog(
            entry = promptTarget,
            reason = state.passwordPromptReason,
            isLoading = state.switchingAccountUid == promptTarget.uid,
            onConfirm = { password -> viewModel.switchToSavedAccount(promptTarget, password) },
            onDismiss = { viewModel.dismissPasswordPrompt() }
        )
    }
}

@Composable
private fun LoginForm(
    copy: AuthLocalizedCopy,
    isLoading: Boolean,
    onSubmit: (String, String) -> Unit,
    onForgotPassword: () -> Unit,
    onSwitchToRegister: () -> Unit
) {
    val strings = LocalAppStrings.current
    var identifier by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        AuthStyledTextField(
            value = identifier,
            onValueChange = { identifier = it },
            label = strings.emailOrUsername,
            leadingIcon = if (!identifier.startsWith("@") && identifier.contains("@")) {
                Icons.Rounded.Email
            } else {
                Icons.Rounded.AlternateEmail
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
                keyboardType = KeyboardType.Text
            ),
            modifier = Modifier.testTag("login_identifier_input")
        )
        Spacer(modifier = Modifier.height(12.dp))
        AuthStyledTextField(
            value = password,
            onValueChange = { password = it },
            label = strings.password,
            leadingIcon = Icons.Rounded.Lock,
            trailingContent = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "Şifreyi gizle" else "Şifreyi göster",
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (!isLoading) onSubmit(identifier, password)
            }),
            modifier = Modifier.testTag("login_password_input")
        )
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            TextButton(
                onClick = onForgotPassword,
                modifier = Modifier.testTag("forgot_password_button")
            ) {
                Text(
                    text = strings.forgotPassword,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        AuthGradientSubmitButton(
            text = strings.login,
            isLoading = isLoading,
            onClick = { onSubmit(identifier, password) },
            gradientColors = listOf(PrimaryBlue, Turquoise),
            modifier = Modifier.testTag("login_submit_button")
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = copy.noAccountPrompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onSwitchToRegister) {
                Text(
                    text = strings.register,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RegisterForm(
    copy: AuthLocalizedCopy,
    isLoading: Boolean,
    onSubmit: (String, String, String, String) -> Unit,
    onSwitchToLogin: () -> Unit
) {
    val strings = LocalAppStrings.current
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val usernameValid = remember(username) { isValidAuthUsername(username) }
    val emailValid = remember(email) { isValidAuthEmail(email) }

    Column(modifier = Modifier.fillMaxWidth()) {
        AuthStyledTextField(
            value = username,
            onValueChange = { username = it },
            label = strings.username,
            supportingText = strings.usernameHint,
            leadingIcon = Icons.Rounded.Person,
            isValidIndicator = usernameValid,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
                keyboardType = KeyboardType.Text
            ),
            modifier = Modifier.testTag("register_username_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        AuthStyledTextField(
            value = email,
            onValueChange = { email = it },
            label = strings.emailAddress,
            leadingIcon = Icons.Rounded.Email,
            isValidIndicator = emailValid,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.testTag("register_email_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        AuthStyledTextField(
            value = password,
            onValueChange = { password = it },
            label = strings.password,
            supportingText = if (password.isEmpty()) strings.passwordHint else null,
            leadingIcon = Icons.Rounded.Lock,
            trailingContent = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "Şifreyi gizle" else "Şifreyi göster",
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.testTag("register_password_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        AuthStyledTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = strings.confirmPassword,
            leadingIcon = Icons.Rounded.Lock,
            isValidIndicator = confirmPassword.isNotEmpty() && password == confirmPassword,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (!isLoading) onSubmit(username, email, password, confirmPassword)
            }),
            modifier = Modifier.testTag("register_confirm_password_input")
        )

        PasswordStrengthMeter(
            password = password,
            confirmPassword = confirmPassword,
            copy = copy
        )

        Spacer(modifier = Modifier.height(18.dp))
        AuthGradientSubmitButton(
            text = strings.createAccount,
            isLoading = isLoading,
            onClick = { onSubmit(username, email, password, confirmPassword) },
            gradientColors = listOf(PrimaryBlue, PurpleAccent),
            modifier = Modifier.testTag("register_submit_button")
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = copy.hasAccountPrompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onSwitchToLogin) {
                Text(
                    text = strings.login,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SavedAccountsSection(
    copy: AuthLocalizedCopy,
    accounts: List<SavedAccountEntry>,
    isLoading: Boolean,
    switchingAccountUid: String?,
    onSelectAccount: (SavedAccountEntry) -> Unit,
    onRemoveAccount: (SavedAccountEntry) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GradientIconBadge(
                icon = Icons.Rounded.SwapHoriz,
                gradientColors = listOf(PrimaryBlue, PurpleAccent),
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${copy.savedAccountsTitle} (${accounts.size}/${MultiAccountManager.MAX_SAVED_ACCOUNTS})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = copy.savedAccountsSubtitle(MultiAccountManager.MAX_SAVED_ACCOUNTS),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            accounts.forEach { entry ->
                val isSwitchingThis = switchingAccountUid == entry.uid
                Surface(
                    onClick = { if (!isLoading) onSelectAccount(entry) },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSwitchingThis) {
                            PrimaryBlue.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_saved_account_${entry.uid}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            photoUrl = entry.photoUrl,
                            displayName = entry.displayName.ifBlank { entry.username },
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = entry.displayName.ifBlank { entry.username.ifBlank { "Kullanıcı" } },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (entry.username.isNotBlank()) {
                                    VerifiedAccountBadge(username = entry.username, iconSize = 15.dp)
                                }
                            }
                            Text(
                                text = entry.username.takeIf { it.isNotBlank() }?.let { "@$it" } ?: entry.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSwitchingThis) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = PrimaryBlue
                                )
                            }
                        } else {
                            IconButton(onClick = { onRemoveAccount(entry) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = copy.removeAccountDesc,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
