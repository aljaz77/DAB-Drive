package app.dabdrive

import io.github.jvspier.dabplay.audio.boosted
import org.junit.Assert.assertTrue
import org.junit.Test

class BoostTest {
    @Test
    fun doublesQuietSamplesAndNeverWrapsLoudOnes() {
        assertTrue(boosted(1000, 2f) in 1998..2000)
        assertTrue(boosted(30000, 2f) > 30000)
        assertTrue(boosted(Short.MAX_VALUE, 2f) > 0)
        assertTrue(boosted(Short.MIN_VALUE, 2f) < -30000)
    }
}
