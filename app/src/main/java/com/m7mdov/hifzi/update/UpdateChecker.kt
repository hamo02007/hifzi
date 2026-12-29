package com.m7mdov.hifzi.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.m7mdov.hifzi.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** بيسأل عن آخر إصدار فقط لما المستخدم يضغط على الزر. */
object UpdateChecker {

    sealed interface Result {
        data class Available(val latest: String, val url: String) : Result
        data class UpToDate(val current: String) : Result
        data class Failed(val reason: String) : Result
    }

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    suspend fun check(): Result = withContext(Dispatchers.IO) {
        val repo = BuildConfig.UPDATE_REPO
        if (repo.isBlank()) return@withContext Result.Failed("النسخة دي مش مرتبطة بمصدر تحديثات")
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Hifzi-Android")
            }
            when (val code = conn.responseCode) {
                200 -> {
                    val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    val tag = json.optString("tag_name")
                    val assets = json.optJSONArray("assets")
                    var apk: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val a = assets.getJSONObject(i)
                            if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                                apk = a.optString("browser_download_url")
                                break
                            }
                        }
                    }
                    val url = apk?.takeIf { it.isNotBlank() } ?: json.optString("html_url")
                    if (isNewer(tag, currentVersion)) Result.Available(tag.removePrefix("v"), url)
                    else Result.UpToDate(currentVersion)
                }
                404 -> Result.Failed("مفيش إصدار منشور لسه")
                else -> Result.Failed("تعذّر الوصول للخادم ($code)")
            }
        } catch (e: Exception) {
            Result.Failed("اتأكد من الاتصال بالإنترنت وجرّب تاني")
        } finally {
            conn?.disconnect()
        }
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = Regex("\\d+").findAll(remote).map { it.value.toLongOrNull() ?: 0L }.toList()
        val l = Regex("\\d+").findAll(local).map { it.value.toLongOrNull() ?: 0L }.toList()
        if (r.isEmpty()) return false
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0L }
            val b = l.getOrElse(i) { 0L }
            if (a != b) return a > b
        }
        return false
    }

    fun open(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
