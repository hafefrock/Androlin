package id.androlin.app

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

class Prefs(context: Context) {
    private val store = context.getSharedPreferences("desktop", Context.MODE_PRIVATE)

    var pinned: Set<String>
        get() = store.getStringSet("pinned", emptySet()).orEmpty().toSet()
        set(value) = store.edit().putStringSet("pinned", value).apply()

    var wallpaper: String?
        get() = store.getString("wallpaper", null)
        set(value) = store.edit().putString("wallpaper", value).apply()
}

/** Menyimpan izin baca agar wallpaper tetap bisa dibuka setelah aplikasi dimulai ulang. */
fun keepReadAccess(context: Context, uri: Uri) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

fun loadWallpaper(context: Context, uri: String): ImageBitmap? = runCatching {
    val parsed = Uri.parse(uri)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    // Perkecil gambar besar supaya tidak kehabisan memori.
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(parsed)?.use {
        BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
    }
}.getOrNull()
