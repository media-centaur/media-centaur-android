package app.mediacentaur.tv.shell

import java.net.URI

/**
 * What a finished page load says about the device. The WebView reports a
 * load as finished whether it reached the host or not, under the address
 * it asked for: a load that failed shows the browser's error page, which
 * is nobody's pairing. A loaded page of the host that is not its pairing
 * page means the device's session holds a player.
 */
object PageLoad {
    fun paired(url: String, failed: Boolean): Boolean {
        if (failed) return false
        val path = try { URI(url).path } catch (_: Exception) { null } ?: return false
        return path != "/pair"
    }
}
