package com.forge3d.cad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.forge3d.cad.ui.screens.CadEditorScreen
import com.forge3d.cad.ui.theme.Forge3DTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Forge3DTheme {
                CadEditorScreen()
            }
        }
    }
}
