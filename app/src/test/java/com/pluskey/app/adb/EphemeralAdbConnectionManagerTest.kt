package com.pluskey.app.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EphemeralAdbConnectionManagerTest {

    @Test
    fun createsTemporaryRsaCertificateWithoutCrashing() {
        val manager = EphemeralAdbConnectionManager.create()
        assertNotNull(manager)
    }

    @Test
    fun normalizesIpv4AndFallsBackToLoopbackForIpv6() {
        assertEquals("192.168.1.42", EphemeralAdbConnectionManager.normalizeHost("192.168.1.42"))
        assertEquals("127.0.0.1", EphemeralAdbConnectionManager.normalizeHost("fe80::1%wlan0"))
        assertEquals("127.0.0.1", EphemeralAdbConnectionManager.normalizeHost(""))
    }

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
