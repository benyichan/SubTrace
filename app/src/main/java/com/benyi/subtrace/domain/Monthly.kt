package com.benyi.subtrace.domain

import com.benyi.subtrace.data.Subscription
import java.time.LocalDate
import java.time.YearMonth

/** 单月支出桶：按周期「开始日所在月」聚合的扣费。 */
data class MonthBucket(
    val year: Int,
    val month: Int,
    val byCategory: Map<String, Double>,
    val total: Double
)

/** 月度支出聚合（纯逻辑，可单测）。 */
object Monthly {

    /**
     * 近 [months] 个自然月（含当月，旧→新排列）的历史支出。
     * 口径：每笔周期的金额计入其「开始日所在月」——月付每次续费若都登记了周期，
     * 就呈现真实逐月扣费；年付/买断落在登记那个月；试用期金额通常为 0。
     * 未来才开始的续订周期不进历史图（到期日历与「未来 30 天到期」已覆盖）。
     */
    fun spending(subs: List<Subscription>, today: LocalDate, months: Int = 12): List<MonthBucket> {
        val thisMonth = YearMonth.from(today)
        return spendingWindow(
            subs,
            thisMonth.minusMonths((months - 1).toLong()),
            months
        )
    }

    /**
     * 从 [fromMonth] 起连续 [months] 个自然月（旧→新）的支出桶。
     * 统一口径：每笔周期的金额计入其「开始日所在月」；金额未知不计入。
     */
    fun spendingWindow(
        subs: List<Subscription>,
        fromMonth: YearMonth,
        months: Int
    ): List<MonthBucket> {
        val months_ = (0 until months).map { fromMonth.plusMonths(it.toLong()) }
        val byMonthAmount = mutableMapOf<YearMonth, MutableMap<String, Double>>()
        for (sub in subs) {
            for (p in sub.periods) {
                val amt = p.amount ?: continue // 金额未知不计入
                val ym = YearMonth.from(p.start)
                val map = byMonthAmount.getOrPut(ym) { mutableMapOf() }
                map[sub.category] = (map[sub.category] ?: 0.0) + amt
            }
        }
        return months_.map { ym ->
            val cats = byMonthAmount[ym].orEmpty()
            MonthBucket(
                year = ym.year,
                month = ym.monthValue,
                byCategory = cats,
                total = cats.values.sum()
            )
        }
    }

    /** 柱状图着色用：全量订阅里出现频率最高的前 [top] 个分类（按累计金额）。 */
    fun topCategories(subs: List<Subscription>, top: Int = 4): List<String> =
        subs.flatMap { s -> s.periods.mapNotNull { p -> p.amount?.let { s.category to it } } }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.sum() }
            .entries
            .sortedByDescending { it.value }
            .take(top)
            .map { it.key }
}
