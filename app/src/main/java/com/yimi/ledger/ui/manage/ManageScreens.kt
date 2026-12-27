package com.yimi.ledger.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.db.RecurringFrequency
import com.yimi.ledger.data.db.RecurringKind
import com.yimi.ledger.data.db.RecurringRuleEntity
import com.yimi.ledger.data.db.UsageObjectEntity
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.YimiCard
import com.yimi.ledger.ui.theme.YimiSubPageScaffold
import com.yimi.ledger.ui.theme.YimiButton
import com.yimi.ledger.ui.theme.YimiTextField
import com.yimi.ledger.ui.theme.CategoryBadge
import com.yimi.ledger.ui.theme.StatusPill
import com.yimi.ledger.ui.theme.SegmentedToggle
import com.yimi.ledger.ui.theme.MoneyText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun BudgetScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val scope = rememberCoroutineScope()
    val settings by app.container.settings.settings.collectAsState(initial = com.yimi.ledger.data.AppSettings())
    val month = YearMonth.now().toString()
    val budgets by app.container.books.observeBudgets(settings.currentLedgerId, month).collectAsState(initial = emptyList())
    var total by remember(budgets) { mutableStateOf(budgets.find { it.category.isNullOrBlank() }?.amount?.toString() ?: "3000") }
    var message by remember { mutableStateOf("") }
    ManageScaffold("预算", onBack) {
        Text("当前账本月度总预算", color = InkSecondary)
        ManageField(total, { total = it }, "例如 3000")
        ActionLabel("保存总预算") {
            scope.launch { total.toDoubleOrNull()?.let { app.container.books.setBudget(settings.currentLedgerId, month, it); message = "总预算已保存" } }
        }
        if (message.isNotBlank()) Text(message, color = com.yimi.ledger.ui.theme.ReadyGreen, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(16.dp))
        Categories.EXPENSE.forEach { category ->
            var value by remember(category, budgets) { mutableStateOf(budgets.find { it.category == category }?.amount?.toString() ?: "") }
            YimiCard(modifier = Modifier.padding(top = 8.dp), radius = 14.dp) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    CategoryBadge(category, size = 32.dp)
                    Text(Categories.displayName(category), modifier = Modifier.weight(1f).padding(start = 8.dp), color = Ink, fontWeight = FontWeight.SemiBold)
                    ManageField(value, { value = it }, "不限", Modifier.weight(1f))
                    ActionLabel("保存") {
                    scope.launch { value.toDoubleOrNull()?.let { app.container.books.setBudget(settings.currentLedgerId, month, it, category) } }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val cats by app.container.books.observeCategories().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var addOpen by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(Categories.TYPE_EXPENSE) }
    var parentForAdd by remember { mutableStateOf<CategoryEntity?>(null) }
    var expanded by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedType by remember { mutableStateOf(Categories.TYPE_EXPENSE) }
    ManageScaffold("分类", onBack) {
        SegmentedToggle("支出分类", "收入分类", selectedType == Categories.TYPE_EXPENSE, { selectedType = Categories.TYPE_EXPENSE }, { selectedType = Categories.TYPE_INCOME })
        ActionLabel("+ 新增分类") {
            newName = ""
            newType = Categories.TYPE_EXPENSE
            parentForAdd = null
            addOpen = true
        }
        cats.filter { it.parentId == null && it.type == selectedType }.forEach { cat ->
            YimiCard(modifier = Modifier.padding(top = 8.dp), radius = 14.dp) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    CategoryBadge(cat.name, size = 34.dp)
                    Text(Categories.displayName(cat.name, cat.type), modifier = Modifier.weight(1f).padding(start = 8.dp), color = Ink, fontWeight = FontWeight.SemiBold)
                    StatusPill(if (cat.builtin) "内置" else "自定义", cat.builtin)
                    Text(if (cat.type == "income") "收入" else "支出", color = if (cat.type == "income") com.yimi.ledger.ui.theme.IncomeGreen else ExpenseRed, fontSize = 12.sp)
                    Text(
                        if (cat.id in expanded) "收起" else "二级",
                        color = ExpenseRed,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { expanded = if (cat.id in expanded) expanded - cat.id else expanded + cat.id }.padding(horizontal = 8.dp),
                    )
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "上移", tint = InkSecondary, modifier = Modifier.clickable { scope.launch { app.container.books.moveCategory(cat.id, -1) } }.padding(4.dp))
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "下移", tint = InkSecondary, modifier = Modifier.clickable { scope.launch { app.container.books.moveCategory(cat.id, 1) } }.padding(4.dp))
                    if (!cat.builtin) Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = ExpenseRed, modifier = Modifier.clickable { scope.launch { app.container.books.deleteCategory(cat.id) } }.padding(4.dp))
                }
                if (cat.id in expanded) {
                    val children = cats.filter { it.parentId == cat.id }
                    Text(
                        "+ 新增二级分类",
                        color = ExpenseRed,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 10.dp).clickable {
                            newName = ""
                            newType = cat.type
                            parentForAdd = cat
                            addOpen = true
                        },
                    )
                    children.forEach { child ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(child.name, modifier = Modifier.weight(1f), color = InkSecondary, fontSize = 13.sp)
                            if (!child.builtin) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = ExpenseRed, modifier = Modifier.clickable { scope.launch { app.container.books.deleteCategory(child.id) } }.padding(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    if (addOpen) {
        AlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(if (parentForAdd == null) "新增一级分类" else "新增二级分类", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(if (parentForAdd == null) "一级分类名称" else "二级分类名称") },
                        placeholder = { Text(if (parentForAdd == null) "例如：宠物、教育" else "例如：早餐、打车网约车") },
                        singleLine = true,
                    )
                    if (parentForAdd == null) Row(Modifier.padding(top = 12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        Text("支出", color = if (newType == Categories.TYPE_EXPENSE) Ink else InkSecondary, modifier = Modifier.clickable { newType = Categories.TYPE_EXPENSE }.padding(8.dp))
                        Text("收入", color = if (newType == Categories.TYPE_INCOME) Ink else InkSecondary, modifier = Modifier.clickable { newType = Categories.TYPE_INCOME }.padding(8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            app.container.books.saveCategory(
                                CategoryEntity(
                                    name = newName.trim(),
                                    type = parentForAdd?.type ?: newType,
                                    parentId = parentForAdd?.id,
                                    sortOrder = cats.count { it.parentId == parentForAdd?.id },
                                ),
                            )
                            addOpen = false
                        }
                    },
                ) { Text("保存", color = Ink) }
            },
            dismissButton = { TextButton(onClick = { addOpen = false }) { Text("取消", color = InkSecondary) } },
            containerColor = com.yimi.ledger.ui.theme.SurfaceWhite,
        )
    }
}

@Composable
fun RecurringScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val settings by app.container.settings.settings.collectAsState(initial = com.yimi.ledger.data.AppSettings())
    val rules by app.container.books.observeRecurring(settings.currentLedgerId).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var addKind by remember { mutableStateOf(RecurringKind.RECURRING) }
    var addOpen by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var periods by remember { mutableStateOf("12") }
    ManageScaffold("周期与分期", onBack) {
        YimiCard(radius = 16.dp) {
            Text("还没有周期账单？", color = Ink, fontWeight = FontWeight.SemiBold)
            Text("把固定支出或分期付款集中管理，到期后提醒你确认。", color = InkSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                ActionLabel("+ 周期账单") { addKind = RecurringKind.RECURRING; addOpen = true }
                ActionLabel("+ 分期付款") { addKind = RecurringKind.INSTALLMENT; addOpen = true }
            }
        }
        rules.forEach { rule ->
            YimiCard(modifier = Modifier.padding(top = 10.dp)) {
                Text(rule.note.ifBlank { rule.category }, color = Ink, fontWeight = FontWeight.SemiBold)
                MoneyText(rule.amount, color = ExpenseRed, modifier = Modifier.padding(top = 3.dp))
                Text("${if (rule.kind == RecurringKind.RECURRING) "周期账单" else "分期付款"} · 每月 · 下次 ${rule.nextDate}", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                Text("删除", color = ExpenseRed, modifier = Modifier.clickable { scope.launch { app.container.books.deleteRule(rule.id) } })
            }
        }
    }
    if (addOpen) {
        AlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(if (addKind == RecurringKind.RECURRING) "新增周期账单" else "新增分期付款", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    YimiTextField(note, { note = it }, "名称，例如房租")
                    YimiTextField(amount, { amount = it }, "金额", keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, prefix = "¥")
                    if (addKind == RecurringKind.INSTALLMENT) YimiTextField(periods, { periods = it }, "期数", keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                }
            },
            confirmButton = {
                TextButton(enabled = note.isNotBlank() && amount.toDoubleOrNull() != null, onClick = {
                    scope.launch {
                        val value = amount.toDoubleOrNull() ?: return@launch
                        app.container.books.saveRule(RecurringRuleEntity(ledgerId = settings.currentLedgerId, kind = addKind, type = Categories.TYPE_EXPENSE, amount = if (addKind == RecurringKind.INSTALLMENT) value / (periods.toIntOrNull() ?: 1) else value, category = "其他", note = note.trim(), frequency = RecurringFrequency.MONTHLY, totalAmount = if (addKind == RecurringKind.INSTALLMENT) value else null, totalPeriods = if (addKind == RecurringKind.INSTALLMENT) periods.toIntOrNull() else null, installmentAmount = if (addKind == RecurringKind.INSTALLMENT) value / (periods.toIntOrNull() ?: 1) else null, nextDate = LocalDate.now().toString()))
                        addOpen = false
                        note = ""
                        amount = ""
                    }
                }) { Text("保存", color = Ink) }
            },
            dismissButton = { TextButton(onClick = { addOpen = false }) { Text("取消", color = InkSecondary) } },
            containerColor = com.yimi.ledger.ui.theme.SurfaceWhite,
        )
    }
}

@Composable
fun CurrencyScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val rates by app.container.books.observeRates().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    ManageScaffold("汇率", onBack) {
        Text("本地离线汇率，可手动修改。1 外币 = ? 人民币", color = InkSecondary)
        rates.forEach { rate ->
            var value by remember(rate.code, rate.rateToCny) { mutableStateOf(rate.rateToCny.toString()) }
            YimiCard(modifier = Modifier.padding(top = 8.dp), radius = 14.dp) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("${rate.code} ${rate.name}", modifier = Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold)
                    ManageField(value, { value = it }, "汇率", Modifier.weight(1f))
                    ActionLabel("保存") {
                    scope.launch { value.toDoubleOrNull()?.let { app.container.books.updateRate(rate.code, it); message = "汇率已保存" } }
                    }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = com.yimi.ledger.ui.theme.ReadyGreen, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun UsageObjectScreen(
    onBack: () -> Unit,
    onExternalPickerStart: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    val objects by app.container.books.observeUsageObjects().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<UsageObjectEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var draftAvatarPath by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<java.io.File?>(null) }

    fun replaceDraftAvatar(nextPath: String?) {
        val currentOriginal = editing?.avatarPath
        if (draftAvatarPath != null && draftAvatarPath != currentOriginal && draftAvatarPath != nextPath) {
            com.yimi.ledger.backup.AvatarStore.deleteIfLocalPhoto(draftAvatarPath)
        }
        draftAvatarPath = nextPath
    }

    fun dismissEditor() {
        val currentOriginal = editing?.avatarPath
        if (draftAvatarPath != null && draftAvatarPath != currentOriginal) {
            com.yimi.ledger.backup.AvatarStore.deleteIfLocalPhoto(draftAvatarPath)
        }
        editing = null
        draftAvatarPath = null
    }

    val pickAvatarFromGallery = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.yimi.ledger.backup.AvatarStore.saveFromUri(context, uri)
            }
            if (saved != null) {
                replaceDraftAvatar(saved)
            }
        }
    }

    val takeAvatarPhoto = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
    ) { success ->
        val rawFile = pendingCameraFile
        pendingCameraFile = null
        if (!success || rawFile == null) {
            runCatching { rawFile?.delete() }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.yimi.ledger.backup.AvatarStore.saveFromFile(context, rawFile)
            }
            if (saved != null) {
                replaceDraftAvatar(saved)
            }
        }
    }

    fun launchCameraCapture() {
        val (tempFile, uri) = com.yimi.ledger.backup.AvatarStore.createCameraCaptureTarget(context)
        pendingCameraFile = tempFile
        onExternalPickerStart()
        takeAvatarPhoto.launch(uri)
    }

    val requestCameraPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            android.widget.Toast.makeText(context, "需要相机权限才能拍照设置头像", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val selfEntity = objects.firstOrNull { it.name == "自己" }
    val customObjects = objects.filterNot { it.name == "自己" }

    ManageScaffold("使用对象", onBack) {
        Text(
            "记账时用于区分这笔钱给谁花。支持上传照片、拍照或选用内置头像，统计排行中会同步展示。",
            color = InkSecondary,
            fontSize = 13.sp,
        )
        ActionLabel("+ 新增使用对象", modifier = Modifier.padding(top = 10.dp)) {
            editing = UsageObjectEntity(name = "")
            name = ""
            draftAvatarPath = null
        }

        // 默认「自己」卡片置顶，方便随时为自己设置头像或更换内置图标。
        YimiCard(modifier = Modifier.padding(top = 10.dp), radius = 14.dp) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                com.yimi.ledger.ui.theme.UsageObjectAvatar(
                    name = "自己",
                    avatarPath = selfEntity?.avatarPath,
                    size = 42.dp,
                )
                Spacer(Modifier.padding(start = 12.dp))
                Column(Modifier.weight(1f)) {
                    Text("自己", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text("默认使用对象", color = InkSecondary, fontSize = 12.sp)
                }
                Text(
                    "设头像",
                    color = InkSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable {
                            editing = selfEntity ?: UsageObjectEntity(name = "自己", sortOrder = -1)
                            name = "自己"
                            draftAvatarPath = selfEntity?.avatarPath
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (customObjects.isEmpty()) {
            YimiCard(modifier = Modifier.padding(top = 8.dp), radius = 14.dp) {
                Text("还没有其他自定义对象", color = InkSecondary)
                Text(
                    "例如添加“儿子”“女儿”“妈妈”后，AI 记账与统计页都会自动识别并展示对应头像。",
                    color = InkSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        customObjects.forEach { item ->
            YimiCard(modifier = Modifier.padding(top = 8.dp), radius = 14.dp) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    com.yimi.ledger.ui.theme.UsageObjectAvatar(
                        name = item.name,
                        avatarPath = item.avatarPath,
                        size = 42.dp,
                        modifier = Modifier.clickable {
                            editing = item
                            name = item.name
                            draftAvatarPath = item.avatarPath
                        },
                    )
                    Spacer(Modifier.padding(start = 12.dp))
                    Text(item.name, modifier = Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(
                        "编辑",
                        color = InkSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable {
                                editing = item
                                name = item.name
                                draftAvatarPath = item.avatarPath
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        "删除",
                        color = ExpenseRed,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable { scope.launch { app.container.books.deleteUsageObject(item.id) } }
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
    }

    editing?.let { current ->
        val isSelf = current.name == "自己"
        val hasCustomPhoto = !draftAvatarPath.isNullOrBlank() &&
            !com.yimi.ledger.backup.AvatarStore.isPreset(draftAvatarPath)
        val activePresetId = if (hasCustomPhoto) {
            null
        } else {
            com.yimi.ledger.ui.theme.UsageObjectAvatars.resolvePreset(name.ifBlank { "自己" }, draftAvatarPath).id
        }
        AlertDialog(
            onDismissRequest = { dismissEditor() },
            title = {
                Text(
                    when {
                        isSelf -> "设置「自己」的头像"
                        current.id == 0L -> "新增使用对象"
                        else -> "编辑使用对象"
                    },
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    com.yimi.ledger.ui.theme.UsageObjectAvatar(
                        name = name.ifBlank { "自己" },
                        avatarPath = draftAvatarPath,
                        size = 72.dp,
                    )
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "相册选图",
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                .background(FillMuted)
                                .clickable {
                                    onExternalPickerStart()
                                    pickAvatarFromGallery.launch("image/*")
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                        Text(
                            "拍照",
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                .background(FillMuted)
                                .clickable {
                                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        android.Manifest.permission.CAMERA,
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        launchCameraCapture()
                                    } else {
                                        onExternalPickerStart()
                                        requestCameraPermission.launch(android.Manifest.permission.CAMERA)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                        if (hasCustomPhoto) {
                            Text(
                                "恢复图标",
                                color = ExpenseRed,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                    .background(FillMuted)
                                    .clickable { replaceDraftAvatar(null) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }

                    if (!isSelf) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("对象名称") },
                            placeholder = { Text("例如：儿子、女儿、妈妈") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }

                    Text(
                        "或选择自带头像图标",
                        color = InkSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 8.dp),
                    )
                    com.yimi.ledger.ui.theme.UsageObjectAvatars.PRESETS.chunked(4).forEach { presetRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                        ) {
                            presetRow.forEach { preset ->
                                val selected = activePresetId == preset.id
                                Column(
                                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                        .clickable {
                                            replaceDraftAvatar(com.yimi.ledger.backup.AvatarStore.presetValue(preset.id))
                                        }
                                        .padding(4.dp),
                                ) {
                                    androidx.compose.foundation.layout.Box(
                                        modifier = Modifier
                                            .clip(androidx.compose.foundation.shape.CircleShape)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        2.dp,
                                                        ExpenseRed,
                                                        androidx.compose.foundation.shape.CircleShape,
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .padding(2.dp),
                                    ) {
                                        com.yimi.ledger.ui.theme.UsageObjectAvatar(
                                            name = if (preset.id == com.yimi.ledger.ui.theme.UsageObjectAvatars.PRESET_INITIAL) {
                                                name.ifBlank { "自" }
                                            } else {
                                                preset.label
                                            },
                                            avatarPath = com.yimi.ledger.backup.AvatarStore.presetValue(preset.id),
                                            size = 38.dp,
                                        )
                                    }
                                    Text(
                                        preset.label,
                                        color = if (selected) ExpenseRed else InkSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val finalAvatar = draftAvatarPath
                        scope.launch {
                            app.container.books.saveUsageObject(
                                current.copy(
                                    name = name.trim(),
                                    sortOrder = if (isSelf) -1 else if (current.id == 0L) objects.size else current.sortOrder,
                                    avatarPath = finalAvatar,
                                ),
                            )
                            editing = null
                            draftAvatarPath = null
                        }
                    },
                ) { Text("保存", color = Ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { dismissEditor() }) { Text("取消", color = InkSecondary) }
            },
            containerColor = com.yimi.ledger.ui.theme.SurfaceWhite,
        )
    }
}

@Composable
fun LedgerManageScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val ledgers by app.container.books.observeLedgers().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ManageScaffold("账本", onBack) {
        Text("新建旅行账本", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            scope.launch {
                val id = app.container.books.addLedger("旅行")
                app.container.settings.setCurrentLedger(id)
            }
        })
        ledgers.forEach { ledger ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(ledger.name, modifier = Modifier.weight(1f).clickable {
                    scope.launch { app.container.settings.setCurrentLedger(ledger.id) }
                }, color = Ink)
            }
        }
    }
}

@Composable
private fun ManageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    YimiSubPageScaffold(title, onBack, content = content)
}

@Composable
private fun ManageField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    YimiTextField(value, onValueChange, placeholder, modifier)
}

@Composable
private fun ActionLabel(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    YimiButton(label, onClick, modifier = modifier, filled = false)
}
