package com.benyi.subtrace.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * 本地 JSON 文件持久化，完全离线。
 * 写入走「临时文件 → rename」原子替换，写前把上一份完好数据滚成 .bak；
 * 主文件损坏时自动从 .bak 恢复，恢复失败也不覆盖损坏文件（留给用户取证）。
 */
object Store {
    private const val FILE_NAME = "subscriptions.json"
    private const val BACKUP_NAME = "subscriptions.bak.json"
    private const val TMP_NAME = "subscriptions.tmp.json"

    /** 数据 schema 版本：0 = v2.4 及更早（无该字段）；1 = v2.5 起（+autoRenew/可空金额）。 */
    private const val SCHEMA_VERSION_KEY = "schemaVersion"
    private const val CURRENT_SCHEMA_VERSION = 1
    private const val MIGRATION_SNAPSHOT = "subscriptions.pre-v2.5.json"

    /** 最近一次 load 是否走了恢复通道（主文件损坏）。UI 层读一次后应提示用户。 */
    var dataRecoveryNeeded = false
        private set

    fun load(context: Context): List<Subscription> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) {
            val samples = sampleData(LocalDate.now())
            save(context, samples)
            return samples
        }
        parseFile(file)?.let { parsed ->
            upgradeSnapshotIfNeeded(context, file)
            return parsed
        }

        // 主文件损坏：先试备份；备份可用则原子回写为新的主文件
        dataRecoveryNeeded = true
        val backup = File(context.filesDir, BACKUP_NAME)
        parseFile(backup)?.let { recovered ->
            atomicWrite(context, recovered)
            return recovered
        }
        // 备份也没有：返回示例数据但绝不覆盖损坏文件，用户还有机会手工找回
        return sampleData(LocalDate.now())
    }

    fun save(context: Context, subs: List<Subscription>) {
        val file = File(context.filesDir, FILE_NAME)
        // 当前主文件完好才值得留备份（损坏内容不值得备份）
        if (file.exists() && parseFile(file) != null) {
            runCatching { file.copyTo(File(context.filesDir, BACKUP_NAME), overwrite = true) }
        }
        atomicWrite(context, subs)
    }

    /** 备份恢复：外部导入的全量 JSON 直接原子落盘（供「恢复备份」功能使用）。 */
    fun restore(context: Context, subs: List<Subscription>) {
        atomicWrite(context, subs)
    }

    /**
     * 旧版本数据升级快照：首次以新版本读到旧 schema（无 schemaVersion 字段）时，
     * 把升级前的原始文件原样复制一份留存。只读 + 复制，绝不改动主文件；
     * 主文件在下一次用户操作保存时才自然带上新 schema 标记。
     */
    private fun upgradeSnapshotIfNeeded(context: Context, file: File) {
        runCatching {
            val version = JSONObject(file.readText()).optInt(SCHEMA_VERSION_KEY, 0)
            if (version >= CURRENT_SCHEMA_VERSION) return
            val snapshot = File(context.filesDir, MIGRATION_SNAPSHOT)
            if (!snapshot.exists()) {
                file.copyTo(snapshot, overwrite = false)
            }
        }
    }

    /** 全量导出 JSON（与落盘格式一致，供「导出备份」使用）。 */
    fun exportJson(subs: List<Subscription>): String =
        JSONObject().put("subscriptions", subsToJson(subs)).toString()

    /** 解析导出的备份 JSON；格式非法返回 null。 */
    fun importJson(text: String): List<Subscription>? = runCatching {
        val root = JSONObject(text)
        val arr = root.optJSONArray("subscriptions") ?: return null
        (0 until arr.length()).map { parseSubscription(arr.getJSONObject(it)) }
    }.getOrNull()

    private fun subsToJson(subs: List<Subscription>): JSONArray {
        val arr = JSONArray()
        subs.forEach { arr.put(toJson(it)) }
        return arr
    }

    private fun atomicWrite(context: Context, subs: List<Subscription>) {
        val content = JSONObject()
            .put("schemaVersion", CURRENT_SCHEMA_VERSION)
            .put("subscriptions", subsToJson(subs))
            .toString()
        val dir = context.filesDir
        val tmp = File(dir, TMP_NAME)
        val dest = File(dir, FILE_NAME)
        tmp.writeText(content)
        if (!tmp.renameTo(dest)) {
            // 极端文件系统上 rename 可能失败，退回直接写（仍比旧版少一次截断窗口）
            dest.writeText(content)
            tmp.delete()
        }
    }

    private fun parseFile(file: File): List<Subscription>? = runCatching {
        val root = JSONObject(file.readText())
        val arr = root.optJSONArray("subscriptions") ?: JSONArray()
        (0 until arr.length()).map { parseSubscription(arr.getJSONObject(it)) }
    }.getOrNull()

    private fun toJson(sub: Subscription): JSONObject {
        val periods = JSONArray()
        sub.periods.forEach { p ->
            periods.put(
                JSONObject()
                    .put("id", p.id)
                    .put("type", p.type.name)
                    .put("amount", p.amount ?: JSONObject.NULL)
                    .put("start", p.start.toString())
                    .put("customDays", p.customDays ?: JSONObject.NULL)
                    .put("note", p.note)
                    .put("isTrial", p.isTrial)
                    .put("autoRenew", p.autoRenew)
            )
        }
        return JSONObject()
            .put("id", sub.id)
            .put("name", sub.name)
            .put("category", sub.category)
            .put("remindDaysBefore", sub.remindDaysBefore)
            .put("note", sub.note)
            .put("iconId", sub.iconId ?: JSONObject.NULL)
            .put("iconCustomPath", sub.iconCustomPath ?: JSONObject.NULL)
            .put("isExample", sub.isExample)
            .put("periods", periods)
    }

    private fun parseSubscription(obj: JSONObject): Subscription {
        val periodsArr = obj.optJSONArray("periods") ?: JSONArray()
        val periods = (0 until periodsArr.length()).map { i ->
            val p = periodsArr.getJSONObject(i)
            SubPeriod(
                id = p.optString("id"),
                type = runCatching { PeriodType.valueOf(p.optString("type")) }
                    .getOrDefault(PeriodType.MONTHLY),
                amount = if (p.isNull("amount")) null else p.optDouble("amount"),
                start = runCatching { LocalDate.parse(p.optString("start")) }
                    .getOrDefault(LocalDate.now()),
                customDays = if (p.isNull("customDays")) null else p.optInt("customDays"),
                note = p.optString("note"),
                isTrial = p.optBoolean("isTrial", false),
                autoRenew = p.optBoolean("autoRenew", false)
            )
        }
        return Subscription(
            id = obj.optString("id"),
            name = obj.optString("name"),
            category = obj.optString("category", "其他"),
            remindDaysBefore = obj.optInt("remindDaysBefore", 3),
            note = obj.optString("note"),
            iconId = if (obj.isNull("iconId")) null else obj.optString("iconId"),
            iconCustomPath = if (obj.isNull("iconCustomPath")) null else obj.optString("iconCustomPath"),
            isExample = obj.optBoolean("isExample", false),
            periods = periods
        )
    }

    /** 首次打开的示例数据（可删除）：月付生效中、永久买断、断档后重新订阅。 */
    private fun sampleData(today: LocalDate): List<Subscription> = listOf(
        Subscription(
            name = "示例 · Netflix",
            category = "娱乐",
            remindDaysBefore = 3,
            note = "示例数据，可删除",
            iconId = "netflix",
            isExample = true,
            periods = listOf(
                SubPeriod(
                    type = PeriodType.MONTHLY,
                    amount = 68.0,
                    start = today.minusDays(10)
                )
            )
        ),
        Subscription(
            name = "示例 · 买断软件",
            category = "软件",
            remindDaysBefore = 3,
            note = "示例数据，可删除。永久买断越用每天越便宜",
            iconId = "notion",
            isExample = true,
            periods = listOf(
                SubPeriod(
                    type = PeriodType.LIFETIME,
                    amount = 298.0,
                    start = today.minusDays(200)
                )
            )
        ),
        Subscription(
            name = "示例 · iCloud+",
            category = "云服务",
            remindDaysBefore = 5,
            note = "示例数据，可删除。中间断档过一段时间后重新订阅",
            iconId = "icloud",
            isExample = true,
            periods = listOf(
                SubPeriod(
                    type = PeriodType.YEARLY,
                    amount = 252.0,
                    start = today.minusDays(500)
                ),
                SubPeriod(
                    type = PeriodType.YEARLY,
                    amount = 252.0,
                    start = today.minusDays(20)
                )
            )
        )
    )
}
