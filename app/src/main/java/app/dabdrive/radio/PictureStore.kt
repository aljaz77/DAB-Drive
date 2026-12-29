package app.dabdrive.radio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

/**
 * The last picture each station sent, so it can be shown when that station is not playing.
 * Call [save] from one thread at a time.
 */
class PictureStore(private val directory: File) {
    private val _pictures = MutableStateFlow(load())
    val pictures: StateFlow<Map<String, ByteArray>> = _pictures.asStateFlow()

    private fun load(): Map<String, ByteArray> =
        directory.listFiles().orEmpty()
            .filterNot { it.name.endsWith(".tmp") }
            .associate { it.name.replace('_', ':') to it.readBytes() }

    fun save(key: String, picture: ByteArray) {
        if (_pictures.value[key]?.contentEquals(picture) == true) return
        directory.mkdirs()
        val file = File(directory, key.replace(':', '_'))
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(picture)
        if (tmp.renameTo(file)) _pictures.update { it + (key to picture) }
    }
}
