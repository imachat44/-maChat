package com.example.core.util

import android.net.Uri
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer

class DataUriFetcher(
    private val data: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val raw = data.toString()
        val commaIndex = raw.indexOf(',')
        if (commaIndex <= 5 || commaIndex >= raw.lastIndex) return null

        val header = raw.substring(5, commaIndex)
        val payload = raw.substring(commaIndex + 1)
        val mimeType = header.substringBefore(';')
            .trim()
            .ifBlank { "image/jpeg" }
        val isBase64 = header.contains(";base64", ignoreCase = true)

        val bytes = try {
            if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                Uri.decode(payload).toByteArray(Charsets.UTF_8)
            }
        } catch (_: Throwable) {
            return null
        }

        if (bytes.isEmpty()) return null

        val buffer = Buffer().write(bytes)
        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = mimeType,
            dataSource = DataSource.MEMORY
        )
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            return if (data.scheme.equals("data", ignoreCase = true)) {
                DataUriFetcher(data, options)
            } else {
                null
            }
        }
    }
}
