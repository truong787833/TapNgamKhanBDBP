package vn.bdbp.scatt.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.bdbp.scatt.data.AppConfig
import vn.bdbp.scatt.model.OtaReleaseInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object OtaUpdater {

    private const val OTA_DIR_NAME = "ota_updates"
    private const val OTA_APK_NAME = "TapNgamKhanBDBP_update.apk"

    fun cleanupOldOtaFiles(context: Context) {
        try {
            val dir = File(context.cacheDir, OTA_DIR_NAME)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun checkForUpdate(versionJsonUrl: String): Result<OtaReleaseInfo?> =
        withContext(Dispatchers.IO) {
            try {
                val rawUrl = versionJsonUrl.trim()
                val sep = if ("?" in rawUrl) "&" else "?"
                val noCacheUrl = "$rawUrl${sep}t=${System.currentTimeMillis()}"
                val conn = (URL(noCacheUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("Máy chủ trả về mã lỗi HTTP $code")
                    )
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val remoteVersion = json.optString("version", "").trim()
                val remoteBuild = json.optInt("buildNumber", 0)
                val apkUrl = json.optString("apkUrl", "").trim()
                val releaseNotes = json.optString("releaseNotes", "")

                if (remoteVersion.isEmpty() || apkUrl.isEmpty() || remoteBuild <= 0) {
                    return@withContext Result.failure(
                        IllegalStateException("Tệp version.json không đúng định dạng.")
                    )
                }

                if (remoteBuild > AppConfig.VERSION_CODE) {
                    Result.success(
                        OtaReleaseInfo(
                            version = remoteVersion,
                            buildNumber = remoteBuild,
                            apkUrl = apkUrl,
                            releaseNotes = releaseNotes
                        )
                    )
                } else {
                    Result.success(null)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            cleanupOldOtaFiles(context)
            val otaDir = File(context.cacheDir, OTA_DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            val outFile = File(otaDir, OTA_APK_NAME)

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Không tải được gói cài đặt (HTTP $code)")
                )
            }

            val totalBytes = conn.contentLength.toLong().coerceAtLeast(1L)
            var downloaded = 0L
            var lastPct = -1

            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                        if (pct != lastPct) {
                            lastPct = pct
                            withContext(Dispatchers.Main) { onProgress(pct) }
                        }
                    }
                }
            }
            conn.disconnect()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
