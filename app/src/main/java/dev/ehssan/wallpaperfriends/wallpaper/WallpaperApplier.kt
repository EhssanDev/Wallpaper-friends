package dev.ehssan.wallpaperfriends.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WallpaperApplier {

    /** Applies the given image bytes to both the home screen and the lock screen. */
    suspend fun apply(context: Context, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalArgumentException("Not a valid image")
        val manager = WallpaperManager.getInstance(context)
        manager.setBitmap(
            bitmap,
            null,
            true,
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        )
    }
}
