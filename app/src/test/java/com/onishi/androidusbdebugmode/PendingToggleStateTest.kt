package com.onishi.androidusbdebugmode

import org.junit.Assert.assertEquals
import org.junit.Test

class PendingToggleStateTest {
    private var now = 0L
    private val state = PendingToggleState(timeoutMillis = 1_000L, clock = { now })

    @Test
    fun `resolve returns observed value when nothing is pending`() {
        assertEquals(true, state.resolve(observed = true))
        assertEquals(false, state.resolve(observed = false))
    }

    @Test
    fun `resolve keeps target while observed value lags behind`() {
        state.start(target = false)
        now = 500L

        assertEquals(false, state.resolve(observed = true))
    }

    @Test
    fun `resolve follows observed value once it matches target`() {
        state.start(target = true)
        assertEquals(true, state.resolve(observed = true))

        now = 100L
        assertEquals(false, state.resolve(observed = false))
    }

    @Test
    fun `resolve falls back to observed value after timeout`() {
        state.start(target = true)
        now = 1_000L

        assertEquals(false, state.resolve(observed = false))
    }

    @Test
    fun `clear drops pending target`() {
        state.start(target = true)
        state.clear()

        assertEquals(false, state.resolve(observed = false))
    }
}
