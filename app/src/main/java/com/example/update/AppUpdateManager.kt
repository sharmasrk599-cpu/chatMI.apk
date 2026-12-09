package com.example.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import java.net.URI
import java.util.Locale

enum class UpdateErrorType {
    NO_INTERNET,
    INVALID_URL,
    LAUNCH_FAILED
}

data class UpdateLaunchError(
    val errorType: UpdateErrorType,
    val messageEn: String,
    val messageHi: String
)

/**
 * Google Play Store-compliant update helper.
 * Checks server release version codes against the installed app version and launches the official
 * Google Play Store listing (or Admin's verified HTTPS release page) via standard Android intents
 * without requesting restricted permissions or installing external APKs directly.
 */
object AppUpdateManager {

    fun isUpdateAvailable(installedVersionCode: Int, serverVersionCode: Long): Boolean {
        return serverVersionCode > installedVersionCode.toLong()
    }

    fun buildPlayStoreWebUrl(packageName: String): String {
        return "https://play.google.com/store/apps/details?id=${packageName.trim()}"
    }

    fun resolveEffectiveUpdateUrl(configuredUrl: String, packageName: String): String {
        val clean = configuredUrl.trim()
        return clean.ifBlank { buildPlayStoreWebUrl(packageName) }
    }

    fun isPlayStoreUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isBlank()) return false
        return runCatching {
            val host = URI(clean).host?.lowercase(Locale.US).orEmpty()
            host == "play.google.com" || host == "market.android.com"
        }.getOrDefault(false)
    }

    fun isValidHttpsUpdateUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isBlank()) return false
        return runCatching {
            val parsed = URI(clean)
            val scheme = parsed.scheme?.lowercase(Locale.US)
            val host = parsed.host
            scheme == "https" && !host.isNullOrBlank() && host.contains('.')
        }.getOrDefault(false)
    }

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun extractPlayStorePackageId(url: String): String? {
        if (!isPlayStoreUrl(url)) return null
        return runCatching {
            Uri.parse(url.trim()).getQueryParameter("id")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun createPlayStoreMarketIntent(packageId: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${packageId.trim()}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createHttpsViewIntent(httpsUrl: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(httpsUrl.trim())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Opens Google Play Store directly for 1-tap updates (or falls back to browser HTTPS URL).
     */
    fun launchPlayStoreOrHttpsUpdate(
        context: Context,
        configuredUrl: String
    ): Result<Unit> {
        val targetUrl = resolveEffectiveUpdateUrl(configuredUrl, context.packageName)
        if (!isValidHttpsUpdateUrl(targetUrl)) {
            return Result.failure(
                IllegalArgumentException("Only secure HTTPS update links are allowed.")
            )
        }
        if (!isNetworkConnected(context)) {
            return Result.failure(
                IllegalStateException("NO_INTERNET")
            )
        }

        val playId = extractPlayStorePackageId(targetUrl)
        if (!playId.isNullOrBlank()) {
            val launchedMarket = runCatching {
                context.startActivity(createPlayStoreMarketIntent(playId))
            }.isSuccess
            if (launchedMarket) return Result.success(Unit)
        }

        return runCatching {
            context.startActivity(createHttpsViewIntent(targetUrl))
        }.recoverCatching { err ->
            if (err is ActivityNotFoundException) {
                throw IllegalStateException("No browser or Play Store app available to open update link.")
            }
            throw err
        }
    }
}
