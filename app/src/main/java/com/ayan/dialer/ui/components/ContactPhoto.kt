package com.ayan.dialer.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Decoded contact photos, kept in memory only while the app runs. */
private object PhotoCache : LruCache<String, ImageBitmap>(120)

/**
 * The contact photo at [uri] (a ContactsContract content:// URI), decoded off the main thread at
 * about [sizePx], or null while loading, when there is none, or when it can't be read.
 */
@Composable
fun rememberContactPhoto(uri: String?, sizePx: Int): ImageBitmap? {
    if (uri == null || LocalInspectionMode.current) return null
    val context = LocalContext.current
    val key = "$uri@$sizePx"
    val photo by produceState(PhotoCache.get(key), key) {
        if (value == null) value = withContext(Dispatchers.IO) { decode(context, uri, sizePx) }?.also { PhotoCache.put(key, it) }
    }
    return photo
}

private fun decode(context: Context, uri: String, sizePx: Int): ImageBitmap? = try {
    val source = ImageDecoder.createSource(context.contentResolver, uri.toUri())
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val scale = sizePx.toFloat() / minOf(info.size.width, info.size.height)
        if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
    }.asImageBitmap()
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
} catch (_: IllegalArgumentException) {
    null
}
