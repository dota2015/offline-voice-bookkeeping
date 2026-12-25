package com.yimi.ledger

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.assets.AssetsScreen
import com.yimi.ledger.ui.home.HomeScreen
import com.yimi.ledger.ui.home.HomeViewModel
import com.yimi.ledger.ui.manage.BudgetScreen
import com.yimi.ledger.ui.manage.CategoryScreen
import com.yimi.ledger.ui.manage.CurrencyScreen
import com.yimi.ledger.ui.manage.RecurringScreen
import com.yimi.ledger.ui.manage.UsageObjectScreen
import com.yimi.ledger.ui.models.BundledInitOverlay
import com.yimi.ledger.ui.models.ModelsScreen
import com.yimi.ledger.ui.settings.SettingsScreen
import com.yimi.ledger.ui.stats.StatsScreen
import com.yimi.ledger.ui.stats.StatsViewModel
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.YimiTheme
import com.yimi.ledger.ui.voice.VoiceSessionViewModel
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    private val container get() = (application as LedgerApp).container

    private val homeViewModel: HomeViewModel by viewModels { HomeViewModel.factory(container) }
    private val statsViewModel: StatsViewModel by viewModels { StatsViewModel.factory(container) }
    private val voiceViewModel: VoiceSessionViewModel by viewModels { VoiceSessionViewModel.factory(container) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNeededPermissions()
        handleConfirmIntent(intent)
        setContent {
            YimiTheme {
                var tab by remember { mutableStateOf(Tab.HOME) }
                var overlay by remember { mutableStateOf<Overlay?>(null) }
                BackHandler(enabled = overlay != null) {
                    overlay = if (overlay == Overlay.DIAGNOSTICS) Overlay.MODELS else null
                }
                val init by container.modelManager.initState.collectAsState()
                val modelStates by container.modelManager.states.collectAsState()
                val accounts by container.books.observeAccounts().collectAsState(initial = emptyList())
                val asrReady = modelStates.find { it.spec.id == com.yimi.ledger.models.ModelCatalog.ASR.id }?.installed == true
                val llmReady = modelStates.any { it.spec.relativeDir == "models/llm" && it.installed }
                LaunchedEffect(init.done, asrReady) { voiceViewModel.refreshAsrHint() }
                if (!init.done || init.running) {
                    BundledInitOverlay(init)
                    return@YimiTheme
                }
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ExpenseRed,
                    selectedTextColor = ExpenseRed,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = InkSecondary,
                    unselectedTextColor = InkSecondary,
                )
                Scaffold(
                    containerColor = Bg,
                    bottomBar = {
                        if (overlay == null) {
                            NavigationBar(
                                containerColor = SurfaceWhite,
                                tonalElevation = 0.dp,
                            ) {
                                NavigationBarItem(
                                    selected = tab == Tab.HOME,
                                    onClick = { tab = Tab.HOME },
                                    icon = { Icon(Icons.Outlined.Home, contentDescription = "首页") },
                                    label = { Text("明细") },
                                    colors = navColors,
                                )
                                NavigationBarItem(
                                    selected = tab == Tab.STATS,
                                    onClick = { tab = Tab.STATS },
                                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = "统计") },
                                    label = { Text("统计") },
                                    colors = navColors,
                                )
                                NavigationBarItem(
                                    selected = tab == Tab.ASSETS,
                                    onClick = { tab = Tab.ASSETS },
                                    icon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = "资产") },
                                    label = { Text("资产") },
                                    colors = navColors,
                                )
                                NavigationBarItem(
                                    selected = tab == Tab.SETTINGS,
                                    onClick = { tab = Tab.SETTINGS },
                                    icon = { Icon(Icons.Outlined.Settings, contentDescription = "设置") },
                                    label = { Text("设置") },
                                    colors = navColors,
                                )
                            }
                        }
                    },
                ) { padding ->
                    androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
                        when (overlay) {
                            Overlay.MODELS -> ModelsScreen(
                                manager = container.modelManager,
                                onBack = { overlay = null },
                                onOpenDiagnostics = { overlay = Overlay.DIAGNOSTICS },
                            )
                            Overlay.DIAGNOSTICS -> com.yimi.ledger.ui.diag.DiagnosticsScreen(
                                onBack = { overlay = Overlay.MODELS },
                            )
                            Overlay.BUDGET -> BudgetScreen(onBack = { overlay = null })
                            Overlay.CATEGORY -> CategoryScreen(onBack = { overlay = null })
                            Overlay.RECURRING -> RecurringScreen(onBack = { overlay = null })
                            Overlay.CURRENCY -> CurrencyScreen(onBack = { overlay = null })
                            Overlay.USAGE_OBJECTS -> UsageObjectScreen(onBack = { overlay = null })
                            null -> when (tab) {
                                Tab.HOME -> HomeScreen(
                                    homeViewModel = homeViewModel,
                                    voiceViewModel = voiceViewModel,
                                    onRequestMic = { requestNeededPermissions() },
                                    asrReady = asrReady,
                                    llmReady = llmReady,
                                    onOpenModels = { overlay = Overlay.MODELS },
                                    onOpenBudget = { overlay = Overlay.BUDGET },
                                    accounts = accounts,
                                )
                                Tab.STATS -> StatsScreen(statsViewModel)
                                Tab.ASSETS -> AssetsScreen()
                                Tab.SETTINGS -> SettingsScreen(
                                    onOpenModels = { overlay = Overlay.MODELS },
                                    onOpenBudget = { overlay = Overlay.BUDGET },
                                    onOpenCategories = { overlay = Overlay.CATEGORY },
                                    onOpenRecurring = { overlay = Overlay.RECURRING },
                                    onOpenCurrency = { overlay = Overlay.CURRENCY },
                                    onOpenUsageObjects = { overlay = Overlay.USAGE_OBJECTS },
                                    onOpenDiagnostics = { overlay = Overlay.DIAGNOSTICS },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleConfirmIntent(intent)
    }

    private fun handleConfirmIntent(intent: android.content.Intent?) {
        val json = intent?.getStringExtra(EXTRA_CONFIRM_JSON) ?: return
        val raw = intent.getStringExtra(EXTRA_RAW_TEXT).orEmpty()
        val items = runCatching { Json.decodeFromString<List<ParsedTransaction>>(json) }.getOrDefault(emptyList())
        if (items.isNotEmpty()) {
            voiceViewModel.openConfirm(items, raw)
        }
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }

    companion object {
        const val EXTRA_CONFIRM_JSON = "confirm_json"
        const val EXTRA_RAW_TEXT = "raw_text"
    }
}

private enum class Tab { HOME, STATS, ASSETS, SETTINGS }
private enum class Overlay { MODELS, DIAGNOSTICS, BUDGET, CATEGORY, RECURRING, CURRENCY, USAGE_OBJECTS }

@Suppress("UNUSED")
private fun unusedFactory(): ViewModelProvider.Factory? = null

@Suppress("UNUSED")
private fun unusedVm(): ViewModel? = null
