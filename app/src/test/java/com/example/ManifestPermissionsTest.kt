package com.example

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Рекламные библиотеки не должны приносить в детское приложение лишние разрешения (проверяется итоговый манифест). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManifestPermissionsTest {
    @Test
    fun adSdksAddNoSensitivePermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toList()
        println("MANIFEST-PERMISSIONS " + permissions.sorted().joinToString())
        val banned = listOf("AD_ID", "LOCATION", "READ_PHONE_STATE", "GET_ACCOUNTS", "CAMERA", "CONTACTS", "BLUETOOTH")
        val found = permissions.filter { p -> banned.any { p.contains(it) } }
        assertTrue("Лишние разрешения из библиотек: $found", found.isEmpty())
    }
}
