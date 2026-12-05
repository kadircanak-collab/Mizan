package com.mizan.app.data.remote

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import com.mizan.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Available(val release: AppReleaseInfo) : UpdateUiState
    data class Downloading(val release: AppReleaseInfo, val progress: Float) : UpdateUiState
    data class AwaitingPermission(val release: AppReleaseInfo, val apkFile: File) : UpdateUiState
    data class Installing(val release: AppReleaseInfo, val apkFile: File) : UpdateUiState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : UpdateUiState
    data class Error(val messageTr: String) : UpdateUiState
}

/**
 * Checks GitHub Releases (`kadircanak-collab/Mizan`) for newer signed APKs and installs them
 * directly inside the app via Android FileProvider + Package Installer.
 */
class AppUpdateChecker(
    context: Context,
    private val githubRepo: String = BuildConfig.GITHUB_REPO,
) {
    private val appContext = context.applicationContext
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    suspend fun checkForUpdates(silent: Boolean = false): UpdateUiState = withContext(Dispatchers.IO) {
        if (!silent) {
            _uiState.value = UpdateUiState.Checking
        }
        try {
            val url = "https://api.github.com/repos/$githubRepo/releases/latest"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Mizan-Android/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    val state = if (silent) UpdateUiState.Idle else UpdateUiState.UpToDate(currentVersionName)
                    _uiState.value = state
                    return@withContext state
                }
                if (!resp.isSuccessful) {
                    val state = if (silent) {
                        UpdateUiState.Idle
                    } else {
                        UpdateUiState.Error("GitHub'a erişilemedi (HTTP ${resp.code}).")
                    }
                    _uiState.value = state
                    return@withContext state
                }

                val body = resp.body?.string().orEmpty()
                val release = parseReleaseJson(body)
                if (release == null) {
                    val state = if (silent) UpdateUiState.Idle else UpdateUiState.UpToDate(currentVersionName)
                    _uiState.value = state
                    return@withContext state
                }

                val state = if (isNewerVersion(release.versionName, currentVersionName)) {
                    UpdateUiState.Available(release)
                } else {
                    if (silent) UpdateUiState.Idle else UpdateUiState.UpToDate(currentVersionName)
                }
                _uiState.value = state
                state
            }
        } catch (e: Exception) {
            val state = if (silent) {
                UpdateUiState.Idle
            } else {
                UpdateUiState.Error("Güncelleme kontrol edilemedi: internet bağlantını kontrol et.")
            }
            _uiState.value = state
            state
        }
    }

    suspend fun downloadAndInstall(release: AppReleaseInfo) = withContext(Dispatchers.IO) {
        _uiState.value = UpdateUiState.Downloading(release, 0f)
        try {
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            // Clean previous APKs so cache stays small
            updatesDir.listFiles()?.forEach { it.delete() }
            val targetFile = File(updatesDir, "mizan-${release.versionName}.apk")

            val req = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "Mizan-Android/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    _uiState.value = UpdateUiState.Error("APK indirilemedi (HTTP ${resp.code}).")
                    return@withContext
                }
                val body = resp.body ?: run {
                    _uiState.value = UpdateUiState.Error("Boş indirme yanıtı alındı.")
                    return@withContext
                }
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        var lastEmittedPct = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastEmittedPct) {
                                    lastEmittedPct = pct
                                    _uiState.value = UpdateUiState.Downloading(release, pct / 100f)
                                }
                            }
                        }
                    }
                }
            }

            _uiState.value = UpdateUiState.ReadyToInstall(release, targetFile)
            launchApkInstaller(targetFile, release)
        } catch (e: Exception) {
            _uiState.value = UpdateUiState.Error("İndirme sırasında hata oluştu: ${e.localizedMessage ?: "Bilinmeyen hata"}")
        }
    }

    /**
     * Called from [MainActivity.onResume]: if the user just enabled "Install unknown apps"
     * permission and pressed Back to Mizan, resume installing automatically.
     */
    fun resumePendingInstallIfPermitted() {
        val current = _uiState.value
        if (current is UpdateUiState.AwaitingPermission &&
            current.apkFile.exists() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appContext.packageManager.canRequestPackageInstalls())
        ) {
            launchApkInstaller(current.apkFile, current.release)
        }
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(permIntent) }
        }
    }

    fun launchApkInstaller(apkFile: File, releaseOverride: AppReleaseInfo? = null): Boolean {
        val release = releaseOverride ?: currentReleaseOrNull()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !appContext.packageManager.canRequestPackageInstalls()
            ) {
                if (release != null) {
                    _uiState.value = UpdateUiState.AwaitingPermission(release, apkFile)
                }
                openInstallPermissionSettings()
                return false
            }

            if (release != null) {
                _uiState.value = UpdateUiState.Installing(release, apkFile)
            }

            // Primary path: Android PackageInstaller Session API (pops native system "Güncelle"
            // dialog directly inside Mizan, never opens Chrome or File Manager)
            val sessionStarted = runCatching { installViaPackageInstallerSession(apkFile) }.getOrDefault(false)
            if (sessionStarted) {
                true
            } else {
                // Automatic fallback: FileProvider ACTION_VIEW
                launchViaFileProviderIntent(apkFile)
            }
        } catch (e: Exception) {
            _uiState.value = UpdateUiState.Error("Kurulum başlatılamadı: ${e.localizedMessage ?: "Yetki gerekli"}")
            false
        }
    }

    private fun installViaPackageInstallerSession(apkFile: File): Boolean {
        val installer = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(appContext.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        var session: PackageInstaller.Session? = null
        try {
            session = installer.openSession(sessionId)
            FileInputStream(apkFile).use { input ->
                session.openWrite("mizan_update.apk", 0, apkFile.length()).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                    }
                    session.fsync(output)
                }
            }
            val callbackIntent = Intent(appContext, ApkInstallReceiver::class.java).apply {
                action = ApkInstallReceiver.ACTION_APK_INSTALL_RESULT
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(appContext, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
            return true
        } catch (e: Exception) {
            runCatching { session?.abandon() }
            throw e
        } finally {
            runCatching { session?.close() }
        }
    }

    fun launchViaFileProviderIntent(apkFile: File): Boolean {
        return try {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(installIntent)
            true
        } catch (e: Exception) {
            _uiState.value = UpdateUiState.Error("Kurulum başlatılamadı: ${e.localizedMessage ?: "Yetki gerekli"}")
            false
        }
    }

    fun onSessionInstallSuccess() {
        _uiState.value = UpdateUiState.Idle
    }

    fun onSessionInstallAborted() {
        val current = _uiState.value
        if (current is UpdateUiState.Installing) {
            _uiState.value = UpdateUiState.ReadyToInstall(current.release, current.apkFile)
        }
    }

    fun onSessionInstallFailed(messageTr: String) {
        val current = _uiState.value
        if (current is UpdateUiState.Installing && current.apkFile.exists()) {
            // Try fallback installer once if PackageInstaller failed on custom OEM ROM
            val openedFallback = launchViaFileProviderIntent(current.apkFile)
            if (openedFallback) {
                _uiState.value = UpdateUiState.ReadyToInstall(current.release, current.apkFile)
                return
            }
        }
        _uiState.value = UpdateUiState.Error(messageTr)
    }

    private fun currentReleaseOrNull(): AppReleaseInfo? = when (val s = _uiState.value) {
        is UpdateUiState.Available -> s.release
        is UpdateUiState.Downloading -> s.release
        is UpdateUiState.AwaitingPermission -> s.release
        is UpdateUiState.Installing -> s.release
        is UpdateUiState.ReadyToInstall -> s.release
        else -> null
    }

    fun dismissDialog() {
        _uiState.value = UpdateUiState.Idle
    }

    companion object {
        fun parseReleaseJson(rawJson: String): AppReleaseInfo? {
            return runCatching {
                val obj = JsonParser.parseString(rawJson).asJsonObject
                val tag = obj.get("tag_name")?.takeIf { !it.isJsonNull }?.asString?.trim() ?: return null
                val version = tag.removePrefix("v").removePrefix("V").trim()
                if (version.isEmpty()) return null

                val title = obj.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: "Mizan $tag"
                val notes = obj.get("body")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val assets = obj.getAsJsonArray("assets") ?: return null

                var apkUrl: String? = null
                var apkName = "Mizan-$tag.apk"
                var apkSize = 0L
                for (assetEl in assets) {
                    if (!assetEl.isJsonObject) continue
                    val asset = assetEl.asJsonObject
                    val name = asset.get("name")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    val dlUrl = asset.get("browser_download_url")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.isNotBlank()) {
                        apkUrl = dlUrl
                        apkName = name
                        apkSize = asset.get("size")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
                        break
                    }
                }
                val finalUrl = apkUrl ?: return null
                AppReleaseInfo(
                    versionName = version,
                    tagName = tag,
                    title = title,
                    releaseNotes = notes,
                    apkDownloadUrl = finalUrl,
                    apkFileName = apkName,
                    apkSizeBytes = apkSize,
                )
            }.getOrNull()
        }

        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            val remoteParts = remoteVersion.removePrefix("v").removePrefix("V")
                .split('.')
                .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
            val currentParts = currentVersion.removePrefix("v").removePrefix("V")
                .split('.')
                .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }
    }
}
