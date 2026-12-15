package app.rork.baau7naz5bieoycxje426.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rork.baau7naz5bieoycxje426.AppViewModel
import app.rork.baau7naz5bieoycxje426.data.Place
import app.rork.baau7naz5bieoycxje426.data.Sky
import app.rork.baau7naz5bieoycxje426.data.WeatherService
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
private fun ScreenTitle(text: String, theme: WTheme) {
    Text(
        text, color = theme.ink, fontFamily = BigFont, fontWeight = FontWeight.Black,
        fontSize = 56.sp, lineHeight = 56.sp, letterSpacing = (-1).sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 14.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlacesScreen(vm: AppViewModel, theme: WTheme, onPicked: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(listOf<Place>()) }
    var searching by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(query) {
        if (query.trim().length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300)
        results = try { WeatherService.search(query) } catch (e: Exception) { emptyList() }
        searching = false
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp)) {
        ScreenTitle("Places", theme)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(theme.panel)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = theme.sub, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search for a city", color = theme.sub, fontSize = 17.sp)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = theme.ink, fontSize = 17.sp),
                    cursorBrush = SolidColor(Accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close, "Clear", tint = theme.sub,
                    modifier = Modifier.size(20.dp).combinedClickable(onClick = { query = "" }),
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        if (query.trim().length >= 2) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (results.isEmpty() && !searching) {
                    item { Text("No matches", color = theme.sub, fontSize = 16.sp) }
                }
                items(results, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(theme.panel)
                            .combinedClickable(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.add(p)
                                query = ""
                                onPicked()
                            })
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(p.name, color = theme.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.Add, "Add", tint = Accent)
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(vm.places, key = { it.id }) { p ->
                    var menu by remember { mutableStateOf(false) }
                    val f = vm.forecasts[p.id]
                    val sky = f?.now?.sky ?: Sky.CLOUDY
                    val th = makeTheme(sky, f?.now?.isDay ?: true)
                    Box {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(th.top, th.bottom)))
                                .combinedClickable(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        vm.select(p.id)
                                        onPicked()
                                    },
                                    onLongClick = { if (vm.places.size > 1) menu = true },
                                )
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.name, color = th.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    if (p.isCurrentLocation) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Filled.NearMe, null, tint = th.ink, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (f != null) f.now.sky.title(f.now.isDay) else if (vm.failed.contains(p.id)) "Unavailable" else "Loading…",
                                    color = th.sub, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                )
                            }
                            if (f != null) {
                                Text(
                                    "${f.now.temp.roundToInt()}°", color = th.ink, fontFamily = BigFont,
                                    fontWeight = FontWeight.Black, fontSize = 44.sp, letterSpacing = (-1).sp,
                                )
                            }
                            if (p.id == vm.selectedId) {
                                Spacer(Modifier.width(10.dp))
                                Box(Modifier.size(9.dp).clip(CircleShape).background(Accent))
                            }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Remove") }, onClick = {
                                menu = false
                                vm.remove(p.id)
                            })
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, theme: WTheme) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp)) {
        ScreenTitle("Settings", theme)
        SettingRow("Temperature", if (vm.fahrenheit) "Fahrenheit (°F)" else "Celsius (°C)", vm.fahrenheit, theme) {
            vm.updateFahrenheit(it)
        }
        Spacer(Modifier.height(10.dp))
        SettingRow(
            "Wind and rain", if (vm.imperial) "mph and inches" else "km/h and millimeters", vm.imperial, theme,
        ) { vm.updateImperial(it) }
        Spacer(Modifier.height(26.dp))
        Text("About", color = theme.sub, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(theme.panel).padding(16.dp),
        ) {
            Text("W84Rain", color = theme.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Weather data by Open-Meteo.com. Your saved places and settings stay on this device.",
                color = theme.sub, fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, on: Boolean, theme: WTheme, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(theme.panel).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = theme.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(value, color = theme.sub, fontSize = 14.sp)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}
