package app.rork.baau7naz5bieoycxje426.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rork.baau7naz5bieoycxje426.AppViewModel
import app.rork.baau7naz5bieoycxje426.R
import app.rork.baau7naz5bieoycxje426.data.Fmt
import app.rork.baau7naz5bieoycxje426.data.Metric

val BigFont = FontFamily(Font(R.font.barlow_condensed_black, FontWeight.Black))

private enum class Span { HOURS, DAYS }

private fun metricIcon(m: Metric): ImageVector = when (m) {
    Metric.TEMP -> Icons.Outlined.Thermostat
    Metric.RAIN -> Icons.Outlined.WaterDrop
    Metric.WIND -> Icons.Outlined.Air
    Metric.SUN -> Icons.Outlined.WbTwilight
    Metric.UV -> Icons.Outlined.WbSunny
    Metric.PRESSURE -> Icons.Outlined.Speed
}

@Composable
fun WeatherScreen(vm: AppViewModel, theme: WTheme) {
    var metric by remember { mutableStateOf(Metric.TEMP) }
    var span by remember { mutableStateOf(Span.HOURS) }
    var hourIndex by remember { mutableStateOf<Int?>(null) }
    var dayIndex by remember { mutableIntStateOf(0) }
    val f = vm.forecast
    val place = vm.selected

    LaunchedEffect(vm.selectedId) {
        hourIndex = null
        dayIndex = 0
    }

    if (f == null || place == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (place != null && vm.failed.contains(place.id)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Can't load the forecast", color = theme.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("Check your connection and try again.", color = theme.sub, fontSize = 15.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(Accent)
                            .clickable { vm.retry() }.padding(horizontal = 26.dp, vertical = 12.dp),
                    ) { Text("Retry", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            } else {
                CircularProgressIndicator(color = Accent)
            }
        }
        return
    }

    val fmt = Fmt(f, vm.imperial)
    val ro = when (span) {
        Span.HOURS -> {
            val i = hourIndex
            if (i == null) fmt.nowReadout(metric) else fmt.hourReadout(metric, f.hours[i.coerceIn(0, f.hours.size - 1)], i == 0)
        }
        Span.DAYS -> fmt.dayReadout(metric, f.days[dayIndex.coerceIn(0, f.days.size - 1)])
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(place.name, color = theme.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (place.isCurrentLocation) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.NearMe, null, tint = theme.ink, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.weight(1f))

        // Big readout
        Text(ro.label, color = theme.sub, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
        val chars = ro.big.length
        val sizeDp = when {
            chars <= 3 -> 230f
            else -> 230f * 3f / chars
        }
        val bigSp = with(LocalDensity.current) { sizeDp.dp.toSp() }
        Row(Modifier.fillMaxWidth().height(190.dp), verticalAlignment = Alignment.Top) {
            Text(
                ro.big,
                color = theme.ink,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    fontFamily = BigFont,
                    fontWeight = FontWeight.Black,
                    fontSize = bigSp,
                    lineHeight = bigSp * 0.85f,
                    letterSpacing = (-3).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                ),
            )
            if (ro.degree) {
                Box(
                    Modifier.padding(top = 34.dp, start = 2.dp).size(36.dp)
                        .border(BorderStroke(9.dp, theme.ink), CircleShape),
                )
            } else if (ro.suffix.isNotEmpty()) {
                Text(
                    ro.suffix, color = theme.ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 34.dp, start = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (ro.windDir != null) {
                Icon(
                    Icons.Filled.Navigation, null, tint = theme.ink,
                    modifier = Modifier.size(18.dp).rotate((ro.windDir + 180).toFloat()),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(ro.line1, color = theme.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (ro.line2.isNotEmpty()) {
                Spacer(Modifier.width(14.dp))
                Text(ro.line2, color = theme.sub, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.weight(1f))

        // Metric tabs
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Metric.entries.forEach { m ->
                val sel = m == metric
                Column(
                    Modifier.weight(1f).height(62.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (sel) theme.ink else Color.Transparent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            metric = m
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val c = if (sel) (if (theme.dark) Color(0xFF14161A) else Color.White) else theme.ink
                    Icon(metricIcon(m), null, tint = c, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (sel) m.label else fmt.tabValue(m), color = c, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // Span switch
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(Span.HOURS to "24 hours", Span.DAYS to "10 days").forEach { (s, t) ->
                Text(
                    t,
                    color = if (span == s) theme.ink else theme.sub,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        span = s
                        hourIndex = null
                    },
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (span == Span.HOURS) {
            HourChart(f, fmt, metric, theme, hourIndex ?: 0, { hourIndex = it }, Modifier.fillMaxWidth().height(190.dp))
        } else {
            DayBars(f, fmt, metric, theme, dayIndex, { dayIndex = it }, Modifier.fillMaxWidth().height(190.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "W84Rain data by Open-Meteo", color = theme.sub, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
    }
}
