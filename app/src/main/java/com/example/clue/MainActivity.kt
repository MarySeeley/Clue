package com.example.clue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.clue.ui.ClueApp
import com.example.clue.ui.ClueTheme
import com.example.clue.ui.ClueViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ClueViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ClueTheme { ClueApp(viewModel) } }
    }
}
