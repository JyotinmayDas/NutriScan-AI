package com.example.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.min

private const val MAX_BASE64_LENGTH = 58_000

object ThumbnailCodec {

    fun encodeThumbnailBase64(source: Bitmap): String? {
        return try {
            val cropSize = min(source.width, source.height).coerceAtLeast(1)
            val startX = ((source.width - cropSize) / 2).coerceAtLeast(0)
            val startY = ((source.height - cropSize) / 2).coerceAtLeast(0)
            val square = Bitmap.createBitmap(source, startX, startY, cropSize, cropSize)

            val attempts = listOf(
                240 to 62,
                220 to 52,
                192 to 44,
                160 to 36
            )
            var result: String? = null
            for ((dim, quality) in attempts) {
                val scaled = if (square.width > dim) {
                    Bitmap.createScaledBitmap(square, dim, dim, true)
                } else {
                    square
                }
                val stream = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
                val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                if (scaled !== square && scaled !== source) {
                    scaled.recycle()
                }
                if (encoded.length <= MAX_BASE64_LENGTH) {
                    result = encoded
                    break
                }
            }
            if (square !== source) {
                square.recycle()
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    fun decodeThumbnailBitmap(encoded: String): Bitmap? {
        if (encoded.isBlank()) return null
        return try {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
