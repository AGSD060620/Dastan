package com.ricardo.dastan
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ricardo.dastan.ui.DastanApp
import com.ricardo.dastan.ui.theme.DastanTheme
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DastanTheme { DastanApp() } }
    }
}
