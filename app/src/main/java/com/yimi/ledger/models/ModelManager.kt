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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class ModelUiState(
    val spec: ModelSpec,
    val installed: Boolean,
    val bytesOnDisk: Long,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
    val bundled: Boolean = false,
    val statusLabel: String = "",
)

data class BundledInitState(
    val running: Boolean = false,
    val done: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
    val error: String? = null,
    val bundledPresent: Boolean = false,
)

class ModelManager(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val installer = BundledModelInstaller(
        AndroidBundledAssetSource(context.assets),
        context.filesDir,
    )
    private val extractMutex = Mutex()

    private val _states = MutableStateFlow(snapshot())
    val states: StateFlow<List<ModelUiState>> = _states.asStateFlow()

    private val _initState = MutableStateFlow(BundledInitState())
    val initState: StateFlow<BundledInitState> = _initState.asStateFlow()

    @Volatile
    private var cancelled = false

    fun bundledPresent(): Boolean = installer.bundledPresent()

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
        _states.value = snapshot()
    }

    fun snapshot(): List<ModelUiState> {
        val bundled = installer.bundledPresent()
        return ModelCatalog.ALL.map { spec ->
            val dir = File(context.filesDir, spec.relativeDir)
            val installed = spec.files.all { File(dir, it.fileName).let { f -> f.exists() && f.length() > 0 } }
            val isBundledSpec = spec.id == ModelCatalog.ASR.id || spec.id == ModelCatalog.LLM_MINICPM.id
            val bundledReady = bundled && isBundledSpec && installed
            ModelUiState(
                spec = spec,
                installed = installed,
                bytesOnDisk = spec.files.sumOf { File(dir, it.fileName).takeIf { f -> f.exists() }?.length() ?: 0L },
                bundled = bundled && isBundledSpec,
                statusLabel = when {
                    bundledReady -> "已内置就绪"
                    installed -> "已安装"
                    bundled && isBundledSpec -> "已内置，待解压"
                    else -> "未安装"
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

    fun cancel() {
        cancelled = true
    }

    suspend fun download(spec: ModelSpec) = withContext(Dispatchers.IO) {
        cancelled = false
        update(spec.id) { it.copy(downloading = true, progress = 0f, message = "开始下载") }
        try {
            val destDir = File(context.filesDir, spec.relativeDir).apply { mkdirs() }
            val archiveUrls = spec.files.map { it.url }.distinct()
            if (spec.files.any { it.archiveEntry != null } && archiveUrls.size == 1) {
                downloadAndExtractTarBz2(archiveUrls.first(), destDir, spec)
            } else {
                spec.files.forEachIndexed { index, file ->
                    downloadFile(file.url, File(destDir, file.fileName), spec.id, index, spec.files.size)
                }
            }
            update(spec.id) {
                it.copy(downloading = false, progress = 1f, installed = true, message = "下载完成")
            }
        } catch (t: Throwable) {
            update(spec.id) {
                it.copy(downloading = false, message = t.message ?: "下载失败")
            }
            throw t
        } finally {
            refresh()
        }
    }

    fun delete(spec: ModelSpec) {
        val dir = File(context.filesDir, spec.relativeDir)
        spec.files.forEach { File(dir, it.fileName).delete() }
        refresh()
    }

    private suspend fun downloadFile(
        url: String,
        dest: File,
        specId: String,
        index: Int,
        total: Int,
    ) {
        val tmp = File(dest.parentFile, dest.name + ".part")
        val request = Request.Builder().url(url).header("User-Agent", "YimiLedger/1.0").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} 下载失败")
            val body = response.body ?: error("空响应")
            val length = body.contentLength().coerceAtLeast(1L)
            body.byteStream().use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        if (cancelled) error("已取消")
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readTotal += n
                        val fileProgress = (readTotal.toFloat() / length.toFloat()).coerceIn(0f, 1f)
                        val overall = (index + fileProgress) / total
                        update(specId) { it.copy(progress = overall, message = "下载中 ${(overall * 100).toInt()}%") }
                    }
                }
            }
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
    }

    private suspend fun downloadAndExtractTarBz2(url: String, destDir: File, spec: ModelSpec) {
        val archive = File(context.cacheDir, spec.id + ".tar.bz2")
        downloadFile(url, archive, spec.id, 0, 1)
        update(spec.id) { it.copy(message = "正在解压模型", progress = 0.95f) }
        val needed = spec.files.mapNotNull { it.archiveEntry }.toSet()
        BufferedInputStream(archive.inputStream()).use { fileIn ->
            BZip2CompressorInputStream(fileIn).use { bz ->
                TarArchiveInputStream(bz).use { tar ->
                    while (true) {
                        coroutineContext.ensureActive()
                        if (cancelled) error("已取消")
                        val entry = tar.nextEntry ?: break
                        val name = File(entry.name).name
                        if (!entry.isDirectory && name in needed) {
                            FileOutputStream(File(destDir, name)).use { out -> tar.copyTo(out) }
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

    private fun update(id: String, transform: (ModelUiState) -> ModelUiState) {
        _states.value = _states.value.map { if (it.spec.id == id) transform(it) else it }
    }
}
