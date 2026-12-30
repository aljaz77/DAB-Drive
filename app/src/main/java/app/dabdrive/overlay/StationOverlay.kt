package app.dabdrive.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.dabdrive.MainActivity
import app.dabdrive.radio.PictureStore
import app.dabdrive.radio.Radio
import app.dabdrive.settings.SettingsRepository
import app.dabdrive.ui.DabTheme
import app.dabdrive.ui.RadioActions
import app.dabdrive.ui.RadioScreen

private const val AFTER_PICK_MS = 1_500L

/** Compose needs these to run in a window that has no activity behind it. */
private class WindowOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/** Restarts the countdown for as long as the screen is being touched. */
@SuppressLint("ViewConstructor")
private class TouchAwareFrame(context: Context, private val touched: (down: Boolean) -> Unit) : FrameLayout(context) {
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        touched(event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL)
        return super.dispatchTouchEvent(event)
    }
}

/**
 * The radio screen shown for a few seconds over whatever app is in front, when the station is
 * changed from outside DAB Drive (steering wheel buttons). Main thread only.
 */
class StationOverlay(
    private val context: Context,
    private val radio: Radio,
    private val settings: SettingsRepository,
    private val pictures: PictureStore,
) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val dismiss = Runnable { hide() }
    private var window: FrameLayout? = null
    private var owner: WindowOwner? = null

    /** True while DAB Drive itself is on screen; there is nothing to announce then. */
    var appVisible = false
        set(value) {
            field = value
            if (value) hide()
        }

    val showing: Boolean get() = window != null

    fun stationStepped() {
        val s = settings.settings.value
        if (!s.overlay || appVisible || !Settings.canDrawOverlays(context)) return
        if (window == null) show()
        countDown(s.overlaySeconds * 1_000L)
    }

    private fun countDown(millis: Long) {
        handler.removeCallbacks(dismiss)
        handler.postDelayed(dismiss, millis)
    }

    private fun show() {
        val owner = WindowOwner()
        val frame = TouchAwareFrame(context) { down ->
            if (down) handler.removeCallbacks(dismiss)
            else countDown(settings.settings.value.overlaySeconds * 1_000L)
        }
        frame.setViewTreeLifecycleOwner(owner)
        frame.setViewTreeSavedStateRegistryOwner(owner)
        frame.addView(ComposeView(context).apply { setContent { RadioOverCurrentApp() } })

        val screen = context.resources.displayMetrics
        val percent = settings.settings.value.overlaySizePercent
        val full = percent >= 100
        val params = WindowManager.LayoutParams(
            if (full) WindowManager.LayoutParams.MATCH_PARENT else screen.widthPixels * percent / 100,
            if (full) WindowManager.LayoutParams.MATCH_PARENT else screen.heightPixels * percent / 100,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Keys keep going to the app underneath, and so do touches outside a smaller overlay.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }

        try {
            windows.addView(frame, params)
        } catch (e: RuntimeException) {
            // Some car systems refuse overlays even with the permission given.
            Log.w("StationOverlay", "cannot show the overlay", e)
            owner.destroy()
            return
        }
        window = frame
        this.owner = owner
    }

    fun hide() {
        handler.removeCallbacks(dismiss)
        val frame = window ?: return
        window = null
        windows.removeView(frame)
        owner?.destroy()
        owner = null
    }

    private fun openApp() {
        hide()
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @androidx.compose.runtime.Composable
    private fun RadioOverCurrentApp() {
        val ui by settings.settings.collectAsState()
        val state by radio.state.collectAsState()
        val saved by pictures.pictures.collectAsState()
        DabTheme(ui) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    TextButton(
                        onClick = ::hide,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).align(Alignment.CenterHorizontally),
                    ) { Text("✕  Close", fontSize = 18.sp) }
                    RadioScreen(
                        state, ui, radio.tunerDescription,
                        RadioActions(
                            play = {
                                radio.play(it)
                                countDown(AFTER_PICK_MS)
                            },
                            togglePlay = radio::togglePlay,
                            skip = radio::skip,
                            toggleFavorite = radio::toggleFavorite,
                            fullScan = radio::fullScan,
                            stopScan = radio::stopScan,
                            openSettings = ::openApp,
                        ),
                        saved,
                        followCurrent = true,
                    )
                }
            }
        }
    }
}
