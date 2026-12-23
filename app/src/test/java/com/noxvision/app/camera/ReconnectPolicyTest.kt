package com.noxvision.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReconnectPolicyTest {
    private val policy = ReconnectPolicy(delaysMs = listOf(1_000L, 2_000L))

    @Test
    fun aFirstConnectionThatFailsIsNotRetried() {
        assertNull(policy.onLost(0L))
    }

    @Test
    fun retriesWithGrowingDelayAndThenGivesUp() {
        policy.onLive(1_000L)
        assertEquals(1_000L, policy.onLost(60_000L))
        assertEquals(1, policy.attempt)
        assertEquals(2_000L, policy.onLost(62_000L))
        assertNull(policy.onLost(65_000L))
        assertEquals(0, policy.attempt)
    }

    @Test
    fun aLastingPictureStartsOver() {
        policy.onLive(0L)
        policy.onLost(60_000L)
        policy.onLive(62_000L)
        assertEquals(1_000L, policy.onLost(80_000L))
    }

    @Test
    fun aFlappingStreamStillGivesUp() {
        policy.onLive(0L)
        assertEquals(1_000L, policy.onLost(60_000L))
        policy.onLive(62_000L)
        assertEquals(2_000L, policy.onLost(63_000L))
        policy.onLive(66_000L)
        assertNull(policy.onLost(67_000L))
    }

    @Test
    fun disconnectingStopsRetries() {
        policy.onLive(0L)
        policy.reset()
        assertNull(policy.onLost(60_000L))
    }
}
