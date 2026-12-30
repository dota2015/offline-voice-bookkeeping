package com.yimi.ledger.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.confirm.ConfirmSheet
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.CategoryBadge
import com.yimi.ledger.ui.theme.CjkSans
import com.yimi.ledger.ui.theme.DividerSoft
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.IncomeGreen
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.MoneyText
import com.yimi.ledger.ui.theme.MonthPill
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.TabularFigures
import com.yimi.ledger.ui.theme.YimiCard
import com.yimi.ledger.ui.theme.moneyYuan
import com.yimi.ledger.ui.voice.VoiceLivePanel
import com.yimi.ledger.ui.voice.VoicePhase
import com.yimi.ledger.ui.voice.VoiceSessionViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    voiceViewModel: VoiceSessionViewModel,
    onRequestMic: () -> Unit,
    asrReady: Boolean = true,
    llmReady: Boolean = true,
    isCloudMode: Boolean = false,
    onOpenModels: () -> Unit = {},
    onOpenBudget: () -> Unit = {},
    onExternalPickerStart: () -> Unit = {},
    accounts: List<com.yimi.ledger.data.db.AccountEntity> = emptyList(),
) {
    val home by homeViewModel.state.collectAsState()
    val voice by voiceViewModel.state.collectAsState()
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    val scope = rememberCoroutineScope()
    val categoryRows by app.container.books.observeCategories().collectAsState(initial = emptyList())
    val usageObjects by app.container.books.observeUsageObjects().collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    var typed by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var keyboardOpen by remember { mutableStateOf(false) }
    var imagePickerOpen by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var missingModelPrompt by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val pickImageForParse = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                com.yimi.ledger.backup.ReceiptStore.copyFromUri(context, uri)
            }
            voiceViewModel.parseImage(File(path), isCloudMode = isCloudMode)
        }
    }

    val takePhotoForParse = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (!success || file == null) {
            runCatching { file?.delete() }
            return@rememberLauncherForActivityResult
        }
        voiceViewModel.parseImage(file, isCloudMode = isCloudMode)
    }

    fun launchReceiptCamera() {
        val (file, uri) = com.yimi.ledger.backup.ReceiptStore.createCameraCaptureTarget(context)
        pendingCameraFile = file
        onExternalPickerStart()
        takePhotoForParse.launch(uri)
    }

    val requestCameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchReceiptCamera()
        } else {
            android.widget.Toast.makeText(context, "需要相机权限才能拍照识图记账", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Box(Modifier.fillMaxSize().background(Bg)) {
        val palette = com.yimi.ledger.ui.theme.CurrentPalette
        com.yimi.ledger.ui.theme.HomeHeaderBackdrop(
            style = palette.style,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("霞姐AI记账", color = palette.headerTitleColor, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(home.currentLedgerName, color = palette.headerSubtitleColor, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                }
                Text(
                    if (home.calendarMode) "列表" else "日历",
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, RoundedCornerShape(999.dp))
                        .clickable { homeViewModel.toggleCalendar() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = Ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthPill(
                    label = "${home.month.year}年${home.month.monthValue}月",
                    onPrev = { homeViewModel.shiftMonth(-1) },
                    onNext = { homeViewModel.shiftMonth(1) },
                )
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable { searchOpen = !searchOpen },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = Ink)
                }
            }
            if (searchOpen) {
                BasicTextField(
                    value = home.query,
                    onValueChange = homeViewModel::setQuery,
                    singleLine = true,
                    cursorBrush = SolidColor(Ink),
                    textStyle = TextStyle(color = Ink, fontSize = 14.sp, fontFamily = CjkSans),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    decorationBox = { inner ->
                        if (home.query.isBlank()) {
                            Text("搜索备注、分类或原文", color = InkTertiary, fontSize = 14.sp)
                        }
                        inner()
                    },
                )
            }
            HeroCard(expense = home.expense, income = home.income, budget = home.budget, onOpenBudget = onOpenBudget)
            if (home.calendarMode) {
                CalendarMonth(
                    month = home.month,
                    expense = home.dailyExpense,
                    income = home.dailyIncome,
                    selected = home.selectedDate,
                    onSelect = { homeViewModel.selectDate(it) },
                )
            }
            if (!asrReady || !llmReady) {
                Text(
                    when {
                        !asrReady && !llmReady -> "语音与大模型尚未就绪。可先手动填表记账，点按前往下载或配置云端模型。"
                        !asrReady -> "语音模型尚未下载。文字与手动填表记账仍可用。"
                        else -> "解析模型尚未就绪。自然语言解析需先下载端侧模型或配置云端模型，手动填表记账仍可用。"
                    },
                    color = InkSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenModels)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            voice.asrHint?.let {
                Text(it, color = InkSecondary, fontSize = 12.sp, maxLines = 2, modifier = Modifier.padding(top = 8.dp))
            }
            LazyColumn(
                modifier = Modifier.weight(1f).padding(bottom = 76.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                home.groups.forEach { group ->
                    item(key = group.date) {
                        DayGroupCard(
                            group = group,
                            onOpen = { editing = it },
                            onDelete = { homeViewModel.delete(it) },
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                    .padding(bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VoiceLivePanel(
                state = voice,
                onCancel = voiceViewModel::cancelActiveSession,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .shadow(10.dp, RoundedCornerShape(999.dp), ambientColor = Color(0x22111827), spotColor = Color(0x33111827))
                        .clip(RoundedCornerShape(999.dp))
                        .background(com.yimi.ledger.ui.theme.BrandAccent)
                        .pointerInput(asrReady, llmReady) {
                            detectTapGestures(
                                onPress = {
                                    if (!asrReady || !llmReady) {
                                        missingModelPrompt = true
                                        return@detectTapGestures
                                    }
                                    onRequestMic()
                                    voiceViewModel.onPressStart(context)
                                    tryAwaitRelease()
                                    voiceViewModel.onPressEnd()
                                },
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = "按住说话", tint = Color.White)
                    Text("按住说话", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                Box(
                    Modifier
                        .size(46.dp)
                        .shadow(8.dp, CircleShape, ambientColor = Color(0x14111827), spotColor = Color(0x22111827))
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable {
                            if (!llmReady) {
                                missingModelPrompt = true
                            } else {
                                imagePickerOpen = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = "识图记账", tint = com.yimi.ledger.ui.theme.BrandAccent)
                }
                Box(
                    Modifier
                        .size(46.dp)
                        .shadow(8.dp, CircleShape, ambientColor = Color(0x14111827), spotColor = Color(0x22111827))
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable {
                            keyboardOpen = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Keyboard, contentDescription = "文字记账", tint = com.yimi.ledger.ui.theme.BrandAccent)
                }
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable { voiceViewModel.openManualForm() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "手动新增", tint = com.yimi.ledger.ui.theme.BrandAccent)
                }
            }
            voice.error?.let {
                Text(it, color = ExpenseRed, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }

    if (imagePickerOpen) {
        AlertDialog(
            onDismissRequest = { imagePickerOpen = false },
            title = { Text("拍照 / 传图记账", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (isCloudMode) {
                            "当前为云端模型模式：将直接上传小票或支付截图给云端模型识图解析，并自动保存为小票附件。"
                        } else {
                            "当前为本地模型模式：先用离线本地 OCR 提取图片文字，再交由端侧模型解析，全程不上传图片。"
                        },
                        color = InkSecondary,
                        fontSize = 13.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(com.yimi.ledger.ui.theme.BrandAccent)
                                .clickable {
                                    imagePickerOpen = false
                                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        android.Manifest.permission.CAMERA,
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        launchReceiptCamera()
                                    } else {
                                        onExternalPickerStart()
                                        requestCameraPermission.launch(android.Manifest.permission.CAMERA)
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("拍照识图", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(FillMuted)
                                .clickable {
                                    imagePickerOpen = false
                                    onExternalPickerStart()
                                    pickImageForParse.launch("image/*")
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("相册选图", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { imagePickerOpen = false }) { Text("取消", color = InkSecondary) }
            },
            containerColor = SurfaceWhite,
        )
    }

    if (missingModelPrompt || voice.needsModelDownload) {
        AlertDialog(
            onDismissRequest = {
                missingModelPrompt = false
                voiceViewModel.clearModelPrompt()
            },
            title = { Text("需要下载端侧模型", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "语音和自然语言解析需要先下载语音与端侧大模型（或在设置中配置云端模型）。可从魔搭社区在线下载。手动填表记账现在就能用。",
                    color = InkSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    missingModelPrompt = false
                    voiceViewModel.clearModelPrompt()
                    onOpenModels()
                }) { Text("去下载", color = Ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        missingModelPrompt = false
                        voiceViewModel.clearModelPrompt()
                        voiceViewModel.openManualForm()
                    }) { Text("手动记账", color = Ink) }
                    TextButton(onClick = {
                        missingModelPrompt = false
                        voiceViewModel.clearModelPrompt()
                    }) { Text("稍后", color = InkSecondary) }
                }
            },
            containerColor = SurfaceWhite,
        )
    }

    if (keyboardOpen) {
        AlertDialog(
            onDismissRequest = { keyboardOpen = false },
            title = { Text("文字记账", fontWeight = FontWeight.Bold) },
            text = {
                BasicTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Ink),
                    textStyle = TextStyle(color = Ink, fontSize = 15.sp, fontFamily = CjkSans),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(FillMuted)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    decorationBox = { inner ->
                        if (typed.isBlank()) Text("例如：昨天打车25，今天买咖啡18", color = InkTertiary, fontSize = 14.sp)
                        inner()
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (typed.isNotBlank()) {
                        voiceViewModel.parseText(typed.trim())
                        typed = ""
                        keyboardOpen = false
                    }
                }) { Text("解析", color = Ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { keyboardOpen = false }) { Text("取消", color = InkSecondary) }
            },
            containerColor = SurfaceWhite,
        )
    }

    editing?.let { entity ->
        val rates by app.container.books.observeRates().collectAsState(initial = emptyList())
        val accountName = accounts.firstOrNull { it.id == entity.accountId }?.name
        val targetAccountName = accounts.firstOrNull { it.id == entity.targetAccountId }?.name
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = sheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp,
        ) {
            ConfirmSheet(
                rawText = entity.rawText.orEmpty(),
                drafts = listOf(
                    ParsedTransaction(
                        amount = entity.originalAmount ?: entity.amount,
                        type = entity.type,
                        category = entity.category,
                        date = entity.date,
                        note = entity.note,
                        account = accountName,
                        targetAccount = targetAccountName,
                        subcategory = entity.subcategory,
                        currency = entity.currency,
                        reimburseStatus = entity.reimburseStatus,
                        attachmentPath = entity.attachmentPath,
                        debtKind = entity.debtKind,
                        detailCategory = entity.detailCategory,
                    ),
                ),
                onChange = { list ->
                    val first = list.first()
                    val resolvedAccountId = first.account?.let { name ->
                        accounts.firstOrNull { it.name == name }?.id
                    } ?: entity.accountId
                    val resolvedTargetAccountId = first.targetAccount?.let { name ->
                        accounts.firstOrNull { it.name == name }?.id
                    }
                    val rate = com.yimi.ledger.data.calc.CurrencyConverter.rateOf(first.currency, rates)
                    val cny = com.yimi.ledger.data.calc.CurrencyConverter.toCny(first.amount, first.currency, rates)
                    editing = entity.copy(
                        amount = cny,
                        originalAmount = first.amount,
                        fxRate = rate,
                        currency = first.currency,
                        type = first.type,
                        category = first.category,
                        date = first.date,
                        note = first.note,
                        accountId = resolvedAccountId,
                        targetAccountId = if (first.type == com.yimi.ledger.data.model.Categories.TYPE_TRANSFER) resolvedTargetAccountId else null,
                        subcategory = first.subcategory,
                        detailCategory = first.detailCategory,
                        reimburseStatus = first.reimburseStatus,
                        attachmentPath = first.attachmentPath,
                        debtKind = first.debtKind,
                    )
                },
                onSave = {
                    editing?.let(homeViewModel::update)
                    editing = null
                },
                onDismiss = { editing = null },
                accounts = accounts,
                categoryRows = categoryRows,
                usageObjects = usageObjects.map { it.name },
                onDelete = {
                    homeViewModel.delete(entity)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun HeroCard(
    expense: Double,
    income: Double,
    budget: com.yimi.ledger.data.calc.BudgetSnapshot?,
    onOpenBudget: () -> Unit,
) {
    YimiCard(modifier = Modifier.padding(top = 12.dp).clickable(onClick = onOpenBudget), radius = 16.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("本月支出", color = InkSecondary, fontSize = 11.sp)
                MoneyText(expense, color = ExpenseRed, fontSize = 16.sp, modifier = Modifier.padding(top = 3.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("本月收入", color = InkSecondary, fontSize = 11.sp)
                MoneyText(income, color = IncomeGreen, fontSize = 16.sp, modifier = Modifier.padding(top = 3.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("本月结余", color = InkSecondary, fontSize = 11.sp)
                MoneyText(income - expense, color = Ink, fontSize = 16.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        if (budget != null) {
            val pct = if (budget.totalBudget <= 0) 0f else (budget.spent / budget.totalBudget).toFloat().coerceIn(0f, 1f)
            Text(
                "本月预算 ${moneyYuan(budget.totalBudget)} · 剩余 ${moneyYuan(budget.remaining)} · 日均可用 ${moneyYuan(budget.dailyAvailable)}",
                color = if (budget.overspent) ExpenseRed else InkSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DividerSoft),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(pct)
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (budget.overspent) ExpenseRed else IncomeGreen),
                )
            }
        } else {
            Text("点击设置本月预算", color = InkTertiary, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun CalendarMonth(
    month: java.time.YearMonth,
    expense: Map<String, Double>,
    income: Map<String, Double>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    val firstDow = month.atDay(1).dayOfWeek.value % 7
    val days = month.lengthOfMonth()
    YimiCard(modifier = Modifier.padding(top = 12.dp), radius = 16.dp) {
        Text("账单日历", fontWeight = FontWeight.SemiBold, color = Ink)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (0 until 6).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0 until 7).forEach { dow ->
                        val dayNum = week * 7 + dow - firstDow + 1
                        if (dayNum in 1..days) {
                            val date = month.atDay(dayNum).toString()
                            val active = date == selected
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) Ink else FillMuted)
                                    .clickable { onSelect(date) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("$dayNum", color = if (active) Color.White else Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                val exp = expense[date] ?: 0.0
                                if (exp > 0) {
                                    Text("%.0f".format(exp), color = if (active) Color.White else ExpenseRed, fontSize = 9.sp)
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayGroupCard(
    group: DayGroup,
    onOpen: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(dayLabel(group.date), color = InkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                "支出 ${moneyYuan(group.expense)}",
                color = InkSecondary,
                fontSize = 12.sp,
                style = TabularFigures,
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceWhite)
                .border(1.dp, Hairline, RoundedCornerShape(16.dp)),
        ) {
            group.items.forEachIndexed { index, item ->
                SwipeRevealRow(item = item, onOpen = onOpen, onDelete = onDelete)
                if (index != group.items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 62.dp),
                        color = DividerSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeRevealRow(
    item: TransactionEntity,
    onOpen: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
) {
    val density = LocalDensity.current
    val revealWidth = with(density) { 92.dp.toPx() }
    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
    Box(
        Modifier.fillMaxWidth().clipToBounds().background(ExpenseRed),
    ) {
        Row(
            Modifier
                .align(Alignment.CenterEnd)
                .width(92.dp)
                .clickable {
                    offsetX = 0f
                    onDelete(item)
                }
                .padding(horizontal = 12.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = Color.White)
            Text("删除", color = Color.White, modifier = Modifier.padding(start = 5.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.toInt(), 0) }
                .background(SurfaceWhite)
                .pointerInput(item.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            offsetX = (offsetX + dragAmount).coerceIn(-revealWidth, 0f)
                        },
                        onDragEnd = {
                            offsetX = if (offsetX < -revealWidth / 2f) -revealWidth else 0f
                        },
                        onDragCancel = {
                            offsetX = if (offsetX < -revealWidth / 2f) -revealWidth else 0f
                        },
                    )
                },
        ) {
            TransactionRow(
                item = item,
                onClick = {
                    if (offsetX < -1f) {
                        offsetX = 0f
                    } else {
                        onOpen(item)
                    }
                },
            )
        }
    }
}

@Composable
private fun TransactionRow(
    item: TransactionEntity,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(item.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.note.ifBlank { item.category }, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 15.sp)
            Text(
                listOfNotNull(
                    item.detailCategory?.takeIf { it.isNotBlank() },
                    item.category,
                    item.subcategory?.takeIf { it.isNotBlank() }?.let { "对象：$it" },
                ).joinToString(" · "),
                color = InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            (if (item.type == "income") "+" else "-") + moneyYuan(item.amount),
            color = if (item.type == "income") IncomeGreen else Ink,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            style = TabularFigures,
        )
    }
}

private fun dayLabel(date: String): String {
    val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
    val today = LocalDate.now()
    val suffix = when (parsed) {
        today -> " 今天"
        today.minusDays(1) -> " 昨天"
        else -> ""
    }
    return parsed.format(DateTimeFormatter.ofPattern("M月d日")) + suffix
}
