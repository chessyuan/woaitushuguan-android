package com.venue.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.venue.companion.data.ConfigManager
import com.venue.companion.ui.MainScreen
import com.venue.companion.ui.MainViewModel
import com.venue.companion.ui.theme.ThemeManager
import com.venue.companion.ui.theme.WoAiTuShuGuanTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(MainViewModel::class.java))
                return MainViewModel(ConfigManager(applicationContext)) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val themeManager = ThemeManager.getInstance(applicationContext)

        setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}