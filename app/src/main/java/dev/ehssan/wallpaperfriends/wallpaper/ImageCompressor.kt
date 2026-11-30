package dev.ehssan.wallpaperfriends.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** Shrinks a picked photo so it fits as one Firestore field (no paid Storage
 *  product, no billing account needed - the whole point of this app staying
 *  free). Targets a conservative size well under Firestore's 1 MiB document
 *  cap, leaving room for the base64 inflation and the request's other fields. */
object ImageCompressor {

    private const val MAX_DIMENSION = 1440
    private const val TARGET_BYTES = 650_000

    suspend fun compress(original: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        val bitmap = decodeScaled(original, MAX_DIMENSION)
            ?: throw IllegalArgumentException("Not a valid image")

        var quality = 85
        var current = bitmap
        var encoded = jpeg(current, quality)

        var attempts = 0
        while (encoded.size > TARGET_BYTES && attempts < 8) {
            attempts++
            if (quality > 45) {
                quality -= 15
            } else {
                val newWidth = max(1, (current.width * 0.8).toInt())
                val newHeight = max(1, (current.height * 0.8).toInt())
                current = Bitmap.createScaledBitmap(current, newWidth, newHeight, true)
                quality = 65
            }
            encoded = jpeg(current, quality)
        }
        encoded
    }

    private fun jpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        return stream.toByteArray()
    }

    /** Decodes with inSampleSize so we never hold a huge bitmap in memory just
     *  to immediately scale it down. */
    private fun decodeScaled(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxDimension || bounds.outHeight / (sample * 2) >= maxDimension) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        val largestSide = max(decoded.width, decoded.height)
        if (largestSide <= maxDimension) return decoded

        val scale = maxDimension.toFloat() / largestSide
        return Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
    }
}
