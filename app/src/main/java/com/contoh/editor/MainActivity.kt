package com.contoh.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import com.contoh.editor.ui.AppNav
import com.contoh.editor.ui.theme.AppTheme
import com.contoh.editor.ui.theme.Tokens

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.contoh.editor.data.AppGraph.init(applicationContext)
        setContent {
            AppTheme {
                AppNav(Modifier.fillMaxSize().background(Tokens.bg).safeDrawingPadding())
            }
        }
    }
}
