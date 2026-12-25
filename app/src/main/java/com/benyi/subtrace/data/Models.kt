package com.benyi.subtrace.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class PeriodType(val label: String) {
    MONTHLY("月付"),
    QUARTERLY("季付"),
    YEARLY("年付"),
    CUSTOM("自定义天数"),
    LIFETIME("永久"),
    ONE_TIME("一次性买断")
}

/**
 * 一次订阅周期。固定周期覆盖 [start, expiry)：
 * expiry 是到期/续费日当天，剩余天数 = expiry - 今天。
 * 永久与一次性买断没有 expiry。
 */
data class SubPeriod(
    val id: String = UUID.randomUUID().toString(),
    val type: PeriodType,
    val amount: Double,
    val start: LocalDate,
    val customDays: Int? = null,
    val note: String = "",
    /** 试用期：到期即试用结束，提醒按固定 3/1/0 天密集排布。 */
    val isTrial: Boolean = false
) {
    val isPermanent: Boolean get() = type == PeriodType.LIFETIME || type == PeriodType.ONE_TIME

    val expiry: LocalDate?
        get() = when (type) {
            PeriodType.MONTHLY -> start.plusMonths(1)
            PeriodType.QUARTERLY -> start.plusMonths(3)
            PeriodType.YEARLY -> start.plusYears(1)
            PeriodType.CUSTOM -> start.plusDays((customDays ?: 30).toLong().coerceAtLeast(1))
            PeriodType.LIFETIME, PeriodType.ONE_TIME -> null
        }

    /** 固定周期总天数；永久为 null。 */
    val totalDays: Long? get() = expiry?.let { ChronoUnit.DAYS.between(start, it) }

    fun covers(date: LocalDate): Boolean =
        !date.isBefore(start) && (expiry == null || date.isBefore(expiry))

    /** 截至今天（含今天）已经历的订阅天数。 */
    fun elapsedDays(today: LocalDate): Long {
        if (today.isBefore(start)) return 0
        val endExclusive = minOf(today.plusDays(1), expiry ?: today.plusDays(1))
        return ChronoUnit.DAYS.between(start, endExclusive).coerceAtLeast(0)
    }

    /** 距到期天数；已到期为负数，永久为 null。 */
    fun remainingDays(today: LocalDate): Long? =
        expiry?.let { ChronoUnit.DAYS.between(today, it) }

    /** 固定周期每日成本；永久为 null（用摊销口径）。 */
    val dailyCost: Double? get() = totalDays?.takeIf { it > 0 }?.let { amount / it }

    /** 折算月支出（仅固定周期）。 */
    fun monthlyEquivalent(): Double = when (type) {
        PeriodType.MONTHLY -> amount
        PeriodType.QUARTERLY -> amount / 3.0
        PeriodType.YEARLY -> amount / 12.0
        PeriodType.CUSTOM -> amount * 30.4375 / (customDays ?: 30).coerceAtLeast(1)
        PeriodType.LIFETIME, PeriodType.ONE_TIME -> 0.0
    }
}

data class Subscription(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String = "其他",
    val remindDaysBefore: Int = 3,
    val note: String = "",
    val iconId: String? = null,
    val iconCustomPath: String? = null,
    val isExample: Boolean = false,
    val periods: List<SubPeriod> = emptyList()
) {
    val sortedPeriods: List<SubPeriod> get() = periods.sortedBy { it.start }
}

enum class SubStatus(val label: String) {
    ACTIVE("生效中"),
    PERMANENT("永久"),
    GAP("断档中"),
    EXPIRED("已到期"),
    UPCOMING("未开始")
}
