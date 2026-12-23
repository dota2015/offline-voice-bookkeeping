package com.yimi.ledger.models

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class ModelDownloaderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var downloader: ModelDownloader

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        downloader = ModelDownloader()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun resumesFromPartFileUsingRangeRequests() {
        val payload = ByteArray(8_192) { index -> (index % 251).toByte() }
        val dest = tmp.newFile("model.bin")
        dest.delete()
        val part = ModelDownloader.partFile(dest)
        part.writeBytes(payload.copyOfRange(0, 3_000))

        server.dispatcher = rangeDispatcher(payload)

        val progress = mutableListOf<DownloadProgress>()
        downloader.download(
            urls = listOf(server.url("/model.bin").toString()),
            dest = dest,
            expectedSize = payload.size.toLong(),
            expectedSha256 = sha256(payload),
            onProgress = { progress += it },
        )

        assertTrue(dest.exists())
        assertArrayEquals(payload, dest.readBytes())
        assertFalse(part.exists())
        val recorded = server.takeRequest()
        assertEquals("bytes=3000-", recorded.getHeader("Range"))
        assertTrue(progress.any { it.downloadedBytes >= 3_000L })
        assertEquals(payload.size.toLong(), dest.length())
    }

    @Test
    fun fallsBackToNextSourceWhenPrimaryFails() {
        val payload = "fallback-bytes".toByteArray()
        val dest = tmp.newFile("tokens.txt")
        dest.delete()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (request.path == "/primary") {
                    MockResponse().setResponseCode(503).setBody("unavailable")
                } else {
                    MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
                        .setHeader("Accept-Ranges", "bytes")
                }
            }
        }

        downloader.download(
            urls = listOf(
                server.url("/primary").toString(),
                server.url("/backup").toString(),
            ),
            dest = dest,
            expectedSize = payload.size.toLong(),
            expectedSha256 = sha256(payload),
        )

        assertArrayEquals(payload, dest.readBytes())
        assertEquals("/primary", server.takeRequest().path)
        assertEquals("/backup", server.takeRequest().path)
    }

    @Test
    fun rejectsChecksumMismatchAndDeletesCorruptPart() {
        val dest = tmp.newFile("bad.bin")
        dest.delete()
        server.enqueue(MockResponse().setBody("not-the-real-model"))

        val error = runCatching {
            downloader.download(
                urls = listOf(server.url("/bad.bin").toString()),
                dest = dest,
                expectedSize = "not-the-real-model".length.toLong(),
                expectedSha256 = sha256("expected".toByteArray()),
            )
        }.exceptionOrNull()

        assertTrue(error?.message.orEmpty().contains("SHA-256"))
        assertFalse(dest.exists())
        assertFalse(ModelDownloader.partFile(dest).exists())
    }

    @Test
    fun pauseKeepsPartialFileForResume() {
        val payload = ByteArray(64 * 1024) { 7 }
        val dest = tmp.newFile("pause.bin")
        dest.delete()
        val control = DownloadControl()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(payload))
                .throttleBody(1024, 20, java.util.concurrent.TimeUnit.MILLISECONDS),
        )

        val error = runCatching {
            downloader.download(
                urls = listOf(server.url("/pause.bin").toString()),
                dest = dest,
                expectedSize = payload.size.toLong(),
                control = control,
                onProgress = { progress ->
                    if (progress.downloadedBytes >= 4_096L) control.pause()
                },
            )
        }.exceptionOrNull()

        assertTrue(error is DownloadPausedException)
        assertFalse(dest.exists())
        val part = ModelDownloader.partFile(dest)
        assertTrue(part.exists())
        assertTrue(part.length() in 1 until payload.size.toLong())
    }

    @Test
    fun parseContentRangeTotalReadsFullSize() {
        assertEquals(1561318368L, ModelDownloader.parseContentRangeTotal("bytes 0-0/1561318368"))
        assertEquals(
            1000L,
            ModelDownloader.resolveTotal("bytes 100-199/1000", 100L, 100L, 0L, true),
        )
    }

    private fun rangeDispatcher(payload: ByteArray) = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            val range = request.getHeader("Range")
            val start = range?.removePrefix("bytes=")?.substringBefore("-")?.toIntOrNull() ?: 0
            val slice = payload.copyOfRange(start, payload.size)
            val response = MockResponse()
                .setHeader("Accept-Ranges", "bytes")
                .setBody(Buffer().write(slice))
            return if (start > 0) {
                response.setResponseCode(206)
                    .setHeader("Content-Range", "bytes $start-${payload.lastIndex}/${payload.size}")
            } else {
                response.setResponseCode(200)
            }
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
