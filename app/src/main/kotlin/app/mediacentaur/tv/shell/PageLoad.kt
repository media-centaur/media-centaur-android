package app.mediacentaur.tv.shell

import java.net.URI

/**
 * What a finished page load says about the device. The WebView reports a
 * load as finished whether it reached the host or not, under the address
 * it asked for: a load that failed shows the browser's error page, which
 * is nobody's pairing, and the app draws its own screen over it
 * ([Unreachable]). A loaded page of the host that is not its pairing page
 * means the device's session holds a player ([Paired]). Anything else,
 * the pairing page or a page of another site a link led to, is a page to
 * show and nothing more ([Unpaired]).
 */
sealed interface PageLoad {
    /** The load failed; [reason] is the WebView's own description of why. */
    data class Unreachable(val reason: String) : PageLoad

    data object Paired : PageLoad

    data object Unpaired : PageLoad

    companion object {
        /** [url] finished loading for a device whose host is [host]; [failure] is the main frame's error, if it had one. */
        fun of(url: String, failure: String?, host: String): PageLoad {
            if (failure != null) return Unreachable(failure)
            val page = parse(url) ?: return Unpaired
            val home = parse(host) ?: return Unpaired
            val ofTheHost = page.scheme == home.scheme && page.authority == home.authority
            return if (ofTheHost && page.path != "/pair") Paired else Unpaired
        }

        private fun parse(url: String): URI? =
            try { URI(url).takeIf { it.authority != null } } catch (_: Exception) { null }
    }
}
