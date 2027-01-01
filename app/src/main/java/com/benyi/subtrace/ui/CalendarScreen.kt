package com.benyi.subtrace.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.domain.CalendarData
import com.benyi.subtrace.domain.Monthly
import com.benyi.subtrace.icons.SubscriptionIconView
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 订阅日历页：到期/扣费双标注月历 + 选中日明细 + 下一期到期。 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CalendarScreen(
    subs: List<Subscription>,
    today: LocalDate,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    onOpen: (String) -> Unit
) {
    if (subs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                    "添加订阅后，这里会标出每一次到期和扣费。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = brandSub()
                )
            }
        }
        return
    }

    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }
    val entriesByDate = remember(subs, month) {
        CalendarData.expiriesInMonth(subs, month)
    }
    val startsByDate = remember(subs, month) {
        CalendarData.startsInMonth(subs, month)
    }
    val monthTotal = remember(entriesByDate) { CalendarData.monthExpiryTotal(entriesByDate) }
    val monthCount = entriesByDate.values.sumOf { it.size }
    // 本月扣费（周期开始日落在当月的金额）与活跃订阅数
    val monthSpend = remember(subs, month) {
        Monthly.spendingWindow(subs, month, 1).first().total
    }
    val activeCount = remember(subs) {
        subs.count { s -> s.periods.any { it.covers(today) } }
    }
    // 全局下一期到期（跨月也有看点）
    val next = remember(subs, today) { CalendarData.nextExpiry(subs, today) }
    // 选中日无到期时展示当日仍有效的订阅
    val activeEntries = remember(subs, selected) {
        CalendarData.activeOn(subs, selected).sortedBy { it.sub.name }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "cal-hero") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonthNavButton(AppGlyph.CHEVRON_LEFT) { month = month.minusMonths(1) }
                        Text(
                            "${month.year}年${month.monthValue}月",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = brandInk()
                        )
                        MonthNavButton(AppGlyph.CHEVRON_RIGHT) { month = month.plusMonths(1) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (monthCount > 0) "本月到期 $monthCount 个 · 合计 ${fmtMoney(monthTotal)}"
                            else "本月没有订阅到期",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (monthCount > 0) Brand.accent else brandSub()
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (monthSpend > 0.0) "本月扣费 ${fmtMoney(monthSpend)} · 当前活跃 $activeCount 个"
                        else "当前活跃 $activeCount 个订阅",
                        style = MaterialTheme.typography.labelLarge,
                        color = brandSub()
                    )
                }
            }
        }
        item(key = "cal-grid") {
            Card(
                shape = CardShape,
                colors = softCardColors(),
                elevation = softCardElevation()
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 16.dp)) {
                    CalendarGrid(
                        month = month,
                        today = today,
                        selected = selected,
                        entriesByDate = entriesByDate,
                        startsByDate = startsByDate,
                        onPick = { selected = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(Brand.accentSoft, "到期日")
                        Spacer(Modifier.width(14.dp))
                        LegendDot(brandSub().copy(alpha = 0.4f), "扣费日")
                    }
                }
            }
        }
        item(key = "cal-day-title") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val rel = when {
                    selected == today -> "今天"
                    selected.isAfter(today) ->
                        "还有 ${ChronoUnit.DAYS.between(today, selected)} 天"
                    else ->
                        "已过 ${ChronoUnit.DAYS.between(selected, today)} 天"
                }
                Text(
                    if (entriesByDate[selected].orEmpty().isNotEmpty()) {
                        "${selected.monthValue}月${selected.dayOfMonth}日到期"
                    } else {
                        "${selected.monthValue}月${selected.dayOfMonth}日"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = brandInk()
                )
                Text(
                    rel,
                    style = MaterialTheme.typography.labelMedium,
                    color = brandSub()
                )
            }
        }
        val dayEntries = CalendarData.sortedEntries(entriesByDate[selected].orEmpty(), today)
        if (dayEntries.isNotEmpty()) {
            // 当日到期明细
            items(dayEntries, key = { "exp-" + it.sub.id + "-" + it.period.id }) { entry ->
                CalendarEntryRow(
                    entry = entry,
                    today = today,
                    sharedScope = sharedScope,
                    visibilityScope = visibilityScope,
                    onClick = { onOpen(entry.sub.id) }
                )
            }
        } else {
            // 当日没有到期：展示当日仍有效的订阅，让任何一天都有信息可看
            val actives = activeEntries
            if (actives.isNotEmpty()) {
                item(key = "cal-day-active-title") {
                    Text(
                        "当日有效的订阅",
                        style = MaterialTheme.typography.labelLarge,
                        color = brandSub(),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(actives, key = { "act-" + it.sub.id + "-" + it.period.id }) { entry ->
                    CalendarActiveRow(entry = entry, today = today) { onOpen(entry.sub.id) }
                }
            } else {
                item(key = "cal-day-empty") {
                    Text(
                        "这一天没有任何订阅在有效期内",
                        style = MaterialTheme.typography.bodyMedium,
                        color = brandSub(),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            }
        }
        // 下一期到期卡：跨月也有看点；选中日列表已展示同一订阅时不重复显示
        if (next != null) {
            val alreadyInList = dayEntries.any {
                it.sub.id == next.sub.id && it.period.id == next.period.id
            }
            if (!alreadyInList) {
                item(key = "cal-next") {
                    NextExpiryCard(entry = next, today = today) { onOpen(next.sub.id) }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = brandSub()
        )
    }
}

@Composable
private fun MonthNavButton(glyph: AppGlyph, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Brand.accentSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AppGlyphIcon(glyph, iconSize = 16.dp, color = Brand.accent)
    }
}

/** 周一开头的月历网格：到期=分类色实心点；扣费日=日期带描边圆环。 */
@Composable
private fun CalendarGrid(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    entriesByDate: Map<LocalDate, List<CalendarData.Entry>>,
    startsByDate: Map<LocalDate, Int>,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
    val (leadingBlank, rows) = CalendarData.gridLayout(month)
    val daysInMonth = month.lengthOfMonth()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            weekdays.forEach { w ->
                Text(
                    w,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val index = row * 7 + col
                    val day = index - leadingBlank + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..daysInMonth) {
                            val date = month.atDay(day)
                            CalendarCell(
                                date = date,
                                isToday = date == today,
                                isSelected = date == selected,
                                hasCharge = startsByDate.containsKey(date),
                                dots = entriesByDate[date].orEmpty()
                                    .take(3)
                                    .map { categoryColorOf(it.sub.category) },
                                onClick = { onPick(date) }
                            )
                        } else {
                            Spacer(Modifier.height(52.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    hasCharge: Boolean,
    dots: List<Color>,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isSelected -> Brand.accent
                        isToday -> Brand.accentSoft
                        else -> Color.Transparent
                    }
                )
                .then(
                    if (hasCharge && !isSelected) {
                        Modifier.border(1.5.dp, brandSub().copy(alpha = 0.7f), CircleShape)
                    } else Modifier
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${date.dayOfMonth}",
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> Color.White
                    isToday -> Brand.accent
                    else -> brandInk()
                }
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(maxOf(dots.size, 1)) { i ->
                Box(
                    Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(dots.getOrNull(i) ?: Color.Transparent)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** 当天到期明细行。 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CalendarEntryRow(
    entry: CalendarData.Entry,
    today: LocalDate,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit
) {
    val sub = entry.sub
    val period = entry.period
    val remaining = period.remainingDays(today)
    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation(),
        modifier = with(sharedScope) {
            Modifier
                .fillMaxWidth()
                .sharedBounds(
                    rememberSharedContentState(key = "calendar-card-${sub.id}"),
                    animatedVisibilityScope = visibilityScope,
                    boundsTransform = { _, _ ->
                        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    }
                )
                .clickable(onClick = onClick)
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                with(sharedScope) {
                    Modifier.sharedElement(
                        rememberSharedContentState(key = "calendar-icon-${sub.id}"),
                        animatedVisibilityScope = visibilityScope,
                        boundsTransform = { _, _ ->
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        }
                    )
                }
            ) {
                SubscriptionIconView(
                    iconId = sub.iconId,
                    name = sub.name,
                    customPath = sub.iconCustomPath,
                    size = 44.dp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    sub.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = brandInk()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append(sub.category)
                        append(" · ")
                        append(
                            when {
                                remaining == 0L -> "今天到期"
                                remaining != null && remaining > 0 -> "剩 $remaining 天"
                                else -> "已到期 ${remaining?.let { -it } ?: 0} 天"
                            }
                        )
                        if (period.isTrial) append(" · 试用")
                        if (period.autoRenew) append(" · 自动续费")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = brandSub()
                )
            }
            Text(
                period.amount?.let { fmtMoney(it) } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (period.amount == null) brandSub() else brandInk()
            )
        }
    }
}

/** 当日有效（未到期）行：随便点一天都有信息可看。 */
@Composable
private fun CalendarActiveRow(entry: CalendarData.Entry, today: LocalDate, onClick: () -> Unit) {
    val sub = entry.sub
    val period = entry.period
    val remaining = period.remainingDays(today)
    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            SubscriptionIconView(
                iconId = sub.iconId,
                name = sub.name,
                customPath = sub.iconCustomPath,
                size = 44.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    sub.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = brandInk()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append(sub.category)
                        append(" · 订阅中")
                        if (remaining != null && remaining >= 0) {
                            append(" · 剩 $remaining 天")
                        }
                        append(" · ${fmtDateShort(period.start)}起")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = brandSub()
                )
            }
            Text(
                "有效",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Brand.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brand.accentSoft)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/** 下一期到期卡：全局最近一次到期 + 倒计时大数字。 */
@Composable
private fun NextExpiryCard(entry: CalendarData.Entry, today: LocalDate, onClick: () -> Unit) {
    val sub = entry.sub
    val period = entry.period
    val remaining = period.remainingDays(today) ?: 0
    Card(
        shape = CardShape,
        colors = softCardColors(),
        elevation = softCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            SubscriptionIconView(
                iconId = sub.iconId,
                name = sub.name,
                customPath = sub.iconCustomPath,
                size = 48.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "下一期到期",
                    style = MaterialTheme.typography.labelMedium,
                    color = brandSub()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    sub.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = brandInk()
                )
                Text(
                    buildString {
                        append(fmtDateShort(entry.period.expiry ?: today))
                        append(" · ")
                        append(
                            when {
                                remaining == 0L -> "今天到期"
                                else -> "还剩 $remaining 天"
                            }
                        )
                        period.amount?.let { append(" · ${fmtMoney(it)}") }
                        if (period.autoRenew) append(" · 自动续费")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = brandSub()
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$remaining",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = Brand.accent
                )
                Text(
                    " 天",
                    style = MaterialTheme.typography.labelLarge,
                    color = brandSub(),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        }
    }
}
