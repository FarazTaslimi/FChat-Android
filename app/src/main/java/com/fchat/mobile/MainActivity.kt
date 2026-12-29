package com.fchat.mobile

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.fchat.mobile.ui.FChatApp
import com.fchat.mobile.ui.FChatColors
import com.fchat.mobile.ui.FChatTheme
import com.fchat.mobile.ui.FChatViewModel

class MainActivity : ComponentActivity() {
    private val chatViewModel: FChatViewModel by viewModels()
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
        setContent {
            val vm = chatViewModel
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

    override fun onStop() {
        super.onStop()
        chatViewModel.onAppBackground()
    }
}
