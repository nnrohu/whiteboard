package com.chalkmate.app

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import android.os.Build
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
    fun manifestAllowsOnlyApprovedPermissionsAndScopesFileProviderToExports() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val allowed = setOf(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE,
            Manifest.permission.WAKE_LOCK,
            Manifest.permission.RECEIVE_BOOT_COMPLETED,
            Manifest.permission.FOREGROUND_SERVICE,
            "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        val disallowed = requested - allowed
        assertTrue(disallowed.isEmpty(), "Unexpected permission(s) in manifest (ADR 0015): $disallowed")
        assertFalse(
            Manifest.permission.READ_EXTERNAL_STORAGE in requested,
            "App must not request READ_EXTERNAL_STORAGE permission",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertFalse(
                Manifest.permission.READ_MEDIA_IMAGES in requested,
                "App must not request READ_MEDIA_IMAGES permission",
            )
        } else {
            assertFalse(
                "android.permission.READ_MEDIA_IMAGES" in requested,
                "App must not request READ_MEDIA_IMAGES permission",
            )
        }
        assertFalse(Manifest.permission.CAMERA in requested, "App must not request CAMERA permission")
        assertFalse(Manifest.permission.RECORD_AUDIO in requested, "App must not request RECORD_AUDIO permission")

        val authority = fileProviderAuthority(context.packageName)
        val providerInfo = pm.resolveContentProvider(authority, 0)
        assertNotNull(providerInfo, "Expected FileProvider registered for $authority")
        assertEquals("androidx.core.content.FileProvider", providerInfo.name)
        assertFalse(providerInfo.exported, "FileProvider must not be exported")
        assertTrue(providerInfo.grantUriPermissions, "FileProvider must grant temporary URI permissions")

        val entries = mutableListOf<Triple<String, String?, String?>>()
        context.resources.getXml(R.xml.file_paths).use { parser ->
            var event = parser.eventType
            while (event != XmlResourceParser.END_DOCUMENT) {
                if (event == XmlResourceParser.START_TAG && parser.name != "paths") {
                    entries += Triple(
                        parser.name,
                        parser.getAttributeValue(null, "name"),
                        parser.getAttributeValue(null, "path"),
                    )
                }
                event = parser.next()
            }
        }
        assertEquals(listOf(Triple<String, String?, String?>("cache-path", "exports", "exports/")), entries)
        assertEquals(
            0,
            context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP,
            "Cloud Auto Backup must stay disabled so lesson data leaves device only via .chalkmate export (T10)",
        )
    }
}
