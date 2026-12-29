package com.example.data.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateStatus(
    val currentVersionName: String,
    val currentVersionCode: Long,
    val latestTag: String? = null,
    val apkDownloadUrl: String? = null,
    val releasePageUrl: String = DEFAULT_RELEASES_URL,
    val actionsPageUrl: String = DEFAULT_ACTIONS_URL,
    val isUpdateAvailable: Boolean = false,
    val statusMessage: String,
    val requiresPublicOrToken: Boolean = false
) {
    companion object {
        const val DEFAULT_RELEASES_URL = "https://github.com/sirlegoles-sys/Scalping-Mochila/releases/latest"
        const val DEFAULT_ACTIONS_URL = "https://github.com/sirlegoles-sys/Scalping-Mochila/actions"
        const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/sirlegoles-sys/Scalping-Mochila/releases/latest"
    }
}

sealed class ApkInstallResult {
    data class InstallerLaunched(val fileBytes: Long, val tag: String?) : ApkInstallResult()
    data class PermissionNeeded(val message: String) : ApkInstallResult()
    data class Failed(val message: String) : ApkInstallResult()
}

/**
 * Real in-app APK updater against GitHub Releases.
 * - Checks latest release tag & .apk asset URL directly.
 * - Downloads the .apk inside the app with live progress (no browser, no ZIP!).
 * - Validates APK magic header (PK) and launches Android's native 1-tap Update dialog via FileProvider.
 * - Tracks lastUpdateTime so once installed it won't keep nagging for the same tag.
 *
 * NOTE: Android OS forbids silently installing updates with zero user tap (Play Store privilege only).
 */
class AppUpdateChecker(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val prefs = context.getSharedPreferences("scalping_mochila_prefs", Context.MODE_PRIVATE)

    private fun packageInfoSafe() = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
    } catch (_: Exception) {
        null
    }

    fun currentVersion(): Pair<String, Long> {
        val info = packageInfoSafe() ?: return "1.0" to 1L
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        return (info.versionName ?: "1.0") to code
    }

    private fun reconcileInstalledTag() {
        val info = packageInfoSafe() ?: return
        val pendingTag = prefs.getString("pending_update_tag", null) ?: return
        val pendingAt = prefs.getLong("pending_update_requested_at", 0L)
        if (pendingAt > 0L && info.lastUpdateTime > pendingAt) {
            prefs.edit()
                .putString("last_installed_tag", pendingTag)
                .remove("pending_update_tag")
                .remove("pending_update_requested_at")
                .apply()
        }
    }

    suspend fun checkForUpdate(): AppUpdateStatus = withContext(Dispatchers.IO) {
        reconcileInstalledTag()
        val (curName, curCode) = currentVersion()
        val installedTag = prefs.getString("last_installed_tag", null)
        val req = Request.Builder()
            .url(AppUpdateStatus.GITHUB_LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "ScalpingMochilaAndroid/$curName")
            .get()
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    200 -> {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val tag = json.optString("tag_name", "").trim()
                        val htmlUrl = json.optString("html_url", AppUpdateStatus.DEFAULT_RELEASES_URL)
                        val assets = json.optJSONArray("assets")
                        var apkUrl: String? = null
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                val name = asset.optString("name", "")
                                if (name.endsWith(".apk", ignoreCase = true)) {
                                    apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                                    break
                                }
                            }
                        }
                        val remoteCode = extractBuildNumber(tag)
                        val prefCode = installedTag?.let { extractBuildNumber(it) } ?: 0L
                        val installedCode = maxOf(curCode, prefCode)
                        val displayCurrentVersion = if (curCode >= prefCode && curCode > 1L) {
                            "v$curName"
                        } else {
                            installedTag ?: "v$curName"
                        }
                        val newer = when {
                            tag.isBlank() || apkUrl == null -> false
                            remoteCode != null -> remoteCode > installedCode
                            installedTag != null && tag.equals(installedTag, ignoreCase = true) -> false
                            else -> !tag.equals("v$curName", ignoreCase = true) && !tag.equals(curName, ignoreCase = true)
                        }
                        AppUpdateStatus(
                            currentVersionName = displayCurrentVersion,
                            currentVersionCode = installedCode,
                            latestTag = tag.ifBlank { null },
                            apkDownloadUrl = apkUrl,
                            releasePageUrl = htmlUrl,
                            isUpdateAvailable = newer,
                            statusMessage = when {
                                newer -> "Instalada: $displayCurrentVersion · Nueva versión $tag lista. Toca «Actualizar ahora» para instalar encima sin perder datos."
                                apkUrl == null -> "Instalada: $displayCurrentVersion · Release $tag encontrado, sin .apk adjunto aún."
                                else -> "App al día ($displayCurrentVersion)."
                            },
                            requiresPublicOrToken = false
                        )
                    }
                    404, 401, 403 -> AppUpdateStatus(
                        currentVersionName = installedTag ?: curName,
                        currentVersionCode = curCode,
                        isUpdateAvailable = false,
                        requiresPublicOrToken = true,
                        statusMessage = "Tu repo en GitHub sigue privado (🔒 HTTP ${resp.code}). Pásalo a Público una sola vez para que la app se actualice sola aquí adentro, o usa «Abrir Releases» en Brave."
                    )
                    else -> AppUpdateStatus(
                        currentVersionName = installedTag ?: curName,
                        currentVersionCode = curCode,
                        isUpdateAvailable = false,
                        statusMessage = "No se pudo verificar actualización (HTTP ${resp.code})."
                    )
                }
            }
        } catch (e: Exception) {
            AppUpdateStatus(
                currentVersionName = installedTag ?: curName,
                currentVersionCode = curCode,
                isUpdateAvailable = false,
                statusMessage = "Sin conexión al consultar GitHub (${e.javaClass.simpleName})."
            )
        }
    }

    suspend fun downloadAndInstallApk(
        apkUrl: String,
        tag: String?,
        onProgress: (Int) -> Unit
    ): ApkInstallResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                runCatching { context.startActivity(intent) }
            }
            return@withContext ApkInstallResult.PermissionNeeded(
                "Activa «Permitir desde esta fuente» para Scalping Mochila (solo una vez) y vuelve a tocar «Actualizar ahora»."
            )
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "scalping-mochila-update.apk")
        if (apkFile.exists()) apkFile.delete()

        val req = Request.Builder()
            .url(apkUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "ScalpingMochilaAndroid")
            .get()
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApkInstallResult.Failed("Descarga rechazada (HTTP ${resp.code}). Verifica que el repo esté público.")
                }
                val body = resp.body ?: return@withContext ApkInstallResult.Failed("Respuesta vacía del servidor.")
                val totalLen = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val effectiveTotal = if (totalLen > 0L) totalLen else 25_000_000L
                            val maxCap = if (totalLen > 0L) 100 else 95
                            val pct = ((downloaded * 100L) / effectiveTotal).toInt().coerceIn(1, maxCap)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                        onProgress(100)
                        output.flush()
                    }
                }

                // Validate real APK (ZIP header PK\x03\x04 and > 1 MB)
                val header = ByteArray(2)
                val headerOk = apkFile.length() > 1_000_000L && apkFile.inputStream().use {
                    it.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
                }
                if (!headerOk) {
                    apkFile.delete()
                    return@withContext ApkInstallResult.Failed("El archivo bajado no es un APK válido (puede ser página de login de repo privado).")
                }

                if (!tag.isNullOrBlank()) {
                    prefs.edit()
                        .putString("pending_update_tag", tag)
                        .putLong("pending_update_requested_at", System.currentTimeMillis())
                        .apply()
                }

                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(installIntent)
                }
                ApkInstallResult.InstallerLaunched(downloaded, tag)
            }
        } catch (e: Exception) {
            ApkInstallResult.Failed("Error descargando APK: ${e.javaClass.simpleName}.")
        }
    }

    private fun extractBuildNumber(tag: String): Long? {
        val digits = Regex("(\\d+)").findAll(tag).mapNotNull { it.value.toLongOrNull() }.toList()
        return digits.lastOrNull()
    }
}
