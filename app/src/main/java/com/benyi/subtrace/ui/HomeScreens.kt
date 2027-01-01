package com.benyi.subtrace.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benyi.subtrace.data.SubStatus
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.domain.Calc
import com.benyi.subtrace.domain.Monthly
import com.benyi.subtrace.icons.AppIcons
import com.benyi.subtrace.icons.BrandIcons
import com.benyi.subtrace.icons.SubscriptionIconView
import com.benyi.subtrace.icons.iconDominantColor
import kotlin.math.PI
import kotlin.math.sin
import java.time.LocalDate
import java.time.YearMonth

/**
 * 数字滚动计数：首帧直达目标值，只有值真实变化时才平滑过渡。
 * 修复旧版「每张卡片组合都从 0 滚到目标」导致的列表滚动抖动。
 */
@Composable
fun AnimatedMoney(
    value: Double,
    style: TextStyle,
    color: Color = MaterialTheme.colorScheme.onSurface,
    daily: Boolean = false
) {
    val animatable = remember { Animatable(value.toFloat()) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        val target = value.toFloat()
        if (!initialized) {
            animatable.snapTo(target)
            initialized = true
        } else if (animatable.value != target) {
            animatable.animateTo(
                target,
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    Text(
        text = if (daily) fmtDaily(animatable.value.toDouble()) else fmtMoney(animatable.value.toDouble()),
        style = style,
        color = color
    )
}

@Composable
fun StatusChip(status: SubStatus) {
    // 固定品牌 chip 色板：脱离壁纸动态色
    val (bg, fg) = when (status) {
        SubStatus.ACTIVE -> Brand.accentSoft to Brand.accent
        SubStatus.PERMANENT -> GoldContainer to GoldOnContainer
        SubStatus.GAP -> Color(0xFFF7E3DF) to Color(0xFF96402F)
        SubStatus.UPCOMING -> Color(0xFFDFF3EF) to Color(0xFF2A7D6F)
        SubStatus.EXPIRED -> Color(0xFFE9EDF4) to Color(0xFF5C6B85)
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = if (status == SubStatus.PERMANENT) "∞ 永久" else status.label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TrialChip() {
    Surface(color = Color(0xFFF6E7BF), shape = RoundedCornerShape(50)) {
        Text(
            "试用",
            color = Color(0xFF7A5C00),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// 永久/买断专属金色（与动态色协调的克制金，非高饱和黄）
val GoldContainer = Color(0xFFF3E2B3)
val GoldOnContainer = Color(0xFF5C4300)
val GoldBorderBrush = Brush.linearGradient(
    listOf(Color(0xFFD9A441), Color(0xFFF0D488), Color(0xFFB9822E), Color(0xFFE8C766))
)

/**
 * 搜索索引：把名称、分类、备注和图标中英文别名拼成一个小写友好串，
 * 列表搜索时 O(N) contains，避免每键全表扫描图标库。
 */
private fun searchIndexText(sub: Subscription): String = buildString {
    append(sub.name).append(' ')
    append(sub.category).append(' ')
    append(sub.note).append(' ')
    val rawId = sub.iconId?.removePrefix("brand:")
    (AppIcons.byId(rawId) ?: AppIcons.match(sub.name))?.let { e ->
        append(e.name).append(' ')
        e.aliases.forEach { append(it).append(' ') }
    }
    (BrandIcons.byId(rawId) ?: BrandIcons.match(sub.name))?.let { b ->
        append(b.name).append(' ')
        b.aliases.forEach { append(it).append(' ') }
    }
}

/** 搜索关键词高亮。 */
@Composable
fun highlightedText(text: String, query: String): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return AnnotatedString(text)
    val highlightBg = Brand.accentSoft
    val highlightFg = Brand.accent
    return buildAnnotatedString {
        var start = 0
        while (true) {
            val idx = text.indexOf(q, start, ignoreCase = true)
            if (idx < 0) {
                append(text.substring(start))
                break
            }
            append(text.substring(start, idx))
            withStyle(
                SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(text.substring(idx, idx + q.length))
            }
            start = idx + q.length
        }
    }
}

@Composable
private fun SearchIcon(modifier: Modifier = Modifier, color: Color) {
    // 放大镜：圆心与手柄构成的包围盒上下对称（0.08~0.88），视觉重心即几何中心
    Canvas(modifier.size(20.dp)) {
        val stroke = size.minDimension * 0.11f
        drawCircle(
            color = color,
            radius = size.minDimension * 0.32f,
            center = Offset(size.width * 0.40f, size.height * 0.40f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.64f, size.height * 0.64f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

/** 首页搜索框（overlay 展开）：聚焦时描边点亮+轻微放大，清空按钮弹簧进出；可自动聚焦弹键盘。 */
@Composable
fun SubscriptionSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) {
            Brand.accent
        } else {
            brandSub().copy(alpha = 0.35f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "searchBorder"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "searchScale"
    )
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(28.dp)
            )
    ) {
        // 对齐关键点：文字行高与字形盒完全等高（Trim.Both + Center + 去 font
        // padding），行盒在 52dp 行内垂直居中；20dp 图标同行 CenterVertically
        // 居中 —— icon 视觉重心与文字光学中心落在同一水平线上。
        val searchTextStyle = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
            lineHeight = 22.sp,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both
            ),
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val focusRequester = remember { FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(52.dp)
                .padding(start = 16.dp, end = 8.dp)
        ) {
            SearchIcon(color = brandSub())
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        "搜索订阅、分类或备注",
                        style = searchTextStyle,
                        color = brandSub().copy(alpha = 0.85f)
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = searchTextStyle.copy(
                        color = brandInk()
                    ),
                    cursorBrush = SolidColor(Brand.accent),
                    interactionSource = interaction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (autoFocus) Modifier.focusRequester(focusRequester) else Modifier)
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = scaleIn(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brand.accentSoft)
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    // × 用 Canvas 画，保证几何中心与圆心严格重合
                    val crossColor = Brand.accent
                    Canvas(Modifier.size(14.dp)) {
                        val inset = size.minDimension * 0.12f
                        val stroke = size.minDimension * 0.13f
                        drawLine(
                            color = crossColor,
                            start = Offset(inset, inset),
                            end = Offset(size.width - inset, size.height - inset),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = crossColor,
                            start = Offset(size.width - inset, inset),
                            end = Offset(inset, size.height - inset),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SubscriptionListScreen(
    subs: List<Subscription>,
    today: LocalDate,
    query: String,
    onQueryChange: (String) -> Unit,
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    onOpen: (String) -> Unit
) {
    val searching = query.isNotBlank()
    // 两级缓存：索引串只在订阅集合变化时重建；过滤结果随关键词重建
    val index = remember(subs) { subs.map { it to searchIndexText(it) } }
    val filtered = remember(index, query, today) {
        val q = query.trim()
        val candidates = if (q.isEmpty()) {
            subs
        } else {
            index.filter { it.second.contains(q, ignoreCase = true) }.map { it.first }
        }
        Calc.sorted(candidates, today)
    }
    // 搜索 overlay 展开时拦截返回键：先收起搜索
    androidx.activity.compose.BackHandler(enabled = searchOpen) { onSearchOpenChange(false) }
    Box(Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedVisibility(
            visible = !searchOpen,
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium))
        ) {
        Column(Modifier.fillMaxSize()) {
            if (subs.isEmpty()) {
                EmptyState()
            } else {
                LazyColumn(
                    state = rememberLazyListState(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
            item(key = "overview") {
                AnimatedVisibility(
                    visible = !searching,
                    enter = expandVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(),
                    exit = shrinkVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut()
                ) {
                    OverviewCard(subs, today)
                }
            }
            if (filtered.isEmpty() && searching) {
                item(key = "no-result") {
                    NoResultState(query.trim()) { onQueryChange("") }
                }
            }
            items(filtered, key = { it.id }) { sub ->
                Box(
                    Modifier.animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        fadeOutSpec = spring(stiffness = Spring.StiffnessMedium)
                    )
                ) {
                    SubscriptionCard(
                        sub = sub,
                        today = today,
                        query = query,
                        sharedScope = sharedScope,
                        visibilityScope = visibilityScope
                    ) { onOpen(sub.id) }
                }
            }
        }
            }
        }
        }

        // 搜索模式页：顶部搜索框 + 实时过滤结果
        androidx.compose.animation.AnimatedVisibility(
            visible = searchOpen,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* 吞掉空白区点击 */ }
            ) {
                SubscriptionSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    autoFocus = true,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                )
                if (!searching) {
                    Text(
                        "输入关键词，搜索订阅、分类或备注",
                        style = MaterialTheme.typography.bodyMedium,
                        color = brandSub(),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp)
                    )
                } else if (filtered.isEmpty()) {
                    NoResultState(query.trim()) { onQueryChange("") }
                } else {
                    Text(
                        "找到 ${filtered.size} 个订阅",
                        style = MaterialTheme.typography.labelLarge,
                        color = brandSub(),
                        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp)
                    )
                    LazyColumn(
                        state = rememberLazyListState(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { sub ->
                            SubscriptionCard(
                                sub = sub,
                                today = today,
                                query = query,
                                sharedScope = sharedScope,
                                visibilityScope = visibilityScope
                            ) { onOpen(sub.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoResultState(query: String, onClear: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 56.dp, start = 32.dp, end = 32.dp)
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(Brand.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            SearchIcon(
                modifier = Modifier.size(40.dp),
                color = Brand.accent
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("没有找到「$query」", style = MaterialTheme.typography.titleLarge, color = brandInk())
        Spacer(Modifier.height(6.dp))
        Text(
            "试试换个关键词，或按分类、备注搜索。",
            style = MaterialTheme.typography.bodyMedium,
            color = brandSub(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = Brand.accent,
            modifier = Modifier.clickable { onClear() }
        ) {
            Text(
                "清除搜索",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun OverviewCard(subs: List<Subscription>, today: LocalDate) {
    val active = subs.filter { Calc.status(it, today) == SubStatus.ACTIVE }
    val permanent = subs.filter { Calc.status(it, today) == SubStatus.PERMANENT }
    val monthly = active.sumOf { Calc.currentPeriod(it, today)?.monthlyEquivalent() ?: 0.0 }
    val permanentDaily = permanent.sumOf { Calc.displayDailyCost(it, today) ?: 0.0 }
    val avgDaily = monthly / 30.4375 + permanentDaily
    val onContainer = brandInk()
    val curveColor = Brand.accent

    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation()
    ) {
        Box {
            // 背景微型摊销曲线：每天成本随时间衰减的意象
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val path = androidx.compose.ui.graphics.Path()
                val steps = 60
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = w * t
                    val y = h * (0.92f - 0.62f * (1f - 1f / (1f + t * 4.5f)))
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = curveColor.copy(alpha = 0.30f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
                val fill = androidx.compose.ui.graphics.Path().apply {
                    addPath(path)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        listOf(curveColor.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                // 今天的轨迹点
                val dotT = 0.72f
                val dotX = w * dotT
                val dotY = h * (0.92f - 0.62f * (1f - 1f / (1f + dotT * 4.5f)))
                drawCircle(color = GoldContainer, radius = 9f, center = Offset(dotX, dotY))
                drawCircle(color = Color.White, radius = 4f, center = Offset(dotX, dotY))
            }
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 22.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "平均每天",
                        style = MaterialTheme.typography.labelLarge,
                        color = brandSub()
                    )
                    Text(
                        "SubTrace · 订迹",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = brandSub()
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedMoney(
                        value = avgDaily,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 56.sp
                        ),
                        color = onContainer,
                        daily = true
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "/ 天",
                        style = MaterialTheme.typography.titleMedium,
                        color = brandSub(),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroPill("本月折算 ${fmtMoney(monthly)}", Brand.accent)
                    HeroPill("生效中 ${active.size}", Brand.accent)
                    if (permanent.isNotEmpty()) {
                        HeroPill("∞ 永久 ${permanent.size}", Brand.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPill(text: String, contentColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = contentColor.copy(alpha = 0.10f)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/** 统一 section 标题：小圆底图标 + 粗标题（Clerio 风）。 */
@Composable
fun SectionHeader(glyph: AppGlyph, title: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Brand.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            AppGlyphIcon(glyph, iconSize = 14.dp, color = Brand.accent)
        }
        Spacer(Modifier.width(9.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = brandInk()
        )
    }
}

private fun Modifier.dashedBorder(color: Color, cornerRadiusDp: Float): Modifier =
    drawBehind {
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(cornerRadiusDp * density, cornerRadiusDp * density),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        )
    }

/**
 * 订阅卡片，按类型分型：
 * - 永久/买断：金色渐变描边 + 淡金渐变底 + ∞ 永久徽章
 * - 试用中：tertiary 试用徽章
 * - 断档中：整体灰化去饱和 + 虚线描边
 * - 已到期：更深灰化
 * - 临近到期：警示色描边 + 右上角「剩 X 天」角标
 * - 生效中：白色悬浮卡片 + 图标品牌色轻染色
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SubscriptionCard(
    sub: Subscription,
    today: LocalDate,
    query: String = "",
    sharedScope: SharedTransitionScope? = null,
    visibilityScope: AnimatedVisibilityScope? = null,
    sharedKeyPrefix: String = "list",
    onClick: () -> Unit
) {
    val status = Calc.status(sub, today)
    val current = Calc.currentPeriod(sub, today)
    val onTrial = current?.isTrial == true
    val remaining = current?.remainingDays(today)
    val expiringSoon = status == SubStatus.ACTIVE && !onTrial && remaining != null &&
        remaining <= maxOf(sub.remindDaysBefore.toLong(), 3L)
    val daily = Calc.displayDailyCost(sub, today)
    val permanent = status == SubStatus.PERMANENT
    val grayed = status == SubStatus.GAP || status == SubStatus.EXPIRED

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )

    val cardShape = CardShape
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    // 从图标提取主色（进度波浪用），卡片本体保持纯白——品牌感由 icon 承担
    val brandColor = remember(sub.iconId, sub.name, sub.iconCustomPath) {
        iconDominantColor(context, sub.iconId, sub.name, sub.iconCustomPath)
    }
    // 参考图卡片不带品牌染色：统一纯白/深蓝卡
    val containerColor = if (isSystemInDarkTheme()) Brand.cardDark else Brand.cardLight
    val outlineVariant = brandSub().copy(alpha = 0.45f)
    val errorColor = Color(0xFFD0453B)

    Box(Modifier.fillMaxWidth()) {
        Card(
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = CardDefaults.cardElevation(
                defaultElevation = if (permanent) 6.dp else 4.dp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (sharedScope != null && visibilityScope != null) {
                        with(sharedScope) {
                            Modifier.sharedBounds(
                                rememberSharedContentState(
                                    key = "$sharedKeyPrefix-card-${sub.id}"
                                ),
                                animatedVisibilityScope = visibilityScope,
                                boundsTransform = { _, _ ->
                                    spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                }
                            )
                        }
                    } else Modifier
                )
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .then(
                    when {
                        permanent -> Modifier.border(1.5.dp, GoldBorderBrush, cardShape)
                        expiringSoon -> Modifier.border(
                            1.5.dp, errorColor.copy(alpha = 0.65f), cardShape
                        )
                        status == SubStatus.GAP -> Modifier.dashedBorder(
                            outlineVariant.copy(alpha = 0.9f), 26f
                        )
                        status == SubStatus.UPCOMING -> Modifier.dashedBorder(
                            Color(0xFF2A9D8F).copy(alpha = 0.6f), 26f
                        )
                        else -> Modifier.border(
                            1.dp, outlineVariant.copy(alpha = 0.6f), cardShape
                        )
                    }
                )
                .clickable(interactionSource = interaction, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
        ) {
            Box {
                if (permanent) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        GoldContainer.copy(alpha = 0.38f),
                                        Color.Transparent,
                                        GoldContainer.copy(alpha = 0.18f)
                                    )
                                )
                            )
                    )
                }
                Column(
                    Modifier
                        .padding(16.dp)
                        .alpha(
                            when (status) {
                                SubStatus.GAP -> 0.72f
                                SubStatus.EXPIRED -> 0.55f
                                else -> 1f
                            }
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.then(
                                if (sharedScope != null && visibilityScope != null) {
                                    with(sharedScope) {
                                        Modifier.sharedElement(
                                            rememberSharedContentState(
                                                key = "$sharedKeyPrefix-icon-${sub.id}"
                                            ),
                                            animatedVisibilityScope = visibilityScope,
                                            boundsTransform = { _, _ ->
                                                spring(
                                                    dampingRatio = 0.85f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            }
                                        )
                                    }
                                } else Modifier
                            )
                        ) {
                            Box(
                                if (grayed) Modifier.grayscale() else Modifier
                            ) {
                                SubscriptionIconView(
                                    iconId = sub.iconId,
                                    name = sub.name,
                                    customPath = sub.iconCustomPath,
                                    size = 56.dp
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    highlightedText(sub.name, query),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(8.dp))
                                if (onTrial) TrialChip() else StatusChip(status)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                highlightedText(subLine(sub, today, status), query),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (expiringSoon) {
                                    errorColor
                                } else {
                                    brandSub()
                                }
                            )
                            if (query.isNotBlank() && sub.note.isNotBlank() &&
                                sub.note.contains(query.trim(), ignoreCase = true)
                            ) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    highlightedText(sub.note, query),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (daily != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                AnimatedMoney(
                                    value = daily,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (permanent) {
                                        GoldOnContainer
                                    } else {
                                        Brand.accent
                                    },
                                    daily = true
                                )
                                Text(
                                    if (permanent) "摊到每天" else "每天",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = brandSub()
                                )
                            }
                        }
                    }
                    if (status == SubStatus.ACTIVE && current != null &&
                        current.totalDays != null
                    ) {
                        val total = current.totalDays!!.toFloat()
                        val elapsed = current.elapsedDays(today).toFloat()
                        val progress by animateFloatAsState(
                            targetValue = (elapsed / total).coerceIn(0f, 1f),
                            animationSpec = spring(stiffness = Spring.StiffnessLow),
                            label = "periodProgress"
                        )
                        Spacer(Modifier.height(12.dp))
                        WavyProgress(
                            progress = progress,
                            color = if (expiringSoon) {
                                errorColor
                            } else {
                                brandColor ?: Brand.accent
                            },
                            trackColor = brandSub().copy(alpha = 0.30f)
                        )
                    }
                }
            }
        }
        // 临近到期角标
        if (expiringSoon && remaining != null) {
            Surface(
                color = errorColor,
                shape = RoundedCornerShape(50),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer { translationY = (-8).dp.toPx(); translationX = (-12).dp.toPx() }
            ) {
                Text(
                    if (remaining == 0L) "今天到期" else "剩 $remaining 天",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

private fun subLine(sub: Subscription, today: LocalDate, status: SubStatus): String {
    val current = Calc.currentPeriod(sub, today)
    val remaining = current?.remainingDays(today)
    return buildString {
        append(sub.category)
        when (status) {
            SubStatus.ACTIVE -> {
                val expiry = current?.expiry
                if (expiry != null) {
                    if (current?.isTrial == true) {
                        append(" · 试用")
                        append(
                            when {
                                remaining == 0L -> " · 今天结束"
                                remaining != null -> " · 还剩 $remaining 天"
                                else -> ""
                            }
                        )
                    } else {
                        append(" · ${fmtDateShort(expiry)}到期")
                        append(
                            when {
                                remaining == 0L -> " · 今天到期"
                                remaining != null -> " · 还剩 $remaining 天"
                                else -> ""
                            }
                        )
                    }
                    if (current?.amount == null) append(" · 金额未知")
                    if (current?.autoRenew == true) append(" · 自动续费")
                }
            }

            SubStatus.PERMANENT -> {
                val used = current?.elapsedDays(today) ?: 0
                append(" · 已使用 $used 天")
                if (current?.amount == null) append(" · 金额未知")
                if (current?.autoRenew == true) append(" · 自动续费")
            }

            SubStatus.GAP -> {
                val next = Calc.nextPeriod(sub, today)
                if (next != null) append(" · ${fmtDateShort(next.start)}重新开始")
            }

            SubStatus.UPCOMING -> {
                val next = Calc.nextPeriod(sub, today)
                if (next != null) append(" · ${fmtDateShort(next.start)}开始")
            }

            SubStatus.EXPIRED -> {
                val lastExpiry = sub.sortedPeriods.lastOrNull()?.expiry
                if (lastExpiry != null) append(" · ${fmtDateShort(lastExpiry)}已到期")
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Brand.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "订",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = Brand.accent
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("还没有订阅", style = MaterialTheme.typography.titleLarge, color = brandInk())
            Spacer(Modifier.height(6.dp))
            Text(
                "添加你的第一个订阅，看清它每天到底花多少钱，\n到期前我会提醒你。",
                style = MaterialTheme.typography.bodyMedium,
                color = brandSub(),
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class StatsData(
    val activeCount: Int,
    val permanentCount: Int,
    val monthly: Double,
    val totalSpent: Double,
    val calendarDays: Int,
    val expiring30: List<Pair<Subscription, Long>>
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun StatsScreen(
    subs: List<Subscription>,
    today: LocalDate,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    onOpen: (String) -> Unit
) {
    // 统计计算缓存：Pager 三页常驻时避免父级重组（如搜索输入）反复重算。
    val stats = remember(subs, today) {
        val active = subs.filter { Calc.status(it, today) == SubStatus.ACTIVE }
        val permanent = subs.filter { Calc.status(it, today) == SubStatus.PERMANENT }
        val monthly = active.sumOf {
            Calc.currentPeriod(it, today)?.monthlyEquivalent() ?: 0.0
        }
        val totalSpent = subs.sumOf { Calc.totalSpent(it) }
        val expiring30 = subs.mapNotNull { sub ->
            val current = Calc.currentPeriod(sub, today) ?: return@mapNotNull null
            val remaining = current.remainingDays(today) ?: return@mapNotNull null
            if (remaining in 0..30) sub to remaining else null
        }.sortedBy { it.second }
        // 历史日均：总花费 ÷ 全库最早订阅至今的自然天数
        val firstEver = subs.map { it.sortedPeriods.firstOrNull()?.start }
            .filterNotNull().minOrNull()
        val calendarDays = firstEver?.let {
            java.time.temporal.ChronoUnit.DAYS.between(it, today).toInt() + 1
        } ?: 0
        StatsData(
            activeCount = active.size,
            permanentCount = permanent.size,
            monthly = monthly,
            totalSpent = totalSpent,
            calendarDays = calendarDays,
            expiring30 = expiring30
        )
    }
    val active = stats.activeCount
    val permanent = stats.permanentCount
    val monthly = stats.monthly
    val totalSpent = stats.totalSpent
    val expiring30 = stats.expiring30
    val buckets = remember(subs, today) { Monthly.spending(subs, today) }
    val topCategories = remember(subs) { Monthly.topCategories(subs) }

    var showPoster by remember { mutableStateOf(false) }
    if (showPoster) {
        PosterDialog(subs, today) { showPoster = false }
    }

    // 分类占比（近 12 个月扣费）
    val categoryShares = remember(subs, today) {
        val thisMonth = YearMonth.from(today)
        val catTotals = subs.flatMap { s ->
            s.periods.mapNotNull { p ->
                val amt = p.amount ?: return@mapNotNull null
                val ym = YearMonth.from(p.start)
                if (ym >= thisMonth.minusMonths(11) && ym <= thisMonth) s.category to amt else null
            }
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        val total = catTotals.values.sum()
        catTotals.entries.sortedByDescending { it.value }
            .map { CategoryShare(it.key, it.value, if (total > 0) (it.value / total).toFloat() else 0f) }
    }
    val categoryTotal = categoryShares.sumOf { it.amount }

    // 订阅排行（月折算，年付摊到月后可比）
    val rankRows = remember(subs, today) {
        subs.map { SubRankRow(it, it.periods.sumOf { p -> p.monthlyEquivalent() }) }
            .filter { it.monthly > 0.0 }
            .sortedByDescending { it.monthly }
    }

    // 未来 12 个月续费分布（当月起，按周期开始月聚合）
    val futureBuckets = remember(subs, today) {
        Monthly.spendingWindow(subs, YearMonth.from(today), 12)
    }
    val monthOverMonth = MonthOverMonthChip(buckets.last().total, buckets[buckets.size - 2].total)

    LazyColumn(
        state = rememberLazyListState(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "stats-chart") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(AppGlyph.CHART, "月度支出")
                        monthOverMonth
                    }
                    Spacer(Modifier.height(10.dp))
                    MonthlyBarChart(buckets = buckets, topCategories = topCategories)
                }
            }
        }
        item(key = "stats-donut") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                Column(Modifier.padding(18.dp)) {
                    SectionHeader(AppGlyph.CHART, "分类占比 · 近 12 个月")
                    Spacer(Modifier.height(14.dp))
                    CategoryDonutChart(categoryShares, categoryTotal)
                }
            }
        }
        if (rankRows.isNotEmpty()) {
            item(key = "stats-rank") {
                Card(
                    shape = CardShape,
                    colors = softCardColors(),
                    elevation = softCardElevation()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        SectionHeader(AppGlyph.CHART, "订阅排行 · 月折算")
                        Spacer(Modifier.height(14.dp))
                        SubscriptionRankList(rankRows)
                    }
                }
            }
        }
        item(key = "stats-numbers-1") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("生效中", "$active 个", Modifier.weight(1f))
                StatCard("永久", "$permanent 个", Modifier.weight(1f))
            }
        }
        item(key = "stats-numbers-2") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MoneyStatCard("折算月支出", monthly, Modifier.weight(1f))
                MoneyStatCard("折算年支出", monthly * 12, Modifier.weight(1f))
            }
        }
        item(key = "stats-numbers-3") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    "历史总花费",
                    fmtMoney(totalSpent),
                    Modifier.weight(1f)
                )
                StatCard(
                    "历史日均",
                    if (stats.calendarDays > 0 && totalSpent > 0) {
                        fmtDaily(totalSpent / stats.calendarDays)
                    } else {
                        "—"
                    },
                    Modifier.weight(1f)
                )
            }
        }
        item(key = "stats-future") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                Column(Modifier.padding(18.dp)) {
                    SectionHeader(AppGlyph.CALENDAR, "未来 12 个月续费分布")
                    Spacer(Modifier.height(14.dp))
                    FutureBarChart(futureBuckets)
                }
            }
        }
        item(key = "poster") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(CardShape)
                    .background(Brand.dockDark)
                    .clickable { showPoster = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "生成订阅海报",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        item(key = "stats-expiring-title") {
            SectionHeader(
                AppGlyph.CALENDAR,
                "未来 30 天到期",
                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
            )
        }
        if (expiring30.isEmpty()) {
            item(key = "stats-expiring-empty") {
                Text(
                    "未来 30 天没有要到期的订阅",
                    color = brandSub(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(expiring30, key = { it.first.id }) { (sub, _) ->
                Box(
                    Modifier.animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        fadeOutSpec = spring(stiffness = Spring.StiffnessMedium)
                    )
                ) {
                    SubscriptionCard(
                        sub = sub,
                        today = today,
                        sharedScope = sharedScope,
                        visibilityScope = visibilityScope,
                        sharedKeyPrefix = "stats"
                    ) { onOpen(sub.id) }
                }
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = brandSub()
            )
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = brandInk()
            )
        }
    }
}

@Composable
fun MoneyStatCard(title: String, value: Double, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = brandSub()
            )
            Spacer(Modifier.height(6.dp))
            AnimatedMoney(
                value,
                MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = brandInk()
            )
        }
    }
}

/** 去饱和灰化（断档/已到期卡片图标）。 */
private fun Modifier.grayscale(): Modifier = drawWithContent {
    val paint = android.graphics.Paint().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(
            android.graphics.ColorMatrix().apply { setSaturation(0.12f) }
        )
    }
    with(drawContext.canvas.nativeCanvas) {
        val checkpoint = saveLayer(null, paint)
        drawContent()
        restoreToCount(checkpoint)
    }
}

/** Material 3 Expressive 波浪进度：已用部分为波浪线，剩余为直线轨道。 */
@Composable
private fun WavyProgress(progress: Float, color: Color, trackColor: Color) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val w = size.width
        val midY = size.height / 2
        val amp = size.height * 0.32f
        val wavelength = 26.dp.toPx()
        val filledW = w * progress.coerceIn(0f, 1f)
        // 轨道
        drawLine(
            color = trackColor,
            start = Offset(filledW, midY),
            end = Offset(w, midY),
            strokeWidth = 3.5f,
            cap = StrokeCap.Round
        )
        // 波浪已用段
        if (filledW > 2f) {
            val path = androidx.compose.ui.graphics.Path()
            val steps = (filledW / 4f).toInt().coerceAtLeast(2)
            for (i in 0..steps) {
                val x = filledW * i / steps
                val y = midY + amp * sin(2 * PI * x / wavelength).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
        // 当前点
        drawCircle(color = color, radius = 5f, center = Offset(filledW, midY))
    }
}
