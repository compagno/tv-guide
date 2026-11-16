package com.tvguide.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.di.AppScope
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.notify.AlertRescheduler
import com.tvguide.app.domain.widget.WidgetRefreshWatcher
import com.tvguide.app.ui.OpenTitleIntent
import com.tvguide.app.ui.TvGuideApp
import com.tvguide.app.ui.theme.LayoutSpec
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.TvGuideTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Single activity of the app: sets up the theme, the window-size-based layout and the notification permission. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var widgetWatcher: WidgetRefreshWatcher
    @Inject lateinit var appScope: AppScope
    @Inject lateinit var preferences: UserPreferencesStore
    @Inject lateinit var alertRescheduler: AlertRescheduler

    /** Title a widget row asked to open; cleared once the screen has opened it. */
    private var requestedTitle by mutableStateOf<TitleRef?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only on a fresh start: after rotation the same intent comes back and must not reopen the title.
        if (savedInstanceState == null) requestedTitle = OpenTitleIntent.titleFrom(intent)
        // Redraw the home widget when a like or a watched mark changes (once per process, not once per activity).
        appScope.launchOnce { widgetWatcher.run() }
        // Make sure the held notification is planned for the saved time. ensurePlanned keeps an existing plan, so opening
        // the app never moves it (only changing the time in Settings does).
        lifecycleScope.launch { alertRescheduler.ensurePlanned(preferences.preferences.first().notificationTime) }
        setContent {
            val appearance by remember { preferences.preferences.map { it.appearance } }
                .collectAsState(initial = preferences.lastKnownAppearance)
            // Status and navigation bar icons turn dark on the Light background and stay light on every dark one.
            val light = appearance.background == BackgroundChoice.LIGHT
            // Only when the choice changes, not on every recomposition.
            LaunchedEffect(light) { applyBarStyle(light) }
            TvGuideTheme(appearance) {
                AskForNotificationPermissionOnce()
                val widthClass = calculateWindowSizeClass(this).widthSizeClass
                val heightDp = LocalConfiguration.current.screenHeightDp.dp
                CompositionLocalProvider(LocalLayoutSpec provides LayoutSpec.from(widthClass, heightDp)) {
                    TvGuideApp(openTitleRequest = requestedTitle, onOpenTitleRequestHandled = { requestedTitle = null })
                }
            }
        }
    }

    /**
     * Edge-to-edge with transparent bars; [light] picks dark icons (Light background) or light icons. The second scrim of
     * `SystemBarStyle.light` is only used by old Android versions that cannot draw dark icons; from Android 10 the system
     * keeps 3-button navigation icons readable on its own (contrast enforcement stays on).
     */
    private fun applyBarStyle(light: Boolean) {
        val style = if (light) {
            SystemBarStyle.light(Color.TRANSPARENT, OLD_ANDROID_DARK_SCRIM)
        } else {
            SystemBarStyle.dark(Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private companion object {
        /** The usual translucent dark bar background of AndroidX, for versions without dark bar icons. */
        val OLD_ANDROID_DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }

    /** The app is already open and a widget row was tapped (launch mode singleTask delivers the intent here). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        OpenTitleIntent.titleFrom(intent)?.let { requestedTitle = it }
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
