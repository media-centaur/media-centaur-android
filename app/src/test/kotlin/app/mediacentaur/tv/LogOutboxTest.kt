package app.mediacentaur.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class LogOutboxTest {
    private var clock = 1_000L
    private val outbox = LogOutbox(capacity = 3, now = { clock })
    private val sent = mutableListOf<LogOutbox.Line>()
    private var open = true
    private val send: (LogOutbox.Line) -> Boolean = { line -> open.also { if (it) sent += line } }

    @Test
    fun `lines written with no channel wait, and go oldest first when one attaches`() {
        outbox.add("info", "loading")
        clock = 2_000
        outbox.add("warn", "page failed")
        outbox.attach(send)

        assertEquals(
            listOf(LogOutbox.Line(1_000, "info", "loading"), LogOutbox.Line(2_000, "warn", "page failed")),
            sent,
        )
    }

    @Test
    fun `an attached channel gets each line as it is written, once`() {
        outbox.attach(send)
        outbox.add("info", "channel: up")
        outbox.detach(send)
        outbox.attach(send)

        assertEquals(listOf("channel: up"), sent.map { it.text })
    }

    @Test
    fun `only the newest lines are kept while waiting`() {
        for (number in 1..5) outbox.add("info", "line $number")
        outbox.attach(send)

        assertEquals(listOf("line 3", "line 4", "line 5"), sent.map { it.text })
    }

    @Test
    fun `after a channel lets go, lines wait for the next one`() {
        outbox.attach(send)
        outbox.detach(send)
        outbox.add("info", "channel: closed")
        assertEquals(emptyList<LogOutbox.Line>(), sent)

        outbox.attach(send)
        assertEquals(listOf("channel: closed"), sent.map { it.text })
    }

    @Test
    fun `a channel that has gone does not take the outbox from its successor`() {
        val later = mutableListOf<LogOutbox.Line>()
        val laterSend: (LogOutbox.Line) -> Boolean = { later.add(it) }
        outbox.attach(send)
        outbox.attach(laterSend)
        outbox.detach(send)
        outbox.add("info", "line")

        assertEquals(listOf("line"), later.map { it.text })
    }

    @Test
    fun `a line the channel refuses waits for the next channel - the socket had closed`() {
        outbox.attach(send)
        open = false
        outbox.add("info", "channel: closed")
        outbox.add("warn", "channel: failed")
        assertEquals(emptyList<LogOutbox.Line>(), sent)

        open = true
        outbox.attach(send)
        assertEquals(listOf("channel: closed", "channel: failed"), sent.map { it.text })
    }

    @Test
    fun `a channel that refuses a waiting line takes none after it`() {
        outbox.add("info", "one")
        open = false
        outbox.attach(send)
        open = true
        outbox.add("info", "two")
        assertEquals(emptyList<LogOutbox.Line>(), sent)

        outbox.attach(send)
        assertEquals(listOf("one", "two"), sent.map { it.text })
    }
}
