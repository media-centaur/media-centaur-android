package app.mediacentaur.tv

/**
 * The app's own log lines on their way to the host, which shows them in
 * its Console under the player. A device keeps a few hours of logcat and
 * the host is where a fault is read (the phone, 2026-12-04: the host's
 * journal held half the story and the phone's log was gone), so each
 * line at info and above also goes up the channel.
 *
 * Lines wait here while no channel is open: those are the ones that say
 * why. The newest [capacity] are kept and sent, oldest first, when a
 * channel takes the outbox ([attach]); from then each line is sent as it
 * is written, until the channel lets go ([detach]) or a send is refused:
 * a socket that has just closed refuses, and the line that says so waits
 * for the next channel with the rest. [now] is injected for tests.
 */
class LogOutbox(private val capacity: Int = 200, private val now: () -> Long = System::currentTimeMillis) {
    /** One line: when the device wrote it (epoch ms), its level (`info`, `warn`, `error`) and its text. */
    data class Line(val at: Long, val level: String, val text: String)

    private val waiting = ArrayDeque<Line>()
    private var send: ((Line) -> Boolean)? = null

    @Synchronized
    fun add(level: String, text: String) {
        val line = Line(now(), level, text)
        if (send?.invoke(line) == true) return
        send = null
        if (waiting.size == capacity) waiting.removeFirst()
        waiting.addLast(line)
    }

    /**
     * [send] gets every waiting line now, oldest first, and each later one
     * as it is written. It answers whether it took the line; the first it
     * refuses stays, and the outbox waits for another channel.
     */
    @Synchronized
    fun attach(send: (Line) -> Boolean) {
        while (waiting.isNotEmpty()) {
            if (!send(waiting.first())) return
            waiting.removeFirst()
        }
        this.send = send
    }

    /** Lets go of [send], unless a later channel has attached its own. */
    @Synchronized
    fun detach(send: (Line) -> Boolean) {
        if (this.send === send) this.send = null
    }
}
