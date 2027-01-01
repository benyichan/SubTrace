package com.benyi.subtrace.ui

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benyi.subtrace.data.Store
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.domain.Calc
import com.benyi.subtrace.domain.Export
import com.benyi.subtrace.notify.Reminders
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch

private sealed interface Screen {
    data object Home : Screen

    /** origin：卡片来源页（list/calendar/stats），共享元素 key 按来源隔离。 */
    data class Detail(val subId: String, val origin: String = "list") : Screen
}

private sealed interface Sheet {
    data class EditSub(val subId: String?) : Sheet
    data class PeriodForm(val subId: String, val periodId: String?) : Sheet
}

private fun toast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SubscriptionApp() {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var subs by remember { mutableStateOf(Store.load(context)) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    // Pager 状态提升到顶层：进详情再返回时页码不丢；三页常驻组合，
    // 切换不销毁/重组卡片列表，滚动位置与图标缓存都保留。
    val pagerState = rememberPagerState(initialPage = 0) { 3 }
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var recoveryDismissed by remember { mutableStateOf(false) }

    fun persist(newSubs: List<Subscription>) {
        val old = subs
        subs = newSubs
        Store.save(context, newSubs)
        Reminders.scheduleAll(context, newSubs, old)
    }

    BackHandler(enabled = screen is Screen.Detail && sheet == null) {
        screen = Screen.Home
    }

    // ── 备份与导出（SAF，用户主动触发才读写）──────────────────────────
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(Store.exportJson(subs).toByteArray(Charsets.UTF_8))
            }
            toast(context, "备份已导出")
        }.onFailure { toast(context, "导出失败：${it.message}") }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(Export.csv(subs, today).toByteArray(Charsets.UTF_8))
            }
            toast(context, "CSV 已导出")
        }.onFailure { toast(context, "导出失败：${it.message}") }
    }
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            }.orEmpty()
            val imported = Store.importJson(text)
            if (imported == null) {
                toast(context, "不是有效的 SubTrace 备份文件")
            } else {
                persist(imported)
                toast(context, "已恢复 ${imported.size} 个订阅")
            }
        }.onFailure { toast(context, "恢复失败：${it.message}") }
    }

    CanvasBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    // 标题在 topBar slot 内读页码：翻页只重组标题，不动内容区
                    title = {
                        val t = when (val s = screen) {
                            Screen.Home -> when (pagerState.currentPage) {
                                0 -> "SubTrace"
                                1 -> "日历"
                                else -> "统计"
                            }

                            is Screen.Detail ->
                                subs.firstOrNull { it.id == s.subId }?.name ?: "订阅详情"
                        }
                        Text(t, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = brandInk())
                    },
                    navigationIcon = {
                        if (screen is Screen.Detail) {
                            TextButton(onClick = { screen = Screen.Home }) {
                                Text("‹ 返回", fontSize = 16.sp, color = Brand.accent)
                            }
                        }
                    },
                    actions = {
                        if (screen is Screen.Home) {
                            if (pagerState.currentPage == 0) {
                                Box(
                                    Modifier
                                        .padding(end = 10.dp)
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight)
                                        .clickable { searchOpen = !searchOpen },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppGlyphIcon(
                                        AppGlyph.SEARCH,
                                        iconSize = 18.dp,
                                        color = if (searchQuery.isNotBlank()) Brand.accent else brandSub()
                                    )
                                    if (searchQuery.isNotBlank() && !searchOpen) {
                                        Box(
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Brand.accent)
                                        )
                                    }
                                }
                            }
                            Box(
                                Modifier
                                    .padding(end = 14.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight)
                                    .clickable { showSettings = true },
                                contentAlignment = Alignment.Center
                            ) {
                                AppGlyphIcon(
                                    AppGlyph.SLIDERS,
                                    iconSize = 18.dp,
                                    color = brandSub()
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            bottomBar = {
                if (screen is Screen.Home) {
                    CapsuleNavBar(pagerState = pagerState) { index ->
                        scope.launch {
                            // 快速利落的固定时长动画：整屏位移不再用慢弹簧拖尾
                            pagerState.animateScrollToPage(
                                index,
                                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                // visible 读取限制在 FAB slot：翻页只重组这里
                val onFirstPage by remember { derivedStateOf { pagerState.currentPage == 0 } }
                AnimatedVisibility(
                    visible = screen is Screen.Home && onFirstPage,
                    enter = scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(),
                    exit = scaleOut(
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) + fadeOut()
                ) {
                    FloatingActionButton(
                        onClick = { sheet = Sheet.EditSub(null) },
                        containerColor = Brand.dockDark,
                        contentColor = Brand.dockLightOnDark
                    ) {
                        Text("+", fontSize = 26.sp)
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                SharedTransitionLayout {
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            val forward = targetState is Screen.Detail
                            val enter = slideInHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) { width -> if (forward) width / 3 else -width / 3 } + fadeIn()
                            val exit = slideOutHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) { width -> if (forward) -width / 4 else width / 4 } + fadeOut()
                            enter togetherWith exit
                        },
                        label = "screenTransition"
                    ) { current ->
                        val visibilityScope = this
                        when (current) {
                            Screen.Home -> {
                                // 三页常驻的 HorizontalPager：跟手滑动 + 点击快速滚动。
                                // 页面偏移只在 graphicsLayer（绘制阶段）读取，滑动全程零重组；
                                // 过渡效果减淡（淡入/缩放/视差），双页同绘不再拖帧。
                                HorizontalPager(
                                    state = pagerState,
                                    beyondViewportPageCount = 1,
                                    modifier = Modifier.fillMaxSize()
                                ) { page ->
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val offset = (
                                                    (pagerState.currentPage - page) +
                                                        pagerState.currentPageOffsetFraction
                                                    ).coerceIn(-1f, 1f)
                                                val distance = abs(offset)
                                                alpha = 1f - 0.12f * distance
                                                val scale = 1f - 0.015f * distance
                                                scaleX = scale
                                                scaleY = scale
                                                translationX = offset * size.width * 0.03f
                                            }
                                    ) {
                                        when (page) {
                                            0 -> SubscriptionListScreen(
                                                subs = subs,
                                                today = today,
                                                query = searchQuery,
                                                onQueryChange = { searchQuery = it },
                                                searchOpen = searchOpen,
                                                onSearchOpenChange = { searchOpen = it },
                                                sharedScope = this@SharedTransitionLayout,
                                                visibilityScope = visibilityScope
                                            ) {
                                                screen = Screen.Detail(it, origin = "list")
                                            }

                                            1 -> CalendarScreen(
                                                subs = subs,
                                                today = today,
                                                sharedScope = this@SharedTransitionLayout,
                                                visibilityScope = visibilityScope
                                            ) {
                                                screen = Screen.Detail(it, origin = "calendar")
                                            }

                                            else -> StatsScreen(
                                                subs = subs,
                                                today = today,
                                                sharedScope = this@SharedTransitionLayout,
                                                visibilityScope = visibilityScope
                                            ) {
                                                screen = Screen.Detail(it, origin = "stats")
                                            }
                                        }
                                    }
                                }
                            }

                            is Screen.Detail -> {
                                val sub = subs.firstOrNull { it.id == current.subId }
                                if (sub == null) {
                                    Box(Modifier.padding(24.dp)) { Text("订阅不存在") }
                                } else {
                                    DetailScreen(
                                        sub = sub,
                                        today = today,
                                        sharedScope = this@SharedTransitionLayout,
                                        visibilityScope = visibilityScope,
                                        sharedKeyPrefix = current.origin,
                                        onEdit = { sheet = Sheet.EditSub(sub.id) },
                                        onAddPeriod = { sheet = Sheet.PeriodForm(sub.id, null) },
                                        onEditPeriod = { sheet = Sheet.PeriodForm(sub.id, it) },
                                        onDeletePeriod = { periodId ->
                                            persist(
                                                subs.map {
                                                    if (it.id == sub.id) {
                                                        it.copy(
                                                            periods = it.periods
                                                                .filter { p -> p.id != periodId }
                                                        )
                                                    } else it
                                                }
                                            )
                                        },
                                        onDeleteSub = {
                                            persist(subs.filter { it.id != sub.id })
                                            screen = Screen.Home
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 数据恢复提示：主文件损坏但备份救回来时提示一次
    if (Store.dataRecoveryNeeded && !recoveryDismissed) {
        AlertDialog(
            onDismissRequest = { recoveryDismissed = true },
            title = { Text("数据已自动恢复") },
            text = {
                Text(
                    "本地数据文件损坏，已从备份恢复。" +
                        "建议先在右上角设置里导出一份新备份，确认数据完整后继续使用。"
                )
            },
            confirmButton = {
                TextButton(onClick = { recoveryDismissed = true }) { Text("知道了") }
            }
        )
    }

    // 新增/编辑/续订：底部表单
    sheet?.let { currentSheet ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = sheetState,
            containerColor = if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight
        ) {
            when (currentSheet) {
                is Sheet.EditSub -> {
                    val existing = currentSheet.subId?.let { id ->
                        subs.firstOrNull { it.id == id }
                    }
                    EditSubscriptionContent(
                        existing = existing,
                        today = today,
                        onSave = { saved ->
                            persist(
                                if (existing == null) subs + saved
                                else subs.map { if (it.id == saved.id) saved else it }
                            )
                            sheet = null
                            val origin = (screen as? Screen.Detail)?.origin ?: "list"
                            screen = Screen.Detail(saved.id, origin = origin)
                        },
                        onCancel = { sheet = null }
                    )
                }

                is Sheet.PeriodForm -> {
                    val sub = subs.firstOrNull { it.id == currentSheet.subId }
                    if (sub == null) {
                        sheet = null
                    } else {
                        val existingPeriod = currentSheet.periodId?.let { pid ->
                            sub.periods.firstOrNull { it.id == pid }
                        }
                        val suggestedStart = Calc.currentPeriod(sub, today)?.expiry
                            ?: sub.sortedPeriods.lastOrNull()?.expiry
                            ?: today
                        PeriodFormContent(
                            title = "${sub.name} · " +
                                if (existingPeriod == null) "续订 / 重新订阅" else "编辑周期",
                            existingPeriod = existingPeriod,
                            suggestedStart = maxOf(suggestedStart, today),
                            onSave = { period ->
                                persist(
                                    subs.map {
                                        if (it.id == sub.id) {
                                            val periods = if (existingPeriod == null) {
                                                it.periods + period
                                            } else {
                                                it.periods.map { p ->
                                                    if (p.id == period.id) period else p
                                                }
                                            }
                                            it.copy(periods = periods)
                                        } else it
                                    }
                                )
                                sheet = null
                            },
                            onCancel = { sheet = null }
                        )
                    }
                }
            }
        }
    }

    // 数据与备份
    if (showSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = sheetState,
            containerColor = if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight
        ) {
            SettingsSheet(
                onExportJson = {
                    showSettings = false
                    exportJsonLauncher.launch("subtrace-backup-${LocalDate.now()}.json")
                },
                onRestore = {
                    showSettings = false
                    importJsonLauncher.launch(arrayOf("*/*"))
                },
                onExportCsv = {
                    showSettings = false
                    exportCsvLauncher.launch("subtrace-${LocalDate.now()}.csv")
                }
            )
        }
    }
}

/** 数据与备份底部面板。 */
@Composable
private fun SettingsSheet(
    onExportJson: () -> Unit,
    onRestore: () -> Unit,
    onExportCsv: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text("数据与备份", style = MaterialTheme.typography.titleLarge, color = brandInk())
        Spacer(Modifier.height(4.dp))
        Text(
            "数据只存在这台手机上；备份建议定期导出到网盘或电脑",
            style = MaterialTheme.typography.bodySmall,
            color = brandSub()
        )
        Spacer(Modifier.height(14.dp))
        SettingRow(AppGlyph.DOWNLOAD, "导出备份（JSON）", "全部订阅与周期，可用来恢复或换机") { onExportJson() }
        SettingRow(AppGlyph.UPLOAD, "恢复备份", "用备份文件覆盖当前数据") { onRestore() }
        SettingRow(AppGlyph.CHART, "导出明细（CSV）", "订阅×周期逐行明细，表格软件可开") { onExportCsv() }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun SettingRow(glyph: AppGlyph, title: String, desc: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Brand.accentSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            AppGlyphIcon(glyph, iconSize = 18.dp, color = Brand.accent)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = brandInk()
            )
            Spacer(Modifier.height(2.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = brandSub()
            )
        }
    }
}

/**
 * 胶囊导航（悬浮 dock）：矢量图标 + 文字；指示器位置直接由 Pager 偏移驱动
 * （graphicsLayer 绘制阶段读取，零重组），点击与跟手滑动时指示器都与页面同步。
 */
@Composable
private fun CapsuleNavBar(pagerState: PagerState, onTabChange: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val tab = pagerState.currentPage
    Surface(color = Color.Transparent) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(50))
                .background(Brand.dockDark)
        ) {
            val itemWidth = maxWidth / 3
            val density = androidx.compose.ui.platform.LocalDensity.current
            val itemWidthPx = with(density) { itemWidth.toPx() }
            Box(
                Modifier
                    .width(itemWidth)
                    .height(56.dp)
                    .graphicsLayer {
                        val fraction = pagerState.currentPage +
                            pagerState.currentPageOffsetFraction
                        translationX = fraction * itemWidthPx
                    }
                    .padding(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
            )
            Row(Modifier.fillMaxWidth()) {
                val items = listOf(
                    Triple("订阅", AppGlyph.LIST, 0),
                    Triple("日历", AppGlyph.CALENDAR, 1),
                    Triple("统计", AppGlyph.CHART, 2)
                )
                items.forEach { (label, glyph, index) ->
                    val selected = tab == index
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            Brand.inkLight
                        } else {
                            Brand.dockLightOnDark.copy(alpha = 0.78f)
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "navColor"
                    )
                    Box(
                        Modifier
                            .width(itemWidth)
                            .height(56.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (tab != index) {
                                    haptic.performHapticFeedback(
                                        HapticFeedbackType.TextHandleMove
                                    )
                                    onTabChange(index)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppGlyphIcon(glyph, iconSize = 17.dp, color = contentColor)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                label,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = contentColor
                            )
                        }
                    }
                }
            }
        }
    }
}
