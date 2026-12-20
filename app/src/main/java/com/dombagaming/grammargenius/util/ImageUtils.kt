package com.dombagaming.grammargenius.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class NormalizedCropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

object ImageUtils {

    fun createCameraPhotoUri(context: Context): Uri {
        val file = File(context.cacheDir, "camera_photo_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun copyUriToCache(context: Context, sourceUri: Uri): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(context.cacheDir, "shared_image_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            Uri.fromFile(destFile)
        }.getOrNull()
    }

    suspend fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1800
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var inSampleSize = 1
            while (bounds.outWidth / inSampleSize > maxDimension * 2 ||
                bounds.outHeight / inSampleSize > maxDimension * 2
            ) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null

            val rotation = readExifRotation(context, uri)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            scaleDownIfNeeded(rotated, maxDimension)
        }.getOrNull()
    }

    suspend fun cropAndSaveToCache(
        context: Context,
        sourceUri: Uri,
        cropRect: NormalizedCropRect
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = loadOrientedBitmap(context, sourceUri, maxDimension = 2048)
                ?: return@withContext null

            val x = (cropRect.left.coerceIn(0f, 1f) * bitmap.width).roundToInt()
                .coerceIn(0, bitmap.width - 1)
            val y = (cropRect.top.coerceIn(0f, 1f) * bitmap.height).roundToInt()
                .coerceIn(0, bitmap.height - 1)
            val right = (cropRect.right.coerceIn(0f, 1f) * bitmap.width).roundToInt()
                .coerceIn(x + 1, bitmap.width)
            val bottom = (cropRect.bottom.coerceIn(0f, 1f) * bitmap.height).roundToInt()
                .coerceIn(y + 1, bitmap.height)

            val width = max(1, right - x)
            val height = max(1, bottom - y)

            val cropped = Bitmap.createBitmap(bitmap, x, y, width, height)
            if (cropped !== bitmap) bitmap.recycle()

            val outFile = File(context.cacheDir, "cropped_image_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            cropped.recycle()
            Uri.fromFile(outFile)
        }.getOrNull()
    }

    suspend fun encodeUriToBase64Jpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600,
        quality: Int = 85
    ): String = withContext(Dispatchers.IO) {
        val bitmap = loadOrientedBitmap(context, uri, maxDimension)
            ?: throw IllegalStateException("Could not read selected image.")
        try {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        } finally {
            bitmap.recycle()
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val targetW = max(1, (bitmap.width * ratio).roundToInt())
        val targetH = max(1, (bitmap.height * ratio).roundToInt())
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
