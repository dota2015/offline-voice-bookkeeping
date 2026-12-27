package com.yimi.ledger.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import kotlin.math.min

/**
 * Manages local cropped square avatar photos and built-in preset identifiers
 * for usage objects. Presets are stored as "preset:<id>" in avatarPath, while
 * custom gallery/camera photos are stored as compact 256x256 JPEG files under
 * filesDir/avatars/.
 */
object AvatarStore {
    const val PRESET_PREFIX = "preset:"
    private const val AVATAR_SIZE_PX = 256
    private const val JPEG_QUALITY = 88

    fun isPreset(avatarPath: String?): Boolean =
        avatarPath != null && avatarPath.startsWith(PRESET_PREFIX)

    fun presetId(avatarPath: String?): String? =
        if (isPreset(avatarPath)) avatarPath?.removePrefix(PRESET_PREFIX) else null

    fun presetValue(id: String): String = "$PRESET_PREFIX$id"

    fun avatarsDir(context: Context): File = File(context.filesDir, "avatars").apply { mkdirs() }

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val tempFile = File(avatarsDir(context), "cam_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
        return tempFile to uri
    }

    fun saveFromUri(context: Context, uri: Uri): String? {
        val raw = decodeBitmap(context, uri) ?: return null
        return writeSquareAvatar(context, raw)
    }

    fun saveFromFile(context: Context, sourceFile: File): String? {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sourceFile)
        val raw = decodeBitmap(context, uri) ?: BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return null
        val saved = writeSquareAvatar(context, raw)
        runCatching { sourceFile.delete() }
        return saved
    }

    fun deleteIfLocalPhoto(path: String?) {
        if (path.isNullOrBlank() || isPreset(path)) return
        runCatching { File(path).delete() }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val minEdge = min(info.size.width, info.size.height)
                if (minEdge > AVATAR_SIZE_PX * 2) {
                    val scale = (AVATAR_SIZE_PX * 2).toFloat() / minEdge.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val minEdge = min(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (minEdge / (sample * 2) >= AVATAR_SIZE_PX) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    }.getOrNull()

    private fun writeSquareAvatar(context: Context, bitmap: Bitmap): String? = runCatching {
        val size = min(bitmap.width, bitmap.height)
        val x = (bitmap.width - size) / 2
        val y = (bitmap.height - size) / 2
        val cropped = Bitmap.createBitmap(bitmap, x, y, size, size)
        val scaled = if (size != AVATAR_SIZE_PX) {
            Bitmap.createScaledBitmap(cropped, AVATAR_SIZE_PX, AVATAR_SIZE_PX, true)
        } else {
            cropped
        }
        val dest = File(avatarsDir(context), "${UUID.randomUUID()}.jpg")
        dest.outputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        if (scaled !== cropped) scaled.recycle()
        if (cropped !== bitmap) cropped.recycle()
        bitmap.recycle()
        dest.absolutePath
    }.getOrNull()
}
