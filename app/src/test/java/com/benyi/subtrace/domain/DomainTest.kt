package com.benyi.subtrace.domain

import com.benyi.subtrace.data.PeriodType
import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SubPeriodTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 25)

    @Test
    fun monthlyExpiryIsNextMonthSameDay() {
        val p = SubPeriod(type = PeriodType.MONTHLY, amount = 68.0, start = LocalDate.of(2026, 12, 1))
        assertEquals(LocalDate.of(2027, 1, 1), p.expiry)
        assertEquals(31L, p.totalDays)
    }

    @Test
    fun yearlyAcrossLeapYear() {
        val p = SubPeriod(type = PeriodType.YEARLY, amount = 252.0, start = LocalDate.of(2027, 3, 1))
        assertEquals(LocalDate.of(2028, 3, 1), p.expiry)
        assertEquals(366L, p.totalDays) // 2028 是闰年
    }

    @Test
    fun permanentHasNoExpiry() {
        val p = SubPeriod(type = PeriodType.LIFETIME, amount = 298.0, start = today)
        assertNull(p.expiry)
        assertNull(p.totalDays)
        assertTrue(p.isPermanent)
    }

    @Test
    fun monthlyEquivalentCustomDays() {
        val p = SubPeriod(
            type = PeriodType.CUSTOM, amount = 30.0,
            start = today, customDays = 10
        )
        // 30 元 / 10 天 → 3 元/天 → 约 91.3125 元/月
        assertEquals(30.0 * 30.4375 / 10, p.monthlyEquivalent(), 1e-9)
    }

    @Test
    fun coversIsStartInclusiveExpiryExclusive() {
        val p = SubPeriod(type = PeriodType.MONTHLY, amount = 1.0, start = LocalDate.of(2026, 12, 1))
        assertTrue(p.covers(LocalDate.of(2026, 12, 1)))
        assertTrue(p.covers(LocalDate.of(2026, 12, 31)))
        assertFalse(p.covers(LocalDate.of(2027, 1, 1)))
    }
}

class TrialReminderTest {

    @Test
    fun trialUsesFixedThreeTiers() {
        val p = SubPeriod(type = PeriodType.MONTHLY, amount = 0.0, start = LocalDate.now(), isTrial = true)
        assertEquals(listOf(0, 1, 3), com.benyi.subtrace.notify.Reminders.triggerDaysBefore(p, 30))
    }

    @Test
    fun normalDeduplicatesZeroReminder() {
        val p = SubPeriod(type = PeriodType.MONTHLY, amount = 1.0, start = LocalDate.now())
        // remindDaysBefore = 0 时 before 与 day 同日，去重后只有当天一档
        assertEquals(listOf(0), com.benyi.subtrace.notify.Reminders.triggerDaysBefore(p, 0))
        assertEquals(listOf(0, 5), com.benyi.subtrace.notify.Reminders.triggerDaysBefore(p, 5))
    }
}
