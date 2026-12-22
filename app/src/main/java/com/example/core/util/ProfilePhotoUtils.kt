package com.example.core.util

object ProfilePhotoUtils {
    const val MAX_PROFILE_PHOTOS = 3

    /**
     * Merges [primaryPhotoUrl] and [photoUrls] into a canonical list of up to [MAX_PROFILE_PHOTOS]
     * distinct non-blank photo URLs, always placing the active main photo first when present.
     */
    fun normalizeProfilePhotos(
        primaryPhotoUrl: String?,
        photoUrls: List<String>
    ): List<String> {
        val cleanMain = primaryPhotoUrl?.trim().orEmpty()
        val cleaned = photoUrls.map { it.trim() }.filter { it.isNotEmpty() }
        val merged = buildList {
            if (cleanMain.isNotEmpty()) {
                add(cleanMain)
            }
            for (url in cleaned) {
                if (url !in this) {
                    add(url)
                }
            }
        }
        return merged.take(MAX_PROFILE_PHOTOS)
    }

    /**
     * Adds a new photo or replaces an existing slot at [replaceIndex], returning (updatedList, mainPhotoUrl).
     * When adding the first photo or replacing the active main photo, updates mainPhotoUrl automatically.
     */
    fun addOrReplacePhoto(
        currentPhotos: List<String>,
        currentMainPhotoUrl: String,
        newPhotoUrl: String,
        replaceIndex: Int? = null
    ): Pair<List<String>, String> {
        val cleanNew = newPhotoUrl.trim()
        val normalized = normalizeProfilePhotos(currentMainPhotoUrl, currentPhotos).toMutableList()
        if (cleanNew.isEmpty()) {
            val fallbackMain = resolveMainPhotoUrl(normalized, currentMainPhotoUrl)
            return normalized to fallbackMain
        }
        if (replaceIndex != null && replaceIndex in normalized.indices) {
            val wasMain = normalized[replaceIndex] == currentMainPhotoUrl.trim() || replaceIndex == 0
            normalized.removeAt(replaceIndex)
            normalized.removeAll { it == cleanNew }
            val insertIdx = replaceIndex.coerceIn(0, normalized.size)
            normalized.add(insertIdx, cleanNew)
            val updated = normalized.take(MAX_PROFILE_PHOTOS)
            val nextMain = if (wasMain) cleanNew else resolveMainPhotoUrl(updated, currentMainPhotoUrl)
            return canonicalOrderWithMain(updated, nextMain) to nextMain
        }
        if (cleanNew in normalized) {
            val nextMain = resolveMainPhotoUrl(normalized, currentMainPhotoUrl).ifEmpty { cleanNew }
            return canonicalOrderWithMain(normalized, nextMain) to nextMain
        }
        if (normalized.size >= MAX_PROFILE_PHOTOS) {
            val fallbackMain = resolveMainPhotoUrl(normalized, currentMainPhotoUrl)
            return normalized to fallbackMain
        }
        normalized.add(cleanNew)
        val nextMain = currentMainPhotoUrl.trim().takeIf { it in normalized } ?: cleanNew
        return canonicalOrderWithMain(normalized, nextMain) to nextMain
    }

    /**
     * Promotes the photo at [index] to be the main profile photo (and places it first in the canonical list).
     */
    fun setMainPhotoAt(
        currentPhotos: List<String>,
        index: Int
    ): Pair<List<String>, String> {
        val normalized = currentPhotos.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_PROFILE_PHOTOS)
        if (index !in normalized.indices) {
            val fallback = normalized.firstOrNull().orEmpty()
            return normalized to fallback
        }
        val chosen = normalized[index]
        return canonicalOrderWithMain(normalized, chosen) to chosen
    }

    /**
     * Removes the photo at [index]. If the removed photo was the main profile photo,
     * promotes the next remaining photo as main (or "" if none remain).
     */
    fun removePhotoAt(
        currentPhotos: List<String>,
        currentMainPhotoUrl: String,
        index: Int
    ): Pair<List<String>, String> {
        val normalized = normalizeProfilePhotos(currentMainPhotoUrl, currentPhotos).toMutableList()
        if (index !in normalized.indices) {
            val fallback = resolveMainPhotoUrl(normalized, currentMainPhotoUrl)
            return normalized to fallback
        }
        val removed = normalized.removeAt(index)
        if (normalized.isEmpty()) {
            return emptyList<String>() to ""
        }
        val nextMain = if (removed == currentMainPhotoUrl.trim() || currentMainPhotoUrl.trim() !in normalized) {
            normalized.first()
        } else {
            currentMainPhotoUrl.trim()
        }
        return canonicalOrderWithMain(normalized, nextMain) to nextMain
    }

    private fun resolveMainPhotoUrl(photos: List<String>, candidateMain: String): String {
        val clean = candidateMain.trim()
        return if (clean.isNotEmpty() && clean in photos) clean else photos.firstOrNull().orEmpty()
    }

    private fun canonicalOrderWithMain(photos: List<String>, mainPhoto: String): List<String> {
        val cleanMain = mainPhoto.trim()
        if (cleanMain.isEmpty() || cleanMain !in photos) return photos.take(MAX_PROFILE_PHOTOS)
        return (listOf(cleanMain) + photos.filter { it != cleanMain }).take(MAX_PROFILE_PHOTOS)
    }
}
