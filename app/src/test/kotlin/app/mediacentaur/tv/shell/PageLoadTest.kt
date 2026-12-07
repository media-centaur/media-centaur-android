package app.mediacentaur.tv.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class PageLoadTest {
    private val host = "http://192.168.1.5:2160"

    private fun loaded(url: String, failure: String? = null) = PageLoad.of(url, failure, host)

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

    @Test
    fun anAddressThatIsNotOneIsNoPage() {
        assertEquals(PageLoad.Unpaired, loaded("about:blank"))
        assertEquals(PageLoad.Unpaired, loaded("not a url"))
    }

    // A link on a page can lead to another site inside the WebView; its
    // pages say nothing about this device's pairing.
    @Test
    fun aPageOfAnotherSiteIsNotThePairedPlayers() {
        assertEquals(PageLoad.Unpaired, loaded("https://example.org/title/1"))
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
