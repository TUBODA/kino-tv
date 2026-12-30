package com.kino.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import com.kino.tv.core.designsystem.theme.KinoTvTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val kinoApp = application as KinoApplication
        setContent {
            KinoTvTheme {
                KinoApp(app = kinoApp)
            }
        }
    }
}
