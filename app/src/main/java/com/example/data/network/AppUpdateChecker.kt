package com.example.data.network

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateStatus(
    val currentVersionName: String,
    val currentVersionCode: Long,
    val latestTag: String? = null,
    val apkDownloadUrl: String? = null,
    val releasePageUrl: String = DEFAULT_RELEASES_URL,
    val actionsPageUrl: String = DEFAULT_ACTIONS_URL,
    val isUpdateAvailable: Boolean = false,
    val statusMessage: String
) {
    companion object {
        const val DEFAULT_RELEASES_URL = "https://github.com/sirlegoles-sys/Scalping-Mochila/releases/latest"
        const val DEFAULT_ACTIONS_URL = "https://github.com/sirlegoles-sys/Scalping-Mochila/actions"
        const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/sirlegoles-sys/Scalping-Mochila/releases/latest"
    }
}

/**
 * Honest Android update checker against GitHub Releases.
 * IMPORTANT: Android forbids silently overwriting an installed APK without user confirmation.
 * This checks for newer tags and provides a one-tap link directly to the .apk release asset
 * (or GitHub Actions page if the repository is private).
 */
class AppUpdateChecker(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    fun currentVersion(): Pair<String, Long> {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            (info.versionName ?: "1.0") to code
        } catch (_: Exception) {
            "1.0" to 1L
        }
    }

    suspend fun checkForUpdate(): AppUpdateStatus = withContext(Dispatchers.IO) {
        val (curName, curCode) = currentVersion()
        val req = Request.Builder()
            .url(AppUpdateStatus.GITHUB_LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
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
                        val newer = (remoteCode != null && remoteCode > curCode) ||
                            (tag.isNotBlank() && !tag.equals("v$curName", ignoreCase = true) && !tag.equals(curName, ignoreCase = true))
                        AppUpdateStatus(
                            currentVersionName = curName,
                            currentVersionCode = curCode,
                            latestTag = tag.ifBlank { null },
                            apkDownloadUrl = apkUrl,
                            releasePageUrl = htmlUrl,
                            isUpdateAvailable = newer,
                            statusMessage = if (newer) {
                                "Nueva versión $tag disponible. Toca «Descargar APK» e instala encima (conserva tus datos)."
                            } else {
                                "Versión actual $curName al día (${tag.ifBlank { "sin etiqueta" }})."
                            }
                        )
                    }
                    404, 401, 403 -> AppUpdateStatus(
                        currentVersionName = curName,
                        currentVersionCode = curCode,
                        isUpdateAvailable = false,
                        statusMessage = "Repositorio privado o sin Release publicado aún (HTTP ${resp.code}). Usa «Abrir GitHub Actions» para bajar la APK más reciente."
                    )
                    else -> AppUpdateStatus(
                        currentVersionName = curName,
                        currentVersionCode = curCode,
                        isUpdateAvailable = false,
                        statusMessage = "No se pudo verificar actualización (HTTP ${resp.code})."
                    )
                }
            }
        } catch (e: Exception) {
            AppUpdateStatus(
                currentVersionName = curName,
                currentVersionCode = curCode,
                isUpdateAvailable = false,
                statusMessage = "Sin conexión al consultar GitHub (${e.javaClass.simpleName})."
            )
        }
    }

    private fun extractBuildNumber(tag: String): Long? {
        val digits = Regex("(\\d+)").findAll(tag).mapNotNull { it.value.toLongOrNull() }.toList()
        return digits.lastOrNull()
    }
}
