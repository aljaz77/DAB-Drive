package app.dabdrive

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.dabdrive.playback.RadioService
import app.dabdrive.ui.DabDriveApp
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {
    private var controller: ListenableFuture<MediaController>? = null
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as DabApp
        if (savedInstanceState == null) app.usb?.connect(askPermission = true)
        setContent { DabDriveApp(app.radio, app.settings, app.pictures) }

        scope.launch {
            app.settings.settings.map { it.keepScreenOn }.collect { on ->
                if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        if (savedInstanceState == null && app.settings.settings.value.autoPlay && !app.radio.state.value.playing) {
            app.radio.state.value.current?.let(app.radio::play)
        }
    }

    // Android sends this when the stick is plugged in while the app is already open.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        (application as DabApp).usb?.connect(askPermission = true)
    }

    override fun onStart() {
        super.onStart()
        (application as DabApp).overlay.appVisible = true
        // Connecting starts the media service, so playback keeps going in the background.
        controller = MediaController.Builder(this, SessionToken(this, ComponentName(this, RadioService::class.java)))
            .buildAsync()
    }

    override fun onStop() {
        (application as DabApp).overlay.appVisible = false
        controller?.let(MediaController::releaseFuture)
        controller = null
        super.onStop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
