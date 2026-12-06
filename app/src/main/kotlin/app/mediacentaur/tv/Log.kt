package app.mediacentaur.tv

import android.util.Log as AndroidLog

/**
 * The one tag the app's own log lines carry. libmpv's lines go under [MPV_TAG].
 * `mc-tv log` filters logcat on both. Lines at info and above also go to
 * the host ([outbox]); debug lines, which are the channel's own frames, do not.
 */
object Log {
    const val TAG = "MediaCentaur"
    const val MPV_TAG = "mpv"

    val outbox = LogOutbox()

    fun d(message: String) { AndroidLog.d(TAG, message) }
    fun i(message: String) { AndroidLog.i(TAG, message); outbox.add("info", message) }
    fun w(message: String, error: Throwable? = null) { AndroidLog.w(TAG, message, error); outbox.add("warn", message) }
    fun e(message: String, error: Throwable? = null) { AndroidLog.e(TAG, message, error); outbox.add("error", message) }
}
