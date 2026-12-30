package app.dabdrive.playback

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import app.dabdrive.radio.Radio
import app.dabdrive.tuner.Station
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

fun Station.toMediaItem(radioText: String? = null, artwork: ByteArray? = null): MediaItem = MediaItem.Builder()
    .setMediaId(key)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(name)
            .setArtist(radioText ?: ensemble)
            .setArtworkData(artwork, artwork?.let { MediaMetadata.PICTURE_TYPE_OTHER })
            .setStation(name)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .build(),
    )
    .build()

/** Presents the radio as a media player, which is what Android Auto and steering wheel keys talk to. */
@UnstableApi
class RadioPlayer(
    private val radio: Radio,
    /** Called after next or previous, wherever it came from. */
    private val onStep: () -> Unit = {},
) : SimpleBasePlayer(Looper.getMainLooper()) {

    fun refresh() = invalidateState()

    /** What next/previous walk through, always containing the current station. */
    private fun playlist(): List<Station> {
        val list = radio.skipList()
        val current = radio.state.value.current ?: return list
        return if (list.any { it.key == current.key }) list else listOf(current) + list
    }

    override fun getState(): State {
        val s = radio.state.value
        val builder = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder().addAll(
                    Player.COMMAND_PLAY_PAUSE, Player.COMMAND_STOP, Player.COMMAND_PREPARE, Player.COMMAND_RELEASE,
                    Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_MEDIA_ITEM, Player.COMMAND_SET_MEDIA_ITEM,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_METADATA,
                    Player.COMMAND_GET_TIMELINE,
                ).build(),
            )
            .setPlayWhenReady(s.playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)

        val list = playlist()
        if (list.isNotEmpty()) {
            val index = list.indexOfFirst { it.key == s.current?.key }.coerceAtLeast(0)
            val items = list.map {
                val current = it.key == s.current?.key
                val item = it.toMediaItem(
                    radioText = if (current) s.reception?.radioText?.ifEmpty { null } else null,
                    artwork = if (current) s.slide else null,
                )
                MediaItemData.Builder(it.key)
                    .setMediaItem(item)
                    .setMediaMetadata(item.mediaMetadata)
                    .setIsSeekable(false)
                    .build()
            }
            builder.setPlaylist(items)
                .setRepeatMode(Player.REPEAT_MODE_ALL)
                .setCurrentMediaItemIndex(index)
                // Paused is "ready but not playing"; IDLE would read as stopped on the car screen.
                .setPlaybackState(Player.STATE_READY)
        }
        return builder.build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        // A repeated "play" must not retune, which would be audible.
        if (!playWhenReady) radio.pause() else if (!radio.state.value.playing) radio.play()
        return Futures.immediateVoidFuture()
    }

    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleStop(): ListenableFuture<*> {
        radio.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSetMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<*> {
        val id = mediaItems.getOrNull(startIndex.coerceAtLeast(0))?.mediaId
        radio.state.value.stations.find { it.key == id }?.let(radio::play)
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                radio.skip(1)
                onStep()
            }
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                radio.skip(-1)
                onStep()
            }
            Player.COMMAND_SEEK_TO_MEDIA_ITEM -> playlist().getOrNull(mediaItemIndex)?.let(radio::play)
        }
        return Futures.immediateVoidFuture()
    }
}
