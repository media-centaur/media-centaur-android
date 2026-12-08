package app.mediacentaur.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class LogTest {
    @Test
    fun `a media URL is written without its token`() {
        val frame = """{"command":["loadfile","http://192.168.1.10:2160/media/abc?t=SFMyNTY.g2gD_x-y.z"],"request_id":3}"""

        assertEquals(
            """{"command":["loadfile","http://192.168.1.10:2160/media/abc?t=<token>"],"request_id":3}""",
            Log.withoutTokens(frame),
        )
    }

    @Test
    fun `a token cut short by the line's length is still left out`() {
        assertEquals("Playing: http://host/media/abc?t=<token>", Log.withoutTokens("Playing: http://host/media/abc?t=SFMyNTY.g2"))
    }

    @Test
    fun `a line without a token is written as it is`() {
        assertEquals("""{"event":"pause","at":"?"}""", Log.withoutTokens("""{"event":"pause","at":"?"}"""))
    }
}
