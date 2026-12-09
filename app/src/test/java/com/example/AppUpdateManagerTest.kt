package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.PlatformConfig
import com.example.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateManagerTest {

    @Test
    fun `applicationId remains unchanged and restricted install permission is not declared`() {
        assertEquals("com.aistudio.chatmi.rxktmq", BuildConfig.APPLICATION_ID)
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(
            "Play Store compliant build must not request REQUEST_INSTALL_PACKAGES",
            requested.contains(Manifest.permission.REQUEST_INSTALL_PACKAGES)
        )
    }

    @Test
    fun `version checking detects newer server version accurately`() {
        assertTrue(AppUpdateManager.isUpdateAvailable(installedVersionCode = 1, serverVersionCode = 2L))
        assertFalse(AppUpdateManager.isUpdateAvailable(installedVersionCode = 2, serverVersionCode = 2L))
        assertFalse(AppUpdateManager.isUpdateAvailable(installedVersionCode = 3, serverVersionCode = 2L))

        val configNewer = PlatformConfig(latestVersionCode = 5L, latestVersionName = "1.5", forceUpdate = true)
        assertTrue(configNewer.hasNewerUpdate(installedVersionCode = 1))
        assertFalse(configNewer.hasNewerUpdate(installedVersionCode = 5))
    }

    @Test
    fun `https url validation strictly rejects insecure schemes`() {
        assertTrue(AppUpdateManager.isValidHttpsUpdateUrl("https://play.google.com/store/apps/details?id=com.aistudio.chatmi.rxktmq"))
        assertTrue(AppUpdateManager.isValidHttpsUpdateUrl("https://chatmi.app/releases"))
        assertFalse(AppUpdateManager.isValidHttpsUpdateUrl("http://chatmi.app/releases"))
        assertFalse(AppUpdateManager.isValidHttpsUpdateUrl("file:///sdcard/chatmi.apk"))
        assertFalse(AppUpdateManager.isValidHttpsUpdateUrl("javascript:alert(1)"))
        assertFalse(AppUpdateManager.isValidHttpsUpdateUrl(""))
    }

    @Test
    fun `play store url builder and market intent work cleanly`() {
        val pkg = "com.aistudio.chatmi.rxktmq"
        val defaultUrl = AppUpdateManager.resolveEffectiveUpdateUrl("", pkg)
        assertEquals("https://play.google.com/store/apps/details?id=$pkg", defaultUrl)
        assertTrue(AppUpdateManager.isPlayStoreUrl(defaultUrl))
        assertEquals(pkg, AppUpdateManager.extractPlayStorePackageId(defaultUrl))
        assertNull(AppUpdateManager.extractPlayStorePackageId("https://chatmi.app/update"))

        val marketIntent = AppUpdateManager.createPlayStoreMarketIntent(pkg)
        assertEquals(Intent.ACTION_VIEW, marketIntent.action)
        assertEquals("market://details?id=$pkg", marketIntent.data.toString())

        val webIntent = AppUpdateManager.createHttpsViewIntent(defaultUrl)
        assertEquals(Intent.ACTION_VIEW, webIntent.action)
        assertEquals(defaultUrl, webIntent.data.toString())
    }
}
