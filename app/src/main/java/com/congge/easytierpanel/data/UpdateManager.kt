package com.congge.easytierpanel.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.congge.easytierpanel.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val title: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String,
    val apkName: String,
)

data class UpdateUiState(
    val checking: Boolean = false,
    val info: UpdateInfo? = null,
    val status: String? = null,
    val error: String? = null,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val dialogVisible: Boolean = false,
)

/** GitHub Releases based online update. Network calls must run off the main thread. */
object UpdateManager {
    const val REPO = "fyhbauyg/easytier-panel"
    const val REPO_URL = "https://github.com/$REPO"
    const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val PREF = "easytier_update"
    private const val KEY_LAST_CHECK = "last_check"
    private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000

    class UpdateException(message: String) : Exception(message)

    fun shouldCheckOnLaunch(context: Context): Boolean {
        val last = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last >= CHECK_INTERVAL_MS
    }

    private fun markChecked(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    fun check(context: Context): UpdateInfo? {
        val body = httpGet(API_LATEST)
        val json = try { JSONObject(body) } catch (_: Throwable) { throw UpdateException("更新服务器返回的数据格式无效") }
        val tag = json.optString("tag_name").trim()
        val version = UpdateVersion.normalize(tag)
        if (version.isBlank()) throw UpdateException("最新 Release 缺少版本标签")
        markChecked(context)
        if (!UpdateVersion.newer(version, BuildConfig.VERSION_NAME)) return null
        var apkUrl = ""
        var apkName = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            var bestSize = -1L
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true) && name.startsWith("EasyTierPanel-", ignoreCase = true)) {
                    val size = asset.optLong("size", 0L)
                    if (size > bestSize) {
                        bestSize = size
                        apkUrl = asset.optString("browser_download_url")
                        apkName = name
                    }
                }
            }
        }
        return UpdateInfo(
            version = version,
            title = json.optString("name").ifBlank { "v$version" },
            notes = json.optString("body").trim().take(1600),
            pageUrl = json.optString("html_url").ifBlank { "$REPO_URL/releases/latest" },
            apkUrl = apkUrl,
            apkName = apkName,
        )
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "EasyTierPanel/${BuildConfig.VERSION_NAME}")
        try {
            val code = conn.responseCode
            if (code == 404) throw UpdateException("仓库还没有发布 Release")
            if (code !in 200..299) throw UpdateException("GitHub 返回 HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: UpdateException) {
            throw e
        } catch (_: Throwable) {
            throw UpdateException("无法连接 GitHub，请检查网络后重试")
        } finally {
            conn.disconnect()
        }
    }

    fun downloadApk(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File {
        if (info.apkUrl.isBlank()) throw UpdateException("最新 Release 没有可下载的 APK 资产")
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val temp = File(dir, "download-${info.version}.part")
        val target = File(dir, info.apkName.ifBlank { "EasyTierPanel-${info.version}.apk" })
        if (temp.exists()) temp.delete()
        val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
        conn.connectTimeout = 12_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "EasyTierPanel/${BuildConfig.VERSION_NAME}")
        conn.setRequestProperty("Accept", "application/octet-stream")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw UpdateException("下载失败，HTTP $code")
            val total = conn.contentLengthLong
            var done = 0L
            var lastPercent = -1
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) { lastPercent = pct; onProgress(pct) }
                        }
                    }
                }
            }
            if (done < 1_000_000L) throw UpdateException("下载的安装包不完整")
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(100)
            return target
        } catch (e: UpdateException) {
            throw e
        } catch (_: Throwable) {
            throw UpdateException("下载安装包失败，请检查网络后重试")
        } finally {
            conn.disconnect()
            if (temp.exists()) temp.delete()
        }
    }

    fun install(context: Context, apk: File): Boolean = runCatching {
        val uri = Uri.parse("content://${context.packageName}.update.files/${apk.name}")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    internal fun openApk(context: Context, name: String): ParcelFileDescriptor? = runCatching {
        if (!name.endsWith(".apk", true) || name.contains('/') || name.contains("..")) return null
        val file = File(File(context.cacheDir, "update"), name)
        if (!file.exists()) return null
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }.getOrNull()
}

/** Read-only content provider exposing only downloaded APK files to the system installer. */
class UpdateApkProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val ctx = context ?: return null
        return UpdateManager.openApk(ctx, uri.lastPathSegment ?: return null)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
