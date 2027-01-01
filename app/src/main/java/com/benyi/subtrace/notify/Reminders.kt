package com.benyi.subtrace.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.benyi.subtrace.MainActivity
import com.benyi.subtrace.R
import com.benyi.subtrace.data.Store
import com.benyi.subtrace.data.SubPeriod
import com.benyi.subtrace.data.Subscription
import com.benyi.subtrace.icons.renderIconBitmap
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Reminders {
    private const val CHANNEL_ID = "subscription_expiry"
    const val EXTRA_SUB_ID = "sub_id"
    const val EXTRA_PERIOD_ID = "period_id"

    /** 试用期固定密集提醒档位：提前 3 天、1 天、当天。 */
    private val TRIAL_REMIND_DAYS = listOf(3, 1, 0)

    private fun requestCode(subId: String, periodId: String, daysBefore: Int): Int =
        (subId + periodId + "d$daysBefore").hashCode() and Int.MAX_VALUE

    private fun notifyId(subId: String, periodId: String): Int =
        (subId + periodId + "notify").hashCode() and Int.MAX_VALUE

    /** v2.2 旧版闹钟的 PendingIntent（kind 字符串公式），仅用于升级后取消遗留。 */
    private fun legacyPendingIntent(
        context: Context,
        subId: String,
        periodId: String,
        kind: String
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        (subId + periodId + kind).hashCode() and Int.MAX_VALUE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun pendingIntent(
        context: Context,
        subId: String,
        periodId: String,
        daysBefore: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_SUB_ID, subId)
            putExtra(EXTRA_PERIOD_ID, periodId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(subId, periodId, daysBefore),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 一个周期的提醒触发日集合（去重后相对到期日的提前天数）。 */
    fun triggerDaysBefore(period: SubPeriod, remindDaysBefore: Int): List<Int> {
        val base = if (period.isTrial) {
            TRIAL_REMIND_DAYS
        } else {
            listOf(remindDaysBefore, 0)
        }
        // 自动续费：保证到期前 1 天有一条「续费或取消自动续费」提醒
        val withAutoRenew = if (period.autoRenew) base + 1 else base
        return withAutoRenew.distinct().sorted()
    }

    /**
     * 为所有固定周期排到期提醒，并清掉旧数据里已不存在的订阅/周期与旧版遗留闹钟。
     * 用 setWindow 非精确闹钟，不需要精确闹钟权限；开机后由 BootReceiver 恢复。
     */
    fun scheduleAll(context: Context, subs: List<Subscription>, oldSubs: List<Subscription> = emptyList()) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = LocalDateTime.now()

        fun cancel(subId: String, periodId: String, daysBefore: Int) {
            alarmManager.cancel(pendingIntent(context, subId, periodId, daysBefore))
        }

        // 旧版（v2.2）把 kind 编进 requestCode（"before"/"day"），升级后先清遗留闹钟
        (subs + oldSubs).forEach { sub ->
            sub.periods.forEach { period ->
                if (period.expiry != null) {
                    alarmManager.cancel(legacyPendingIntent(context, sub.id, period.id, "before"))
                    alarmManager.cancel(legacyPendingIntent(context, sub.id, period.id, "day"))
                }
            }
        }

        for (sub in subs) {
            for (period in sub.periods) {
                val expiry = period.expiry ?: continue
                for (daysBefore in triggerDaysBefore(period, sub.remindDaysBefore)) {
                    val triggerAt = expiry.minusDays(daysBefore.toLong()).atTime(9, 0)
                    val pi = pendingIntent(context, sub.id, period.id, daysBefore)
                    if (triggerAt.isAfter(now)) {
                        val triggerMs = triggerAt.atZone(ZoneId.systemDefault())
                            .toInstant().toEpochMilli()
                        // 6 小时窗口内触发即可，避免精确闹钟权限
                        alarmManager.setWindow(
                            AlarmManager.RTC_WAKEUP,
                            triggerMs,
                            6 * 60 * 60 * 1000L,
                            pi
                        )
                    } else {
                        alarmManager.cancel(pi)
                    }
                }
            }
        }

        // 被删除的订阅/周期：旧集合有、新集合没有的 alarm 全部取消
        val currentIds = subs.flatMap { s -> s.periods.map { s.id to it.id } }.toSet()
        oldSubs.forEach { sub ->
            sub.periods.forEach { period ->
                if (sub.id to period.id !in currentIds) {
                    for (d in TRIAL_REMIND_DAYS + listOf(sub.remindDaysBefore)) {
                        cancel(sub.id, period.id, d)
                    }
                }
            }
        }
    }

    fun handleReminder(context: Context, subId: String?, periodId: String?) {
        if (subId == null) return
        val subs = Store.load(context)
        val sub = subs.firstOrNull { it.id == subId } ?: return
        val period = sub.periods.firstOrNull { it.id == periodId } ?: return
        val expiry = period.expiry ?: return
        val today = LocalDate.now()
        val remaining = java.time.temporal.ChronoUnit.DAYS.between(today, expiry)
        if (remaining < 0) return

        ensureChannel(context)
        val dateText = expiry.format(DateTimeFormatter.ofPattern("M月d日"))
        val title = when {
            period.isTrial && remaining == 0L -> "${sub.name} 试用今天结束"
            period.isTrial -> "${sub.name} 试用还有 $remaining 天结束"
            remaining == 0L -> "${sub.name} 今天到期"
            else -> "${sub.name} 还有 $remaining 天到期"
        }
        val text = "到期日 $dateText，续订 " +
            (period.amount?.let { trimAmount(it) } ?: "金额未知，可补录") +
            (period.dailyCost?.let { "，约 ${trimAmount(it)}/天" } ?: "") +
            if (period.autoRenew && remaining > 0) {
                "\n已开启自动续费，记得续费或取消自动续费"
            } else {
                ""
            }

        val openIntent = PendingIntent.getActivity(
            context,
            sub.id.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = renderIconBitmap(context, sub.iconId, sub.name, sub.iconCustomPath)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_subscription)
            .setLargeIcon(largeIcon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(notifyId(sub.id, period.id), notification)
        } catch (e: SecurityException) {
            // 未授予通知权限时静默跳过
        }
        // 提醒后重新排程（处理续订等变化）
        scheduleAll(context, subs)
    }

    private fun trimAmount(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString()
        else String.format("%.2f", v)

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "订阅到期提醒",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply { description = "订阅到期前与到期当天的提醒" }
                )
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.handleReminder(
            context,
            intent.getStringExtra(Reminders.EXTRA_SUB_ID),
            intent.getStringExtra(Reminders.EXTRA_PERIOD_ID)
        )
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            Reminders.scheduleAll(context, Store.load(context))
        }
    }
}
