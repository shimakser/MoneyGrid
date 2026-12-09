package by.shimakser.moneygrid

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import by.shimakser.moneygrid.data.settings.AppTheme
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.MoneyGridApp
import by.shimakser.moneygrid.ui.theme.MoneyGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by ServiceLocator.settings.settings.collectAsState()
            val dark = when (settings.theme) {
                AppTheme.DARK -> true
                AppTheme.LIGHT -> false
                AppTheme.SYSTEM -> isSystemInDarkTheme()
            }
            SideEffect {
                val bar = if (dark) Color.parseColor("#232227") else Color.parseColor("#FFFFFF")
                val page = if (dark) Color.parseColor("#232227") else Color.parseColor("#F2F3F5")
                window.decorView.setBackgroundColor(page)
                enableEdgeToEdge(
                    statusBarStyle = if (dark) {
                        SystemBarStyle.dark(bar)
                    } else {
                        SystemBarStyle.light(bar, Color.parseColor("#1B1C1F"))
                    },
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(bar)
                    } else {
                        SystemBarStyle.light(bar, Color.parseColor("#1B1C1F"))
                    },
                )
            }
            MoneyGridTheme(darkTheme = dark) {
                MoneyGridApp()
            }
        }
    }

    override fun onPause() {
        ServiceLocator.settings.markPaused()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        ServiceLocator.settings.bumpLockCheck()
    }
}
