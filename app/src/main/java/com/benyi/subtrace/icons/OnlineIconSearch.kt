package com.benyi.subtrace.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 在线搜索结果（iTunes Search API，与 HQ ICON 同源）。 */
data class OnlineAppResult(
    val name: String,
    val artist: String,
    val artworkUrl: String
)

/**
 * 在线图标搜索兜底：仅在用户在图标选择器里主动点击「在线搜索」时联网。
 * 选中后下载图标到 App 私有目录并绑定订阅，之后完全离线可用。
 */
object OnlineIconSearch {

    suspend fun search(term: String): List<OnlineAppResult> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(term.trim(), "UTF-8")
        // 中国区优先，无结果再查美区（与内置库抓取策略一致）
        for (country in listOf("cn", "us")) {
            val results = runCatching { fetch(country, q) }.getOrDefault(emptyList())
            if (results.isNotEmpty()) return@withContext results
        }
        emptyList()
    }

    private fun fetch(country: String, encodedTerm: String): List<OnlineAppResult> {
        val url = URL(
            "https://itunes.apple.com/$country/search" +
                "?term=$encodedTerm&entity=software&limit=24"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "SubTrace/1.2 (Android)")
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONObject(text).optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<OnlineAppResult>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("trackName")
            val art = item.optString("artworkUrl512")
                .ifBlank { item.optString("artworkUrl100") }
            if (name.isBlank() || art.isBlank()) continue
            out.add(
                OnlineAppResult(
                    name = name,
                    artist = item.optString("artistName"),
                    artworkUrl = art
                )
            )
        }
        return out
    }

    /** 下载小图预览（选择器网格用）。 */
    suspend fun loadPreview(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
            }
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    /** 下载选中图标并存入 App 私有目录，返回文件路径（绑定为自定义图标）。 */
    suspend fun downloadAndSave(context: Context, result: OnlineAppResult): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = loadPreview(result.artworkUrl) ?: return@runCatching null
                val dir = File(context.filesDir, "icons").apply { mkdirs() }
                val dest = File(dir, "online-${UUID.randomUUID()}.png")
                dest.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                dest.absolutePath
            }.getOrNull()
        }
}
