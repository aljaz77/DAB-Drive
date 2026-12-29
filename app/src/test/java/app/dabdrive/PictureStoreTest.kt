package app.dabdrive

import app.dabdrive.radio.PictureStore
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PictureStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun picturesSurviveARestart() {
        val directory = folder.root.resolve("pictures")
        PictureStore(directory).apply {
            save("E0.1234", byteArrayOf(1, 2))
            save("5C:7", byteArrayOf(3))
            save("E0.1234", byteArrayOf(4))
        }
        val reloaded = PictureStore(directory).pictures.value
        assertArrayEquals(byteArrayOf(4), reloaded.getValue("E0.1234"))
        assertArrayEquals(byteArrayOf(3), reloaded.getValue("5C:7"))
    }
}
