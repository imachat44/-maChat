package com.example.features.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.util.AuthActionLinkUtils
import com.example.core.util.AuthActionMode
import com.example.core.util.AuthActionPayload
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import com.google.firebase.auth.ActionCodeEmailInfo
import com.google.firebase.auth.ActionCodeResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthActionCodeException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private sealed interface AuthLinkDialogState {
    data object Loading : AuthLinkDialogState
    data class PasswordResetReady(val email: String) : AuthLinkDialogState
    data class ConfirmEmailChange(val oldEmail: String, val newEmail: String) : AuthLinkDialogState
    data class ConfirmRecoverEmail(val restoredEmail: String) : AuthLinkDialogState
    data class Success(val title: String, val message: String) : AuthLinkDialogState
    data class Error(val message: String) : AuthLinkDialogState
}

@Composable
fun AuthActionLinkDialog(
    payload: AuthActionPayload,
    auth: FirebaseAuth,
    onEmailVerifiedOrChanged: suspend (newEmail: String?) -> Unit = {},
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var state by remember(payload) { mutableStateOf<AuthLinkDialogState>(AuthLinkDialogState.Loading) }
    var isSubmitting by remember(payload) { mutableStateOf(false) }
    var inlineError by remember(payload) { mutableStateOf<String?>(null) }

    var newPassword by remember(payload) { mutableStateOf("") }
    var confirmPassword by remember(payload) { mutableStateOf("") }
    var showPassword by remember(payload) { mutableStateOf(false) }

    LaunchedEffect(payload) {
        state = AuthLinkDialogState.Loading
        inlineError = null
        try {
            when (payload.mode) {
                AuthActionMode.RESET_PASSWORD -> {
                    val email = auth.verifyPasswordResetCode(payload.oobCode).await()
                    state = AuthLinkDialogState.PasswordResetReady(email = email)
                }

                AuthActionMode.VERIFY_EMAIL -> {
                    auth.applyActionCode(payload.oobCode).await()
                    runCatching { auth.currentUser?.reload()?.await() }
                    runCatching { onEmailVerifiedOrChanged(auth.currentUser?.email) }
                    state = AuthLinkDialogState.Success(
                        title = "Hesabınız Doğrulandı",
                        message = "İmaChat e-posta adresiniz başarıyla doğrulandı. Artık güvenle devam edebilirsiniz."
                    )
                }

                AuthActionMode.VERIFY_AND_CHANGE_EMAIL -> {
                    val result = auth.checkActionCode(payload.oobCode).await()
                    val emailInfo = result.info as? ActionCodeEmailInfo
                    val oldEmail = emailInfo?.previousEmail.orEmpty()
                    val targetEmail = result.info?.email.orEmpty()
                    state = AuthLinkDialogState.ConfirmEmailChange(
                        oldEmail = oldEmail,
                        newEmail = targetEmail
                    )
                }

                AuthActionMode.RECOVER_EMAIL -> {
                    val result = auth.checkActionCode(payload.oobCode).await()
                    val restoredEmail = if (result.operation == ActionCodeResult.RECOVER_EMAIL) {
                        result.info?.email.orEmpty()
                    } else {
                        result.info?.email.orEmpty()
                    }
                    state = AuthLinkDialogState.ConfirmRecoverEmail(restoredEmail = restoredEmail)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            state = AuthLinkDialogState.Error(mapActionCodeError(e))
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = imeAwareDialogProperties(),
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                val (icon, bgBrush) = when (state) {
                    is AuthLinkDialogState.Success -> Icons.Rounded.CheckCircle to Brush.linearGradient(
                        listOf(Turquoise, PrimaryBlue)
                    )
                    is AuthLinkDialogState.Error -> Icons.Rounded.ErrorOutline to Brush.linearGradient(
                        listOf(Color(0xFFE53935), Color(0xFFF97316))
                    )
                    is AuthLinkDialogState.PasswordResetReady -> Icons.Rounded.LockReset to Brush.linearGradient(
                        listOf(PrimaryBlue, PurpleAccent)
                    )
                    is AuthLinkDialogState.ConfirmRecoverEmail -> Icons.Rounded.Restore to Brush.linearGradient(
                        listOf(PrimaryBlue, Turquoise)
                    )
                    else -> Icons.Rounded.MarkEmailRead to Brush.linearGradient(
                        listOf(Turquoise, PrimaryBlue)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(bgBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when (val s = state) {
                        AuthLinkDialogState.Loading -> "${AuthActionLinkUtils.APP_BRAND_NAME} Doğrulama"
                        is AuthLinkDialogState.PasswordResetReady -> "${AuthActionLinkUtils.APP_BRAND_NAME} • Yeni Şifre"
                        is AuthLinkDialogState.ConfirmEmailChange -> "${AuthActionLinkUtils.APP_BRAND_NAME} • E-posta Değişikliği"
                        is AuthLinkDialogState.ConfirmRecoverEmail -> "${AuthActionLinkUtils.APP_BRAND_NAME} • E-posta Geri Yükleme"
                        is AuthLinkDialogState.Success -> s.title
                        is AuthLinkDialogState.Error -> "Bağlantı Geçersiz"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            ImeDismissOnBackEffect()
            when (val s = state) {
                AuthLinkDialogState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = PrimaryBlue,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Bağlantı kontrol ediliyor...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is AuthLinkDialogState.PasswordResetReady -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${s.email} hesabı için yeni İmaChat şifrenizi belirleyin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = {
                                newPassword = it
                                inlineError = null
                            },
                            label = { Text("Yeni şifre") },
                            supportingText = { Text("En az 8 karakter, harf ve rakam") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "Şifreyi gizle" else "Şifreyi göster"
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_link_new_password_input")
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                inlineError = null
                            },
                            label = { Text("Yeni şifre (tekrar)") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_link_confirm_password_input")
                        )
                        inlineError?.let { err ->
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                is AuthLinkDialogState.ConfirmEmailChange -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "İmaChat hesabınızın e-posta adresini aşağıdaki şekilde değiştirmeyi onaylıyor musunuz?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (s.oldEmail.isNotBlank()) {
                                    Text(
                                        text = "Mevcut: ${s.oldEmail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Yeni: ${s.newEmail.ifBlank { "Belirtilen yeni e-posta" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrimaryBlue
                                )
                            }
                        }
                        inlineError?.let { err ->
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                is AuthLinkDialogState.ConfirmRecoverEmail -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "İmaChat hesabınızın e-posta adresini eski adresinize geri döndürmek istiyor musunuz?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (s.restoredEmail.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = s.restoredEmail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        inlineError?.let { err ->
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                is AuthLinkDialogState.Success -> {
                    Text(
                        text = s.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                is AuthLinkDialogState.Error -> {
                    Text(
                        text = s.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            when (val s = state) {
                is AuthLinkDialogState.PasswordResetReady -> {
                    Button(
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        onClick = {
                            val pw = newPassword
                            if (!isStrongResetPassword(pw)) {
                                inlineError = "Yeni şifre en az 8 karakter olmalı, harf ve rakam içermelidir."
                                return@Button
                            }
                            if (pw != confirmPassword) {
                                inlineError = "Girilen şifreler birbiriyle eşleşmiyor."
                                return@Button
                            }
                            isSubmitting = true
                            inlineError = null
                            scope.launch {
                                try {
                                    auth.confirmPasswordReset(payload.oobCode, pw).await()
                                    isSubmitting = false
                                    state = AuthLinkDialogState.Success(
                                        title = "Şifre Güncellendi",
                                        message = "İmaChat şifreniz başarıyla değiştirildi. Yeni şifrenizle giriş yapabilirsiniz."
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    isSubmitting = false
                                    inlineError = mapActionCodeError(e)
                                }
                            }
                        },
                        modifier = Modifier.testTag("auth_link_confirm_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Onayla")
                    }
                }

                is AuthLinkDialogState.ConfirmEmailChange -> {
                    Button(
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        onClick = {
                            isSubmitting = true
                            inlineError = null
                            scope.launch {
                                try {
                                    auth.applyActionCode(payload.oobCode).await()
                                    runCatching { auth.currentUser?.reload()?.await() }
                                    val updatedEmail = auth.currentUser?.email ?: s.newEmail
                                    runCatching { onEmailVerifiedOrChanged(updatedEmail) }
                                    isSubmitting = false
                                    state = AuthLinkDialogState.Success(
                                        title = "E-posta Değiştirildi",
                                        message = "İmaChat e-posta adresiniz başarıyla güncellendi."
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    isSubmitting = false
                                    inlineError = mapActionCodeError(e)
                                }
                            }
                        },
                        modifier = Modifier.testTag("auth_link_confirm_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Onayla")
                    }
                }

                is AuthLinkDialogState.ConfirmRecoverEmail -> {
                    Button(
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        onClick = {
                            isSubmitting = true
                            inlineError = null
                            scope.launch {
                                try {
                                    auth.applyActionCode(payload.oobCode).await()
                                    runCatching { auth.currentUser?.reload()?.await() }
                                    val restored = auth.currentUser?.email ?: s.restoredEmail
                                    runCatching { onEmailVerifiedOrChanged(restored) }
                                    isSubmitting = false
                                    state = AuthLinkDialogState.Success(
                                        title = "E-posta Geri Yüklendi",
                                        message = "Eski İmaChat e-posta adresiniz başarıyla geri yüklendi."
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    isSubmitting = false
                                    inlineError = mapActionCodeError(e)
                                }
                            }
                        },
                        modifier = Modifier.testTag("auth_link_confirm_button")
                    ) {
                        Text("Onayla")
                    }
                }

                is AuthLinkDialogState.Success, is AuthLinkDialogState.Error -> {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        modifier = Modifier.testTag("auth_link_done_button")
                    ) {
                        Text("Tamam")
                    }
                }

                AuthLinkDialogState.Loading -> Unit
            }
        },
        dismissButton = {
            if (state !is AuthLinkDialogState.Success && state !is AuthLinkDialogState.Error) {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = onDismiss
                ) {
                    Text("İptal")
                }
            }
        }
    )
}

private fun isStrongResetPassword(password: String): Boolean {
    return password.length >= 8 &&
        password.any { it.isLetter() } &&
        password.any { it.isDigit() }
}

private fun mapActionCodeError(e: Exception): String {
    return when (e) {
        is FirebaseAuthActionCodeException -> when (e.errorCode) {
            "ERROR_EXPIRED_ACTION_CODE" -> "Bu bağlantının süresi dolmuş. Lütfen İmaChat üzerinden yeni bir bağlantı isteyin."
            "ERROR_INVALID_ACTION_CODE" -> "Bu bağlantı geçersiz veya daha önce kullanılmış."
            else -> "Doğrulama kodu işlenemedi. Lütfen tekrar deneyin."
        }
        is FirebaseAuthWeakPasswordException -> "Yeni şifre çok zayıf. En az 8 karakter, harf ve rakam kullanın."
        is FirebaseAuthInvalidCredentialsException -> "Bilgiler doğrulanamadı. Lütfen bağlantıyı yenileyip tekrar deneyin."
        else -> e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "İşlem tamamlanamadı. Lütfen yeni bir bağlantı isteyip tekrar deneyin."
    }
}
