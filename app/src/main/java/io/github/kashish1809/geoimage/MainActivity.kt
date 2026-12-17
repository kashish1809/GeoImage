package io.github.kashish1809.geoimage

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

class MainActivity : ComponentActivity() {

    /**
     * Set by the camera screen while it is showing. Returns true when it used
     * the press, so the volume does not change.
     */
    var volumeKeyHandler: (() -> Boolean)? = null
    private var volumeKeyUsed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The same view model the screens use, so a change in Settings restyles the app at once.
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            GeoImageTheme(
                font = settings.appFont,
                palette = settings.appPalette,
                customHue = settings.customHue,
                background = settings.appBackground,
            ) {
                GeoImageRoot(vm)
            }
        }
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
}
