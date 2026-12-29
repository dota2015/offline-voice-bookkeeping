package com.yimi.ledger.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

object ReceiptStore {
    private const val VISION_MAX_EDGE_PX = 1280
    private const val VISION_JPEG_QUALITY = 82

    fun receiptsDir(context: Context): File = File(context.filesDir, "receipts").apply { mkdirs() }

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val file = File(receiptsDir(context), "${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun copyFromUri(context: Context, uri: Uri): String {
        val dest = File(receiptsDir(context), "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        return dest.absolutePath
    }

    /**
     * Downscale and compress a local receipt/screenshot image into a compact JPEG payload
     * suitable for direct base64 upload to OpenAI-compatible vision endpoints.
     */
    fun encodeJpegForVision(context: Context?, file: File): ByteArray {
        val decoded = decodeForVision(context, file)
        if (decoded == null) {
            return file.readBytes()
        }
        return try {
            val out = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, VISION_JPEG_QUALITY, out)
            out.toByteArray().takeIf { it.isNotEmpty() } ?: file.readBytes()
        } finally {
            decoded.recycle()
        }
    }

    private fun decodeForVision(context: Context?, file: File): Bitmap? = runCatching {
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > VISION_MAX_EDGE_PX) {
                    val scale = VISION_MAX_EDGE_PX.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (longest / (sample * 2) >= VISION_MAX_EDGE_PX) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }
    }.getOrNull()

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
