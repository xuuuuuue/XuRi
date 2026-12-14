package com.infinite.xuri

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infinite.xuri.data.JournalViewModel
import com.infinite.xuri.ui.MainScreen
import com.infinite.xuri.ui.theme.WarmPaperJournalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WarmPaperJournalTheme {
                val journalViewModel: JournalViewModel = viewModel()
                MainScreen(viewModel = journalViewModel)
            }
        }
    }
}
