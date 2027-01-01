package com.benyi.subtrace.domain

import com.benyi.subtrace.data.PeriodType
import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthlyTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)

    private fun sub(
        name: String, category: String,
        amount: Double, start: LocalDate, isTrial: Boolean = false
    ) = Subscription(
        name = name, category = category,
        periods = listOf(SubPeriod(type = PeriodType.MONTHLY, amount = amount, start = start, isTrial = isTrial))
    )

    @Test
    fun windowIsTwelveMonthsEndingCurrent() {
        val buckets = Monthly.spending(emptyList(), today)
        assertEquals(12, buckets.size)
        assertEquals(YearMonth.of(2026, 1), YearMonth.of(buckets.first().year, buckets.first().month))
        assertEquals(12, buckets.last().month)
    }

    @Test
    fun amountsLandOnStartMonth() {
        val subs = listOf(
            sub("A", "娱乐", 100.0, LocalDate.of(2026, 11, 5)),
            sub("B", "工具", 50.0, LocalDate.of(2026, 11, 20)),
            sub("C", "娱乐", 30.0, LocalDate.of(2026, 12, 1))
        )
        val buckets = Monthly.spending(subs, today)
        val nov = buckets.first { it.month == 11 }
        assertEquals(150.0, nov.total, 1e-9)
        assertEquals(100.0, nov.byCategory["娱乐"]!!, 1e-9)
        assertEquals(50.0, nov.byCategory["工具"]!!, 1e-9)
        val dec = buckets.first { it.month == 12 }
        assertEquals(30.0, dec.total, 1e-9)
        assertTrue(dec.byCategory["娱乐"]!! > 0)
    }

    @Test
    fun outOfWindowPeriodIsIgnoredInHistoryChart() {
        // 未来才开始的续订周期不进历史 12 个月窗口
        val subs = listOf(sub("A", "娱乐", 68.0, LocalDate.of(2027, 2, 1)))
        val buckets = Monthly.spending(subs, today)
        assertTrue(buckets.all { it.total == 0.0 })
        val subsInWindow = listOf(sub("A", "娱乐", 68.0, LocalDate.of(2026, 1, 15)))
        val jan = Monthly.spending(subsInWindow, today).first()
        assertEquals(68.0, jan.total, 1e-9)
    }

    @Test
    fun topCategoriesSortedByAmount() {
        val subs = listOf(
            sub("A", "娱乐", 100.0, today),
            sub("B", "工具", 300.0, today),
            sub("C", "娱乐", 50.0, today),
            sub("D", "AI", 20.0, today)
        )
        assertEquals(listOf("工具", "娱乐", "AI"), Monthly.topCategories(subs, top = 3))
    }
}

class CalendarDataTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)
    private val month = YearMonth.of(2026, 12)

    @Test
    fun expiryLandsOnRightDay() {
        val subs = listOf(
            Subscription(
                name = "A", category = "娱乐",
                periods = listOf(
                    SubPeriod(type = PeriodType.MONTHLY, amount = 68.0, start = LocalDate.of(2026, 11, 28))
                )
            )
        )
        val map = CalendarData.expiriesInMonth(subs, month)
        assertEquals(listOf(LocalDate.of(2026, 12, 28)), map.keys.toList())
        assertEquals(68.0, CalendarData.monthExpiryTotal(map), 1e-9)
    }

    @Test
    fun sameSubSameDayDeduplicated() {
        val subs = listOf(
            Subscription(
                name = "A", category = "娱乐",
                periods = listOf(
                    SubPeriod(type = PeriodType.MONTHLY, amount = 10.0, start = LocalDate.of(2026, 11, 1)),
                    SubPeriod(type = PeriodType.MONTHLY, amount = 20.0, start = LocalDate.of(2026, 11, 2))
                )
            )
        )
        // 两个周期 12-1 与 12-2 各自到期，不同日期不去重；同一天同订阅才去重
        val map = CalendarData.expiriesInMonth(subs, month)
        assertEquals(2, map.size)
    }

    @Test
    fun sameSubSameDayKeepsLatestPeriod() {
        val sameDay = LocalDate.of(2026, 12, 31)
        val subs = listOf(
            Subscription(
                name = "A", category = "娱乐",
                periods = listOf(
                    SubPeriod(type = PeriodType.CUSTOM, amount = 10.0, start = LocalDate.of(2026, 12, 1), customDays = 30),
                    SubPeriod(type = PeriodType.CUSTOM, amount = 99.0, start = LocalDate.of(2026, 12, 2), customDays = 29)
                )
            )
        )
        val map = CalendarData.expiriesInMonth(subs, month)
        val entries = map[sameDay]!!
        assertEquals(1, entries.size)
        assertEquals(99.0, entries[0].period.amount!!, 1e-9)
    }

    @Test
    fun gridLayoutNeverProducesOutOfRangeDays() {
        // 回归：2026-12 前导留白 1 格 + 31 天 = 32 格，行数取整到 35 格，
        // 尾部空格不再被算成 32~35 号（v2.3 首版曾因此 atDay(32) 崩溃）
        val (blank, rows) = CalendarData.gridLayout(YearMonth.of(2026, 12))
        assertEquals(1, blank)
        assertEquals(5, rows)
        // 不变量：网格总格数容得下当月全部日期
        for (m in 1..12) {
            val (b, r) = CalendarData.gridLayout(YearMonth.of(2026, m))
            assertTrue(r * 7 >= b + YearMonth.of(2026, m).lengthOfMonth())
        }
    }

    @Test
    fun sortedEntriesTodayFirstExpiredLast() {
        fun subWithExpiry(name: String, expiry: LocalDate) = Subscription(
            name = name, category = "娱乐",
            periods = listOf(SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = expiry.minusDays(10), customDays = 10))
        )
        val entries = listOf(
            CalendarData.Entry(subWithExpiry("future", LocalDate.of(2027, 1, 5)), SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = LocalDate.of(2026, 12, 26), customDays = 10)),
            CalendarData.Entry(subWithExpiry("today", today), SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = today.minusDays(1), customDays = 1)),
            CalendarData.Entry(subWithExpiry("old-expired", LocalDate.of(2026, 12, 1)), SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = LocalDate.of(2026, 11, 20), customDays = 10)),
            CalendarData.Entry(subWithExpiry("recent-expired", LocalDate.of(2026, 12, 20)), SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = LocalDate.of(2026, 12, 10), customDays = 10))
        )
        val sorted = CalendarData.sortedEntries(entries, today)
        assertEquals(listOf("today", "future", "recent-expired", "old-expired"), sorted.map { it.sub.name })
    }
}

class UnknownAmountTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)

    private fun sub(periods: List<SubPeriod>) = Subscription(name = "A", category = "娱乐", periods = periods)

    @Test
    fun unknownAmountIsExcludedFromMoneyStats() {
        val s = sub(
            listOf(
                SubPeriod(type = PeriodType.MONTHLY, amount = 68.0, start = LocalDate.of(2026, 6, 1)),
                SubPeriod(type = PeriodType.YEARLY, amount = null, start = LocalDate.of(2026, 12, 5))
            )
        )
        assertEquals(68.0, Calc.totalSpent(s), 1e-9)
        assertEquals(1, Calc.unknownAmountPeriods(s))
        // 折算月支出只含已知周期（68 月付），未知的年付不计
        val statsMonthly = s.periods.sumOf { it.monthlyEquivalent() }
        assertEquals(68.0, statsMonthly, 1e-9)
    }

    @Test
    fun dailyCostHiddenWhenCurrentPeriodUnknown() {
        val s = sub(
            listOf(
                SubPeriod(type = PeriodType.MONTHLY, amount = null, start = today.minusDays(10))
            )
        )
        assertNull(Calc.displayDailyCost(s, today))
        assertNull(s.periods[0].dailyCost)
    }

    @Test
    fun amortizationHiddenWhenOnlyUnknownAmounts() {
        val s = sub(
            listOf(
                SubPeriod(type = PeriodType.LIFETIME, amount = null, start = today.minusDays(100))
            )
        )
        assertNull(Calc.amortization(s, today))
    }

    @Test
    fun monthlyChartSkipsUnknownAmount() {
        val s = sub(
            listOf(
                SubPeriod(type = PeriodType.YEARLY, amount = null, start = LocalDate.of(2026, 12, 5)),
                SubPeriod(type = PeriodType.MONTHLY, amount = 68.0, start = LocalDate.of(2026, 12, 15))
            )
        )
        val dec = Monthly.spending(listOf(s), today).last()
        assertEquals(68.0, dec.total, 1e-9)
    }

    @Test
    fun calendarTotalTreatsUnknownAsZero() {
        val s = sub(
            listOf(
                SubPeriod(
                    type = PeriodType.CUSTOM, amount = null,
                    start = LocalDate.of(2026, 11, 5), customDays = 30
                )
            )
        )
        val map = CalendarData.expiriesInMonth(listOf(s), YearMonth.of(2026, 12))
        assertEquals(0.0, CalendarData.monthExpiryTotal(map), 1e-9)
        assertEquals(1, map.size) // 到期日照常出现在日历上
    }

    @Test
    fun csvLeavesAmountBlankForUnknown() {
        val s = sub(
            listOf(
                SubPeriod(type = PeriodType.YEARLY, amount = null, start = LocalDate.of(2026, 12, 5))
            )
        )
        val line = Export.csv(listOf(s), today).split("\r\n")[1]
        assertTrue(line.contains(",,"))
    }
}

class AutoRenewAndV25Test {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)

    @Test
    fun autoRenewAddsDayBeforeReminder() {
        val p = SubPeriod(
            type = PeriodType.MONTHLY, amount = 68.0,
            start = LocalDate.now(), autoRenew = true
        )
        // 普通档位 [0, 3]；autoRenew 并集加 1 → [0, 1, 3]
        assertEquals(listOf(0, 1, 3), com.benyi.subtrace.notify.Reminders.triggerDaysBefore(p, 3))
    }

    @Test
    fun autoRenewNoDuplicateWhenAlreadyIncludesOne() {
        val p = SubPeriod(
            type = PeriodType.MONTHLY, amount = 68.0,
            start = LocalDate.now(), autoRenew = true
        )
        // remindDaysBefore=1 时 1 已存在，去重不重复
        assertEquals(listOf(0, 1), com.benyi.subtrace.notify.Reminders.triggerDaysBefore(p, 1))
    }

    @Test
    fun activeOnReturnsCurrentPeriodsOnly() {
        val past = SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = today.minusDays(30), customDays = 10)
        val current = SubPeriod(type = PeriodType.CUSTOM, amount = 2.0, start = today.minusDays(5), customDays = 30)
        val s = Subscription(name = "A", category = "娱乐", periods = listOf(past, current))
        val actives = CalendarData.activeOn(listOf(s), today)
        assertEquals(1, actives.size)
        assertEquals(2.0, actives[0].period.amount!!, 1e-9)
        // 过去的某一天：past 覆盖（expiry 排他，today-25 在 [today-30, today-20) 内）
        val pastDay = today.minusDays(25)
        assertEquals(1.0, CalendarData.activeOn(listOf(s), pastDay)[0].period.amount!!, 1e-9)
    }

    @Test
    fun nextExpiryPicksEarliestFuture() {
        val s1 = Subscription(
            name = "A", category = "娱乐",
            periods = listOf(SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = today, customDays = 10))
        )
        val s2 = Subscription(
            name = "B", category = "工具",
            periods = listOf(SubPeriod(type = PeriodType.CUSTOM, amount = 2.0, start = today.plusDays(2), customDays = 10))
        )
        val next = CalendarData.nextExpiry(listOf(s1, s2), today)
        // s1 expiry = today+10，s2 = today+12 → 取 s1
        assertEquals("A", next?.sub?.name)
        // 已过期的不算
        val expired = SubPeriod(type = PeriodType.CUSTOM, amount = 1.0, start = today.minusDays(20), customDays = 10)
        val s3 = Subscription(name = "C", category = "娱乐", periods = listOf(expired))
        assertNull(CalendarData.nextExpiry(listOf(s3), today))
    }

    @Test
    fun startsInMonthCountsChargeDays() {
        val s = Subscription(
            name = "A", category = "娱乐",
            periods = listOf(
                SubPeriod(type = PeriodType.MONTHLY, amount = 10.0, start = LocalDate.of(2026, 12, 5)),
                SubPeriod(type = PeriodType.MONTHLY, amount = 20.0, start = LocalDate.of(2026, 12, 20))
            )
        )
        val map = CalendarData.startsInMonth(listOf(s), YearMonth.of(2026, 12))
        assertEquals(2, map.size)
        assertEquals(1, map[LocalDate.of(2026, 12, 5)])
    }
}

class PosterDataTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)
    private val from: LocalDate = LocalDate.of(2026, 1, 1)
    private val to: LocalDate = LocalDate.of(2026, 12, 31)

    @Test
    fun rangeRowsOnlyIncludesChargeInRange() {
        val inRange = Subscription(
            name = "A", category = "娱乐",
            periods = listOf(SubPeriod(type = PeriodType.MONTHLY, amount = 68.0, start = LocalDate.of(2026, 6, 1)))
        )
        val outOfRange = Subscription(
            name = "B", category = "工具",
            periods = listOf(SubPeriod(type = PeriodType.MONTHLY, amount = 50.0, start = LocalDate.of(2027, 2, 1)))
        )
        val rows = PosterData.rangeRows(listOf(inRange, outOfRange), from, to, today)
        assertEquals(1, rows.size)
        assertEquals("A", rows[0].sub.name)
        assertEquals(68.0, rows[0].spent, 1e-9)
    }

    @Test
    fun unknownAmountExcludedFromSpentButRowRemains() {
        val s = Subscription(
            name = "A", category = "娱乐",
            periods = listOf(
                SubPeriod(type = PeriodType.YEARLY, amount = null, start = LocalDate.of(2026, 3, 1))
            )
        )
        val rows = PosterData.rangeRows(listOf(s), from, to, today)
        assertEquals(1, rows.size)
        assertEquals(0.0, rows[0].spent, 1e-9)
        assertEquals(1, PosterData.totals(rows, from, to).unknownAmountPeriods)
        assertNull(PosterData.totals(rows, from, to).daily)
    }

    @Test
    fun rowsSortedBySpentDescAndTotals() {
        val a = Subscription(
            name = "A", category = "娱乐",
            periods = listOf(SubPeriod(type = PeriodType.MONTHLY, amount = 30.0, start = from))
        )
        val b = Subscription(
            name = "B", category = "工具",
            periods = listOf(SubPeriod(type = PeriodType.YEARLY, amount = 252.0, start = from.plusDays(10)))
        )
        val rows = PosterData.rangeRows(listOf(a, b), from, to, today)
        assertEquals(listOf("B", "A"), rows.map { it.sub.name })
        val totals = PosterData.totals(rows, from, to)
        assertEquals(2, totals.count)
        assertEquals(282.0, totals.total, 1e-9)
        // 365 天：282/365 ≈ 0.77
        assertEquals(282.0 / 365, totals.daily!!, 1e-9)
    }
}

class ExportTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)

    @Test
    fun csvEscapesCommaAndQuote() {
        val sub = Subscription(
            name = "名称, 含逗号", category = "工具", note = "备注\"引号",
            periods = listOf(SubPeriod(type = PeriodType.MONTHLY, amount = 68.5, start = LocalDate.of(2026, 12, 1)))
        )
        val csv = Export.csv(listOf(sub), today)
        val firstDataRow = csv.split("\r\n")[1]
        assertTrue(firstDataRow.contains("\"名称, 含逗号\""))
        // 引号按 CSV 规范翻倍转义
        assertTrue(firstDataRow.contains("\"备注\"\"引号\""))
        assertTrue(firstDataRow.contains("68.50"))
        assertTrue(firstDataRow.contains("月付"))
    }

    @Test
    fun csvMarksTrialAndMoneyFormat() {
        val sub = Subscription(
            name = "试用App", category = "AI",
            periods = listOf(
                SubPeriod(type = PeriodType.MONTHLY, amount = 0.0, start = LocalDate.of(2026, 12, 20), isTrial = true),
                SubPeriod(type = PeriodType.LIFETIME, amount = 298.0, start = LocalDate.of(2026, 6, 1))
            )
        )
        val csv = Export.csv(listOf(sub), today)
        val lines = csv.split("\r\n")
        // 周期按开始日排序：6 月的买断在前，12 月的试用在后
        assertTrue(lines[1].contains("永久"))
        assertTrue(lines[2].contains("是"))
        assertTrue(lines[2].contains("试用"))
    }
}
