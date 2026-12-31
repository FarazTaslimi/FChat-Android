package com.fchat.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.fchat.mobile.data.ApiCache
import com.fchat.mobile.ui.FChatLoginApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiCache.init(applicationContext)
        enableEdgeToEdge()
        setContent { FChatLoginApp() }
    }
}
