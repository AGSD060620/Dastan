package com.ricardo.dastan
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ricardo.dastan.data.CrashLog
import com.ricardo.dastan.ui.DastanApp
import com.ricardo.dastan.ui.intro.LeafIntro
/** 音量键翻页接线：阅读页开启时注册回调，返回 true 表示已消费按键。 */
object VolumeKeyHandler {
    var onVolume: ((down: Boolean) -> Boolean)? = null
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        setContent {
            var introFinished by rememberSaveable { mutableStateOf(false) }
            Box(Modifier.fillMaxSize()) {
                DastanApp()
                if (!introFinished) LeafIntro { introFinished = true }
            }
        }
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            val handled = VolumeKeyHandler.onVolume?.invoke(event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) ?: false
            if (handled) return true
        }
        return super.dispatchKeyEvent(event)
    }
}
