package app.rork.baau7naz5bieoycxje426.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.rork.baau7naz5bieoycxje426.AppViewModel
import app.rork.baau7naz5bieoycxje426.data.Sky

private enum class Tab(val title: String, val on: ImageVector, val off: ImageVector) {
    WEATHER("W84Rain", Icons.Filled.Cloud, Icons.Outlined.Cloud),
    PLACES("Places", Icons.Filled.Place, Icons.Outlined.Place),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun AppRoot(vm: AppViewModel) {
    var tab by remember { mutableStateOf(Tab.WEATHER) }
    val f = vm.forecast
    val sky = f?.now?.sky ?: Sky.CLOUDY
    val isDay = f?.now?.isDay ?: true
    val theme = makeTheme(sky, isDay)

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = !theme.dark
            c.isAppearanceLightNavigationBars = !theme.dark
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.requestLocation()
        vm.refreshAll()
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(theme.top, theme.bottom)))) {
        if (tab == Tab.WEATHER) SceneBackground(sky, isDay)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    Tab.WEATHER -> WeatherScreen(vm, theme)
                    Tab.PLACES -> PlacesScreen(vm, theme) { tab = Tab.WEATHER }
                    Tab.SETTINGS -> SettingsScreen(vm, theme)
                }
            }
            Column(Modifier.navigationBarsPadding()) {
                Spacer(Modifier.height(1.dp).fillMaxWidth().background(theme.ink.copy(alpha = 0.08f)))
                Row(Modifier.fillMaxWidth().height(60.dp)) {
                    Tab.entries.forEach { t ->
                        val sel = t == tab
                        Column(
                            Modifier.weight(1f).fillMaxSize()
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tab = t },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        ) {
                            val c = if (sel) Accent else theme.ink.copy(alpha = 0.55f)
                            Icon(if (sel) t.on else t.off, t.title, tint = c, modifier = Modifier.size(24.dp))
                            Text(t.title, color = c, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
