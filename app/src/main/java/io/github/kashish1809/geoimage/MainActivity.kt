package io.github.kashish1809.geoimage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.kashish1809.geoimage.ui.GeoImageRoot
import io.github.kashish1809.geoimage.ui.theme.GeoImageTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GeoImageTheme {
                GeoImageRoot()
            }
        }
    }
}
