package app.dabdrive.playback

import android.app.PendingIntent
import android.content.Intent
import kotlinx.coroutines.flow.combine
import app.dabdrive.radio.findStation
import app.dabdrive.radio.orderStations
import androidx.media3.session.SessionError
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import app.dabdrive.DabApp
import app.dabdrive.MainActivity
import app.dabdrive.radio.RadioState
import app.dabdrive.tuner.Station
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val ROOT = "root"
private const val FAVORITES = "favorites"
private const val ALL = "all"

@UnstableApi
class RadioService : MediaLibraryService() {
    private val radio get() = (application as DabApp).radio
    private val scope = MainScope()
    private var session: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        val player = RadioPlayer(radio) { (application as DabApp).overlay.stationStepped() }
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val session = MediaLibrarySession.Builder(this, player, Callback()).setSessionActivity(openApp).build()
        this.session = session
        addSession(session)

        scope.launch { radio.state.collect { player.refresh() } }
        val settings = (application as DabApp).settings.settings
        scope.launch {
            combine(
                radio.state.map { it.stations to it.favorites },
                settings.map { it.sort to it.favoritesOnly },
                ::Pair,
            ).distinctUntilChanged().collect {
                player.refresh()
                listOf(ROOT, FAVORITES, ALL).forEach { id ->
                    session.notifyChildrenChanged(id, children(id, radio.state.value).size, null)
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun folder(id: String, title: String): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build(),
        )
        .build()

    private fun children(parentId: String, state: RadioState): List<MediaItem> {
        val sort = (application as DabApp).settings.settings.value.sort
        fun items(favoritesOnly: Boolean) = orderStations(state, sort, favoritesOnly).map { it.toMediaItem() }
        return when (parentId) {
            ROOT -> listOf(folder(FAVORITES, "Favorites"), folder(ALL, "All stations"))
            FAVORITES -> items(favoritesOnly = true)
            ALL -> items(favoritesOnly = false)
            else -> emptyList()
        }
    }

    private inner class Callback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT, "DAB Drive"), params))

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val all = children(parentId, radio.state.value)
            val from = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
            val to = (from.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
            return Futures.immediateFuture(LibraryResult.ofItemList(all.subList(from, to), params))
        }

        // Without this, subscriptions are refused and the car screen never learns about new stations.
        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = when (mediaId) {
                ROOT -> folder(ROOT, "DAB Drive")
                FAVORITES -> folder(FAVORITES, "Favorites")
                ALL -> folder(ALL, "All stations")
                else -> radio.state.value.stations.find { it.key == mediaId }?.toMediaItem()
            }
            return Futures.immediateFuture(
                if (item != null) LibraryResult.ofItem(item, null)
                else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE),
            )
        }

        // Lets a steering wheel "play" bring the radio back after the app was closed.
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val state = radio.state.value
            val station = state.current ?: state.stations.firstOrNull()
                ?: return Futures.immediateFailedFuture(UnsupportedOperationException("No stations yet"))
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(listOf(station.toMediaItem()), 0, C.TIME_UNSET),
            )
        }

        // Android Auto sends only the media id of the chosen station; give it back with its details.
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val state = radio.state.value
            return Futures.immediateFuture(
                mediaItems.mapNotNull {
                    findStation(state, it.mediaId, it.requestMetadata.searchQuery)?.toMediaItem()
                }.toMutableList(),
            )
        }
    }
}
