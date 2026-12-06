package app.mediacentaur.tv.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageLoadTest {
    @Test
    fun aLoadedPageOfTheHostIsAPairedPlayers() {
        assertTrue(PageLoad.paired("http://192.168.1.5:2160/", failed = false))
        assertTrue(PageLoad.paired("http://192.168.1.5:2160/settings?section=players", failed = false))
    }

    @Test
    fun thePairingPageIsAnUnpairedDevices() {
        assertFalse(PageLoad.paired("http://192.168.1.5:2160/pair", failed = false))
        assertFalse(PageLoad.paired("http://192.168.1.5:2160/pair?name=tv", failed = false))
    }

    // The WebView reports a failed load as finished, under the address it
    // could not reach: the browser's error page is nobody's pairing.
    @Test
    fun aLoadThatFailedIsNoPage() {
        assertFalse(PageLoad.paired("http://192.168.1.5:2160/", failed = true))
    }

    @Test
    fun anAddressThatIsNotOneIsNoPage() {
        assertFalse(PageLoad.paired("about:blank", failed = false))
        assertFalse(PageLoad.paired("not a url", failed = false))
    }
}
