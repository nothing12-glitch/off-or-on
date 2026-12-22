package com.offoron.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
        val permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { }
        if (Build.VERSION.SDK_INT >= 33) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier) {
                    val viewModel: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                        factory = ViewModelFactory(app)
                    )
                    OffOrOnAppRoot(viewModel)
                }
            }
        }
    }
}
