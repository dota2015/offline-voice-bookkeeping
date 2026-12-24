package com.yimi.ledger.models

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

data class ModelUiState(
    val spec: ModelSpec,
    val installed: Boolean,
    val bytesOnDisk: Long,
    val downloading: Boolean = false,
    val paused: Boolean = false,
    val verifying: Boolean = false,
    val failed: Boolean = false,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val bytesPerSecond: Long = 0L,
    val message: String = "",
    val bundled: Boolean = false,
    val statusLabel: String = "",
    val phase: ModelPhase = ModelPhase.MISSING,
)

data class BundledInitState(
    val running: Boolean = false,
    val done: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
    val error: String? = null,
    val bundledPresent: Boolean = false,
)

class ModelManager(
    private val context: Context,
    private val downloader: ModelDownloader = ModelDownloader(),
) {
    private val installer = BundledModelInstaller(
        AndroidBundledAssetSource(context.assets),
        context.filesDir,
    )
    private val extractMutex = Mutex()
    private val downloadMutex = Mutex()
    private val control = DownloadControl()

    private val _states = MutableStateFlow(snapshot())
    val states: StateFlow<List<ModelUiState>> = _states.asStateFlow()

    private val _initState = MutableStateFlow(BundledInitState())
    val initState: StateFlow<BundledInitState> = _initState.asStateFlow()

    fun bundledPresent(): Boolean = installer.bundledPresent()

    fun asrReady(): Boolean = ModelPaths.asrReady(context)

    fun llmReady(): Boolean = ModelPaths.llmModel(context) != null

    fun modelsReadyForVoice(): Boolean = asrReady()

    fun finishInitWithoutExtraction() {
        val present = installer.bundledPresent()
        _initState.value = BundledInitState(
            running = false,
            done = true,
            progress = 1f,
            message = if (present) "已内置就绪" else "",
            bundledPresent = present,
        )
        refresh()
    }

    fun refresh() {
        ModelPaths.importFromExternalIfNeeded(context)
        val previous = _states.value.associateBy { it.spec.id }
        _states.value = snapshot().map { fresh ->
            val old = previous[fresh.spec.id] ?: return@map fresh
            if (old.downloading || old.paused || old.verifying || old.failed) {
                fresh.copy(
                    downloading = old.downloading,
                    paused = old.paused,
                    verifying = old.verifying,
                    failed = old.failed,
                    progress = old.progress,
                    downloadedBytes = old.downloadedBytes,
                    totalBytes = old.totalBytes,
                    bytesPerSecond = old.bytesPerSecond,
                    message = old.message,
                    statusLabel = old.statusLabel,
                    phase = old.phase,
                )
            } else {
                fresh
            }
        }
    }

    fun snapshot(): List<ModelUiState> {
        val bundled = installer.bundledPresent()
        return ModelCatalog.ALL.map { spec ->
            val dir = File(context.filesDir, spec.relativeDir)
            val installed = spec.files.all { file ->
                File(dir, file.fileName).let { f ->
                    val sizeOk = f.exists() && f.length() > 0L && (file.expectedSize <= 0L || f.length() == file.expectedSize)
                    if (!sizeOk) return@let false
                    if (file.fileName.endsWith(".gguf", ignoreCase = true)) {
                        GgufValidator.validate(f, expectedSize = file.expectedSize).ok
                    } else {
                        true
                    }
                }
            }
            val isBundledSpec = spec.id == ModelCatalog.ASR.id || spec.id == ModelCatalog.LLM_MINICPM.id
            val bundledReady = bundled && isBundledSpec && installed
            val partBytes = spec.files.sumOf { file ->
                val dest = File(dir, file.fileName)
                val part = ModelDownloader.partFile(dest)
                when {
                    dest.exists() && dest.length() > 0L -> dest.length()
                    part.exists() -> part.length()
                    else -> 0L
                }
            }
            val total = spec.expectedBytes
            val paused = !installed && partBytes > 0L
            val corruptGguf = !installed && spec.files.any { file ->
                val dest = File(dir, file.fileName)
                file.fileName.endsWith(".gguf", ignoreCase = true) &&
                    dest.exists() && dest.length() > 0L &&
                    !GgufValidator.validate(dest, expectedSize = file.expectedSize).ok
            }
            val phase = when {
                installed -> ModelPhase.READY
                bundled && isBundledSpec -> ModelPhase.BUNDLED_PENDING
                paused -> ModelPhase.PAUSED
                else -> ModelPhase.MISSING
            }
            val percent = if (total > 0L) ((partBytes * 100) / total).toInt() else 0
            ModelUiState(
                spec = spec,
                installed = installed,
                bytesOnDisk = spec.files.sumOf { File(dir, it.fileName).takeIf { f -> f.exists() }?.length() ?: 0L },
                paused = paused,
                progress = if (total > 0L) (partBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f,
                downloadedBytes = partBytes,
                totalBytes = total,
                bundled = bundled && isBundledSpec,
                phase = phase,
                statusLabel = if (corruptGguf) "文件损坏" else ModelDownloadStatus.label(phase, percent, bundledReady),
                message = when {
                    corruptGguf -> "GGUF 校验失败，请删除后重新下载"
                    paused -> "可继续下载"
                    else -> ""
                },
            )
        }
    }

    suspend fun ensureBundledExtracted(force: Boolean = false) = withContext(Dispatchers.IO) {
        extractMutex.withLock {
            val present = installer.bundledPresent()
            if (!present) {
                _initState.value = BundledInitState(
                    running = false,
                    done = true,
                    progress = 1f,
                    message = "",
                    bundledPresent = false,
                )
                refresh()
                return@withLock
            }
            if (!force && installer.alreadyExtracted()) {
                _initState.value = BundledInitState(
                    running = false,
                    done = true,
                    progress = 1f,
                    message = "已内置就绪",
                    bundledPresent = true,
                )
                refresh()
                return@withLock
            }
            _initState.value = BundledInitState(
                running = true,
                done = false,
                progress = 0f,
                message = "正在初始化离线模型...",
                bundledPresent = true,
            )
            try {
                installer.extract { progress ->
                    _initState.value = BundledInitState(
                        running = true,
                        done = false,
                        progress = progress.fraction,
                        message = "正在初始化离线模型... ${progress.fileName}",
                        bundledPresent = true,
                    )
                }
                ModelPaths.importFromExternalIfNeeded(context)
                _initState.value = BundledInitState(
                    running = false,
                    done = true,
                    progress = 1f,
                    message = "已内置就绪",
                    bundledPresent = true,
                )
            } catch (t: Throwable) {
                _initState.value = BundledInitState(
                    running = false,
                    done = true,
                    progress = 0f,
                    message = "离线模型初始化失败",
                    error = t.message,
                    bundledPresent = true,
                )
                throw t
            } finally {
                refresh()
            }
        }
    }

    fun pause() {
        control.pause()
    }

    fun cancel() {
        control.cancel()
    }

    suspend fun downloadAll() {
        listOf(ModelCatalog.ASR, ModelCatalog.LLM_MINICPM).forEach { spec ->
            val current = _states.value.find { it.spec.id == spec.id }
            if (current?.installed == true) return@forEach
            download(spec)
        }
    }

    suspend fun download(spec: ModelSpec) = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            control.reset()
            update(spec.id) {
                it.copy(
                    downloading = true,
                    paused = false,
                    failed = false,
                    verifying = false,
                    phase = ModelPhase.DOWNLOADING,
                    statusLabel = ModelDownloadStatus.label(ModelPhase.DOWNLOADING, (it.progress * 100).toInt()),
                    message = "开始从${ModelCatalog.SOURCE_LABEL}下载",
                )
            }
            try {
                val destDir = File(context.filesDir, spec.relativeDir).apply { mkdirs() }
                try {
                    spec.files.forEach { file ->
                        downloadModelFile(spec, destDir, file)
                    }
                } catch (paused: DownloadPausedException) {
                    throw paused
                } catch (cancelled: DownloadCancelledException) {
                    throw cancelled
                } catch (directError: Throwable) {
                    if (spec.archiveFallbacks.isEmpty()) throw directError
                    downloadArchiveFallback(spec, destDir)
                }
                spec.files.forEach { file ->
                    val out = File(destDir, file.fileName)
                    if (!downloader.isComplete(out, file.expectedSize, file.sha256)) {
                        error("${file.fileName} 校验失败")
                    }
                }
                update(spec.id) {
                    it.copy(
                        downloading = false,
                        paused = false,
                        verifying = false,
                        failed = false,
                        progress = 1f,
                        installed = true,
                        phase = ModelPhase.READY,
                        statusLabel = ModelDownloadStatus.label(ModelPhase.READY),
                        message = "下载完成",
                    )
                }
            } catch (paused: DownloadPausedException) {
                markStopped(spec.id, paused = true, message = "已暂停，可继续下载")
            } catch (cancelled: DownloadCancelledException) {
                markStopped(spec.id, paused = true, message = "已取消，可继续下载")
            } catch (t: Throwable) {
                update(spec.id) {
                    it.copy(
                        downloading = false,
                        paused = false,
                        verifying = false,
                        failed = true,
                        phase = ModelPhase.FAILED,
                        statusLabel = ModelDownloadStatus.label(ModelPhase.FAILED),
                        message = t.message ?: "下载失败",
                    )
                }
                throw t
            } finally {
                refresh()
            }
        }
    }

    fun delete(spec: ModelSpec) {
        val dir = File(context.filesDir, spec.relativeDir)
        spec.files.forEach { file ->
            File(dir, file.fileName).delete()
            ModelDownloader.partFile(File(dir, file.fileName)).delete()
        }
        refresh()
    }

    private fun downloadModelFile(spec: ModelSpec, destDir: File, file: ModelFile) {
        val dest = File(destDir, file.fileName)
        downloader.download(
            urls = file.sources,
            dest = dest,
            expectedSize = file.expectedSize,
            expectedSha256 = file.sha256,
            control = control,
        ) { progress ->
            publishFileProgress(spec, destDir, file, progress)
        }
    }

    private suspend fun downloadArchiveFallback(spec: ModelSpec, destDir: File) {
        val fallback = spec.archiveFallbacks.first()
        update(spec.id) { it.copy(message = "主源不可用，改用 GitHub Releases 压缩包") }
        val archive = File(context.cacheDir, spec.id + ".tar.bz2")
        downloader.download(
            urls = listOf(fallback.url),
            dest = archive,
            control = control,
        ) { progress ->
            update(spec.id) {
                it.copy(
                    downloading = true,
                    progress = progress.fraction * 0.9f,
                    downloadedBytes = progress.downloadedBytes,
                    totalBytes = progress.totalBytes,
                    bytesPerSecond = progress.bytesPerSecond,
                    verifying = progress.verifying,
                    phase = if (progress.verifying) ModelPhase.VERIFYING else ModelPhase.DOWNLOADING,
                    statusLabel = ModelDownloadStatus.label(
                        if (progress.verifying) ModelPhase.VERIFYING else ModelPhase.DOWNLOADING,
                        ((progress.fraction * 0.9f) * 100).toInt(),
                    ),
                    message = "正在下载 GitHub 备用压缩包 ${progress.percent}%",
                )
            }
        }
        update(spec.id) { it.copy(message = "正在解压模型", progress = 0.95f) }
        val needed = fallback.entries.keys
        BufferedInputStream(archive.inputStream()).use { fileIn ->
            BZip2CompressorInputStream(fileIn).use { bz ->
                TarArchiveInputStream(bz).use { tar ->
                    while (true) {
                        coroutineContext.ensureActive()
                        control.throwIfStopped()
                        val entry = tar.nextEntry ?: break
                        val name = File(entry.name).name
                        if (!entry.isDirectory && name in needed) {
                            val destName = fallback.entries.getValue(name)
                            val tmp = File(destDir, "$destName.extracting")
                            FileOutputStream(tmp).use { out -> tar.copyTo(out) }
                            ModelDownloader.atomicReplace(tmp, File(destDir, destName))
                        }
                    }
                }
            }
        }
        archive.delete()
        spec.files.forEach { file ->
            val out = File(destDir, file.fileName)
            if (!out.exists() || out.length() == 0L) error("解压后缺少 ${file.fileName}")
        }
    }

    private fun publishFileProgress(
        spec: ModelSpec,
        destDir: File,
        current: ModelFile,
        progress: DownloadProgress,
    ) {
        val completed = spec.files.takeWhile { it.fileName != current.fileName }.sumOf { file ->
            File(destDir, file.fileName).takeIf { it.exists() }?.length() ?: file.expectedSize
        }
        val total = spec.expectedBytes.takeIf { it > 0L } ?: (completed + progress.totalBytes)
        val downloaded = completed + progress.downloadedBytes
        val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else progress.fraction
        val phase = if (progress.verifying) ModelPhase.VERIFYING else ModelPhase.DOWNLOADING
        val sourceHint = if (progress.sourceUrl.contains("modelscope.cn")) {
            ModelCatalog.SOURCE_LABEL
        } else {
            "备用源"
        }
        update(spec.id) {
            it.copy(
                downloading = true,
                paused = false,
                verifying = progress.verifying,
                failed = false,
                progress = fraction,
                downloadedBytes = downloaded,
                totalBytes = total,
                bytesPerSecond = progress.bytesPerSecond,
                phase = phase,
                statusLabel = ModelDownloadStatus.label(phase, (fraction * 100).toInt()),
                message = if (progress.verifying) {
                    "正在校验 ${current.fileName}"
                } else {
                    "从${sourceHint}下载 ${current.fileName} · ${ModelPaths.formatSize(downloaded)} / ${ModelPaths.formatSize(total)} · ${ModelPaths.formatSize(progress.bytesPerSecond)}/s"
                },
            )
        }
    }

    private fun markStopped(id: String, paused: Boolean, message: String) {
        update(id) {
            it.copy(
                downloading = false,
                paused = paused,
                verifying = false,
                failed = false,
                phase = ModelPhase.PAUSED,
                statusLabel = ModelDownloadStatus.label(ModelPhase.PAUSED, (it.progress * 100).toInt()),
                message = message,
            )
        }
    }

    private fun update(id: String, transform: (ModelUiState) -> ModelUiState) {
        _states.value = _states.value.map { if (it.spec.id == id) transform(it) else it }
    }
}
