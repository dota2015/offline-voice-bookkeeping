package com.yimi.ledger.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelDownloadStatusTest {
    @Test
    fun labelsFollowDownloadStateMachine() {
        assertEquals("未下载", ModelDownloadStatus.label(ModelPhase.MISSING))
        assertEquals("下载中 42%", ModelDownloadStatus.label(ModelPhase.DOWNLOADING, 42))
        assertEquals("已暂停 17%", ModelDownloadStatus.label(ModelPhase.PAUSED, 17))
        assertEquals("校验中", ModelDownloadStatus.label(ModelPhase.VERIFYING))
        assertEquals("下载失败", ModelDownloadStatus.label(ModelPhase.FAILED))
        assertEquals("已就绪", ModelDownloadStatus.label(ModelPhase.READY))
        assertEquals("已内置就绪", ModelDownloadStatus.label(ModelPhase.READY, bundledReady = true))
        assertEquals("已内置，待解压", ModelDownloadStatus.label(ModelPhase.BUNDLED_PENDING))
    }

    @Test
    fun readyAndResumeFlags() {
        assertTrue(ModelDownloadStatus.isReady(ModelPhase.READY))
        assertFalse(ModelDownloadStatus.isReady(ModelPhase.DOWNLOADING))
        assertTrue(ModelDownloadStatus.canResume(ModelPhase.PAUSED))
        assertTrue(ModelDownloadStatus.canResume(ModelPhase.FAILED))
        assertFalse(ModelDownloadStatus.canResume(ModelPhase.READY))
    }

    @Test
    fun catalogPrefersModelScopeAndKeepsFallbacks() {
        assertTrue(ModelCatalog.ASR.files[0].url.contains("modelscope.cn"))
        assertTrue(ModelCatalog.ASR.files[1].url.contains("modelscope.cn"))
        assertTrue(ModelCatalog.LLM_MINICPM.files[0].url.contains("modelscope.cn"))
        assertTrue(ModelCatalog.LLM_MINICPM.files[0].fallbackUrls.any { it.contains("huggingface.co") })
        assertTrue(ModelCatalog.ASR.archiveFallbacks.any { it.url.contains("github.com") })
        assertEquals(1_561_318_368L, ModelCatalog.MINICPM_SIZE)
        assertEquals(
            "ec2d5801640099e97d8d7e8003ad4d81f336e757811f03a26173dddf386602fd",
            ModelCatalog.MINICPM_SHA256,
        )
        assertEquals("魔搭社区 (ModelScope)", ModelCatalog.SOURCE_LABEL)
    }
}
