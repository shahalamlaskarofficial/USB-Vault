package com.usbvault.app

import com.usbvault.app.core.crypto.MasterLockManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterLockBackoffTest {

    @Test
    fun allowsFirstTwoAttemptsWithoutCooldown() {
        assertEquals(0L, MasterLockManager.computeBackoffDurationMs(0))
        assertEquals(0L, MasterLockManager.computeBackoffDurationMs(1))
        assertEquals(0L, MasterLockManager.computeBackoffDurationMs(2))
    }

    @Test
    fun appliesExponentialCooldownStartingAtThirdFailure() {
        val t3 = MasterLockManager.computeBackoffDurationMs(3)
        val t4 = MasterLockManager.computeBackoffDurationMs(4)
        val t5 = MasterLockManager.computeBackoffDurationMs(5)
        val t7 = MasterLockManager.computeBackoffDurationMs(7)
        assertEquals(5_000L, t3)
        assertTrue(t4 > t3)
        assertTrue(t5 > t4)
        assertEquals(300_000L, t7)
    }
}
