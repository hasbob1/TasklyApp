package com.noor.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.noor.app.ui.NoorRoot
import com.noor.app.ui.NoorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NoorApplication).container
        setContent {
            NoorTheme { NoorRoot(container) }
        }
    }
}
