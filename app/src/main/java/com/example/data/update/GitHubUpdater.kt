package com.example.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val expectedSha256: String?,
    val publishedAt: String,
)

sealed class UpdateState {
    data object Idle : UpdateState()
    data class Checking(val silent: Boolean) : UpdateState()
    data class UpToDate(val currentVersion: String) : UpdateState()
    data class NoReleasesYet(val currentVersion: String) : UpdateState()
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateState()
    data class Downloading(val release: ReleaseInfo, val progressPercent: Int) : UpdateState()
    data class ReadyToInstall(val release: ReleaseInfo, val apkFilePath: String) : UpdateState()
    data class Installing(val release: ReleaseInfo) : UpdateState()
    data class Error(val message: String, val silent: Boolean) : UpdateState()
}

class GitHubUpdater(private val context: Context) {

    companion object {
        const val GITHUB_OWNER = "odisodisseyt-design"
        const val GITHUB_REPO = "Ai_studio"
        const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        private const val ALL_RELEASES_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=1"
        private const val MAX_APK_BYTES = 250L * 1024L * 1024L

        private val ALLOWED_HOSTS = setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    val currentVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openReleasePage(url: String): Intent? {
        val safeUrl = validateTrustedHttpsUrl(url) ?: GITHUB_REPO_URL
        return Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun checkForUpdate(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val latest = fetchReleaseJson(LATEST_RELEASE_API)
                ?: fetchLatestFromList(ALL_RELEASES_API)
                ?: return@withContext Result.success(null)

            val release = parseRelease(latest)
            Result.success(release)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isNewerVersion(remoteVersion: String, localVersion: String = currentVersionName): Boolean {
        val rParts = parseVersionParts(remoteVersion)
        val lParts = parseVersionParts(localVersion)
        if (rParts.isEmpty()) return false
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv > lv) return true
            if (rv < lv) return false
        }
        return false
    }

    suspend fun downloadApk(
        release: ReleaseInfo,
        onProgress: (Int) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val rawUrl = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("В релизе ${release.tagName} не найден APK-файл"))

        val safeUrl = validateTrustedHttpsUrl(rawUrl)
            ?: return@withContext Result.failure(SecurityException("Недоверенный URL загрузки обновления"))

        val safeFileName = sanitizeApkFileName(release.apkFileName ?: "spritechat_${release.versionName}.apk")
        val targetFile = File(updatesDir, safeFileName).canonicalFile
        val baseCanonical = updatesDir.canonicalFile
        if (!targetFile.path.startsWith(baseCanonical.path + File.separator)) {
            return@withContext Result.failure(SecurityException("Недопустимый путь сохранения APK"))
        }

        // Remove older cached APKs
        updatesDir.listFiles()?.forEach { f ->
            if (f.canonicalFile != targetFile && f.name.endsWith(".apk")) {
                runCatching { f.delete() }
            }
        }

        try {
            val request = Request.Builder()
                .url(safeUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "SpriteChat-Android/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Ошибка загрузки APK: HTTP ${resp.code}"))
                }

                // Verify final host after redirects stays on GitHub domains
                val finalHost = resp.request.url.host.lowercase()
                if (finalHost !in ALLOWED_HOSTS && !finalHost.endsWith(".githubusercontent.com")) {
                    return@withContext Result.failure(SecurityException("Перенаправление на недоверенный хост: $finalHost"))
                }

                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Пустой ответ при загрузке"))
                val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                if (total > MAX_APK_BYTES) {
                    return@withContext Result.failure(IllegalStateException("Файл обновления превышает допустимый лимит"))
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReported = -1
                val buffer = ByteArray(16 * 1024)

                FileOutputStream(targetFile).use { out ->
                    body.byteStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                out.close()
                                targetFile.delete()
                                return@withContext Result.failure(IllegalStateException("Файл обновления слишком большой"))
                            }
                            out.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
                                if (pct != lastReported) {
                                    lastReported = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }

                // Verify SHA-256 when provided by GitHub release metadata
                val expectedHash = release.expectedSha256?.lowercase()?.removePrefix("sha256:")
                if (!expectedHash.isNullOrBlank()) {
                    val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actualHash != expectedHash) {
                        targetFile.delete()
                        return@withContext Result.failure(
                            SecurityException("Контрольная сумма SHA-256 не совпадает — файл удалён")
                        )
                    }
                }

                // Basic APK archive validation
                val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageArchiveInfo(
                        targetFile.absolutePath,
                        PackageManager.PackageInfoFlags.of(0),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageArchiveInfo(targetFile.absolutePath, 0)
                }
                if (archiveInfo == null) {
                    targetFile.delete()
                    return@withContext Result.failure(IllegalStateException("Скачанный файл не является корректным APK"))
                }
                if (archiveInfo.packageName != context.packageName) {
                    targetFile.delete()
                    return@withContext Result.failure(
                        SecurityException("Пакет обновления (${archiveInfo.packageName}) не совпадает с текущим приложением")
                    )
                }

                onProgress(100)
                Result.success(targetFile)
            }
        } catch (e: Exception) {
            runCatching { targetFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Installs the downloaded APK using PackageInstaller Session.
     * On Android 12+ (API 31+) with USER_ACTION_NOT_REQUIRED, Android can perform a silent
     * self-update when eligible; otherwise UpdateInstallReceiver launches the standard
     * system confirmation screen cleanly.
     */
    fun installApk(apkFile: File): Result<Unit> {
        if (!apkFile.exists()) {
            return Result.failure(IllegalStateException("APK-файл не найден"))
        }
        if (!canRequestPackageInstalls()) {
            return Result.failure(IllegalStateException("Нет разрешения на установку обновлений"))
        }

        return runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    setRequestUpdateOwnership(true)
                }
            }

            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            session.use { s ->
                apkFile.inputStream().use { input ->
                    s.openWrite("spritechat_update.apk", 0, apkFile.length()).use { output ->
                        input.copyTo(output)
                        s.fsync(output)
                    }
                }

                val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                    action = UpdateInstallReceiver.ACTION_INSTALL_STATUS
                    `package` = context.packageName
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                s.commit(pendingIntent.intentSender)
            }
        }.recoverCatching {
            // Safe fallback to standard PackageInstaller FileProvider Intent
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun fetchReleaseJson(url: String): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SpriteChat-Android/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            if (!resp.isSuccessful) {
                throw IllegalStateException("GitHub API вернул HTTP ${resp.code}")
            }
            val body = resp.body?.string() ?: return null
            return JSONObject(body)
        }
    }

    private fun fetchLatestFromList(url: String): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SpriteChat-Android/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            if (!resp.isSuccessful) {
                throw IllegalStateException("GitHub API вернул HTTP ${resp.code}")
            }
            val body = resp.body?.string() ?: return null
            val arr = JSONArray(body)
            return if (arr.length() > 0) arr.optJSONObject(0) else null
        }
    }

    private fun parseRelease(json: JSONObject): ReleaseInfo {
        val tagName = json.optString("tag_name").ifBlank { json.optString("name", "0.0.0") }
        val versionName = tagName.trim().removePrefix("v").removePrefix("V")
        val title = json.optString("name").ifBlank { tagName }
        val notes = json.optString("body").trim()
        val htmlUrl = json.optString("html_url").ifBlank { GITHUB_REPO_URL }
        val publishedAt = json.optString("published_at")

        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L
        var sha256: String? = null

        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.lowercase().endsWith(".apk")) {
                    apkName = name
                    apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                    apkSize = asset.optLong("size", 0L)
                    sha256 = asset.optString("digest").takeIf { it.isNotBlank() }
                    break
                }
            }
        }

        return ReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            title = title,
            notes = notes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize,
            expectedSha256 = sha256,
            publishedAt = publishedAt,
        )
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").substringBefore("+")
        return cleaned.split(".")
            .mapNotNull { part -> part.filter { it.isDigit() }.toIntOrNull() }
    }

    private fun validateTrustedHttpsUrl(raw: String): String? {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null
        val trusted = host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
        return if (trusted) raw.trim() else null
    }

    private fun sanitizeApkFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(80)
        return if (base.endsWith(".apk")) base else "$base.apk"
    }
}
