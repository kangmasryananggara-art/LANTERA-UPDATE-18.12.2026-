package com.example.util

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ImageUtils"

/**
 * Delegates directly to the user's native camera app (respecting its default settings,
 * resolution, HDR, and format) while explicitly granting read/write FileProvider URI
 * permissions and ClipData so OEM cameras (Samsung, Xiaomi, Oppo, Vivo, etc.) can write safely.
 */
class TakeNativePictureContract : ActivityResultContract<Uri, Boolean>() {
    override fun createIntent(context: Context, input: Uri): Intent {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, input)
            clipData = ClipData.newRawUri("photo", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val handlers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        for (info in handlers) {
            try {
                context.grantUriPermission(info.activityInfo.packageName, input, flags)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to pre-grant camera URI permission to ${info.activityInfo.packageName}", e)
            }
        }
        return intent
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Boolean =
        resultCode == Activity.RESULT_OK
}

object ImageUtils {
    private const val MAX_DIMENSION = 1280
    // 330 KB JPEG -> ~440 KB Base64, safely under Firestore's 480,000-char rule while keeping text sharp.
    private const val MAX_BYTES = 330_000

    fun createTempCameraUri(context: Context, slotId: String): Pair<Uri, File> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val safeSlot = slotId.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val file = File(dir, "capture_${safeSlot}_${System.currentTimeMillis()}.jpg")
        if (file.exists()) file.delete()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            var tempCopy: File? = null
            try {
                // Copy once into a local scratch file so single-use content streams never fail on re-open.
                val scratch = File(
                    File(context.cacheDir, "camera").apply { mkdirs() },
                    "import_${System.currentTimeMillis()}.tmp",
                )
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(scratch).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                } ?: return@withContext Result.failure(
                    IllegalStateException("File gambar tidak dapat dibuka. Pastikan foto tersedia di perangkat.")
                )
                tempCopy = scratch

                if (scratch.length() <= 0L) {
                    return@withContext Result.failure(
                        IllegalStateException("Foto kosong atau gagal tersimpan dari kamera. Silakan coba ambil ulang.")
                    )
                }

                val decoded = decodeOrientedBitmap(scratch)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Format gambar tidak didukung atau file rusak.")
                    )

                var working = ensureSoftwareArgb(decoded)

                val longest = max(working.width, working.height)
                if (longest > MAX_DIMENSION) {
                    val scale = MAX_DIMENSION.toFloat() / longest
                    val scaled = Bitmap.createScaledBitmap(
                        working,
                        (working.width * scale).roundToInt().coerceAtLeast(1),
                        (working.height * scale).roundToInt().coerceAtLeast(1),
                        true,
                    )
                    if (scaled !== working) working.recycle()
                    working = scaled
                }

                var quality = 82
                var bytes: ByteArray
                while (true) {
                    val out = ByteArrayOutputStream()
                    working.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                    if (bytes.size <= MAX_BYTES || quality <= 38) break
                    quality -= 10
                }

                var shrinkAttempts = 0
                while (bytes.size > MAX_BYTES && shrinkAttempts < 6) {
                    val smaller = Bitmap.createScaledBitmap(
                        working,
                        (working.width * 0.78f).roundToInt().coerceAtLeast(1),
                        (working.height * 0.78f).roundToInt().coerceAtLeast(1),
                        true,
                    )
                    if (smaller !== working) working.recycle()
                    working = smaller
                    val out = ByteArrayOutputStream()
                    working.compress(Bitmap.CompressFormat.JPEG, 46, out)
                    bytes = out.toByteArray()
                    shrinkAttempts++
                }
                working.recycle()

                if (bytes.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Gagal mengompresi foto."))
                }

                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (base64.length > 470_000) {
                    return@withContext Result.failure(
                        IllegalStateException("Ukuran foto masih terlalu besar setelah dikompresi. Coba ambil ulang dengan resolusi lebih kecil.")
                    )
                }
                Result.success(base64 to bytes.size)
            } catch (e: OutOfMemoryError) {
                Log.e(TAG, "Out of memory decoding image", e)
                Result.failure(IllegalStateException("Ukuran foto terlalu besar untuk memori perangkat. Coba ambil ulang."))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to compress image", e)
                Result.failure(e)
            } finally {
                tempCopy?.delete()
            }
        }

    private fun decodeOrientedBitmap(file: File): Bitmap? {
        // API 28+ ImageDecoder natively handles JPEG, PNG, WEBP, HEIC/HEIF, AVIF, HDR, and EXIF rotation.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return try {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > MAX_DIMENSION) {
                        val ratio = MAX_DIMENSION.toFloat() / longest
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory", e)
                decodeLegacyBitmap(file)
            }
        }
        return decodeLegacyBitmap(file)
    }

    private fun decodeLegacyBitmap(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null

        var sample = 1
        while (longest / sample > MAX_DIMENSION * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val rotation = try {
            when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
        if (rotation == 0f) return raw
        val matrix = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
            if (it !== raw) raw.recycle()
        }
    }

    private fun ensureSoftwareArgb(bitmap: Bitmap): Bitmap {
        val cfg = bitmap.config
        val needsConvert = cfg == null ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                (cfg == Bitmap.Config.HARDWARE || cfg == Bitmap.Config.RGBA_F16))
        if (needsConvert) {
            return bitmap.copy(Bitmap.Config.ARGB_8888, false).also { bitmap.recycle() }
        }
        return bitmap
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
