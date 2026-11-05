package com.tvguide.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.tvguide.app.ui.TvGuideApp
import com.tvguide.app.ui.theme.LayoutSpec
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.TvGuideTheme
import dagger.hilt.android.AndroidEntryPoint

/** Single activity of the app: sets up the theme, the window-size-based layout and the notification permission. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TvGuideTheme {
                AskForNotificationPermissionOnce()
                val widthClass = calculateWindowSizeClass(this).widthSizeClass
                val heightDp = LocalConfiguration.current.screenHeightDp.dp
                CompositionLocalProvider(LocalLayoutSpec provides LayoutSpec.from(widthClass, heightDp)) {
                    TvGuideApp()
                }
            }
        }
    }
}

/**
 * Android 13+ needs the user's OK before new-episode notifications can appear.
 * We ask at most once ever: not when already granted, and not again after the user answered
 * (a second "no" is permanent on Android, so asking again would do nothing but annoy).
 * The user can still enable notifications in Android settings later.
 */
@androidx.compose.runtime.Composable
private fun AskForNotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val prefs = context.getSharedPreferences("app_flags", Context.MODE_PRIVATE)
        if (granted || prefs.getBoolean("asked_notification_permission", false)) return@LaunchedEffect
        prefs.edit().putBoolean("asked_notification_permission", true).apply()
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
