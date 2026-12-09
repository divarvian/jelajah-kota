package com.arvian.jelajahkota.core.common.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PreparedImageUpload(
    val bytes: ByteArray,
    val mimeType: String
)

/**
 * Memory-safe bounded reader and auto-resizer / compressor for Android Photo Picker URIs.
 * Prevents OutOfMemoryError by rejecting raw streams exceeding [MAX_RAW_READ_BYTES] BEFORE
 * buffering, downsampling large camera shots to [maxDimensionPx], and iteratively compressing
 * JPEG output so high-resolution phone photos fit bucket limits cleanly.
 */
object ImageCompressor {
    const val AVATAR_MAX_DIMENSION_PX = 512
    const val AVATAR_MAX_BYTES = 2 * 1024 * 1024 // 2 MB

    const val GALLERY_MAX_DIMENSION_PX = 1600
    const val GALLERY_MAX_BYTES = 5 * 1024 * 1024 // 5 MB

    /** Absolute safety ceiling on raw source stream size to prevent OOM on huge RAW files. */
    const val MAX_RAW_READ_BYTES = 25 * 1024 * 1024 // 25 MB

    private const val STREAM_BUFFER_SIZE = 16 * 1024

    /**
     * Reads up to [maxBytes] from [input], failing fast the moment a single extra byte is seen.
     */
    fun readBoundedBytes(input: InputStream, maxBytes: Int): Result<ByteArray> {
        if (maxBytes <= 0) {
            return Result.failure(IllegalArgumentException("Batas ukuran file tidak valid."))
        }
        val output = ByteArrayOutputStream(min(maxBytes, 256 * 1024))
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                val maxMb = max(1, maxBytes / (1024 * 1024))
                return Result.failure(
                    IllegalArgumentException("Ukuran file sumber terlalu besar (maksimal $maxMb MB).")
                )
            }
            output.write(buffer, 0, read)
        }
        val bytes = output.toByteArray()
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("File gambar kosong atau tidak dapat dibaca."))
        }
        return Result.success(bytes)
    }

    /**
     * Computes scaled target dimensions preserving aspect ratio so the longer edge is <= [maxDim].
     */
    fun computeScaledDimensions(width: Int, height: Int, maxDim: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0 || maxDim <= 0) return width to height
        val longest = max(width, height)
        if (longest <= maxDim) return width to height
        val scale = maxDim.toFloat() / longest.toFloat()
        val targetW = (width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (height * scale).roundToInt().coerceAtLeast(1)
        return targetW to targetH
    }

    /**
     * Computes power-of-two [BitmapFactory.Options.inSampleSize] so decoded bounds stay close to [maxDim].
     */
    fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sampleSize = 1
        if (width > maxDim || height > maxDim) {
            var halfW = width / 2
            var halfH = height / 2
            while (halfW >= maxDim || halfH >= maxDim) {
                sampleSize *= 2
                halfW /= 2
                halfH /= 2
            }
        }
        return sampleSize.coerceAtLeast(1)
    }

    /**
     * Safely inspects, downsamples, and compresses an image [uri] for upload.
     * Note: [ImageDecoder] (API 28+) automatically respects EXIF orientation tags.
     */
    fun prepareFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        maxDimensionPx: Int,
        targetMaxBytes: Int
    ): Result<PreparedImageUpload> {
        val declaredMime = contentResolver.getType(uri)?.lowercase()

        // Fast-path: check file descriptor declared size before touching bytes
        val declaredSize = runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        if (declaredSize > MAX_RAW_READ_BYTES) {
            val maxMb = MAX_RAW_READ_BYTES / (1024 * 1024)
            return Result.failure(
                IllegalArgumentException("Ukuran file sumber terlalu besar (maksimal $maxMb MB).")
            )
        }

        // Decode downsampled bitmap directly from URI
        val decodedResult = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val size = info.size
                    val (targetW, targetH) = computeScaledDimensions(size.width, size.height, maxDimensionPx)
                    decoder.setTargetSize(targetW, targetH)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val rawBytes = contentResolver.openInputStream(uri)?.use { stream ->
                    readBoundedBytes(stream, MAX_RAW_READ_BYTES).getOrThrow()
                } ?: error("Tidak dapat membuka file gambar yang dipilih.")

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    error("Format gambar tidak dikenali. Gunakan JPG, PNG, atau WebP.")
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
                }
                val sampled = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: error("Gagal memproses gambar yang dipilih.")

                val (targetW, targetH) = computeScaledDimensions(sampled.width, sampled.height, maxDimensionPx)
                if (sampled.width != targetW || sampled.height != targetH) {
                    val scaled = sampled.scale(targetW, targetH)
                    if (scaled != sampled) sampled.recycle()
                    scaled
                } else {
                    sampled
                }
            }
        }

        val bitmap = decodedResult.getOrElse { error ->
            // If file is already small and valid (e.g., unit/edge format), fall back to bounded raw read
            if (declaredMime in setOf("image/jpeg", "image/jpg", "image/png", "image/webp")) {
                val rawFallback = runCatching {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        readBoundedBytes(stream, targetMaxBytes).getOrThrow()
                    }
                }.getOrNull()
                if (rawFallback != null) {
                    val normalizedMime = if (declaredMime == "image/jpg") "image/jpeg" else declaredMime!!
                    return Result.success(PreparedImageUpload(rawFallback, normalizedMime))
                }
            }
            return Result.failure(
                IllegalArgumentException(error.message ?: "Gagal membaca atau memproses gambar.")
            )
        }

        return try {
            compressToFit(bitmap, targetMaxBytes)
        } finally {
            bitmap.recycle()
        }
    }

    private fun compressToFit(bitmap: Bitmap, targetMaxBytes: Int): Result<PreparedImageUpload> {
        val qualities = intArrayOf(88, 78, 68, 56, 44, 34)
        val out = ByteArrayOutputStream()
        for (quality in qualities) {
            out.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (out.size() in 1..targetMaxBytes) {
                return Result.success(
                    PreparedImageUpload(bytes = out.toByteArray(), mimeType = "image/jpeg")
                )
            }
        }
        val maxMb = max(1, targetMaxBytes / (1024 * 1024))
        return Result.failure(
            IllegalArgumentException("Foto tetap melebihi batas $maxMb MB setelah dikompresi. Pilih foto lain.")
        )
    }
}
