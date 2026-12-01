package com.udistrital.reciclajeppc.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object PhotoContent {
    private const val PREFIX = "data:image/jpeg;base64,"
    private const val MAX_BYTES = 100_000

    suspend fun share(context: Context, source: String): String = withContext(Dispatchers.IO) {
        if (source.startsWith(PREFIX)) return@withContext source
        val bitmap = readPicked(context, Uri.parse(source)) ?: error("Unreadable image")
        val buffer = ByteArrayOutputStream()
        var quality = 80
        do {
            buffer.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
            quality -= 10
        } while (buffer.size() > MAX_BYTES && quality >= 10)
        check(buffer.size() <= MAX_BYTES)
        PREFIX + Base64.encodeToString(buffer.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun display(context: Context, source: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (source.startsWith(PREFIX) && source.length <= 140_000) {
                val bytes = Base64.decode(source.substring(PREFIX.length), Base64.DEFAULT)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (opts.outWidth in 1..1024 && opts.outHeight in 1..1024)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
            } else if (source.startsWith("content://media/") || source.startsWith("content://com.android.providers.media.")) {
                readPicked(context, Uri.parse(source))
            } else null
        } catch (_: Exception) { null }
    }

    private fun readPicked(context: Context, uri: Uri): Bitmap? {
        require(uri.scheme == "content")
        val resolver = context.contentResolver
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > 640) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}
