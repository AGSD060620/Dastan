package com.ricardo.dastan
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ricardo.dastan.ui.DastanApp
import com.ricardo.dastan.ui.theme.DastanTheme
/** 音量键翻页接线：阅读页开启时注册回调，返回 true 表示已消费按键。 */
object VolumeKeyHandler {
    var onVolume: ((down: Boolean) -> Boolean)? = null
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DastanTheme { DastanApp() } }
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
