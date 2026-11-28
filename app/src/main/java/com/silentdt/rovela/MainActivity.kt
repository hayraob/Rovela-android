package com.silentdt.rovela

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.silentdt.rovela.ui.RovelaApp
import com.silentdt.rovela.ui.RovelaViewModel
import com.silentdt.rovela.ui.theme.RovelaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as RovelaApplication
        setContent {
            RovelaTheme {
                val viewModel: RovelaViewModel = viewModel(
                    factory = RovelaViewModel.factory(
                        repository = app.repository,
                        backupManager = app.backupManager,
                    )
                )
                RovelaApp(viewModel = viewModel)
            }
        }
    }
}
