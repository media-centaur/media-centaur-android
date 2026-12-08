package app.mediacentaur.tv.bridge

import app.mediacentaur.tv.Log
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * The channel against a real WebSocket server on this machine: what the
 * host sees of it, and what it does when the host closes it. The
 * decisions themselves are [ChannelStateTest]'s; these hold the wiring
 * between OkHttp's callbacks and those decisions.
 */
class ChannelTest {
    /** The host's end of each socket the app opens. */
    private class HostSide : WebSocketListener() {
        val sockets = LinkedBlockingQueue<WebSocket>()
        val frames = LinkedBlockingQueue<JSONObject>()
        val closes = LinkedBlockingQueue<Pair<Int, String>>()

        override fun onOpen(webSocket: WebSocket, response: Response) { sockets += webSocket }
        override fun onMessage(webSocket: WebSocket, text: String) { frames += JSONObject(text) }
        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            closes += code to reason
            webSocket.close(code, reason)
        }

        fun socket(): WebSocket = checkNotNull(sockets.poll(WAIT_S, TimeUnit.SECONDS)) { "the app opened no socket" }

        /** The next frame [matches] accepts, passing over the others. */
        fun frame(matches: (JSONObject) -> Boolean): JSONObject {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_S)
            while (true) {
                val frame = checkNotNull(frames.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)) { "no such frame arrived" }
                if (matches(frame)) return frame
            }
        }
    }

    private val server = MockWebServer()
    private val host = HostSide()
    private val mpv = FakeMpv()
    private val client = OkHttpClient()
    private lateinit var channel: Channel

    @Before
    fun startServer() {
        server.start()
    }

    @After
    fun stopAll() {
        if (::channel.isInitialized) channel.stop()
        server.close()
        client.dispatcher.executorService.shutdown()
    }

    /** Starts the channel; the host admits [admissions] connections. */
    private fun start(admissions: Int = 1) {
        repeat(admissions) { server.enqueue(MockResponse.Builder().webSocketUpgrade(host).build()) }
        channel = Channel(server.url("/").toString(), mpv, mapOf("x-media-centaur-app-version" to "1.2.3"), client)
        channel.start()
    }

    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_S)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "never happened: $what" }
            Thread.sleep(10)
        }
    }

    @Test
    fun `the channel opens at the players path and declares the device`() {
        start()

        val request = checkNotNull(server.takeRequest(WAIT_S, TimeUnit.SECONDS))
        assertEquals("/players/channel", request.target)
        assertEquals("1.2.3", request.headers["x-media-centaur-app-version"])
    }

    @Test
    fun `a command from the host reaches mpv and its reply comes back`() {
        start()

        host.socket().send("""{"command":["set_property","pause",true],"request_id":7}""")

        val reply = host.frame { it.optInt("request_id") == 7 }
        assertEquals("success", reply.getString("error"))
        assertEquals(listOf<Pair<String, Any>>("pause" to true), mpv.set)
    }

    @Test
    fun `a line the app logged before the channel opened reaches the host`() {
        Log.w("a line written while no channel was open")
        start()

        val line = host.frame { it.optString("text") == "a line written while no channel was open" }
        assertEquals("log-message", line.getString("event"))
        assertEquals("app", line.getString("prefix"))
        assertEquals("warn", line.getString("level"))
    }

    @Test
    fun `a channel the host drops connects again`() {
        start(admissions = 2)

        host.socket().close(1001, "going away")

        assertNotNull(host.socket())
        assertFalse(channel.ended)
    }

    // The phone, 2026-12-04: two channels for one player each reconnected
    // when the host evicted it for the other, once a second.
    @Test
    fun `a channel the host replaced stays down`() {
        start(admissions = 2)

        host.socket().close(1000, "replaced")

        await("the channel ended") { channel.ended }
        Thread.sleep(FIRST_RETRY_MS + 500)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a stopped channel closes its socket`() {
        start()
        // The app's end is open once its log lines arrive; a stop before
        // that cancels the connection instead of closing it.
        host.frame { it.optString("event") == "log-message" }

        channel.stop()

        assertEquals(1000 to "app closing", host.closes.poll(WAIT_S, TimeUnit.SECONDS))
        assertTrue(channel.ended)
    }

    private companion object {
        const val WAIT_S = 5L

        /** The first delay of [Backoff]. */
        const val FIRST_RETRY_MS = 1000L
    }
}
