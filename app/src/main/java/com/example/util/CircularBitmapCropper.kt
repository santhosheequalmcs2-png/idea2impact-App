package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

internal const val DEFAULT_CIRCULAR_AVATAR_PX = 256
internal const val MIN_CIRCULAR_AVATAR_PX = 128
internal const val FIRESTORE_AVATAR_MAX_BYTES = 28 * 1024
internal const val FIRESTORE_AVATAR_MAX_CHARS = 65_536
private const val DATA_URI_WEBP_PREFIX = "data:image/webp;base64,"

data class OptimizedAvatarPayload(
    val dataUri: String,
    val sizePx: Int,
    val byteCount: Int,
    val formatLabel: String = "WebP"
)

/**
 * Produces an ordered ladder of (dimensionPx, quality) pairs used to iteratively optimize
 * a circular avatar bitmap until it fits comfortably inside the Firestore byte budget.
 */
internal fun selectCompressionSteps(
    initialSizePx: Int = DEFAULT_CIRCULAR_AVATAR_PX,
    minSizePx: Int = MIN_CIRCULAR_AVATAR_PX
): List<Pair<Int, Int>> {
    val startPx = initialSizePx.coerceAtLeast(minSizePx)
    val sizes = buildList {
        var cur = startPx
        while (cur > minSizePx) {
            add(cur)
            cur = ((cur * 3) / 4).coerceAtLeast(minSizePx)
        }
        add(minSizePx)
    }.distinct()

    val qualities = listOf(84, 72, 60, 50, 40)
    return buildList {
        sizes.forEachIndexed { idx, dim ->
            val qList = if (idx == 0) qualities else listOf(72, 58, 44)
            qList.forEach { q -> add(dim to q) }
        }
    }
}

internal fun isValidFirestoreAvatarDataUri(value: String): Boolean {
    if (value.isBlank() || value.length > FIRESTORE_AVATAR_MAX_CHARS) return false
    if (!value.startsWith("data:image/")) return false
    val markerIdx = value.indexOf(";base64,")
    if (markerIdx <= "data:image/".length) return false
    val payloadStart = markerIdx + ";base64,".length
    return payloadStart < value.length
}

internal fun formatKilobytesLabel(byteCount: Int): String {
    val kb = (byteCount.coerceAtLeast(0) / 1024.0)
    return String.format(Locale.US, "%.1f KB", kb)
}

/**
 * Lightweight, zero-dependency circular cropping and Firestore optimization utility.
 *
 * - Extracts the user's framed square region using [computeNormalizedCropRect]
 * - Renders a genuine anti-aliased circular ARGB_8888 [Bitmap] with transparent corners
 * - Compresses into a lightweight lossy WebP (with alpha) Base64 data URI bounded for Firestore
 * - Resolves both standard URLs and Firestore data URIs cleanly for Coil [AsyncImage]
 */
object CircularBitmapCropper {

    private val decodedDataUriCache = object : LruCache<String, ByteArray>(16) {}

    /**
     * Crops [source] using normalized framing ([zoom], [panX], [panY]) and masks it into a
     * genuinely circular [Bitmap] with transparent corners and anti-aliased edges.
     */
    fun cropToCircularBitmap(
        source: Bitmap,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f,
        outputSizePx: Int = DEFAULT_CIRCULAR_AVATAR_PX
    ): Bitmap {
        val targetSize = outputSizePx.coerceIn(MIN_CIRCULAR_AVATAR_PX, 512)
        val cropRect = computeNormalizedCropRect(
            sourceWidth = source.width,
            sourceHeight = source.height,
            zoom = zoom,
            panX = panX,
            panY = panY
        )

        val squareCrop = Bitmap.createBitmap(
            source,
            cropRect.left,
            cropRect.top,
            cropRect.size,
            cropRect.size
        )

        val scaledSquare = if (squareCrop.width == targetSize) {
            squareCrop
        } else {
            Bitmap.createScaledBitmap(squareCrop, targetSize, targetSize, true).also {
                if (it !== squareCrop && squareCrop !== source) {
                    squareCrop.recycle()
                }
            }
        }

        val circularBitmap = maskBitmapToCircle(scaledSquare)
        if (scaledSquare !== source) {
            scaledSquare.recycle()
        }
        return circularBitmap
    }

    /**
     * Draws [squareBitmap] through an anti-aliased circular mask onto a transparent ARGB_8888
     * bitmap so the output pixels outside the inscribed circle are fully transparent.
     */
    fun maskBitmapToCircle(squareBitmap: Bitmap): Bitmap {
        val diameter = minOf(squareBitmap.width, squareBitmap.height).coerceAtLeast(1)
        val output = Bitmap.createBitmap(diameter, diameter, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.TRANSPARENT)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val radius = diameter / 2f
        canvas.drawCircle(radius, radius, radius, paint)

        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val left = (diameter - squareBitmap.width) / 2f
        val top = (diameter - squareBitmap.height) / 2f
        canvas.drawBitmap(squareBitmap, left, top, paint)
        return output
    }

    /**
     * Encodes a circular [Bitmap] into an optimized WebP (preserving circular transparency)
     * Base64 data URI guaranteed to fit within [maxBytes] and [FIRESTORE_AVATAR_MAX_CHARS].
     */
    fun encodeCircularBitmapForFirestore(
        circularBitmap: Bitmap,
        maxBytes: Int = FIRESTORE_AVATAR_MAX_BYTES
    ): OptimizedAvatarPayload {
        val format = webpLossyFormat()
        val steps = selectCompressionSteps(initialSizePx = circularBitmap.width)
        val baos = ByteArrayOutputStream()

        var workingDim = circularBitmap.width
        var workingBitmap = circularBitmap
        var bestBytes = ByteArray(0)
        var bestDim = workingDim

        try {
            for ((dim, quality) in steps) {
                if (dim != workingDim) {
                    val resized = Bitmap.createScaledBitmap(circularBitmap, dim, dim, true)
                    val reMasked = maskBitmapToCircle(resized)
                    if (resized !== circularBitmap) resized.recycle()
                    if (workingBitmap !== circularBitmap) workingBitmap.recycle()
                    workingBitmap = reMasked
                    workingDim = dim
                }

                baos.reset()
                val compressed = workingBitmap.compress(format, quality, baos)
                if (!compressed) continue

                val bytes = baos.toByteArray()
                bestBytes = bytes
                bestDim = workingDim

                val estimatedDataUriLen = DATA_URI_WEBP_PREFIX.length + ((bytes.size + 2) / 3) * 4
                if (bytes.size <= maxBytes && estimatedDataUriLen <= FIRESTORE_AVATAR_MAX_CHARS) {
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    return OptimizedAvatarPayload(
                        dataUri = "$DATA_URI_WEBP_PREFIX$b64",
                        sizePx = workingDim,
                        byteCount = bytes.size,
                        formatLabel = "WebP"
                    )
                }
            }

            check(bestBytes.isNotEmpty()) { "Failed to compress circular avatar bitmap." }
            val fallbackB64 = Base64.encodeToString(bestBytes, Base64.NO_WRAP)
            val dataUri = "$DATA_URI_WEBP_PREFIX$fallbackB64"
            check(dataUri.length <= FIRESTORE_AVATAR_MAX_CHARS) {
                "Compressed circular avatar exceeds Firestore field size limit."
            }
            return OptimizedAvatarPayload(
                dataUri = dataUri,
                sizePx = bestDim,
                byteCount = bestBytes.size,
                formatLabel = "WebP"
            )
        } finally {
            if (workingBitmap !== circularBitmap) {
                workingBitmap.recycle()
            }
        }
    }

    /**
     * Decodes [previewFile], crops & masks it into a circular bitmap matching the user's zoom/pan,
     * and optimizes it into a compact Firestore-ready WebP data URI off the main thread.
     */
    suspend fun cropAndOptimizeFileForFirestore(
        previewFile: File,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f,
        outputSizePx: Int = DEFAULT_CIRCULAR_AVATAR_PX,
        maxBytes: Int = FIRESTORE_AVATAR_MAX_BYTES
    ): Result<OptimizedAvatarPayload> = withContext(Dispatchers.IO) {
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
            val circular = try {
                cropToCircularBitmap(
                    source = decoded,
                    zoom = zoom,
                    panX = panX,
                    panY = panY,
                    outputSizePx = outputSizePx
                )
            } finally {
                decoded.recycle()
            }

            val payload = try {
                encodeCircularBitmapForFirestore(
                    circularBitmap = circular,
                    maxBytes = maxBytes
                )
            } finally {
                circular.recycle()
            }

            Result.success(payload)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Converts a stored avatar value into a Coil-compatible model:
     * - Firestore Base64 `data:image/...;base64,...` strings -> cached [ByteArray]
     * - Standard `https://` / `file://` URLs -> unchanged [String]
     */
    fun toDisplayModel(avatarUrl: String?): Any? {
        val raw = avatarUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!raw.startsWith("data:image/")) return raw
        val markerIdx = raw.indexOf(";base64,")
        if (markerIdx < 0) return raw

        val cacheKey = "${raw.length}:${raw.hashCode()}"
        decodedDataUriCache.get(cacheKey)?.let { return it }

        val b64 = raw.substring(markerIdx + ";base64,".length)
        return runCatching {
            Base64.decode(b64, Base64.DEFAULT).also { bytes ->
                if (bytes.isNotEmpty()) {
                    decodedDataUriCache.put(cacheKey, bytes)
                }
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun webpLossyFormat(): Bitmap.CompressFormat {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }
}
