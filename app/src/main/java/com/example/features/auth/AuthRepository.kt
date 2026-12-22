package com.example.features.auth

import android.util.Patterns
import com.example.BuildConfig
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.FontScaleOption
import com.example.core.model.StatusPrivacy
import com.example.core.model.ThemeMode
import com.example.core.model.WhoCanCall
import com.example.core.model.WhoCanMessage
import com.example.core.util.AuthActionLinkUtils
import com.google.firebase.FirebaseException
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale

sealed interface SwitchAccountOutcome {
    data object Switched : SwitchAccountOutcome
    data class NeedsPassword(
        val entry: SavedAccountEntry,
        val reason: String? = null
    ) : SwitchAccountOutcome
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val multiAccountManager: MultiAccountManager? = null
) {
    fun cleanUsername(raw: String): String {
        return raw.trim().removePrefix("@").trim()
    }

    fun normalizeUsername(raw: String, locale: Locale = Locale.ROOT): String {
        return raw.trim()
            .removePrefix("@")
            .trim()
            .lowercase(locale)
            .replace("\u0307", "")
    }

    private fun buildUsernameLookupCandidates(rawUsername: String): List<String> {
        val cleaned = cleanUsername(rawUsername)
        if (cleaned.isEmpty()) return emptyList()
        return listOf(
            normalizeUsername(cleaned, Locale.ROOT),
            cleaned.lowercase(Locale.ROOT),
            cleaned.lowercase(Locale.forLanguageTag("tr-TR")),
            cleaned.lowercase(Locale.US),
            cleaned
        ).distinct().filter { isValidUsernameFormat(it) }
    }

    private suspend fun resolveEmailForUsername(rawUsername: String): String? {
        for (candidate in buildUsernameLookupCandidates(rawUsername)) {
            val snap = db.collection("usernames").document(candidate).get().await()
            if (snap.exists()) {
                val email = snap.getString("email")?.trim()
                if (!email.isNullOrEmpty()) return email
            }
        }
        return null
    }

    fun isValidUsernameFormat(username: String): Boolean {
        val cleaned = cleanUsername(username)
        if (cleaned.length !in 3..30) return false
        if (cleaned == "." || cleaned == ".." || (cleaned.startsWith("__") && cleaned.endsWith("__"))) return false
        return cleaned.all { ch ->
            ch == '_' ||
                ch == '.' ||
                ch.isLetterOrDigit() ||
                Character.getType(ch) == Character.NON_SPACING_MARK.toInt()
        }
    }

    fun isValidEmailFormat(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    fun isStrongPassword(password: String): Boolean {
        return password.length >= 8 &&
            password.any { it.isLetter() } &&
            password.any { it.isDigit() }
    }

    private fun checkMaxProfileLimitForLogin(email: String, username: String = ""): IllegalStateException? {
        val mgr = multiAccountManager ?: return null
        if (!mgr.canAddAnotherAccount(null) && !mgr.matchesSavedAccount(email, username)) {
            return IllegalStateException(
                "En fazla ${MultiAccountManager.MAX_SAVED_ACCOUNTS} profil eklenebilir. Yeni bir hesap eklemek için listeden bir profili kaldırın."
            )
        }
        return null
    }

    suspend fun registerWithEmailAndUsername(
        rawUsername: String,
        rawEmail: String,
        password: String
    ): Result<Unit> {
        val displayUsername = cleanUsername(rawUsername)
        val usernameKey = normalizeUsername(displayUsername)
        val email = rawEmail.trim()

        if (!isValidUsernameFormat(displayUsername)) {
            return Result.failure(IllegalArgumentException("Kullanıcı adı 3-30 karakter olmalı; harf, rakam, '_' ve '.' içerebilir."))
        }
        if (!isValidEmailFormat(email)) {
            return Result.failure(IllegalArgumentException("Lütfen geçerli bir e-posta adresi girin."))
        }
        if (!isStrongPassword(password)) {
            return Result.failure(IllegalArgumentException("Şifreniz en az 8 karakter olmalı ve hem harf hem rakam içermelidir."))
        }
        if (multiAccountManager != null && !multiAccountManager.canAddAnotherAccount(null)) {
            return Result.failure(
                IllegalStateException(
                    "En fazla ${MultiAccountManager.MAX_SAVED_ACCOUNTS} profil eklenebilir. Yeni hesap oluşturmak için kayıtlı bir profili kaldırın."
                )
            )
        }

        return try {
            if (resolveEmailForUsername(displayUsername) != null) {
                return Result.failure(IllegalStateException("Bu kullanıcı adı zaten alınmış. Başka bir kullanıcı adı deneyin."))
            }

            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Hesap oluşturulamadı. Lütfen tekrar deneyin."))
            val uid = firebaseUser.uid

            try {
                initializeUserDocuments(
                    uid = uid,
                    username = displayUsername,
                    email = email,
                    displayName = displayUsername,
                    bio = "",
                    firebaseUser = firebaseUser
                )
            } catch (txError: Exception) {
                if (txError is CancellationException) throw txError
                try {
                    firebaseUser.delete().await()
                } catch (_: Exception) {
                }
                if (txError.message?.contains("USERNAME_TAKEN") == true) {
                    return Result.failure(IllegalStateException("Bu kullanıcı adı zaten alınmış."))
                }
                handleFirestoreError(txError, OperationType.WRITE, "users/$uid")
                return Result.failure(IllegalStateException(mapFriendlyAuthError(txError)))
            }

            multiAccountManager?.recordSignedInAccount(
                uid = uid,
                username = displayUsername,
                displayName = displayUsername,
                email = email,
                photoUrl = "",
                password = password
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    private suspend fun initializeUserDocuments(
        uid: String,
        username: String,
        email: String,
        displayName: String,
        bio: String,
        firebaseUser: com.google.firebase.auth.FirebaseUser,
        allowExistingUsername: Boolean = false
    ) {
        firebaseUser.updateProfile(
            userProfileChangeRequest { this.displayName = displayName }
        ).await()

        val displayUsername = cleanUsername(username)
        val usernameKey = normalizeUsername(displayUsername)
        db.runTransaction { tx ->
            val usernameRef = db.collection("usernames").document(usernameKey)
            val existingUsername = tx.get(usernameRef)
            if (existingUsername.exists() && (!allowExistingUsername || existingUsername.getString("uid") != uid)) {
                throw IllegalStateException("USERNAME_TAKEN")
            }
            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("public_profiles").document(uid)
            val settingsRef = userRef.collection("settings").document("preferences")

            if (!existingUsername.exists()) {
                tx.set(
                    usernameRef,
                    mapOf(
                        "uid" to uid,
                        "username" to usernameKey,
                        "email" to email,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            tx.set(
                userRef,
                mapOf(
                    "uid" to uid,
                    "username" to displayUsername,
                    "email" to email,
                    "displayName" to displayName,
                    "bio" to bio,
                    "photoUrl" to "",
                    "coverUrl" to "",
                    "birthDate" to "",
                    "city" to "",
                    "website" to "",
                    "privateAccount" to false,
                    "allowMessageWithoutFollow" to true,
                    "onlineNow" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "accountFrozen" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                publicRef,
                mapOf(
                    "uid" to uid,
                    "username" to displayUsername,
                    "usernameLower" to usernameKey,
                    "displayName" to displayName,
                    "bio" to bio,
                    "photoUrl" to "",
                    "coverUrl" to "",
                    "city" to "",
                    "website" to "",
                    "privateAccount" to false,
                    "allowMessageWithoutFollow" to true,
                    "whoCanMessage" to WhoCanMessage.EVERYONE.name,
                    "whoCanCall" to WhoCanCall.EVERYONE.name,
                    "onlineNow" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "accountFrozen" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                settingsRef,
                mapOf(
                    "uid" to uid,
                    "whoCanMessage" to WhoCanMessage.EVERYONE.name,
                    "whoCanCall" to WhoCanCall.EVERYONE.name,
                    "callNotifications" to true,
                    "callSpeakerDefault" to false,
                    "callNoiseSuppression" to true,
                    "callVibrate" to true,
                    "lastSeenVisible" to true,
                    "onlineStatusVisible" to true,
                    "readReceiptsEnabled" to true,
                    "statusPrivacyDefault" to StatusPrivacy.PUBLIC.name,
                    "msgNotifications" to true,
                    "groupNotifications" to true,
                    "followRequestNotifications" to true,
                    "newFollowerNotifications" to true,
                    "statusNotifications" to true,
                    "likeCommentNotifications" to true,
                    "soundEnabled" to true,
                    "vibrateEnabled" to true,
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "chatWallpaper" to "DEFAULT",
                    "fontScale" to FontScaleOption.MEDIUM.name,
                    "enterToSend" to false,
                    "autoDownloadMedia" to true,
                    "chatBackupEnabled" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    private suspend fun markUserOnline(uid: String) {
        val updateMap = mapOf(
            "onlineNow" to true,
            "accountFrozen" to false,
            "lastSeen" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                if (userSnap.getBoolean("accountFrozen") == true) {
                    return
                }
                val storedUsername = userSnap.getString("username").orEmpty()
                val storedEmail = userSnap.getString("email").orEmpty().ifBlank { auth.currentUser?.email.orEmpty() }
                val key = normalizeUsername(storedUsername)
                if (key.isNotBlank() && isValidUsernameFormat(key) && storedEmail.isNotBlank()) {
                    val usernameRef = db.collection("usernames").document(key)
                    if (!usernameRef.get().await().exists()) {
                        usernameRef.set(
                            mapOf(
                                "uid" to uid,
                                "username" to key,
                                "email" to storedEmail,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                userRef.update(updateMap).await()
                runCatching { db.collection("public_profiles").document(uid).update(updateMap).await() }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    private suspend fun recordAuthenticatedUser(
        uid: String,
        fallbackEmail: String,
        password: String?,
        fallbackUsername: String = "",
        fallbackDisplayName: String = ""
    ) {
        val mgr = multiAccountManager ?: return
        val userSnap = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
        if (userSnap?.getBoolean("accountFrozen") == true) {
            return
        }
        val username = userSnap?.getString("username")?.trim().orEmpty().ifBlank { fallbackUsername }
        val displayName = userSnap?.getString("displayName")?.trim().orEmpty()
            .ifBlank { fallbackDisplayName }
            .ifBlank { username }
        val email = userSnap?.getString("email")?.trim().orEmpty()
            .ifBlank { auth.currentUser?.email.orEmpty() }
            .ifBlank { fallbackEmail }
        val photoUrl = userSnap?.getString("photoUrl")?.trim().orEmpty()
        mgr.recordSignedInAccount(
            uid = uid,
            username = username,
            displayName = displayName,
            email = email,
            photoUrl = photoUrl,
            password = password
        )
    }

    suspend fun restoreReopenedProfileIfNeeded(): Result<Unit> {
        val firebaseUser = auth.currentUser ?: return Result.success(Unit)
        val uid = firebaseUser.uid
        return try {
            val userSnap = db.collection("users").document(uid).get().await()
            if (userSnap.exists()) {
                return Result.success(Unit)
            }
            val email = firebaseUser.email.orEmpty().ifBlank { "$uid@imachat.app" }
            val displayName = firebaseUser.displayName
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@").trim().ifBlank { "İmaChat Üyesi" }
                    .take(60)
            val baseRaw = email.substringBefore("@")
                .ifBlank { displayName }
                .lowercase(Locale.ROOT)
                .replace("\u0307", "")
                .filter { it.isLetterOrDigit() || it == '_' || it == '.' }
                .ifBlank { "kullanici" }
                .take(22)
            val paddedBase = if (baseRaw.length < 3) "${baseRaw}_user" else baseRaw
            var candidate = paddedBase
            var suffix = 1
            while (suffix <= 5) {
                val snap = db.collection("usernames").document(candidate).get().await()
                if (!snap.exists() || snap.getString("uid") == uid) break
                candidate = "${paddedBase.take(20)}_${uid.take(4)}$suffix"
                suffix++
            }
            if (db.collection("usernames").document(candidate).get().await().let {
                    it.exists() && it.getString("uid") != uid
                }
            ) {
                candidate = "u_${uid.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(18)}"
            }
            initializeUserDocuments(
                uid = uid,
                username = candidate,
                email = email,
                displayName = displayName,
                bio = "",
                firebaseUser = firebaseUser,
                allowExistingUsername = true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun loginWithEmailOrUsername(
        identifier: String,
        password: String
    ): Result<Unit> {
        val trimmed = identifier.trim()
        if (trimmed.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Lütfen e-posta/kullanıcı adı ve şifrenizi girin."))
        }
        return try {
            val isEmailAttempt = !trimmed.startsWith("@") && trimmed.contains("@")
            val resolvedEmail = if (isEmailAttempt) {
                if (!isValidEmailFormat(trimmed)) {
                    return Result.failure(IllegalArgumentException("Lütfen geçerli bir e-posta adresi girin."))
                }
                trimmed
            } else {
                val usernameInput = cleanUsername(trimmed)
                if (!isValidUsernameFormat(usernameInput)) {
                    return Result.failure(IllegalArgumentException("Geçersiz kullanıcı adı formatı."))
                }
                resolveEmailForUsername(usernameInput)
                    ?: return Result.failure(IllegalArgumentException("Bu kullanıcı adına ait bir hesap bulunamadı."))
            }

            val resolvedUsernameInput = if (isEmailAttempt) "" else cleanUsername(trimmed)
            checkMaxProfileLimitForLogin(resolvedEmail, resolvedUsernameInput)?.let {
                return Result.failure(it)
            }

            val result = auth.signInWithEmailAndPassword(resolvedEmail, password).await()
            val uid = result.user?.uid
            if (uid != null) {
                markUserOnline(uid)
                recordAuthenticatedUser(uid, resolvedEmail, password)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun switchToSavedAccount(
        target: SavedAccountEntry,
        suppliedPassword: String? = null
    ): Result<SwitchAccountOutcome> {
        if (target.uid == auth.currentUser?.uid) {
            return Result.success(SwitchAccountOutcome.Switched)
        }
        val secret = suppliedPassword?.takeIf { it.isNotEmpty() }
            ?: multiAccountManager?.readCredential(target.uid)
        if (secret.isNullOrEmpty()) {
            return Result.success(SwitchAccountOutcome.NeedsPassword(target))
        }
        return try {
            val resolvedEmail = target.email.trim().ifBlank {
                if (target.username.isNotBlank()) resolveEmailForUsername(target.username).orEmpty() else ""
            }
            if (resolvedEmail.isBlank()) {
                return Result.failure(IllegalStateException("Hesap e-posta bilgisi bulunamadı."))
            }
            val result = auth.signInWithEmailAndPassword(resolvedEmail, secret).await()
            val uid = result.user?.uid
                ?: return Result.failure(IllegalStateException("Hesap geçişi tamamlanamadı."))
            val modSnap = runCatching {
                db.collection("user_moderation").document(uid).get().await()
            }.getOrNull()
            if (modSnap?.getString("status") != "DELETED") {
                val userSnap = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
                if (userSnap != null && userSnap.exists()) {
                    markUserOnline(uid)
                }
            }
            recordAuthenticatedUser(
                uid = uid,
                fallbackEmail = resolvedEmail,
                password = secret,
                fallbackUsername = target.username,
                fallbackDisplayName = target.displayName
            )
            Result.success(SwitchAccountOutcome.Switched)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            if (suppliedPassword.isNullOrEmpty()) {
                multiAccountManager?.clearCredential(target.uid)
                Result.success(
                    SwitchAccountOutcome.NeedsPassword(
                        entry = target,
                        reason = "Kayıtlı oturum bilgisi geçersiz. Lütfen şifrenizi yeniden girin."
                    )
                )
            } else {
                Result.failure(IllegalStateException("Şifre hatalı."))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun sendPasswordReset(identifier: String): Result<Unit> {
        val trimmed = identifier.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Lütfen e-posta adresinizi veya kullanıcı adınızı girin."))
        }
        return try {
            val isEmailAttempt = !trimmed.startsWith("@") && trimmed.contains("@")
            val email = if (isEmailAttempt) {
                if (!isValidEmailFormat(trimmed)) {
                    return Result.failure(IllegalArgumentException("Geçerli bir e-posta adresi girin."))
                }
                trimmed
            } else {
                val usernameInput = cleanUsername(trimmed)
                resolveEmailForUsername(usernameInput)
                    ?: return Result.failure(IllegalArgumentException("Bu kullanıcı adıyla eşleşen hesap bulunamadı."))
            }
            auth.setLanguageCode("tr")
            val settings = AuthActionLinkUtils.buildActionCodeSettings(BuildConfig.APPLICATION_ID)
            auth.sendPasswordResetEmail(email, settings).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        if (!isStrongPassword(newPassword)) {
            return Result.failure(IllegalArgumentException("Yeni şifre en az 8 karakter olmalı, harf ve rakam içermelidir."))
        }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        val email = user.email ?: return Result.failure(IllegalStateException("E-posta bilgisi bulunamadı."))
        return try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
            user.updatePassword(newPassword).await()
            multiAccountManager?.saveCredential(user.uid, newPassword)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun requestEmailChange(currentPassword: String, newEmail: String): Result<Unit> {
        val trimmed = newEmail.trim()
        if (!isValidEmailFormat(trimmed)) {
            return Result.failure(IllegalArgumentException("Lütfen geçerli bir yeni e-posta adresi girin."))
        }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        val oldEmail = user.email ?: return Result.failure(IllegalStateException("Mevcut e-posta bulunamadı."))
        return try {
            user.reauthenticate(EmailAuthProvider.getCredential(oldEmail, currentPassword)).await()
            auth.setLanguageCode("tr")
            val settings = AuthActionLinkUtils.buildActionCodeSettings(BuildConfig.APPLICATION_ID)
            user.verifyBeforeUpdateEmail(trimmed, settings).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        return try {
            auth.setLanguageCode("tr")
            val settings = AuthActionLinkUtils.buildActionCodeSettings(BuildConfig.APPLICATION_ID)
            user.sendEmailVerification(settings).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun changeUsername(oldUsernameRaw: String, newUsernameRaw: String): Result<String> {
        val oldDisplay = cleanUsername(oldUsernameRaw)
        val oldKey = normalizeUsername(oldDisplay)
        val newDisplay = cleanUsername(newUsernameRaw)
        val newKey = normalizeUsername(newDisplay)
        if (!isValidUsernameFormat(newDisplay)) {
            return Result.failure(IllegalArgumentException("Kullanıcı adı 3-30 karakter; harfler, rakam, '_' ve '.' olabilir."))
        }
        if (oldDisplay == newDisplay) {
            return Result.failure(IllegalArgumentException("Yeni kullanıcı adı mevcut kullanıcı adıyla aynı."))
        }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        val uid = user.uid
        val email = user.email ?: ""

        return try {
            db.runTransaction { tx ->
                if (oldKey != newKey) {
                    val newRef = db.collection("usernames").document(newKey)
                    if (tx.get(newRef).exists()) {
                        throw IllegalStateException("USERNAME_TAKEN")
                    }
                    val oldRef = db.collection("usernames").document(oldKey)
                    tx.set(
                        newRef,
                        mapOf(
                            "uid" to uid,
                            "username" to newKey,
                            "email" to email,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (oldKey.isNotBlank() && tx.get(oldRef).exists()) {
                        tx.delete(oldRef)
                    }
                }
                tx.update(
                    db.collection("users").document(uid),
                    mapOf("username" to newDisplay, "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.update(
                    db.collection("public_profiles").document(uid),
                    mapOf(
                        "username" to newDisplay,
                        "usernameLower" to newKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(newDisplay)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.message?.contains("USERNAME_TAKEN") == true) {
                Result.failure(IllegalStateException("Bu kullanıcı adı zaten kullanımda."))
            } else {
                handleFirestoreError(e, OperationType.WRITE, "usernames/$newKey")
                Result.failure(IllegalStateException("Kullanıcı adı güncellenemedi."))
            }
        }
    }

    suspend fun freezeAccount(): Result<Unit> = closeAccount()

    suspend fun closeAccount(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        return try {
            withContext(NonCancellable) {
                val userRef = db.collection("users").document(uid)
                val publicRef = db.collection("public_profiles").document(uid)
                val userSnap = runCatching { userRef.get().await() }.getOrNull()
                val publicSnap = runCatching { publicRef.get().await() }.getOrNull()

                val usernamesToDelete = listOfNotNull(
                    userSnap?.getString("username"),
                    publicSnap?.getString("username"),
                    publicSnap?.getString("usernameLower")
                ).map { normalizeUsername(it) }
                    .filter { it.isNotBlank() && isValidUsernameFormat(it) }
                    .distinct()

                usernamesToDelete.forEach { key ->
                    runCatching { db.collection("usernames").document(key).delete().await() }
                }

                purgeFollowsAndRequestsForUser(uid)

                val nowMs = System.currentTimeMillis()
                val scheduledDeletionAt = Timestamp(Date(AccountClosureLifecycle.computeScheduledDeletionMs(nowMs)))

                val userClosureUpdates = mapOf(
                    "username" to "",
                    "email" to "",
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "accountFrozen" to true,
                    "onlineNow" to false,
                    "closedAt" to FieldValue.serverTimestamp(),
                    "scheduledDeletionAt" to scheduledDeletionAt,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val publicClosureUpdates = mapOf(
                    "username" to "",
                    "usernameLower" to "",
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "accountFrozen" to true,
                    "onlineNow" to false,
                    "closedAt" to FieldValue.serverTimestamp(),
                    "scheduledDeletionAt" to scheduledDeletionAt,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (userSnap?.exists() == true) {
                    userRef.update(userClosureUpdates).await()
                }
                if (publicSnap?.exists() == true) {
                    publicRef.update(publicClosureUpdates).await()
                }
                multiAccountManager?.removeAccount(uid)
                auth.signOut()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(IllegalStateException("Hesap kapatılırken hata oluştu."))
        }
    }

    suspend fun reactivateClosedAccount(newUsernameRaw: String): Result<String> {
        val firebaseUser = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        val uid = firebaseUser.uid
        val newDisplay = cleanUsername(newUsernameRaw)
        val newKey = normalizeUsername(newDisplay)
        if (!isValidUsernameFormat(newDisplay)) {
            return Result.failure(IllegalArgumentException("Kullanıcı adı 3-30 karakter; harfler, rakam, '_' ve '.' olabilir."))
        }
        if (multiAccountManager != null && !multiAccountManager.canAddAnotherAccount(uid)) {
            return Result.failure(
                IllegalStateException(
                    "En fazla ${MultiAccountManager.MAX_SAVED_ACCOUNTS} profil eklenebilir. Bu hesabı etkinleştirmek için önce başka bir kayıtlı profili kaldırın."
                )
            )
        }
        val restoredEmail = firebaseUser.email?.trim().orEmpty().ifBlank { "$uid@imachat.app" }

        return try {
            val userSnap = db.collection("users").document(uid).get().await()
            val evaluation = AccountClosureLifecycle.evaluate(
                closedAtMs = userSnap.getTimestamp("closedAt")?.toDate()?.time,
                scheduledDeletionAtMs = userSnap.getTimestamp("scheduledDeletionAt")?.toDate()?.time
            )
            if (evaluation.status == ClosedAccountStatus.EXPIRED) {
                return Result.failure(IllegalStateException("30 günlük yeniden aktifleştirme süresi dolduğu için hesabınız açılamaz."))
            }

            db.runTransaction { tx ->
                val usernameRef = db.collection("usernames").document(newKey)
                val existingUsername = tx.get(usernameRef)
                if (existingUsername.exists() && existingUsername.getString("uid") != uid) {
                    throw IllegalStateException("USERNAME_TAKEN")
                }
                if (!existingUsername.exists()) {
                    tx.set(
                        usernameRef,
                        mapOf(
                            "uid" to uid,
                            "username" to newKey,
                            "email" to restoredEmail,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "username" to newDisplay,
                        "email" to restoredEmail,
                        "accountFrozen" to false,
                        "onlineNow" to true,
                        "closedAt" to null,
                        "scheduledDeletionAt" to null,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    db.collection("public_profiles").document(uid),
                    mapOf(
                        "username" to newDisplay,
                        "usernameLower" to newKey,
                        "accountFrozen" to false,
                        "onlineNow" to true,
                        "closedAt" to null,
                        "scheduledDeletionAt" to null,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            recordAuthenticatedUser(
                uid = uid,
                fallbackEmail = restoredEmail,
                password = null,
                fallbackUsername = newDisplay
            )
            Result.success(newDisplay)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.message?.contains("USERNAME_TAKEN") == true) {
                Result.failure(IllegalStateException("Bu kullanıcı adı zaten kullanımda."))
            } else {
                handleFirestoreError(e, OperationType.WRITE, "users/$uid")
                Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
            }
        }
    }

    suspend fun deleteExpiredClosedAccount(currentPassword: String? = null): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        val uid = user.uid
        val email = user.email.orEmpty()
        return try {
            if (!currentPassword.isNullOrEmpty() && email.isNotBlank()) {
                user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
            }
            val lastSignInMs = user.metadata?.lastSignInTimestamp ?: 0L
            val sessionRecentlyVerified = currentPassword != null ||
                (lastSignInMs > 0L && (System.currentTimeMillis() - lastSignInMs) <= 4 * 60 * 1000L)
            if (!sessionRecentlyVerified && email.isNotBlank()) {
                return Result.failure(IllegalStateException("REAUTH_REQUIRED"))
            }
            withContext(NonCancellable) {
                purgeAllOwnedAccountData(uid, "")
                try {
                    user.delete().await()
                } catch (recentErr: FirebaseAuthRecentLoginRequiredException) {
                    auth.signOut()
                    throw recentErr
                }
                multiAccountManager?.removeAccount(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(IllegalStateException("REAUTH_REQUIRED"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    suspend fun deleteAccountPermanently(currentPassword: String, username: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
        val uid = user.uid
        val email = user.email ?: return Result.failure(IllegalStateException("E-posta bulunamadı."))
        return try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
            withContext(NonCancellable) {
                purgeAllOwnedAccountData(uid, username)
                user.delete().await()
                multiAccountManager?.removeAccount(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyAuthError(e)))
        }
    }

    private suspend fun purgeFollowsAndRequestsForUser(uid: String) {
        runCatching {
            val followingSnap = db.collection("follows")
                .whereEqualTo("followerUid", uid)
                .get()
                .await()
            followingSnap.documents.forEach { doc ->
                val targetUid = doc.getString("targetUid").orEmpty()
                runCatching { doc.reference.delete().await() }
                if (targetUid.isNotBlank() && targetUid != uid) {
                    runCatching {
                        val targetRef = db.collection("public_profiles").document(targetUid)
                        val snap = targetRef.get().await()
                        if (snap.exists()) {
                            val currentCount = snap.getLong("followersCount") ?: 0L
                            targetRef.update(
                                mapOf(
                                    "followersCount" to maxOf(0L, currentCount - 1L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }
        }
        runCatching {
            val followersSnap = db.collection("follows")
                .whereEqualTo("targetUid", uid)
                .get()
                .await()
            followersSnap.documents.forEach { doc ->
                val followerUid = doc.getString("followerUid").orEmpty()
                runCatching { doc.reference.delete().await() }
                if (followerUid.isNotBlank() && followerUid != uid) {
                    runCatching {
                        val followerRef = db.collection("public_profiles").document(followerUid)
                        val snap = followerRef.get().await()
                        if (snap.exists()) {
                            val currentCount = snap.getLong("followingCount") ?: 0L
                            followerRef.update(
                                mapOf(
                                    "followingCount" to maxOf(0L, currentCount - 1L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }
        }
        runCatching {
            val outgoingReqSnap = db.collection("follow_requests")
                .whereEqualTo("fromUid", uid)
                .get()
                .await()
            outgoingReqSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        runCatching {
            val incomingReqSnap = db.collection("follow_requests")
                .whereEqualTo("toUid", uid)
                .get()
                .await()
            incomingReqSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    private suspend fun purgeAllOwnedAccountData(uid: String, usernameHint: String) {
        val userRef = db.collection("users").document(uid)
        val publicRef = db.collection("public_profiles").document(uid)
        val userSnap = runCatching { userRef.get().await() }.getOrNull()
        val publicSnap = runCatching { publicRef.get().await() }.getOrNull()

        val usernamesToDelete = listOfNotNull(
            usernameHint,
            userSnap?.getString("username"),
            publicSnap?.getString("username"),
            publicSnap?.getString("usernameLower")
        ).map { normalizeUsername(it) }
            .filter { it.isNotBlank() && isValidUsernameFormat(it) }
            .distinct()
        usernamesToDelete.forEach { key ->
            runCatching { db.collection("usernames").document(key).delete().await() }
        }

        purgeFollowsAndRequestsForUser(uid)

        listOf("settings", "blocked_users", "channel_subscriptions", "saved_posts").forEach { sub ->
            runCatching {
                val subSnap = userRef.collection(sub).get().await()
                subSnap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
        }

        runCatching {
            val postsSnap = db.collection("posts").whereEqualTo("authorUid", uid).get().await()
            postsSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        runCatching {
            val statusesSnap = db.collection("statuses").whereEqualTo("authorUid", uid).get().await()
            statusesSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }

        runCatching { publicRef.delete().await() }
        runCatching { userRef.delete().await() }
    }

    suspend fun signOutSafely() {
        withContext(NonCancellable) {
            val uid = auth.currentUser?.uid
            if (uid != null) {
                try {
                    val offlineMap = mapOf(
                        "onlineNow" to false,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    db.collection("users").document(uid).update(offlineMap).await()
                    db.collection("public_profiles").document(uid).update(offlineMap).await()
                } catch (_: Exception) {
                }
            }
            auth.signOut()
        }
    }

    private fun mapFriendlyAuthError(e: Exception): String {
        return when (e) {
            is FirebaseAuthWeakPasswordException ->
                "Şifreniz yeterince güçlü değil. En az 8 karakter, harf ve rakam kullanın."
            is FirebaseAuthUserCollisionException ->
                "Bu e-posta adresi zaten başka bir hesaba kayıtlı."
            is FirebaseAuthInvalidCredentialsException ->
                "E-posta/kullanıcı adı veya şifre hatalı."
            is FirebaseAuthInvalidUserException ->
                "Bu bilgilere sahip bir kullanıcı hesabı bulunamadı."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "E-posta/Şifre ile giriş henüz Firebase Console üzerinden etkinleştirilmemiş."
                "ERROR_TOO_MANY_REQUESTS" ->
                    "Çok fazla deneme yaptınız. Lütfen biraz bekleyip tekrar deneyin."
                "ERROR_NETWORK_REQUEST_FAILED" ->
                    "Ağ bağlantısı hatası. İnternet bağlantınızı kontrol edin."
                else -> "Kimlik doğrulama işlemi tamamlanamadı. Lütfen bilgilerinizi kontrol edin."
            }
            is FirebaseException -> e.localizedMessage ?: "Bağlantı sırasında bir hata oluştu."
            else -> e.message ?: "İşlem sırasında beklenmeyen bir hata oluştu."
        }
    }
}
