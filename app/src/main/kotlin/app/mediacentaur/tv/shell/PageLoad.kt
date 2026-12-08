package app.mediacentaur.tv.shell

import java.net.URI

/**
 * What a finished page load says about the device. The WebView reports a
 * load as finished whether it reached the host or not, under the address
 * it asked for: a load that failed shows the browser's error page, which
 * is nobody's pairing, and the app draws its own screen over it
 * ([Unreachable]). A page that loaded is the install's only when it
 * declares the application's name, as every page of the host does
 * (`<meta name="application-name">` in its root layout and its error
 * pages): a mistyped address can reach another web server, whose page the
 * app replaces with its own screen too ([NotMediaCentaur]). A page of
 * the host that is not its pairing page means the device's session holds
 * a player ([Paired]); the pairing page, or a page of another install, is
 * a page to show and nothing more ([Unpaired]).
 */
sealed interface PageLoad {
    /** The load failed; [reason] is the WebView's own description of why. */
    data class Unreachable(val reason: String) : PageLoad

    /** A page loaded, and it is not a page of a Media Centaur install. */
    data object NotMediaCentaur : PageLoad

    data object Paired : PageLoad

    data object Unpaired : PageLoad

    companion object {
        /** The name every page of an install declares. */
        const val APPLICATION = "Media Centaur"

        /**
         * [url] finished loading for a device whose host is [host]; [failure] is the main
         * frame's error, if it had one, and [application] the name the page declares, if any.
         */
        fun of(url: String, failure: String?, host: String, application: String?): PageLoad {
            if (failure != null) return Unreachable(failure)
            if (application != APPLICATION) return NotMediaCentaur
            if (!ofTheHost(url, host)) return Unpaired
            return if (parse(url)?.path != "/pair") Paired else Unpaired
        }

        /** Whether [url] is a page of the install at [host]: same scheme, address and port. */
        fun ofTheHost(url: String, host: String): Boolean {
            val page = parse(url) ?: return false
            val home = parse(host) ?: return false
            return page.scheme == home.scheme && page.authority == home.authority
        }

        private fun parse(url: String): URI? =
            try { URI(url).takeIf { it.authority != null } } catch (_: Exception) { null }
    }
}
