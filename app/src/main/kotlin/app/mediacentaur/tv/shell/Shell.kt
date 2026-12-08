package app.mediacentaur.tv.shell

import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.net.http.SslError
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import app.mediacentaur.tv.BuildConfig
import app.mediacentaur.tv.Log

/**
 * The WebView showing the host's UI. An unpaired device is sent by the host
 * to its pairing page; a loaded page that is not the pairing page means the
 * device's session holds a player, a load that failed is no page, and a
 * page that does not declare the application's name is another server's:
 * [onPage] says which of these each finished load was ([PageLoad]), so the
 * activity can open the channel or draw its own screen for an address
 * that has no Media Centaur behind it. Two keys the WebView swallows reach the page as
 * synthetic keydowns the host's input system knows: Back as Escape (its
 * BACK action) and Menu as ContextMenu (the track menu during a viewing).
 *
 * Back leaves the app, as the platform's Back does, when the page has
 * nothing left to peel: the page calls `MediaCentaurTV.leave()` (a
 * JavaScript interface) from its main menu, and a page without the input
 * system (the pairing page, an error) leaves on the first Back. Google
 * Play's TV review requires it (TV-DB).
 *
 * The WebView dies with its activity ([destroy]). Left alive it keeps
 * loading, and reports the load to the activity that is gone: a launch
 * while the host was unreachable, left with Back, opened a channel half a
 * minute later that nothing would ever stop, and the next launch's channel
 * and that one evicted each other on the host every second (the phone,
 * 2026-12-04).
 */
class Shell(
    private val webView: WebView,
    private val onPage: (PageLoad) -> Unit,
    private val onLeave: () -> Unit,
    private val onExternalLink: (String) -> Unit,
) {
    /** Why the main frame's current load failed, if it did; set between its start and its finish. */
    private var failure: String? = null

    /** The host whose pages mean a paired player; the address of the last [load]. */
    private var host = ""

    init {
        webView.addJavascriptInterface(ShellInterface(), INTERFACE)
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        CookieManager.getInstance().setAcceptCookie(true)
        // Chromium learns transparency only from this call, never from the XML background;
        // without it the WebView paints its own base colour over the player's surface.
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            // A debug build loads against a dev host whose script has no
            // digest in its path; the WebView's cache would keep a rebuilt
            // script from landing until the entry expired. A release host
            // serves digested assets, which cache safely.
            if (BuildConfig.DEBUG) cacheMode = WebSettings.LOAD_NO_CACHE
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                failure = null
            }

            override fun onPageFinished(view: WebView, url: String) {
                Log.i("page: $url")
                CookieManager.getInstance().flush()
                val failed = failure
                view.evaluateJavascript(APPLICATION_NAME) { name ->
                    onPage(PageLoad.of(url, failed, host, name?.removeSurrounding("\"")))
                }
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                failure = error.description.toString()
                Log.w("page failed: ${request.url} — ${error.description}")
            }

            // The WebView cancels a load over a certificate it does not trust
            // and reports it finished, with a blank page and no error: an
            // address that redirects to such a site (a router's own page)
            // left a black screen with no way back to the address.
            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
                failure = "certificate not trusted"
                Log.w("page failed: ${error.url} — certificate not trusted")
            }

            // A link the user follows off the install is the device's
            // browser's: inside the app its page has no way back (Back
            // leaves the app from a page without the input system) and a
            // TV's remote cannot drive it. A redirect is not a followed link.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (!request.isForMainFrame || request.isRedirect || !request.hasGesture()) return false
                if (PageLoad.ofTheHost(url, host)) return false
                Log.i("external link: $url")
                onExternalLink(url)
                return true
            }

            // A dead renderer must not take the app (and a viewing) down: reload the page instead.
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                Log.w("page renderer gone (crashed: ${detail.didCrash()}); reloading")
                view.post { view.reload() }
                return true
            }
        }
    }

    fun load(url: String) {
        Log.i("loading $url")
        host = url
        webView.loadUrl(url)
    }

    /** Ends the WebView with its activity: the load stops and nothing it would have reported arrives. */
    fun destroy() {
        webView.stopLoading()
        webView.webViewClient = WebViewClient()
        webView.removeJavascriptInterface(INTERFACE)
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    fun back() {
        webView.evaluateJavascript(
            "document.querySelector('[phx-hook=\"InputSystem\"]') ? (${keyScript("Escape")}, 'page') : 'leave'",
        ) { result -> if (result == "\"leave\"") onLeave() }
    }

    fun menu() = key("ContextMenu")

    // Dispatched on what a real key press targets — the focused element, or
    // <body> when nothing is focused — never on the document itself: the
    // page's keyboard source reads the event's target as an element and a
    // document-targeted keydown threw before the key was seen (the Sony,
    // 2026-10-22).
    private fun key(name: String) {
        webView.evaluateJavascript(keyScript(name), null)
    }

    private fun keyScript(name: String) =
        "(document.activeElement || document.body).dispatchEvent(new KeyboardEvent('keydown', {key: '$name', bubbles: true, cancelable: true}))"

    // Called on a WebView binder thread; the activity is left on the UI thread.
    private inner class ShellInterface {
        @JavascriptInterface
        fun leave() {
            webView.post { onLeave() }
        }
    }

    private companion object {
        const val INTERFACE = "MediaCentaurTV"

        /** The application name the page declares, or null; the result arrives as JSON. */
        const val APPLICATION_NAME = "(document.querySelector('meta[name=\"application-name\"]') || {}).content || null"
    }
}
