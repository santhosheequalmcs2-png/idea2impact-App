package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private const val CAMERA_CAPTURE_DIR = "camera_captures"
private const val PROFILE_PHOTO_DIR = "profile_photos"
private const val PROFILE_PREVIEW_MAX_EDGE_PX = 1024
private const val PROFILE_AVATAR_TARGET_PX = 512
private const val PROFILE_AVATAR_JPEG_QUALITY = 88

data class PreparedPhotoPreview(
    val uri: String,
    val filePath: String,
    val width: Int,
    val height: Int
)

internal data class CropSquareRect(
    val left: Int,
    val top: Int,
    val size: Int
)

internal fun computeInSampleSize(rawWidth: Int, rawHeight: Int, targetSize: Int): Int {
    if (rawWidth <= 0 || rawHeight <= 0 || targetSize <= 0) return 1
    var inSampleSize = 1
    while ((rawWidth / (inSampleSize * 2)) >= targetSize &&
        (rawHeight / (inSampleSize * 2)) >= targetSize
    ) {
        inSampleSize *= 2
    }
    return inSampleSize.coerceAtLeast(1)
}

internal fun sanitizeUserIdForFileName(userId: String): String {
    val cleaned = userId.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
    return cleaned.ifBlank { "user" }.take(36)
}

/**
 * Computes the exact square crop region in source bitmap pixels matching a circular crop viewport
 * with normalized zoom (>= 1f) and pan offsets in [-1f, 1f].
 */
internal fun computeNormalizedCropRect(
    sourceWidth: Int,
    sourceHeight: Int,
    zoom: Float,
    panX: Float,
    panY: Float
): CropSquareRect {
    val safeW = sourceWidth.coerceAtLeast(1)
    val safeH = sourceHeight.coerceAtLeast(1)
    val minEdge = minOf(safeW, safeH)
    val safeZoom = zoom.coerceIn(1f, 4f)
    val cropSize = (minEdge / safeZoom).roundToInt().coerceIn(1, minEdge)

    val maxShiftX = (safeW - cropSize) / 2f
    val maxShiftY = (safeH - cropSize) / 2f
    val clampedPanX = panX.coerceIn(-1f, 1f)
    val clampedPanY = panY.coerceIn(-1f, 1f)

    // Positive panX means the user dragged the image to the right, shifting the crop window left.
    val centerX = safeW / 2f - clampedPanX * maxShiftX
    val centerY = safeH / 2f - clampedPanY * maxShiftY

    val left = (centerX - cropSize / 2f).roundToInt().coerceIn(0, safeW - cropSize)
    val top = (centerY - cropSize / 2f).roundToInt().coerceIn(0, safeH - cropSize)
    return CropSquareRect(left = left, top = top, size = cropSize)
}

object ProfilePhotoStorage {

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val captureDir = File(context.cacheDir, CAMERA_CAPTURE_DIR).apply {
            if (!exists()) mkdirs()
        }
        val captureFile = File(captureDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            captureFile
        )
        return captureFile to uri
    }

    /**
     * Copies a photo chosen via the zero-permission Android Photo Picker into cacheDir and prepares
     * an EXIF-oriented, bounded temporary preview file for the interactive circular cropper.
     */
    suspend fun prepareGalleryPhotoPreview(
        context: Context,
        sourceUri: Uri
    ): Result<PreparedPhotoPreview> = withContext(Dispatchers.IO) {
        val captureDir = File(context.cacheDir, CAMERA_CAPTURE_DIR).apply {
            if (!exists()) mkdirs()
        }
        val tempFile = File(captureDir, "gallery_${System.currentTimeMillis()}.tmp")
        try {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to open selected gallery photo.")
                )
            val maxBytes = 25L * 1024L * 1024L
            var totalCopied = 0L
            input.use { stream ->
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        totalCopied += read
                        if (totalCopied > maxBytes) {
                            throw IllegalStateException("Selected photo is too large to process.")
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }
            if (totalCopied <= 0L) {
                runCatching { tempFile.delete() }
                return@withContext Result.failure(
                    IllegalStateException("Selected gallery photo is empty.")
                )
            }
            prepareCapturedPhotoPreview(context = context, sourceFile = tempFile)
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Decodes and EXIF-orients the camera capture into a bounded temporary preview file in cacheDir
     * so the user can inspect and adjust the circular crop immediately before saving.
     */
    suspend fun prepareCapturedPhotoPreview(
        context: Context,
        sourceFile: File
    ): Result<PreparedPhotoPreview> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                return@withContext Result.failure(
                    IllegalStateException("Captured photo file is empty or missing.")
                )
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(
                    IllegalStateException("Unable to read captured image.")
                )
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(
                    rawWidth = bounds.outWidth,
                    rawHeight = bounds.outHeight,
                    targetSize = PROFILE_PREVIEW_MAX_EDGE_PX
                )
            }
            val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to decode captured photo.")
                )

            val oriented = applyExifOrientation(decoded, sourceFile.absolutePath)
            if (oriented !== decoded) {
                decoded.recycle()
            }

            val finalPreview = scaleDownMaxEdge(oriented, PROFILE_PREVIEW_MAX_EDGE_PX)
            if (finalPreview !== oriented) {
                oriented.recycle()
            }

            val width = finalPreview.width
            val height = finalPreview.height

            val previewDir = File(context.cacheDir, CAMERA_CAPTURE_DIR).apply {
                if (!exists()) mkdirs()
            }
            val previewFile = File(previewDir, "preview_${System.currentTimeMillis()}.jpg")
            FileOutputStream(previewFile).use { out ->
                val ok = finalPreview.compress(Bitmap.CompressFormat.JPEG, 92, out)
                if (!ok) {
                    finalPreview.recycle()
                    return@withContext Result.failure(
                        IllegalStateException("Failed to prepare preview image.")
                    )
                }
            }
            finalPreview.recycle()

            // Remove the raw camera capture and any stale preview files.
            runCatching { sourceFile.delete() }
            previewDir.listFiles()?.forEach { existing ->
                if (existing.name.startsWith("preview_") &&
                    existing.absolutePath != previewFile.absolutePath
                ) {
                    runCatching { existing.delete() }
                }
            }

            Result.success(
                PreparedPhotoPreview(
                    uri = Uri.fromFile(previewFile).toString(),
                    filePath = previewFile.absolutePath,
                    width = width,
                    height = height
                )
            )
        } catch (e: Exception) {
            runCatching { sourceFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Renders the user's chosen circular crop region into a permanent 512x512 JPEG in app-private
     * internal storage and returns its file:// URI.
     */
    suspend fun saveCroppedProfilePhoto(
        context: Context,
        previewFile: File,
        userId: String,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f,
        preserveAvatarUri: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!previewFile.exists() || previewFile.length() == 0L) {
                return@withContext Result.failure(
                    IllegalStateException("Preview photo file is missing.")
                )
            }

            val decoded = BitmapFactory.decodeFile(previewFile.absolutePath)
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to decode preview photo.")
                )

            val cropRect = computeNormalizedCropRect(
                sourceWidth = decoded.width,
                sourceHeight = decoded.height,
                zoom = zoom,
                panX = panX,
                panY = panY
            )
            val cropped = Bitmap.createBitmap(
                decoded,
                cropRect.left,
                cropRect.top,
                cropRect.size,
                cropRect.size
            )
            if (cropped !== decoded) {
                decoded.recycle()
            }

            val square = if (cropped.width <= PROFILE_AVATAR_TARGET_PX) {
                cropped
            } else {
                Bitmap.createScaledBitmap(
                    cropped,
                    PROFILE_AVATAR_TARGET_PX,
                    PROFILE_AVATAR_TARGET_PX,
                    true
                ).also {
                    if (it !== cropped) cropped.recycle()
                }
            }

            val safeUid = sanitizeUserIdForFileName(userId)
            val destDir = File(context.filesDir, PROFILE_PHOTO_DIR).apply {
                if (!exists()) mkdirs()
            }
            val prefix = "avatar_${safeUid}_"
            val destFile = File(destDir, "${prefix}${System.currentTimeMillis()}.jpg")

            FileOutputStream(destFile).use { out ->
                val ok = square.compress(Bitmap.CompressFormat.JPEG, PROFILE_AVATAR_JPEG_QUALITY, out)
                if (!ok) {
                    square.recycle()
                    return@withContext Result.failure(
                        IllegalStateException("Failed to compress profile photo.")
                    )
                }
            }
            square.recycle()

            val preservedPath = preserveAvatarUri
                ?.takeIf { it.startsWith("file://") }
                ?.let { runCatching { Uri.parse(it).path }.getOrNull() }

            destDir.listFiles()?.forEach { existing ->
                if (existing.name.startsWith(prefix) &&
                    existing.absolutePath != destFile.absolutePath &&
                    existing.absolutePath != preservedPath
                ) {
                    runCatching { existing.delete() }
                }
            }

            Result.success(Uri.fromFile(destFile).toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveCapturedProfilePhoto(
        context: Context,
        sourceFile: File,
        userId: String,
        preserveAvatarUri: String? = null
    ): Result<String> {
        val preview = prepareCapturedPhotoPreview(context, sourceFile).getOrElse {
            return Result.failure(it)
        }
        return saveCroppedProfilePhoto(
            context = context,
            previewFile = File(preview.filePath),
            userId = userId,
            zoom = 1f,
            panX = 0f,
            panY = 0f,
            preserveAvatarUri = preserveAvatarUri
        )
    }

    private fun scaleDownMaxEdge(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxEdge) return source
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val targetW = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, filePath: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(filePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
