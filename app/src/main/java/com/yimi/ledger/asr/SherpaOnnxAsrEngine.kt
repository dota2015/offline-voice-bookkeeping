package com.yimi.ledger.asr

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class SherpaOnnxAsrEngine(
    context: Context,
) : AsrEngine {
    private val modelDir = File(context.filesDir, "models/asr")
    private val modelFile = File(modelDir, "model.int8.onnx")
    private val tokensFile = File(modelDir, "tokens.txt")
    private val mutex = Mutex()

    @Volatile
    private var recognizer: OfflineRecognizer? = null

    @Volatile
    private var nativeMissing = false

    override fun availability(): AsrAvailability {
        if (nativeMissing) {
            return AsrAvailability(
                AsrStatus.NATIVE_MISSING,
                "Sherpa-ONNX 原生库未加载，请确认已集成 sherpa-onnx AAR。",
                modelDir.absolutePath,
            )
        }
        if (!modelFile.exists() || !tokensFile.exists()) {
            return AsrAvailability(
                AsrStatus.MODEL_MISSING,
                "未找到 SenseVoice-Small 模型。若 APK 已内置权重，请等待首次解压完成；否则请在「模型管理」中处理。目录：${modelDir.absolutePath}",
                modelDir.absolutePath,
            )
        }
        return AsrAvailability(AsrStatus.READY, "SenseVoice-Small 已就绪", modelDir.absolutePath)
    }

    override suspend fun transcribe(samples: FloatArray, sampleRate: Int): String = withContext(Dispatchers.Default) {
        val avail = availability()
        if (avail.status != AsrStatus.READY) {
            throw IllegalStateException(avail.message)
        }
        if (samples.size < sampleRate / 10) return@withContext ""
        mutex.withLock {
            val rec = ensureRecognizer()
            val stream = rec.createStream()
            try {
                stream.acceptWaveform(samples, sampleRate)
                rec.decode(stream)
                rec.getResult(stream).text.trim()
            } finally {
                stream.release()
            }
        }
    }

    override fun release() {
        recognizer?.release()
        recognizer = null
    }

    private fun ensureRecognizer(): OfflineRecognizer {
        recognizer?.let { return it }
        return try {
            val config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    senseVoice = OfflineSenseVoiceModelConfig(
                        model = modelFile.absolutePath,
                        language = "zh",
                        useInverseTextNormalization = true,
                    ),
                    tokens = tokensFile.absolutePath,
                    numThreads = 2,
                    provider = "cpu",
                    debug = false,
                ),
            )
            OfflineRecognizer(assetManager = null, config = config).also { recognizer = it }
        } catch (error: UnsatisfiedLinkError) {
            nativeMissing = true
            throw IllegalStateException("Sherpa-ONNX JNI 加载失败: ${error.message}", error)
        } catch (error: ExceptionInInitializerError) {
            nativeMissing = true
            throw IllegalStateException("Sherpa-ONNX 初始化失败: ${error.message}", error)
        }
    }
}
