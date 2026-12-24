package com.offoron.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.offoron.app.ui.MainViewModel
import com.offoron.app.ui.OffOrOnAppRoot
import com.offoron.app.ui.ViewModelFactory

class MainActivity : ComponentActivity() {

    private val app get() = application as OffOrOnApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { }
        if (Build.VERSION.SDK_INT >= 33) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme(
                colorScheme = androidx.compose.material3.darkColorScheme(
                    primary = androidx.compose.ui.graphics.Color(0xFFFFB74D),
                    background = androidx.compose.ui.graphics.Color(0xFF0B0F14),
                    surface = androidx.compose.ui.graphics.Color(0xFF121821),
                    onBackground = androidx.compose.ui.graphics.Color(0xFFE6E9EC),
                    onSurface = androidx.compose.ui.graphics.Color(0xFFE6E9EC),
                ),
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                androidx.compose.ui.graphics.Color(0xFF0B0F14),
                                androidx.compose.ui.graphics.Color(0xFF101826),
                                androidx.compose.ui.graphics.Color(0xFF0D1219),
                            ),
                        ),
                    ),
                ) {
                    Surface(
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                        val viewModel: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                            factory = ViewModelFactory(app)
                        )
                        OffOrOnAppRoot(viewModel)
                    }
                }
            }
        }
    }
}
