package com.appsfolder.livebridge

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.appsfolder.livebridge.data.AppThemeMode
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.liveupdate.ConverterPrefs
import com.appsfolder.livebridge.ui.oneui.OneUiTheme
import com.appsfolder.livebridge.ui.screens.LiveBridgeApp

class MainActivity : ComponentActivity() {
    private val viewModel: LiveBridgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        syncRecentsVisibility(ConverterPrefs(applicationContext).getHideFromRecentsEnabled())

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.appThemeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            LaunchedEffect(Unit) {
                viewModel.recentsChanged.collect { hidden ->
                    syncRecentsVisibility(hidden)
                }
            }

            OneUiTheme(darkTheme = darkTheme, hapticsEnabled = state.hapticsEnabled) {
                LiveBridgeApp(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncRecentsVisibility(ConverterPrefs(applicationContext).getHideFromRecentsEnabled())
        viewModel.onResume()
    }

    private fun syncRecentsVisibility(hidden: Boolean) {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        manager.appTasks.firstOrNull { it.taskInfo.taskId == taskId }?.setExcludeFromRecents(hidden)
    }
}
