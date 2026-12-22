package com.example.features.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.Keep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Keep
data class SavedAccountEntry(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val lastActiveAtMs: Long = 0L,
    val hasSavedCredential: Boolean = false
)

object MultiAccountCodec {
    private fun escapeField(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '|' -> sb.append("\\p")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeField(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    '\\' -> { sb.append('\\'); i += 2; continue }
                    'p' -> { sb.append('|'); i += 2; continue }
                    'n' -> { sb.append('\n'); i += 2; continue }
                    'r' -> { sb.append('\r'); i += 2; continue }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun splitEscapedRow(line: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '\\' && i + 1 < line.length) {
                current.append(ch).append(line[i + 1])
                i += 2
            } else if (ch == '|') {
                parts.add(unescapeField(current.toString()))
                current.clear()
                i++
            } else {
                current.append(ch)
                i++
            }
        }
        parts.add(unescapeField(current.toString()))
        return parts
    }

    const val MAX_SAVED_ACCOUNTS = 3

    fun canAddAccount(
        entries: List<SavedAccountEntry>,
        candidateUid: String? = null
    ): Boolean {
        val distinctUids = entries.mapNotNull { it.uid.trim().takeIf { id -> id.isNotEmpty() } }.distinct()
        val cleanCandidate = candidateUid?.trim().orEmpty()
        if (cleanCandidate.isNotEmpty() && cleanCandidate in distinctUids) return true
        return distinctUids.size < MAX_SAVED_ACCOUNTS
    }

    fun encodeAccounts(entries: List<SavedAccountEntry>): String {
        return entries
            .filter { it.uid.isNotBlank() }
            .sortedByDescending { it.lastActiveAtMs }
            .distinctBy { it.uid }
            .take(MAX_SAVED_ACCOUNTS)
            .joinToString("\n") { entry ->
                listOf(
                    escapeField(entry.uid),
                    escapeField(entry.username),
                    escapeField(entry.displayName),
                    escapeField(entry.email),
                    escapeField(entry.photoUrl),
                    entry.lastActiveAtMs.toString(),
                    entry.hasSavedCredential.toString()
                ).joinToString("|")
            }
    }

    fun decodeAccounts(raw: String?): List<SavedAccountEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        val deduped = LinkedHashMap<String, SavedAccountEntry>()
        raw.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            val cols = splitEscapedRow(line)
            if (cols.size < 7) return@forEach
            val uid = cols[0].trim()
            if (uid.isBlank()) return@forEach
            val entry = SavedAccountEntry(
                uid = uid,
                username = cols[1],
                displayName = cols[2],
                email = cols[3],
                photoUrl = cols[4],
                lastActiveAtMs = cols[5].toLongOrNull() ?: 0L,
                hasSavedCredential = cols[6].toBooleanStrictOrNull() ?: false
            )
            val existing = deduped[uid]
            if (existing == null || entry.lastActiveAtMs >= existing.lastActiveAtMs) {
                deduped[uid] = entry
            }
        }
        return deduped.values.sortedByDescending { it.lastActiveAtMs }
    }
}

class MultiAccountManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        ensureLoaded()
    }

    val accountsFlow: StateFlow<List<SavedAccountEntry>> = sharedAccountsFlow.asStateFlow()

    fun currentAccounts(): List<SavedAccountEntry> {
        ensureLoaded()
        return sharedAccountsFlow.value
    }

    fun canAddAnotherAccount(candidateUid: String? = null): Boolean {
        return MultiAccountCodec.canAddAccount(currentAccounts(), candidateUid)
    }

    fun matchesSavedAccount(email: String, username: String = ""): Boolean {
        val cleanEmail = email.trim()
        val cleanUser = username.trim().removePrefix("@").trim()
        return currentAccounts().any { entry ->
            (cleanEmail.isNotBlank() && entry.email.equals(cleanEmail, ignoreCase = true)) ||
                (cleanUser.isNotBlank() && entry.username.equals(cleanUser, ignoreCase = true))
        }
    }

    @Synchronized
    fun recordSignedInAccount(
        uid: String,
        username: String,
        displayName: String,
        email: String,
        photoUrl: String = "",
        password: String? = null
    ): Boolean {
        if (uid.isBlank()) return false
        val current = MultiAccountCodec.decodeAccounts(prefs.getString(KEY_ACCOUNTS, null)).toMutableList()
        val existing = current.firstOrNull { it.uid == uid }
        if (existing == null && current.size >= MAX_SAVED_ACCOUNTS) {
            return false
        }

        var hasCred = existing?.hasSavedCredential ?: false
        if (!password.isNullOrEmpty()) {
            val saved = saveCredentialInternal(uid, password)
            if (saved) hasCred = true
        }

        val updated = SavedAccountEntry(
            uid = uid,
            username = username.trim().ifBlank { existing?.username.orEmpty() },
            displayName = displayName.trim().ifBlank { existing?.displayName.orEmpty() }.ifBlank { username.trim() },
            email = email.trim().ifBlank { existing?.email.orEmpty() },
            photoUrl = photoUrl.trim().ifBlank { existing?.photoUrl.orEmpty() },
            lastActiveAtMs = System.currentTimeMillis(),
            hasSavedCredential = hasCred && !readCredential(uid).isNullOrEmpty()
        )

        current.removeAll { it.uid == uid }
        current.add(0, updated)
        persistList(current)
        return true
    }

    @Synchronized
    fun syncCurrentProfileSnapshot(
        uid: String,
        username: String,
        displayName: String,
        email: String,
        photoUrl: String
    ) {
        if (uid.isBlank()) return
        val current = MultiAccountCodec.decodeAccounts(prefs.getString(KEY_ACCOUNTS, null)).toMutableList()
        val existing = current.firstOrNull { it.uid == uid }
        if (existing == null && current.size >= MAX_SAVED_ACCOUNTS) {
            return
        }
        val cleanUsername = username.trim().ifBlank { existing?.username.orEmpty() }
        val cleanDisplayName = displayName.trim().ifBlank { existing?.displayName.orEmpty() }.ifBlank { cleanUsername }
        val cleanEmail = email.trim().ifBlank { existing?.email.orEmpty() }
        val cleanPhoto = photoUrl.trim()

        if (existing != null &&
            existing.username == cleanUsername &&
            existing.displayName == cleanDisplayName &&
            existing.email == cleanEmail &&
            existing.photoUrl == cleanPhoto
        ) {
            return
        }

        val updated = SavedAccountEntry(
            uid = uid,
            username = cleanUsername,
            displayName = cleanDisplayName,
            email = cleanEmail,
            photoUrl = cleanPhoto,
            lastActiveAtMs = existing?.lastActiveAtMs ?: System.currentTimeMillis(),
            hasSavedCredential = (existing?.hasSavedCredential == true) && !readCredential(uid).isNullOrEmpty()
        )
        current.removeAll { it.uid == uid }
        current.add(0, updated)
        persistList(current)
    }

    @Synchronized
    fun saveCredential(uid: String, password: String): Boolean {
        if (uid.isBlank() || password.isEmpty()) return false
        val saved = saveCredentialInternal(uid, password)
        if (!saved) return false
        val current = MultiAccountCodec.decodeAccounts(prefs.getString(KEY_ACCOUNTS, null)).toMutableList()
        val idx = current.indexOfFirst { it.uid == uid }
        if (idx >= 0) {
            current[idx] = current[idx].copy(hasSavedCredential = true)
            persistList(current)
        }
        return true
    }

    @Synchronized
    fun clearCredential(uid: String) {
        if (uid.isBlank()) return
        prefs.edit().remove(credKey(uid)).apply()
        val current = MultiAccountCodec.decodeAccounts(prefs.getString(KEY_ACCOUNTS, null)).toMutableList()
        val idx = current.indexOfFirst { it.uid == uid }
        if (idx >= 0) {
            current[idx] = current[idx].copy(hasSavedCredential = false)
            persistList(current)
        }
    }

    @Synchronized
    fun readCredential(uid: String): String? {
        if (uid.isBlank()) return null
        val encoded = prefs.getString(credKey(uid), null) ?: return null
        return decryptSecret(encoded)
    }

    @Synchronized
    fun removeAccount(uid: String) {
        if (uid.isBlank()) return
        val current = MultiAccountCodec.decodeAccounts(prefs.getString(KEY_ACCOUNTS, null))
            .filterNot { it.uid == uid }
        prefs.edit()
            .remove(credKey(uid))
            .putString(KEY_ACCOUNTS, MultiAccountCodec.encodeAccounts(current))
            .apply()
        sharedAccountsFlow.value = MultiAccountCodec.decodeAccounts(MultiAccountCodec.encodeAccounts(current))
    }

    private fun ensureLoaded() {
        if (!initialized) {
            synchronized(MultiAccountManager::class.java) {
                if (!initialized) {
                    val decoded = MultiAccountCodec.decodeAccounts(prefs.getString(KEY_ACCOUNTS, null))
                    sharedAccountsFlow.value = decoded
                    initialized = true
                }
            }
        }
    }

    private fun persistList(list: List<SavedAccountEntry>) {
        val sorted = MultiAccountCodec.decodeAccounts(MultiAccountCodec.encodeAccounts(list))
        prefs.edit().putString(KEY_ACCOUNTS, MultiAccountCodec.encodeAccounts(sorted)).apply()
        sharedAccountsFlow.value = sorted
    }

    private fun saveCredentialInternal(uid: String, password: String): Boolean {
        val encrypted = encryptSecret(password) ?: return false
        return prefs.edit().putString(credKey(uid), encrypted).commit()
    }

    private fun credKey(uid: String): String = "cred_$uid"

    private fun getOrCreateAesKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return@runCatching existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.getOrNull()
    }

    private fun encryptSecret(plain: String): String? {
        return runCatching {
            val secretKey = getOrCreateAesKey() ?: return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            "$ivB64:$dataB64"
        }.getOrNull()
    }

    private fun decryptSecret(payload: String): String? {
        return runCatching {
            val sep = payload.indexOf(':')
            if (sep <= 0 || sep + 1 >= payload.length) return null
            val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
            val data = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
            val secretKey = getOrCreateAesKey() ?: return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        const val MAX_SAVED_ACCOUNTS = MultiAccountCodec.MAX_SAVED_ACCOUNTS
        private const val PREFS_NAME = "imachat_multi_accounts"
        private const val KEY_ACCOUNTS = "saved_accounts_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "imachat_multi_account_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

        @Volatile
        private var initialized = false
        private val sharedAccountsFlow = MutableStateFlow<List<SavedAccountEntry>>(emptyList())
    }
}
