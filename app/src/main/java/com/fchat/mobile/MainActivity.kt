package com.fchat.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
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
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        enableEdgeToEdge()
        setContent {
            FChatTheme {
                val vm: FChatViewModel = viewModel()
                Surface(modifier = Modifier.fillMaxSize(), color = FChatColors.Background) {
                    FChatApp(vm)
                }
            }
        }
    }
}
