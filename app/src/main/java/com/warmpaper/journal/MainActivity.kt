package com.warmpaper.journal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.warmpaper.journal.data.JournalViewModel
import com.warmpaper.journal.ui.MainScreen
import com.warmpaper.journal.ui.theme.WarmPaperJournalTheme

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
