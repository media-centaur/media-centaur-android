package app.mediacentaur.tv.bridge

import android.webkit.CookieManager
import app.mediacentaur.tv.Log
import app.mediacentaur.tv.LogOutbox
import app.mediacentaur.tv.player.Mpv
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

/**
 * The player channel: one WebSocket to the host's `/players/channel`,
 * opened with the WebView's cookies so the host admits the paired player,
 * carrying one IPC frame per text message each way. Reconnects with
 * backoff from 1 s to 30 s whenever it drops; the host's pings are answered
 * by OkHttp. The upgrade carries the device's declaration of itself
 * (`DeviceDeclaration`). Every frame is logged at debug level, without the
 * tokens of its media URLs: `>>` host to mpv, `<<` mpv to host.
 *
 * A channel runs once: from [start] until [stop], or until the host
 * replaces it ([ended]). [ChannelState] decides which socket is the
 * channel's and what each end means; this class only talks to OkHttp. An
 * ended channel has closed its [Ipc] and stopped its timer, which carries
 * the retries and the [Ipc]'s delayed sends.
 *
 * While its socket is open the channel also carries the app's own log
 * lines to the host ([LogOutbox]), as `log-message` events.
 *
 * [client] is the process's own, with the WebView's cookies; a test
 * passes one without them.
 */
class Channel(
    hostUrl: String,
    mpv: Mpv,
    private val declaration: Map<String, String>,
    private val client: OkHttpClient = processClient,
) : WebSocketListener() {
    private val url = hostUrl.replaceFirst("http", "ws").trimEnd('/') + "/players/channel"
    private val timer = Executors.newSingleThreadScheduledExecutor()
    private val ipc = Ipc(mpv, schedule = ::later)
    private val state = ChannelState<WebSocket>()

    /** This channel's hold on the app's log lines while its socket is open. */
    @Volatile private var logLines: ((LogOutbox.Line) -> Boolean)? = null

    /** True once the channel was stopped or the host replaced it; its owner opens another. */
    val ended: Boolean get() = state.ended

    fun start() = connect()

    fun stop() {
        state.stop()?.let { held ->
            if (held.opened) held.socket.close(NORMAL, "app closing") else held.socket.cancel()
        }
        release()
    }

    // The Ipc first: it waits out a frame in flight, and nothing it holds
    // schedules on the timer afterwards.
    private fun release() {
        releaseLogLines()
        ipc.close()
        timer.shutdownNow()
    }

    private fun connect() {
        state.connect {
            Log.i("channel: connecting $url")
            val request = Request.Builder().url(url).apply { declaration.forEach { (name, value) -> header(name, value) } }.build()
            client.newWebSocket(request, this)
        }
    }

    // A stop between a decision to wait and the wait itself finds the timer shut down.
    private fun later(delayMs: Long, action: () -> Unit) {
        try {
            timer.schedule(action, delayMs, TimeUnit.MILLISECONDS)
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun ended(webSocket: WebSocket, replaced: Boolean) {
        when (val closed = state.closed(webSocket, replaced)) {
            ChannelState.Closed.Stale -> Unit
            is ChannelState.Closed.Retry -> {
                ipc.sink = null
                releaseLogLines()
                Log.i("channel: retrying in ${closed.delayMs}ms")
                later(closed.delayMs) { connect() }
            }
            ChannelState.Closed.Final -> {
                Log.w("channel: the host replaced this channel with a newer one; it stays down")
                release()
            }
        }
    }

    override fun onOpen(webSocket: WebSocket, response: Response) {
        if (!state.opened(webSocket)) {
            webSocket.close(NORMAL, "stale")
            return
        }
        Log.i("channel: up")
        ipc.sink = { text ->
            Log.d("<< ${Log.withoutTokens(text.take(200))}")
            webSocket.send(text)
        }
        val send: (LogOutbox.Line) -> Boolean = { line -> webSocket.send(logMessage(line)) }
        logLines = send
        Log.outbox.attach(send)
    }

    // mpv's own `log-message` event, with the app as its prefix and the
    // device's clock on the line; the host's channel reads it as the
    // app's log rather than the session's event.
    private fun logMessage(line: LogOutbox.Line): String =
        JSONObject()
            .put("event", "log-message")
            .put("prefix", LOG_PREFIX)
            .put("level", line.level)
            .put("text", line.text)
            .put("time", line.at)
            .toString()

    private fun releaseLogLines() {
        logLines?.let(Log.outbox::detach)
        logLines = null
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        Log.d(">> ${Log.withoutTokens(text.take(200))}")
        ipc.handle(text)
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        webSocket.close(code, reason)
    }

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        Log.i("channel: closed ($code $reason)")
        ended(webSocket, replaced = reason == REPLACED)
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        Log.w("channel: failed (${response?.code ?: "no response"}) — ${t.message}")
        ended(webSocket, replaced = false)
    }

    private companion object {
        const val NORMAL = 1000

        /** The close reason of the host's eviction (`Transport.Remote.Channel`, `{1000, "replaced"}`). */
        const val REPLACED = "replaced"

        /** The `log-message` prefix the host reads as the app's own log (`Transport.Remote.Channel`). */
        const val LOG_PREFIX = "app"

        /** One client for the process: its threads and connection pool are shared by every channel. */
        val processClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .cookieJar(WebViewCookieJar())
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build()
        }
    }
}

/** OkHttp reads and writes the WebView's cookies: one jar, one identity. */
class WebViewCookieJar : CookieJar {
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val header = CookieManager.getInstance().getCookie(url.toString()) ?: return emptyList()
        return header.split(';').mapNotNull { Cookie.parse(url, it.trim()) }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val manager = CookieManager.getInstance()
        for (cookie in cookies) manager.setCookie(url.toString(), cookie.toString())
        manager.flush()
    }
}
