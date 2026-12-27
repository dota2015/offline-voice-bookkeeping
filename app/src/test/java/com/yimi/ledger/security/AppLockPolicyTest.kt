package com.yimi.ledger.security

import androidx.test.core.app.ApplicationProvider
import com.yimi.ledger.LedgerApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = LedgerApp::class)
class AppLockPolicyTest {
    @Test
    fun disabledSettingNeverRequiresUnlock() {
        assertFalse(
            AppLockPolicy.shouldRequireUnlock(
                enabled = false,
                deviceSecure = true,
                unlocked = false,
                lastBackgroundElapsedMs = null,
                nowElapsedMs = 100_000L,
            ),
        )
    }

    @Test
    fun unsecuredDeviceAutomaticallySkipsUnlock() {
        assertFalse(
            AppLockPolicy.shouldRequireUnlock(
                enabled = true,
                deviceSecure = false,
                unlocked = false,
                lastBackgroundElapsedMs = null,
                nowElapsedMs = 100_000L,
            ),
        )
    }

    @Test
    fun coldStartRequiresUnlockWhenDeviceIsSecure() {
        assertTrue(
            AppLockPolicy.shouldRequireUnlock(
                enabled = true,
                deviceSecure = true,
                unlocked = false,
                lastBackgroundElapsedMs = null,
                nowElapsedMs = 100_000L,
            ),
        )
    }

    @Test
    fun briefBackgroundUnderOneMinuteStaysUnlocked() {
        assertFalse(
            AppLockPolicy.shouldRequireUnlock(
                enabled = true,
                deviceSecure = true,
                unlocked = true,
                lastBackgroundElapsedMs = 100_000L,
                nowElapsedMs = 159_999L,
            ),
        )
    }

    @Test
    fun backgroundOverOneMinuteRelocks() {
        assertTrue(
            AppLockPolicy.shouldRequireUnlock(
                enabled = true,
                deviceSecure = true,
                unlocked = true,
                lastBackgroundElapsedMs = 100_000L,
                nowElapsedMs = 160_000L,
            ),
        )
    }

    @Test
    fun settingsDefaultsAppLockEnabledAndPersistsChanges() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<LedgerApp>()
        val store = app.container.settings

        assertTrue(store.isAppLockEnabledSync())
        assertTrue(store.settings.first().appLockEnabled)

        store.setAppLockEnabled(false)
        assertFalse(store.isAppLockEnabledSync())
        assertFalse(store.settings.first().appLockEnabled)

        store.setAppLockEnabled(true)
        assertTrue(store.isAppLockEnabledSync())
        assertTrue(store.settings.first().appLockEnabled)
    }
}
