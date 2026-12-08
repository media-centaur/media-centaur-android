package app.mediacentaur.tv.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class PageLoadTest {
    private val host = "http://192.168.1.5:2160"

    private fun loaded(url: String, failure: String? = null, application: String? = "Media Centaur") =
        PageLoad.of(url, failure, host, application)

    @Test
    fun aLoadedPageOfTheHostIsAPairedPlayers() {
        assertEquals(PageLoad.Paired, loaded("http://192.168.1.5:2160/"))
        assertEquals(PageLoad.Paired, loaded("http://192.168.1.5:2160/settings?section=players"))
    }

    @Test
    fun thePairingPageIsAnUnpairedDevices() {
        assertEquals(PageLoad.Unpaired, loaded("http://192.168.1.5:2160/pair"))
        assertEquals(PageLoad.Unpaired, loaded("http://192.168.1.5:2160/pair?name=tv"))
    }

    // The WebView reports a failed load as finished, under the address it
    // could not reach: the browser's error page is nobody's pairing.
    @Test
    fun aLoadThatFailedIsNoPageAndSaysWhy() {
        assertEquals(
            PageLoad.Unreachable("net::ERR_ADDRESS_UNREACHABLE"),
            loaded("http://192.168.1.5:2160/", failure = "net::ERR_ADDRESS_UNREACHABLE"),
        )
    }

    // A mistyped address can reach some other web server, a router's page
    // or another program's: its page loads without error, and only the
    // name the install's pages declare tells it from Media Centaur.
    @Test
    fun aPageThatDoesNotDeclareMediaCentaurIsNotTheInstall() {
        assertEquals(PageLoad.NotMediaCentaur, loaded("http://192.168.1.5:2160/", application = null))
        assertEquals(PageLoad.NotMediaCentaur, loaded("http://192.168.1.5:2160/pair", application = "Router"))
        assertEquals(PageLoad.NotMediaCentaur, loaded("http://192.168.1.1/login", application = null))
        assertEquals(PageLoad.NotMediaCentaur, loaded("about:blank", application = null))
    }

    // A failed load has no page to declare anything.
    @Test
    fun aFailedLoadIsUnreachableWhateverItDeclares() {
        assertEquals(PageLoad.Unreachable("timed out"), loaded("http://192.168.1.5:2160/", failure = "timed out", application = null))
    }

    // Another install's page, reached by a redirect, says nothing about
    // this device's pairing with its own.
    @Test
    fun aPageOfAnotherInstallIsNotThePairedPlayers() {
        assertEquals(PageLoad.Unpaired, loaded("http://192.168.1.5:4003/"))
    }

    // What a tapped link leads to: the host's own pages stay in the app,
    // anything else is the device's browser's.
    @Test
    fun aLinkIsTheHostsOnlyAtItsSchemeAddressAndPort() {
        assertEquals(true, PageLoad.ofTheHost("http://192.168.1.5:2160/library", host))
        assertEquals(false, PageLoad.ofTheHost("https://192.168.1.5:2160/library", host))
        assertEquals(false, PageLoad.ofTheHost("https://example.org/title/1", host))
        assertEquals(false, PageLoad.ofTheHost("mailto:someone@example.org", host))
    }
}
