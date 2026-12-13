package com.pluskey.app.adb

import org.junit.Assert.assertTrue
import org.junit.Test

class EphemeralAdbConnectionManagerTest {

    @Test
    fun explainsColorOsDisablePermissionMonitoringWhenDenied() {
        val hint = EphemeralAdbConnectionManager.buildColorOsErrorHint(
            "SecurityException: Neither user 2000 nor current process has android.permission.GRANT_RUNTIME_PERMISSIONS",
        )
        assertTrue(hint.contains("Disable permission monitoring", ignoreCase = true))
    }

    @Test
    fun preservesUnexpectedShellOutputInErrorMessage() {
        val hint = EphemeralAdbConnectionManager.buildColorOsErrorHint("Unknown package com.example")
        assertTrue(hint.contains("Unknown package com.example"))
    }
}
