package com.example.hokm.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Handles privacy-safe, zero-permission personal avatar storage in app-private filesDir.
 * - Saves cropped/zoomed personal photos as 256x256 JPEG.
 * - Encodes/decodes compact 64x64 JPEG Base64 thumbnails for Bluetooth Classic peer sync.
 */
object AvatarStorageManager {
    private const val AVATAR_FILE_NAME = "profile_avatar.jpg"
    private const val SAVED_SIZE_PX = 256
    private const val SAVED_QUALITY = 86
    private const val BT_THUMB_SIZE_PX = 64
    private const val BT_THUMB_QUALITY = 62
    private const val MAX_DECODE_DIM = 1024

    fun avatarFile(context: Context): File = File(context.filesDir, AVATAR_FILE_NAME)

    /**
     * Safely decodes a picked image URI with power-of-two downsampling and EXIF rotation handling.
     */
    suspend fun decodeSampledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (max(boundsOpts.outWidth / sampleSize, boundsOpts.outHeight / sampleSize) > MAX_DECODE_DIM) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotationDeg = readExifRotation(context, uri)
            if (rotationDeg == 0) rawBitmap else rotateBitmap(rawBitmap, rotationDeg)
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated != source) source.recycle()
        return rotated
    }

    /**
     * Crops source bitmap based on interactive pan/zoom transform inside a square preview viewport
     * and writes a crisp 256x256 JPEG into app-private storage.
     */
    suspend fun saveCroppedAvatar(
        context: Context,
        source: Bitmap,
        scale: Float,
        offsetXFraction: Float,
        offsetYFraction: Float
    ): String? = withContext(Dispatchers.IO) {
        try {
            val outBitmap = renderCroppedSquare(source, SAVED_SIZE_PX, scale, offsetXFraction, offsetYFraction)
            val dest = avatarFile(context)
            FileOutputStream(dest).use { out ->
                outBitmap.compress(Bitmap.CompressFormat.JPEG, SAVED_QUALITY, out)
            }
            outBitmap.recycle()
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Pure pixel cropper producing a square bitmap of [outputSize] matching a center-cropped
     * square viewport with user [scale] (>= 1f) and normalized pan offsets.
     */
    fun renderCroppedSquare(
        source: Bitmap,
        outputSize: Int,
        scale: Float,
        offsetXFraction: Float,
        offsetYFraction: Float
    ): Bitmap {
        val safeScale = scale.coerceIn(1f, 4f)
        val out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val srcMin = min(source.width, source.height).toFloat()
        val cropSide = (srcMin / safeScale).coerceAtLeast(1f)

        val maxShiftX = ((source.width - cropSide) / 2f).coerceAtLeast(0f)
        val maxShiftY = ((source.height - cropSide) / 2f).coerceAtLeast(0f)

        // Positive offsetXFraction drags image right -> crop window shifts left
        val shiftX = (-offsetXFraction * srcMin / safeScale).coerceIn(-maxShiftX, maxShiftX)
        val shiftY = (-offsetYFraction * srcMin / safeScale).coerceIn(-maxShiftY, maxShiftY)

        val centerX = source.width / 2f + shiftX
        val centerY = source.height / 2f + shiftY

        val left = (centerX - cropSide / 2f).roundToInt().coerceIn(0, source.width - 1)
        val top = (centerY - cropSide / 2f).roundToInt().coerceIn(0, source.height - 1)
        val right = (left + cropSide.roundToInt()).coerceIn(left + 1, source.width)
        val bottom = (top + cropSide.roundToInt()).coerceIn(top + 1, source.height)

        canvas.drawBitmap(source, Rect(left, top, right, bottom), Rect(0, 0, outputSize, outputSize), paint)
        return out
    }

    fun deleteCustomAvatar(context: Context, path: String?): Boolean {
        return try {
            val baseDir = context.filesDir.canonicalFile
            val target = if (!path.isNullOrBlank()) File(path).canonicalFile else avatarFile(context).canonicalFile
            if (!target.path.startsWith(baseDir.path + File.separator)) return false
            if (target.exists()) target.delete() else true
        } catch (_: Exception) {
            false
        }
    }

    fun loadAvatarBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Compresses an avatar file or bitmap into a tiny Base64 JPEG (64x64) for Bluetooth Classic RFCOMM.
     */
    fun encodeFileToBtBase64(path: String?): String? {
        val bmp = loadAvatarBitmap(path) ?: return null
        return try {
            encodeBitmapToBtBase64(bmp)
        } finally {
            bmp.recycle()
        }
    }

    fun encodeBitmapToBtBase64(bitmap: Bitmap): String? {
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, BT_THUMB_SIZE_PX, BT_THUMB_SIZE_PX, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, BT_THUMB_QUALITY, baos)
            if (scaled != bitmap) scaled.recycle()
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBtBase64(base64: String?): Bitmap? {
        if (base64.isNullOrBlank() || base64.length > 24_000) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
