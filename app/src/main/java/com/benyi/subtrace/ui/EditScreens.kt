package com.benyi.subtrace.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.benyi.subtrace.data.PeriodType
import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.icons.AppIcons
import com.benyi.subtrace.icons.BrandIcons
import com.benyi.subtrace.icons.OnlineAppResult
import com.benyi.subtrace.icons.OnlineIconSearch
import com.benyi.subtrace.icons.SubscriptionIconView
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

private val CATEGORIES = listOf("娱乐", "音乐", "云服务", "软件", "工具", "AI", "游戏", "学习", "生活", "其他")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = fmtDate(date),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            TextButton(onClick = { showPicker = true }) { Text("选择") }
        },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
    )
    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showPicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

/** 周期表单字段：分段控件选周期类型；可标记为试用周期。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodFields(
    type: PeriodType,
    onTypeChange: (PeriodType) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    start: LocalDate,
    onStartChange: (LocalDate) -> Unit,
    customDaysText: String,
    onCustomDaysChange: (String) -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    isTrial: Boolean,
    onIsTrialChange: (Boolean) -> Unit,
    autoRenew: Boolean,
    onAutoRenewChange: (Boolean) -> Unit
) {
    Text("周期类型", style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(8.dp))
    val rows = PeriodType.entries.chunked(3)
    rows.forEach { rowTypes ->
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            rowTypes.forEachIndexed { index, t ->
                SegmentedButton(
                    selected = type == t,
                    onClick = { onTypeChange(t) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = rowTypes.size
                    ),
                    label = { Text(t.label, maxLines = 1) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    Spacer(Modifier.height(4.dp))
    OutlinedTextField(
        value = amountText,
        onValueChange = { onAmountChange(it.filter { c -> c.isDigit() || c == '.' }) },
        label = { Text("金额（不记得可留空）") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(12.dp))
    DateField("开始日期", start, onStartChange)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = isTrial,
            onClick = { onIsTrialChange(!isTrial) },
            label = { Text("试用周期") }
        )
        Spacer(Modifier.width(8.dp))
        FilterChip(
            selected = autoRenew,
            onClick = { onAutoRenewChange(!autoRenew) },
            label = { Text("已开启自动续费") }
        )
    }
    Text(
        if (isTrial) {
            "试用到期前按 3/1/0 天密集提醒"
        } else if (autoRenew) {
            "到期前 1 天会提醒你续费或取消自动续费"
        } else {
            "按设置的提前天数与到期当天提醒"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp)
    )
    if (type == PeriodType.CUSTOM) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = customDaysText,
            onValueChange = { onCustomDaysChange(it.filter { c -> c.isDigit() }) },
            label = { Text("周期天数") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        label = { Text("周期备注（可选）") },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    )
    val amount = amountText.toDoubleOrNull()
    if (amount != null && amount > 0) {
        val preview = SubPeriod(
            type = type,
            amount = amount,
            start = start,
            customDays = customDaysText.toIntOrNull(),
            isTrial = isTrial
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = buildString {
                val expiry = preview.expiry
                if (expiry != null) {
                    if (isTrial) append("试用 ")
                    append("${fmtDate(expiry)} 到期 · 共 ${preview.totalDays} 天")
                    preview.dailyCost?.let { append(" · ${fmtDaily(it)}/天") }
                } else {
                    append("永久有效 · 用得越久摊到每天越便宜")
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun EditSubscriptionContent(
    existing: Subscription?,
    today: LocalDate,
    onSave: (Subscription) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "娱乐") }
    var remindDays by remember { mutableStateOf(existing?.remindDaysBefore ?: 3) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var iconKey by remember { mutableStateOf(existing?.iconId) }
    var customPath by remember { mutableStateOf(existing?.iconCustomPath) }
    var iconManual by remember {
        mutableStateOf(existing?.iconId != null || existing?.iconCustomPath != null)
    }
    var showIconPicker by remember { mutableStateOf(false) }

    var pType by remember { mutableStateOf(PeriodType.MONTHLY) }
    var pAmount by remember { mutableStateOf("") }
    var pStart by remember { mutableStateOf(today) }
    var pCustomDays by remember { mutableStateOf("30") }
    var pNote by remember { mutableStateOf("") }
    var pTrial by remember { mutableStateOf(false) }
    var pAutoRenew by remember { mutableStateOf(false) }

    // 自动匹配：真实 App 图标优先，其次品牌图形
    val autoKey = remember(name, iconManual) {
        if (iconManual) null
        else AppIcons.match(name)?.id
            ?: BrandIcons.match(name)?.let { "brand:${it.id}" }
    }
    val effectiveKey = if (iconManual) iconKey else autoKey
    val effectiveLabel = when {
        customPath != null -> "自定义图片"
        effectiveKey == null -> "未匹配到图标，用首字块"
        effectiveKey.startsWith("brand:") ->
            BrandIcons.byId(effectiveKey.removePrefix("brand:"))?.name ?: ""
        else -> AppIcons.byId(effectiveKey)?.name ?: ""
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val dir = File(context.filesDir, "icons").apply { mkdirs() }
                val dest = File(dir, "${UUID.randomUUID()}.img")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                customPath = dest.absolutePath
                iconManual = true
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            if (existing == null) "新增订阅" else "编辑订阅",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SubscriptionIconView(
                iconId = effectiveKey,
                name = name.ifBlank { "订阅" },
                customPath = customPath,
                size = 64.dp
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    when {
                        customPath != null -> effectiveLabel
                        effectiveKey != null && iconManual -> effectiveLabel
                        effectiveKey != null -> "已自动匹配：$effectiveLabel"
                        else -> effectiveLabel
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row {
                    TextButton(onClick = { showIconPicker = true }) { Text("选择图标") }
                    TextButton(onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }) { Text("相册图片") }
                    if (customPath != null || iconManual) {
                        TextButton(onClick = {
                            customPath = null
                            iconKey = null
                            iconManual = false
                        }) { Text("清除") }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("订阅名称（如 Netflix、网易云音乐）") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Text("分类", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        CATEGORIES.chunked(5).forEach { rowCats ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowCats.forEach { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = c },
                        label = { Text(c) }
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("到期提醒", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(12.dp))
            OutlinedButton(
                onClick = { remindDays = (remindDays - 1).coerceAtLeast(0) }
            ) { Text("−") }
            Text(
                "提前 $remindDays 天",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodyLarge
            )
            OutlinedButton(
                onClick = { remindDays = (remindDays + 1).coerceAtMost(60) }
            ) { Text("+") }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("备注（可选）") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (existing == null) {
            Spacer(Modifier.height(20.dp))
            Text(
                "第一个订阅周期",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(10.dp))
            PeriodFields(
                type = pType, onTypeChange = { pType = it },
                amountText = pAmount, onAmountChange = { pAmount = it },
                start = pStart, onStartChange = { pStart = it },
                customDaysText = pCustomDays, onCustomDaysChange = { pCustomDays = it },
                note = pNote, onNoteChange = { pNote = it },
                isTrial = pTrial, onIsTrialChange = { pTrial = it },
                autoRenew = pAutoRenew, onAutoRenewChange = { pAutoRenew = it }
            )
        }

        Spacer(Modifier.height(24.dp))
        // 金额留空 = 金额未知；填了则必须大于 0
        val amountValid = existing != null || pAmount.isBlank() || (pAmount.toDoubleOrNull() ?: 0.0) > 0
        Button(
            onClick = {
                val base = existing ?: Subscription(name = name.trim())
                val periods = if (existing == null) {
                    listOf(
                        SubPeriod(
                            type = pType,
                            amount = pAmount.toDoubleOrNull(),
                            start = pStart,
                            customDays = if (pType == PeriodType.CUSTOM) {
                                pCustomDays.toIntOrNull() ?: 30
                            } else null,
                            note = pNote.trim(),
                            isTrial = pTrial,
                            autoRenew = pAutoRenew
                        )
                    )
                } else {
                    existing.periods
                }
                onSave(
                    base.copy(
                        name = name.trim(),
                        category = category,
                        remindDaysBefore = remindDays,
                        note = note.trim(),
                        iconId = if (customPath != null) null else effectiveKey,
                        iconCustomPath = customPath,
                        isExample = existing?.isExample ?: false,
                        periods = periods
                    )
                )
            },
            enabled = name.isNotBlank() && amountValid,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(if (existing == null) "添加订阅" else "保存")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("取消")
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showIconPicker) {
        IconPickerDialog(
            onDismiss = { showIconPicker = false },
            onPick = { key, path ->
                iconKey = key
                customPath = path
                iconManual = true
                showIconPicker = false
            }
        )
    }
}

@Composable
fun PeriodFormContent(
    title: String,
    existingPeriod: SubPeriod?,
    suggestedStart: LocalDate,
    onSave: (SubPeriod) -> Unit,
    onCancel: () -> Unit
) {
    var type by remember { mutableStateOf(existingPeriod?.type ?: PeriodType.MONTHLY) }
    var amount by remember {
        mutableStateOf(existingPeriod?.amount?.let {
            if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
        } ?: "")
    }
    var start by remember { mutableStateOf(existingPeriod?.start ?: suggestedStart) }
    var customDays by remember {
        mutableStateOf((existingPeriod?.customDays ?: 30).toString())
    }
    var note by remember { mutableStateOf(existingPeriod?.note ?: "") }
    var trial by remember { mutableStateOf(existingPeriod?.isTrial ?: false) }
    var autoRenew by remember { mutableStateOf(existingPeriod?.autoRenew ?: false) }

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "开始日期晚于上一周期结束就会形成断档，详情页会明确标出断档天数；与上一周期无缝衔接则直接选到期日。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        PeriodFields(
            type = type, onTypeChange = { type = it },
            amountText = amount, onAmountChange = { amount = it },
            start = start, onStartChange = { start = it },
            customDaysText = customDays, onCustomDaysChange = { customDays = it },
            note = note, onNoteChange = { note = it },
            isTrial = trial, onIsTrialChange = { trial = it },
            autoRenew = autoRenew, onAutoRenewChange = { autoRenew = it }
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                onSave(
                    SubPeriod(
                        id = existingPeriod?.id ?: UUID.randomUUID().toString(),
                        type = type,
                        amount = amount.toDoubleOrNull(),
                        start = start,
                        customDays = if (type == PeriodType.CUSTOM) {
                            customDays.toIntOrNull() ?: 30
                        } else null,
                        note = note.trim(),
                        isTrial = trial,
                        autoRenew = autoRenew
                    )
                )
            },
            enabled = amount.isBlank() || (amount.toDoubleOrNull() ?: 0.0) > 0,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) { Text(if (amount.isBlank()) "保存周期（金额未知）" else "保存周期") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("取消")
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** 应用抽屉式图标选择器：真实 App 图标 + 品牌图形，顶部搜索。 */
@Composable
fun IconPickerDialog(
    onDismiss: () -> Unit,
    onPick: (iconId: String?, customPath: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<OnlineAppResult>?>(null) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    val appResults = remember(query) { AppIcons.search(query) }
    val brandResults = remember(query) { BrandIcons.search(query) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxSize(0.9f),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "选择图标",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "真实 App 图标 ${AppIcons.all.size} 个 · 品牌图形 ${BrandIcons.all.size} 个，离线内置；搜不到可在线搜索",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("搜索，如 Netflix、网易云、京东") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            if (query.isBlank()) return@OutlinedButton
                            onlineLoading = true
                            onlineError = null
                            scope.launch {
                                val results = OnlineIconSearch.search(query)
                                onlineLoading = false
                                onlineResults = results
                                if (results.isEmpty()) {
                                    onlineError = "在线也没有找到，换个关键词试试"
                                }
                            }
                        },
                        enabled = query.isNotBlank() && !onlineLoading,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(if (onlineLoading) "在线搜索中…" else "在线搜索「${query.trim()}」")
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "仅点击时联网，选中后缓存到本机离线使用",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                onlineError?.let { error ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val online = onlineResults
                    if (!online.isNullOrEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "在线结果（点选后缓存到本机）",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(online, key = { "online-" + it.artworkUrl }) { result ->
                            OnlineIconCell(result) {
                                scope.launch {
                                    val path = OnlineIconSearch.downloadAndSave(context, result)
                                    if (path != null) {
                                        onPick(null, path)
                                    } else {
                                        onlineError = "图标下载失败，请重试"
                                    }
                                }
                            }
                        }
                    }
                    if (appResults.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "App 图标",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(appResults, key = { "app-" + it.id }) { entry ->
                            IconGridCell(entry.id, entry.name) { onPick(entry.id, null) }
                        }
                    }
                    if (brandResults.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "品牌图形",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(brandResults, key = { "brand-" + it.id }) { icon ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onPick("brand:${icon.id}", null) }
                                    .padding(4.dp)
                            ) {
                                SubscriptionIconView(
                                    iconId = "brand:${icon.id}",
                                    name = icon.name,
                                    customPath = null,
                                    size = 56.dp
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    icon.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    if (appResults.isEmpty() && brandResults.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "没有找到匹配的图标",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) { Text("取消") }
            }
        }
    }
}

@Composable
private fun IconGridCell(id: String, name: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable { onClick() }
            .padding(4.dp)
    ) {
        SubscriptionIconView(
            iconId = id,
            name = name,
            customPath = null,
            size = 56.dp
        )
        Spacer(Modifier.height(5.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OnlineIconCell(result: OnlineAppResult, onClick: () -> Unit) {
    var bitmap by remember(result.artworkUrl) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }
    LaunchedEffect(result.artworkUrl) {
        bitmap = OnlineIconSearch.loadPreview(result.artworkUrl)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable { onClick() }
            .padding(4.dp)
    ) {
        Box(
            Modifier
                .width(56.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = result.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            result.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
