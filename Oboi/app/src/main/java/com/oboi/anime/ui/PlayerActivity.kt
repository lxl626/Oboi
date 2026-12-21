package com.oboi.anime.ui

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.PlayerLaunch
import com.oboi.anime.ui.theme.OboiTheme
import kotlinx.coroutines.flow.MutableStateFlow

class PlayerActivity : ComponentActivity() {

    companion object {
        val pipMode = MutableStateFlow(false)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppStore.init(applicationContext)
        val data = PlayerLaunch.current
        if (data == null) {
            finish()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val root = findViewById<ViewGroup>(android.R.id.content)
        setContent {
            OboiTheme {
                PlayerScreen(activity = this, initial = data, contentRoot = root)
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (PlayerLaunch.current == null) {
            finish()
            return
        }
        recreate()
    }
}
