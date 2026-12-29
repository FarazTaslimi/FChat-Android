package com.fchat.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fchat.mobile.ui.FChatApp
import com.fchat.mobile.ui.FChatTheme
import com.fchat.mobile.ui.FChatViewModel
import com.fchat.mobile.ui.FChatColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge()
        setContent {
            val vm: FChatViewModel = viewModel()
            FChatTheme {
                val dark = FChatColors.isDark
                val view = LocalView.current
                SideEffect {
                    val activityWindow = (view.context as? android.app.Activity)?.window ?: return@SideEffect
                    WindowCompat.getInsetsController(activityWindow, view).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                Surface(modifier = Modifier.fillMaxSize(), color = FChatColors.Background) {
                    FChatApp(vm)
                }
            }
        }
    }
}
