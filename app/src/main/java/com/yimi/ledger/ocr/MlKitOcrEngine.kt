package com.yimi.ledger.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/**
 * Bundled 100% offline Chinese/Latin OCR backed by ML Kit Chinese Text Recognition v2.
 * Requires no Google Play Services and runs locally on device CPU.
 */
class MlKitOcrEngine(
    private val context: Context,
) : OcrEngine {
    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    override suspend fun recognize(imageFile: File): String = withContext(Dispatchers.Default) {
        if (!imageFile.exists() || imageFile.length() <= 0L) return@withContext ""
        val bitmap = decodeForOcr(imageFile) ?: return@withContext ""
        try {
            val input = InputImage.fromBitmap(bitmap, 0)
            val result = awaitRecognition(input)
            formatReceiptText(result)
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun awaitRecognition(input: InputImage): Text = suspendCancellableCoroutine { cont ->
        recognizer.process(input)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { err ->
                if (cont.isActive) cont.resumeWithException(err)
            }
    }

    private fun decodeForOcr(file: File): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_OCR_EDGE_PX) {
                    val scale = MAX_OCR_EDGE_PX.toFloat() / longest.toFloat()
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
            while (longest / (sample * 2) >= MAX_OCR_EDGE_PX) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }
    }.getOrNull()

    companion object {
        private const val MAX_OCR_EDGE_PX = 1600
        private const val MAX_OCR_CHARS = 1200
        private val STATUS_BAR_NOISE = Regex(
            "^(\\d{1,2}:\\d{2}|[45]G|Wi-?Fi|VPN|HD|VoLTE|\\d+(\\.\\d+)?\\s*[KM]?B/s|\\d{1,3}%)$",
            RegexOption.IGNORE_CASE,
        )
        private val ORDER_ID_LINE = Regex("(交易单号|商户单号|订单编号|订单号|流水号|账单编号|支付单号).*\\d{8,}")
        private val LONG_DIGIT_TOKEN = Regex("\\b\\d{11,}\\b")

        internal fun formatLines(lines: List<Triple<Int, Int, String>>): String {
            return lines
                .sortedWith(compareBy<Triple<Int, Int, String>> { it.first / 24 }.thenBy { it.second })
                .map { it.third.replace(Regex("\\s+"), " ").trim() }
                .filter { line ->
                    line.isNotEmpty() &&
                        !STATUS_BAR_NOISE.matches(line) &&
                        !ORDER_ID_LINE.containsMatchIn(line)
                }
                .map { line -> line.replace(LONG_DIGIT_TOKEN, "").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
                .take(MAX_OCR_CHARS)
        }

        private fun formatReceiptText(result: Text): String {
            val ordered = result.textBlocks.flatMap { block ->
                block.lines.map { line ->
                    val box = line.boundingBox
                    Triple(box?.top ?: 0, box?.left ?: 0, line.text)
                }
            }
            return formatLines(ordered)
        }
    }
}
