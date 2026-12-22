package com.example.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.FontScaleOption
import com.example.core.model.ThemeMode
import com.example.core.model.safeEnum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private val Context.dataStore by preferencesDataStore(name = "imachat_ui_prefs")

enum class ChatBackgroundMode {
    DEFAULT,
    COLOR,
    IMAGE
}

data class ChatBackgroundConfig(
    val mode: ChatBackgroundMode = ChatBackgroundMode.DEFAULT,
    val colorArgb: Long = 0L,
    val secondaryColorArgb: Long = 0L,
    val imagePath: String = "",
    val overlayDim: Float = 0.25f
)

data class LocalAppearanceState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontScale: FontScaleOption = FontScaleOption.MEDIUM,
    val chatWallpaper: String = "DEFAULT",
    val languageCode: String = "tr",
    val chatBackgrounds: Map<String, ChatBackgroundConfig> = emptyMap()
)

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val fontScaleKey = stringPreferencesKey("font_scale")
    private val wallpaperKey = stringPreferencesKey("chat_wallpaper")
    private val languageKey = stringPreferencesKey("language_code")
    private val chatBackgroundsKey = stringPreferencesKey("chat_backgrounds_json")

    val appearanceFlow: Flow<LocalAppearanceState> = context.dataStore.data.map { prefs ->
        LocalAppearanceState(
            themeMode = safeEnum(prefs[themeKey], ThemeMode.SYSTEM),
            fontScale = safeEnum(prefs[fontScaleKey], FontScaleOption.MEDIUM),
            chatWallpaper = prefs[wallpaperKey] ?: "DEFAULT",
            languageCode = prefs[languageKey] ?: "tr",
            chatBackgrounds = decodeBackgrounds(prefs[chatBackgroundsKey])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setFontScale(scale: FontScaleOption) {
        context.dataStore.edit { it[fontScaleKey] = scale.name }
    }

    suspend fun setChatWallpaper(wallpaper: String) {
        context.dataStore.edit { it[wallpaperKey] = wallpaper }
    }

    suspend fun setLanguageCode(code: String) {
        context.dataStore.edit { it[languageKey] = code }
    }

    suspend fun setChatBackgroundColor(
        chatId: String,
        primaryColorArgb: Long,
        secondaryColorArgb: Long = primaryColorArgb
    ) {
        deleteStoredWallpaperFiles(chatId)
        updateChatBackgroundMap(chatId) {
            ChatBackgroundConfig(
                mode = ChatBackgroundMode.COLOR,
                colorArgb = primaryColorArgb,
                secondaryColorArgb = secondaryColorArgb,
                imagePath = "",
                overlayDim = 0f
            )
        }
    }

    suspend fun saveChatBackgroundImage(
        chatId: String,
        uri: Uri,
        overlayDim: Float = 0.25f
    ): Boolean = withContext(Dispatchers.IO) {
        val savedPath = writeWallpaperBitmapFromUri(chatId, uri) ?: return@withContext false
        updateChatBackgroundMap(chatId) { current ->
            ChatBackgroundConfig(
                mode = ChatBackgroundMode.IMAGE,
                colorArgb = 0L,
                secondaryColorArgb = 0L,
                imagePath = savedPath,
                overlayDim = current?.overlayDim?.takeIf { current.mode == ChatBackgroundMode.IMAGE } ?: overlayDim
            )
        }
        true
    }

    suspend fun setChatBackgroundOverlayDim(chatId: String, overlayDim: Float) {
        updateChatBackgroundMap(chatId) { current ->
            val base = current ?: ChatBackgroundConfig()
            base.copy(overlayDim = overlayDim.coerceIn(0f, 0.65f))
        }
    }

    suspend fun resetChatBackground(chatId: String) {
        deleteStoredWallpaperFiles(chatId)
        context.dataStore.edit { prefs ->
            val map = decodeBackgrounds(prefs[chatBackgroundsKey]).toMutableMap()
            map.remove(chatId)
            prefs[chatBackgroundsKey] = encodeBackgrounds(map)
        }
    }

    private suspend fun updateChatBackgroundMap(
        chatId: String,
        transform: (ChatBackgroundConfig?) -> ChatBackgroundConfig
    ) {
        context.dataStore.edit { prefs ->
            val map = decodeBackgrounds(prefs[chatBackgroundsKey]).toMutableMap()
            map[chatId] = transform(map[chatId])
            prefs[chatBackgroundsKey] = encodeBackgrounds(map)
        }
    }

    private fun safePrefixForChat(chatId: String): String =
        "wp_${chatId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_"

    private fun wallpaperDir(): File =
        File(context.filesDir, "chat_wallpapers").apply { if (!exists()) mkdirs() }

    private fun deleteStoredWallpaperFiles(chatId: String) {
        try {
            val dir = wallpaperDir()
            val prefix = safePrefixForChat(chatId)
            dir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
        } catch (_: Exception) {
        }
    }

    private fun writeWallpaperBitmapFromUri(chatId: String, uri: Uri): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = 1440
            var sampleSize = 1
            while ((boundsOpts.outWidth / sampleSize) > maxDim * 2 || (boundsOpts.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val w = decoded.width
            val h = decoded.height
            val scale = minOf(1f, maxDim.toFloat() / maxOf(w, h).toFloat())
            val finalBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            deleteStoredWallpaperFiles(chatId)
            val destFile = File(wallpaperDir(), "${safePrefixForChat(chatId)}${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (finalBitmap != decoded) {
                finalBitmap.recycle()
            }
            decoded.recycle()
            destFile.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeBackgrounds(raw: String?): Map<String, ChatBackgroundConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, ChatBackgroundConfig>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val chatId = keys.next()
                val obj = root.optJSONObject(chatId) ?: continue
                result[chatId] = ChatBackgroundConfig(
                    mode = safeEnum(obj.optString("mode"), ChatBackgroundMode.DEFAULT),
                    colorArgb = obj.optLong("colorArgb", 0L),
                    secondaryColorArgb = obj.optLong("secondaryColorArgb", 0L),
                    imagePath = obj.optString("imagePath", ""),
                    overlayDim = obj.optDouble("overlayDim", 0.25).toFloat().coerceIn(0f, 0.65f)
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeBackgrounds(map: Map<String, ChatBackgroundConfig>): String {
        val root = JSONObject()
        map.forEach { (chatId, cfg) ->
            val obj = JSONObject().apply {
                put("mode", cfg.mode.name)
                put("colorArgb", cfg.colorArgb)
                put("secondaryColorArgb", cfg.secondaryColorArgb)
                put("imagePath", cfg.imagePath)
                put("overlayDim", cfg.overlayDim.toDouble())
            }
            root.put(chatId, obj)
        }
        return root.toString()
    }
}
