package com.yimi.ledger.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class AudioCapture(
    private val sampleRate: Int = SAMPLE_RATE,
) {
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    private var recorder: AudioRecord? = null
    private var job: Job? = null
    private val pcm = ArrayList<Short>(sampleRate * 8)

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope) {
        if (_recording.value) return
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = (minBuf * 2).coerceAtLeast(sampleRate / 5)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("AudioRecord 初始化失败")
        }
        recorder = record
        pcm.clear()
        _recording.value = true
        record.startRecording()
        job = scope.launch(Dispatchers.IO) {
            val buf = ShortArray(bufferSize / 2)
            while (isActive && _recording.value) {
                val read = record.read(buf, 0, buf.size)
                if (read > 0) {
                    var sum = 0.0
                    synchronized(pcm) {
                        for (i in 0 until read) {
                            pcm.add(buf[i])
                            val v = buf[i].toDouble()
                            sum += v * v
                        }
                    }
                    val rms = sqrt(sum / read) / 32768.0
                    _amplitude.value = rms.toFloat().coerceIn(0f, 1f)
                }
            }
        }
    }

    fun stop(): ShortArray {
        _recording.value = false
        job?.cancel()
        job = null
        recorder?.run {
            try {
                stop()
            } catch (_: Exception) {
            }
            release()
        }
        recorder = null
        _amplitude.value = 0f
        return synchronized(pcm) { pcm.toShortArray() }
    }

    fun snapshotFloats(): FloatArray {
        val shorts = synchronized(pcm) { pcm.toShortArray() }
        return FloatArray(shorts.size) { i -> shorts[i] / 32768.0f }
    }

    companion object {
        const val SAMPLE_RATE = 16_000

        fun shortsToFloats(samples: ShortArray): FloatArray =
            FloatArray(samples.size) { i -> samples[i] / 32768.0f }
    }
}
