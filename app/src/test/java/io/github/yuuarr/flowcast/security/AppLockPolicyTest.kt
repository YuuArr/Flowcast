package io.github.yuuarr.flowcast.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class AppLockPolicyTest {
    private val now = Instant.parse("2026-12-09T10:00:00Z")
    private val policy = AppLockPolicy(Clock.fixed(now, ZoneOffset.UTC))

    @Test fun locks_on_cold_start() = assertTrue(policy.shouldLock(enabled = true, lastUnlockedAt = null, now = now))

    @Test fun no_relock_within_60s() {
        assertFalse(policy.shouldLock(true, now.minusSeconds(59), now))
        assertFalse(policy.shouldLock(true, now.minusSeconds(59)))
    }

    @Test fun relock_after_60s() {
        assertTrue(policy.shouldLock(true, now.minusSeconds(60), now))
        assertTrue(policy.shouldLock(true, now.minusSeconds(3600)))
    }

    @Test fun disabled_never_locks() {
        assertFalse(policy.shouldLock(false, null, now))
        assertFalse(policy.shouldLock(false, now.minusSeconds(3600), now))
    }
}
