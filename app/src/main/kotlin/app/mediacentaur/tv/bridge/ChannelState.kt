package app.mediacentaur.tv.bridge

/**
 * Which socket is the channel's, and whether the channel still runs. A
 * channel holds one socket at a time: a connect is refused while one is
 * current, and what any other socket reports is stale and changes nothing.
 * A drop is followed by one retry, after a growing delay ([Backoff]).
 *
 * Two ends are final. A [stop] ends the channel with its owner; the socket
 * it held is closed when it had opened and cancelled when it had not, since
 * a close asked of a connecting socket is sent only after the connection is
 * made, and the host would take that connection for the player's new
 * channel. And a close the host names `replaced` means a newer connection
 * holds this player (`Plugs.PlayerChannel` on the host evicts the older
 * channel): reconnecting would evict that one in turn, and the two would
 * cut each other off every second for as long as both lived (the phone,
 * 2026-12-04). The channel's owner opens a new channel when it next has
 * reason to.
 *
 * [S] is the socket; tests use a string.
 */
class ChannelState<S : Any>(private val backoff: Backoff = Backoff()) {
    /** What the end of a socket means for the channel. */
    sealed interface Closed {
        /** Not the channel's socket, or the channel has ended: nothing follows. */
        data object Stale : Closed

        /** The channel's socket dropped: connect again after [delayMs]. */
        data class Retry(val delayMs: Long) : Closed

        /** The host replaced this channel: it has ended. */
        data object Final : Closed
    }

    /** The socket a stopped channel held, and whether it had opened. */
    data class Held<S>(val socket: S, val opened: Boolean)

    private var current: S? = null
    private var opened = false

    @get:Synchronized
    var ended = false
        private set

    /** Opens a socket with [open] and makes it the channel's; false, opening none, while one is current or after the end. */
    @Synchronized
    fun connect(open: () -> S): Boolean {
        if (ended || current != null) return false
        current = open()
        opened = false
        return true
    }

    /** [socket] opened; false when it is not the channel's, and the caller closes it. */
    @Synchronized
    fun opened(socket: S): Boolean {
        if (ended || socket != current) return false
        opened = true
        backoff.reset()
        return true
    }

    /** [socket] closed or failed. */
    @Synchronized
    fun closed(socket: S, replaced: Boolean): Closed {
        if (ended || socket != current) return Closed.Stale
        current = null
        opened = false
        if (replaced) {
            ended = true
            return Closed.Final
        }
        return Closed.Retry(backoff.next())
    }

    /** Ends the channel; the socket it held, if any, is the caller's to end. */
    @Synchronized
    fun stop(): Held<S>? {
        ended = true
        val socket = current ?: return null
        current = null
        return Held(socket, opened)
    }
}
