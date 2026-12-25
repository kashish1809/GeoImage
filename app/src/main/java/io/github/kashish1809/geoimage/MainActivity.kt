package io.github.kashish1809.geoimage

import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.activity.SystemBarStyle
import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.kashish1809.geoimage.ui.GeoImageRoot
import io.github.kashish1809.geoimage.ui.theme.GeoImageTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /**
     * Set by the camera screen while it is showing. Returns true when it used
     * the press, so the volume does not change.
     */
    var volumeKeyHandler: (() -> Boolean)? = null
    private var volumeKeyUsed = false

    /** True when the quick settings tile asked for the camera and it isn't showing yet. */
    private val openCameraRequest = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After installing with the installer's Open button, tapping the app's icon can stack a second
        // copy on top of the first. Closing it shows the one already open.
        if (!isTaskRoot && intent?.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish()
            return
        }
        // GeoImage is always dark, so the clock and battery are light even when the phone is in light mode.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        // Only on a fresh start, so the app doesn't jump back to the camera when Android recreates it.
        if (savedInstanceState == null && intent?.getBooleanExtra(EXTRA_OPEN_CAMERA, false) == true) {
            openCameraRequest.value = true
        }
        setContent {
            // The same view model the screens use, so a change in Settings restyles the app at once.
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            // Access to photos may have been changed in Android's settings while GeoImage was in the background.
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.importFolderSoon() }
            val openCamera by openCameraRequest.collectAsStateWithLifecycle()
            GeoImageTheme(
                font = settings.appFont,
                palette = settings.appPalette,
                customHue = settings.customHue,
                background = settings.appBackground,
            ) {
                GeoImageRoot(
                    vm = vm,
                    openCamera = openCamera,
                    onCameraOpened = { openCameraRequest.value = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // The tile was tapped while GeoImage was already open, maybe on another screen.
        if (intent.getBooleanExtra(EXTRA_OPEN_CAMERA, false)) openCameraRequest.value = true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val handler = volumeKeyHandler
        if (handler != null && isVolumeKey(keyCode)) {
            // Holding the key repeats the event; only the first press counts.
            if (event.repeatCount > 0 && volumeKeyUsed) return true
            if (event.repeatCount == 0) {
                volumeKeyUsed = handler()
                if (volumeKeyUsed) return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (volumeKeyUsed && isVolumeKey(keyCode)) {
            volumeKeyUsed = false
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun isVolumeKey(keyCode: Int) =
        keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN

    companion object {
        /** Set by the quick settings tile to open the camera screen. */
        const val EXTRA_OPEN_CAMERA = "open_camera"
    }
}
