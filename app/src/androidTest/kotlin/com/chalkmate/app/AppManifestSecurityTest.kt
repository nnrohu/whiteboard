package com.chalkmate.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.app.pdf.fileProviderAuthority
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class AppManifestSecurityTest {
    @Test
    fun manifestOmitsInternetAndExportsFileProviderFalseWithGrantPermissions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(Manifest.permission.INTERNET in requested, "App must not request INTERNET permission")

        val authority = fileProviderAuthority(context.packageName)
        val providerInfo = pm.resolveContentProvider(authority, 0)
        assertNotNull(providerInfo, "Expected FileProvider registered for $authority")
        assertEquals("androidx.core.content.FileProvider", providerInfo.name)
        assertFalse(providerInfo.exported, "FileProvider must not be exported")
        assertTrue(providerInfo.grantUriPermissions, "FileProvider must grant temporary URI permissions")
    }
}
