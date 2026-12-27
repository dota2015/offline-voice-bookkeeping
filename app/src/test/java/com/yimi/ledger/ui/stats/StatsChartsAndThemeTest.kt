package com.yimi.ledger.ui.stats

import androidx.test.core.app.ApplicationProvider
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.SettingsStore
import com.yimi.ledger.ui.theme.AppThemeStyle
import com.yimi.ledger.ui.theme.paletteFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = LedgerApp::class)
class StatsChartsAndThemeTest {
    @Test
    fun donutHitTestResolvesFourEqualSlicesClockwiseFromTop() {
        val values = listOf(25f, 25f, 25f, 25f)
        // Top-right (45 deg) -> slice 0
        assertEquals(0, hitTestDonutSlice(dx = 40f, dy = -40f, innerRadius = 30f, outerRadius = 80f, values = values))
        // Bottom-right (135 deg) -> slice 1
        assertEquals(1, hitTestDonutSlice(dx = 40f, dy = 40f, innerRadius = 30f, outerRadius = 80f, values = values))
        // Bottom-left (225 deg) -> slice 2
        assertEquals(2, hitTestDonutSlice(dx = -40f, dy = 40f, innerRadius = 30f, outerRadius = 80f, values = values))
        // Top-left (315 deg) -> slice 3
        assertEquals(3, hitTestDonutSlice(dx = -40f, dy = -40f, innerRadius = 30f, outerRadius = 80f, values = values))
        // Inside hole -> null
        assertNull(hitTestDonutSlice(dx = 5f, dy = 5f, innerRadius = 30f, outerRadius = 80f, values = values))
        // Outside ring -> null
        assertNull(hitTestDonutSlice(dx = 100f, dy = 0f, innerRadius = 30f, outerRadius = 80f, values = values))
    }

    @Test
    fun trendNearestIndexMapsEdgesAndMidpoints() {
        assertEquals(0, nearestTrendIndex(x = 0f, width = 300f, count = 31))
        assertEquals(15, nearestTrendIndex(x = 150f, width = 300f, count = 31))
        assertEquals(30, nearestTrendIndex(x = 300f, width = 300f, count = 31))
        assertNull(nearestTrendIndex(x = 50f, width = 300f, count = 0))
    }

    @Test
    fun trendLabelFormatsDailyAndYearlyDates() {
        assertEquals("12月26日", formatTrendLabel("2026-12-26", isYearly = false))
        assertEquals("2026年12月", formatTrendLabel("2026-12", isYearly = true))
    }

    @Test
    fun themeStyleDefaultsToWarmAndPersistsAllThreeThemes() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<LedgerApp>()
        val store = app.container.settings

        assertEquals(SettingsStore.THEME_WARM, store.getThemeStyleSync())
        assertEquals(AppThemeStyle.WARM, AppThemeStyle.fromId(store.settings.first().themeStyle))

        store.setThemeStyle(SettingsStore.THEME_PROFESSIONAL)
        assertEquals(SettingsStore.THEME_PROFESSIONAL, store.getThemeStyleSync())
        assertEquals(AppThemeStyle.PROFESSIONAL, AppThemeStyle.fromId(store.settings.first().themeStyle))
        assertEquals(AppThemeStyle.PROFESSIONAL, paletteFor(AppThemeStyle.PROFESSIONAL).style)

        store.setThemeStyle(SettingsStore.THEME_LIGHTWEIGHT)
        assertEquals(SettingsStore.THEME_LIGHTWEIGHT, store.getThemeStyleSync())
        assertEquals(AppThemeStyle.LIGHTWEIGHT, AppThemeStyle.fromId(store.settings.first().themeStyle))

        store.setThemeStyle(SettingsStore.THEME_WARM)
        assertEquals(SettingsStore.THEME_WARM, store.getThemeStyleSync())
    }
}
