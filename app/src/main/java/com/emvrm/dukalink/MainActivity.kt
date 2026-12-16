package com.emvrm.dukalink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.emvrm.dukalink.navigation.AppNavGraph
import com.emvrm.dukalink.ui.theme.DukaLinkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DukaLinkTheme(darkTheme = true) {
                AppNavGraph()
            }
        }
    }
}
