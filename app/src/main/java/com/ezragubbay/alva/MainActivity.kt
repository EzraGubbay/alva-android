package com.ezragubbay.alva

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ezragubbay.alva.data.ThemeChoice
import com.ezragubbay.alva.ui.AlvaApp
import com.ezragubbay.alva.ui.theme.AlvaTheme
import com.ezragubbay.alva.ui.theme.DarkColors
import com.ezragubbay.alva.ui.theme.LightColors

class MainActivity : ComponentActivity() {
    private val model: AlvaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        model.start(if (savedInstanceState == null) fileOf(intent) else null)
        setContent {
            val settings by model.settings.collectAsStateWithLifecycle()
            val dark =
                when (settings?.theme) {
                    ThemeChoice.Light -> false
                    ThemeChoice.Dark -> true
                    else -> isSystemInDarkTheme()
                }
            DisposableEffect(dark) {
                val bar = (if (dark) DarkColors else LightColors).bg.toArgb()
                val style = if (dark) SystemBarStyle.dark(bar) else SystemBarStyle.light(bar, bar)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            AlvaTheme(dark) {
                // Nothing is drawn until the settings are read, so the theme and text size never jump.
                settings?.let { AlvaApp(model, it) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        fileOf(intent)?.let(model::openFromOutside)
    }

    override fun onStop() {
        super.onStop()
        model.onBackground()
    }

    private fun fileOf(intent: Intent?): Uri? =
        intent?.takeIf { it.action == Intent.ACTION_VIEW || it.action == Intent.ACTION_EDIT }?.data
}
