package com.yimi.ledger.llama

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ModelLifecycleManagerTest {
    private class FakeEngine : LlamaEngine {
        var loaded = false
        var loadCount = 0
        var releaseCount = 0
        override val isNativeAvailable: Boolean = true
        override fun isLoaded(): Boolean = loaded
        override suspend fun load(modelPath: String) {
            loaded = true
            loadCount++
        }
        override suspend fun generate(prompt: String, grammar: String, maxTokens: Int): String = "[]"
        override fun release() {
            loaded = false
            releaseCount++
        }
    }

    @Test
    fun preloadLoadsOnce() = runTest {
        val engine = FakeEngine()
        val manager = ModelLifecycleManager(engine, this)
        manager.preload("/tmp/model.gguf")
        manager.preload("/tmp/model.gguf")
        assertTrue(engine.loaded)
        assertTrue(engine.loadCount == 1)
    }

    @Test
    fun idleUnloadAfterThirtySeconds() = runTest {
        val engine = FakeEngine()
        val manager = ModelLifecycleManager(engine, this, idleTimeoutMs = 30_000)
        manager.preload("/tmp/model.gguf")
        manager.scheduleIdleUnload()
        advanceTimeBy(29_000)
        runCurrent()
        assertTrue(engine.loaded)
        advanceTimeBy(1_500)
        runCurrent()
        assertFalse(engine.loaded)
        assertTrue(engine.releaseCount == 1)
    }

    @Test
    fun preloadCancelsPendingUnload() = runTest {
        val engine = FakeEngine()
        val manager = ModelLifecycleManager(engine, this, idleTimeoutMs = 30_000)
        manager.preload("/tmp/model.gguf")
        manager.scheduleIdleUnload()
        advanceTimeBy(10_000)
        manager.preload("/tmp/model.gguf")
        advanceTimeBy(25_000)
        runCurrent()
        assertTrue(engine.loaded)
        assertTrue(engine.releaseCount == 0)
    }
}
