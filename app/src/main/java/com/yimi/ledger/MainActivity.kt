package com.yimi.ledger

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.security.AppLockAuth
import com.yimi.ledger.security.AppLockPolicy
import com.yimi.ledger.ui.assets.AssetsScreen
import com.yimi.ledger.ui.home.HomeScreen
import com.yimi.ledger.ui.home.HomeViewModel
import com.yimi.ledger.ui.lock.AppLockScreen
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
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.confirm.ConfirmSheet
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.YimiTheme
import com.yimi.ledger.ui.voice.VoicePhase
import com.yimi.ledger.ui.voice.VoiceSessionViewModel
import kotlinx.serialization.json.Json

class MainActivity : FragmentActivity() {
    private val container get() = (application as LedgerApp).container

    private val homeViewModel: HomeViewModel by viewModels { HomeViewModel.factory(container) }
    private val statsViewModel: StatsViewModel by viewModels { StatsViewModel.factory(container) }
    private val voiceViewModel: VoiceSessionViewModel by viewModels { VoiceSessionViewModel.factory(container) }

    private var unlocked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var authInFlight = false
    private var promptDismissedByUser = false
    private var backgroundedAtElapsedMs: Long? = null
    private var exemptFromRelock = false
    private var permissionsRequested = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    private val legacyCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        authInFlight = false
        if (result.resultCode == RESULT_OK) {
            onUnlocked()
        } else {
            promptDismissedByUser = true
            lockError = "验证未完成，请点击下方按钮重试"
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val restoredUnlocked = savedInstanceState?.getBoolean(STATE_UNLOCKED, false) ?: false
        val lockRequired = container.settings.isAppLockEnabledSync() && AppLockAuth.isDeviceSecure(this)
        unlocked = restoredUnlocked || !lockRequired
        if (unlocked) {
            requestNeededPermissionsOnce()
        }
        handleConfirmIntent(intent)
        setContent {
            val initialThemeId = remember { container.settings.getThemeStyleSync() }
            val appSettings by container.settings.settings.collectAsState(
                initial = com.yimi.ledger.data.AppSettings(themeStyle = initialThemeId),
            )
            val themeStyle = com.yimi.ledger.ui.theme.AppThemeStyle.fromId(appSettings.themeStyle)
            YimiTheme(style = themeStyle) {
                if (!unlocked) {
                    AppLockScreen(
                        errorMessage = lockError,
                        onUnlockClick = {
                            promptDismissedByUser = false
                            triggerUnlock()
                        },
                    )
                    return@YimiTheme
                }
                var tab by remember { mutableStateOf(Tab.HOME) }
                var overlay by remember { mutableStateOf<Overlay?>(null) }
                var diagnosticsFrom by remember { mutableStateOf<Overlay?>(null) }
                val voice by voiceViewModel.state.collectAsState()
                BackHandler(enabled = overlay != null || voice.phase == VoicePhase.CONFIRM) {
                    when {
                        overlay == Overlay.DIAGNOSTICS -> overlay = diagnosticsFrom
                        overlay != null -> overlay = null
                        else -> voiceViewModel.dismissConfirm()
                    }
                }
                val init by container.modelManager.initState.collectAsState()
                val modelStates by container.modelManager.states.collectAsState()
                val accounts by container.books.observeAccounts().collectAsState(initial = emptyList())
                val categoryRows by container.books.observeCategories().collectAsState(initial = emptyList())
                val usageObjects by container.books.observeUsageObjects().collectAsState(initial = emptyList())
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val confirmSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                var pendingAttachIndex by remember { mutableStateOf<Int?>(null) }
                val pickReceipt = androidx.activity.compose.rememberLauncherForActivityResult(
                    ActivityResultContracts.GetContent(),
                ) { uri ->
                    val index = pendingAttachIndex
                    if (uri != null && index != null) {
                        val path = com.yimi.ledger.backup.ReceiptStore.copyFromUri(context, uri)
                        val drafts = voice.drafts.toMutableList()
                        if (index in drafts.indices) {
                            drafts[index] = drafts[index].copy(attachmentPath = path)
                            voiceViewModel.updateDrafts(drafts)
                        }
                    }
                    pendingAttachIndex = null
                    voiceViewModel.endAttachmentPick()
                }
                val asrReady = modelStates.find { it.spec.id == com.yimi.ledger.models.ModelCatalog.ASR.id }?.installed == true
                val llmReady = appSettings.isCloudReady ||
                    modelStates.any { it.spec.relativeDir == "models/llm" && it.installed }
                fun openOverlay(next: Overlay) {
                    voiceViewModel.onHostLeftPage()
                    overlay = next
                }
                LaunchedEffect(init.done, asrReady) { voiceViewModel.refreshAsrHint() }
                if (!init.done || init.running) {
                    BundledInitOverlay(init)
                    return@YimiTheme
                }
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = com.yimi.ledger.ui.theme.BrandAccent,
                    selectedTextColor = com.yimi.ledger.ui.theme.BrandAccent,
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
                                    onClick = {
                                        if (tab != Tab.HOME) voiceViewModel.onHostLeftPage()
                                        tab = Tab.HOME
                                    },
                                    icon = { Icon(Icons.Outlined.Home, contentDescription = "首页") },
                                    label = { Text("明细") },
                                    colors = navColors,
                                )
                                NavigationBarItem(
                                    selected = tab == Tab.STATS,
                                    onClick = {
                                        if (tab != Tab.STATS) voiceViewModel.onHostLeftPage()
                                        tab = Tab.STATS
                                    },
                                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = "统计") },
                                    label = { Text("统计") },
                                    colors = navColors,
                                )
                                NavigationBarItem(
                                    selected = tab == Tab.ASSETS,
                                    onClick = {
                                        if (tab != Tab.ASSETS) voiceViewModel.onHostLeftPage()
                                        tab = Tab.ASSETS
                                    },
                                    icon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = "资产") },
                                    label = { Text("资产") },
                                    colors = navColors,
                                )
                                NavigationBarItem(
                                    selected = tab == Tab.SETTINGS,
                                    onClick = {
                                        if (tab != Tab.SETTINGS) voiceViewModel.onHostLeftPage()
                                        tab = Tab.SETTINGS
                                    },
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
                                onBack = {
                                    overlay = null
                                },
                                onOpenDiagnostics = { diagnosticsFrom = Overlay.MODELS; overlay = Overlay.DIAGNOSTICS },
                            )
                            Overlay.DIAGNOSTICS -> com.yimi.ledger.ui.diag.DiagnosticsScreen(
                                onBack = { overlay = diagnosticsFrom },
                            )
                            Overlay.BUDGET -> BudgetScreen(onBack = { overlay = null })
                            Overlay.CATEGORY -> CategoryScreen(onBack = { overlay = null })
                            Overlay.RECURRING -> RecurringScreen(onBack = { overlay = null })
                            Overlay.CURRENCY -> CurrencyScreen(onBack = { overlay = null })
                            Overlay.USAGE_OBJECTS -> UsageObjectScreen(
                                onBack = { overlay = null },
                                onExternalPickerStart = { exemptFromRelock = true },
                            )
                            null -> when (tab) {
                                Tab.HOME -> HomeScreen(
                                    homeViewModel = homeViewModel,
                                    voiceViewModel = voiceViewModel,
                                    onRequestMic = { requestNeededPermissions() },
                                    asrReady = asrReady,
                                    llmReady = llmReady,
                                    isCloudMode = appSettings.isCloudMode,
                                    onOpenModels = { openOverlay(Overlay.MODELS) },
                                    onOpenBudget = { openOverlay(Overlay.BUDGET) },
                                    onExternalPickerStart = { exemptFromRelock = true },
                                    accounts = accounts,
                                )
                                Tab.STATS -> StatsScreen(
                                    viewModel = statsViewModel,
                                    onOpenUsageObjects = { openOverlay(Overlay.USAGE_OBJECTS) },
                                )
                                Tab.ASSETS -> AssetsScreen()
                                Tab.SETTINGS -> SettingsScreen(
                                    onOpenModels = { openOverlay(Overlay.MODELS) },
                                    onOpenBudget = { openOverlay(Overlay.BUDGET) },
                                    onOpenCategories = { openOverlay(Overlay.CATEGORY) },
                                    onOpenRecurring = { openOverlay(Overlay.RECURRING) },
                                    onOpenCurrency = { openOverlay(Overlay.CURRENCY) },
                                    onOpenUsageObjects = { openOverlay(Overlay.USAGE_OBJECTS) },
                                    onOpenDiagnostics = { diagnosticsFrom = null; openOverlay(Overlay.DIAGNOSTICS) },
                                )
                            }
                        }
                    }
                }
                if (voice.phase == VoicePhase.CONFIRM) {
                    ModalBottomSheet(
                        onDismissRequest = { voiceViewModel.dismissConfirm() },
                        sheetState = confirmSheetState,
                        containerColor = SurfaceWhite,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        tonalElevation = 0.dp,
                        dragHandle = {
                            Box(
                                Modifier
                                    .padding(top = 10.dp, bottom = 4.dp)
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Hairline),
                            )
                        },
                    ) {
                        ConfirmSheet(
                            rawText = voice.rawText,
                            drafts = voice.drafts,
                            onChange = voiceViewModel::updateDrafts,
                            onSave = { scope.launch { voiceViewModel.saveDrafts() } },
                            onDismiss = { voiceViewModel.dismissConfirm() },
                            accounts = accounts,
                            categoryRows = categoryRows,
                            usageObjects = usageObjects.map { it.name },
                            onPickAttachment = { index ->
                                pendingAttachIndex = index
                                exemptFromRelock = true
                                voiceViewModel.beginAttachmentPick()
                                pickReceipt.launch("image/*")
                            },
                            parseError = voice.error,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (exemptFromRelock) {
            exemptFromRelock = false
            backgroundedAtElapsedMs = null
            return
        }
        val enabled = container.settings.isAppLockEnabledSync()
        val deviceSecure = AppLockAuth.isDeviceSecure(this)
        val needsLock = AppLockPolicy.shouldRequireUnlock(
            enabled = enabled,
            deviceSecure = deviceSecure,
            unlocked = unlocked,
            lastBackgroundElapsedMs = backgroundedAtElapsedMs,
            nowElapsedMs = SystemClock.elapsedRealtime(),
        )
        if (!needsLock) {
            onUnlocked()
            return
        }
        unlocked = false
        backgroundedAtElapsedMs = null
        if (!authInFlight && !promptDismissedByUser) {
            triggerUnlock()
        }
    }

    override fun onStop() {
        super.onStop()
        voiceViewModel.onHostStopped(isChangingConfigurations)
        if (!isChangingConfigurations && !authInFlight && !exemptFromRelock) {
            if (unlocked) {
                backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
            }
            promptDismissedByUser = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_UNLOCKED, unlocked)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleConfirmIntent(intent)
    }

    private fun triggerUnlock() {
        if (authInFlight) return
        authInFlight = true
        lockError = null
        AppLockAuth.authenticate(
            activity = this,
            onLaunchLegacyCredential = { intent ->
                legacyCredentialLauncher.launch(intent)
            },
            onSuccess = {
                authInFlight = false
                onUnlocked()
            },
            onFailure = { userCancelled, message ->
                authInFlight = false
                promptDismissedByUser = true
                lockError = if (userCancelled) {
                    "验证已取消，请点击下方按钮重新解锁"
                } else {
                    message ?: "验证失败，请点击下方按钮重试"
                }
            },
        )
    }

    private fun onUnlocked() {
        unlocked = true
        lockError = null
        backgroundedAtElapsedMs = null
        promptDismissedByUser = false
        requestNeededPermissionsOnce()
    }

    private fun handleConfirmIntent(intent: android.content.Intent?) {
        val json = intent?.getStringExtra(EXTRA_CONFIRM_JSON) ?: return
        val raw = intent.getStringExtra(EXTRA_RAW_TEXT).orEmpty()
        val items = runCatching { Json.decodeFromString<List<ParsedTransaction>>(json) }.getOrDefault(emptyList())
        if (items.isNotEmpty()) {
            voiceViewModel.openConfirm(items, raw)
        }
    }

    private fun requestNeededPermissionsOnce() {
        if (permissionsRequested) return
        permissionsRequested = true
        requestNeededPermissions()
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
        private const val STATE_UNLOCKED = "state_unlocked"
    }
}

private enum class Tab { HOME, STATS, ASSETS, SETTINGS }
private enum class Overlay { MODELS, DIAGNOSTICS, BUDGET, CATEGORY, RECURRING, CURRENCY, USAGE_OBJECTS }

@Suppress("UNUSED")
private fun unusedFactory(): ViewModelProvider.Factory? = null

@Suppress("UNUSED")
private fun unusedVm(): ViewModel? = null
