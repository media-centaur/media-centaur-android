package app.mediacentaur.tv.bridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelStateTest {
    private val state = ChannelState<String>()

    @Test
    fun `a connect takes a socket, and none follows while it is current`() {
        assertTrue(state.connect { "one" })
        assertFalse(state.connect { error("a second socket was opened") })
    }

    @Test
    fun `the current socket opens`() {
        state.connect { "one" }
        assertTrue(state.opened("one"))
    }

    @Test
    fun `a drop is followed by a retry, each later than the last, and an open starts the delays over`() {
        state.connect { "one" }
        assertEquals(ChannelState.Closed.Retry(1_000), state.closed("one", replaced = false))
        state.connect { "two" }
        assertEquals(ChannelState.Closed.Retry(2_000), state.closed("two", replaced = false))
        state.connect { "three" }
        state.opened("three")
        assertEquals(ChannelState.Closed.Retry(1_000), state.closed("three", replaced = false))
    }

    @Test
    fun `a socket reports its end once - a second report schedules nothing`() {
        state.connect { "one" }
        state.closed("one", replaced = false)
        assertEquals(ChannelState.Closed.Stale, state.closed("one", replaced = false))
    }

    @Test
    fun `the end of a socket that is not the current one changes nothing`() {
        state.connect { "one" }
        state.closed("one", replaced = false)
        state.connect { "two" }
        assertEquals(ChannelState.Closed.Stale, state.closed("one", replaced = false))
        assertTrue(state.opened("two"))
    }

    @Test
    fun `a channel the host replaced has ended - no retry, no further connect`() {
        state.connect { "one" }
        state.opened("one")
        assertEquals(ChannelState.Closed.Final, state.closed("one", replaced = true))
        assertTrue(state.ended)
        assertFalse(state.connect { error("connected after the end") })
    }

    @Test
    fun `a stop closes an open socket`() {
        state.connect { "one" }
        state.opened("one")
        assertEquals(ChannelState.Held("one", opened = true), state.stop())
    }

    @Test
    fun `a stop cancels a socket that has not opened, and its late open is refused`() {
        state.connect { "one" }
        assertEquals(ChannelState.Held("one", opened = false), state.stop())
        assertFalse(state.opened("one"))
    }

    @Test
    fun `after a stop nothing connects and no end schedules a retry`() {
        state.connect { "one" }
        state.stop()
        assertEquals(ChannelState.Closed.Stale, state.closed("one", replaced = false))
        assertFalse(state.connect { error("connected after a stop") })
        assertNull(state.stop())
    }
}
