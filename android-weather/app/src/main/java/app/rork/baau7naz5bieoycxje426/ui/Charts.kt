package app.rork.baau7naz5bieoycxje426.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rork.baau7naz5bieoycxje426.data.Day
import app.rork.baau7naz5bieoycxje426.data.Forecast
import app.rork.baau7naz5bieoycxje426.data.Fmt
import app.rork.baau7naz5bieoycxje426.data.Metric
import kotlin.math.roundToInt

@Composable
fun HourChart(
    f: Forecast,
    fmt: Fmt,
    metric: Metric,
    theme: WTheme,
    index: Int?,
    onIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hours = f.hours
    val measurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var width by remember { mutableStateOf(1f) }
    val currentIndex by rememberUpdatedState(index)
    val cb by rememberUpdatedState(onIndex)
    val count = hours.size

    LaunchedEffect(index) {
        if (index != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun indexFor(x: Float): Int {
        val pad = with(density) { 12.dp.toPx() }
        val p = ((x - pad) / (width - pad * 2)).coerceIn(0f, 1f)
        return (p * (count - 1)).roundToInt()
    }

    Canvas(
        modifier
            .pointerInput(count) {
                detectTapGestures(onPress = { o ->
                    width = size.width.toFloat()
                    cb(indexFor(o.x))
                })
            }
            .pointerInput(count) {
                detectHorizontalDragGestures { change, _ ->
                    width = size.width.toFloat()
                    cb(indexFor(change.position.x))
                }
            },
    ) {
        width = size.width
        val axisH = 20.dp.toPx()
        val padX = 12.dp.toPx()
        val padY = 22.dp.toPx()
        val chartH = size.height - axisH
        val vals = hours.map { fmt.hourValue(metric, it) }
        val lo = vals.min()
        val hi = vals.max()
        val range = (hi - lo).let { if (it < 0.0001) 1.0 else it }
        val minV = if (metric == Metric.RAIN || metric == Metric.UV || metric == Metric.SUN) minOf(lo, 0.0) else lo
        val maxV = if (metric == Metric.RAIN) maxOf(hi, 100.0) else if (metric == Metric.SUN) maxOf(hi, 1.0) else hi
        val span = (maxV - minV).let { if (it < 0.0001) range else it }
        fun px(i: Int) = padX + (size.width - padX * 2) * i / maxOf(1, count - 1)
        fun py(i: Int): Float {
            val n = ((vals[i] - minV) / span).toFloat()
            return chartH - padY / 2 - (chartH - padY - 4.dp.toPx()) * n
        }

        // Night shading
        var i = 0
        while (i < count) {
            if (!hours[i].isDay) {
                var j = i
                while (j + 1 < count && !hours[j + 1].isDay) j++
                val x0 = px(i) - (if (i == 0) padX else 0f)
                val x1 = px(j) + (if (j == count - 1) padX else 0f)
                drawRoundRect(
                    theme.ink.copy(alpha = 0.06f), Offset(x0, 0f), androidx.compose.ui.geometry.Size(maxOf(x1 - x0, 2f), chartH),
                    CornerRadius(8.dp.toPx()),
                )
                i = j + 1
            } else i++
        }

        // Smooth line
        val line = Path()
        val fill = Path()
        for (k in 0 until count) {
            val x = px(k)
            val y = py(k)
            if (k == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, chartH)
                fill.lineTo(x, y)
            } else {
                val px0 = px(k - 1)
                val py0 = py(k - 1)
                val mx = (px0 + x) / 2
                line.cubicTo(mx, py0, mx, y, x, y)
                fill.cubicTo(mx, py0, mx, y, x, y)
            }
        }
        fill.lineTo(px(count - 1), chartH)
        fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(theme.ink.copy(alpha = 0.10f), Color.Transparent), 0f, chartH))
        drawPath(line, theme.ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Scrub marker
        val sel = currentIndex ?: 0
        val sx = px(sel)
        val sy = py(sel)
        drawLine(theme.ink.copy(alpha = 0.18f), Offset(sx, 0f), Offset(sx, chartH), 1.dp.toPx())
        drawCircle(Color.White, 8.dp.toPx(), Offset(sx, sy))
        drawCircle(Accent, 6.dp.toPx(), Offset(sx, sy))

        // Value label
        val h = hours[sel]
        val label = when (metric) {
            Metric.TEMP -> "${h.temp.roundToInt()}°"
            Metric.RAIN -> "${h.pop.roundToInt()}%"
            Metric.WIND -> "${h.wind.roundToInt()}"
            Metric.SUN -> "${(fmt.sunAltitude(h.time) * 100).roundToInt()}%"
            Metric.UV -> "${h.uv.roundToInt()}"
            Metric.PRESSURE -> fmt.pressureText(h.pressure)
        }
        val tr = measurer.measure(label, TextStyle(color = theme.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        val lx = (sx - tr.size.width / 2f).coerceIn(0f, size.width - tr.size.width)
        val ly = if (sy - 30.dp.toPx() < 0f) sy + 14.dp.toPx() else sy - 14.dp.toPx() - tr.size.height
        drawText(tr, topLeft = Offset(lx, ly))

        // Axis labels
        val axisStyle = TextStyle(color = theme.sub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        val ticks = listOf(0, 6, 12, 18).filter { it < count }
        for (tk in ticks) {
            val txt = if (tk == 0) "Now" else fmt.axisHour(hours[tk].time)
            val m = measurer.measure(txt, axisStyle)
            val x = (px(tk) - m.size.width / 2f).coerceIn(0f, size.width - m.size.width)
            drawText(m, topLeft = Offset(x, chartH + 3.dp.toPx()))
        }
    }
}

@Composable
fun DayBars(
    f: Forecast,
    fmt: Fmt,
    metric: Metric,
    theme: WTheme,
    index: Int,
    onIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val days: List<Day> = f.days
    val vals = days.map { fmt.dayValue(metric, it) }
    val lo = vals.min()
    val hi = vals.max()
    val haptic = LocalHapticFeedback.current
    val tempLo = days.minOf { it.lo }
    val tempHi = days.maxOf { it.hi }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        days.forEachIndexed { i, d ->
            val selected = i == index
            val norm: Float
            val bottomNorm: Float
            if (metric == Metric.TEMP) {
                val r = (tempHi - tempLo).let { if (it < 0.1) 1.0 else it }
                norm = ((d.hi - tempLo) / r).toFloat()
                bottomNorm = ((d.lo - tempLo) / r).toFloat()
            } else {
                val top = if (metric == Metric.RAIN) maxOf(hi, 100.0) else maxOf(hi, 0.0001)
                val base = if (metric == Metric.PRESSURE) lo - (hi - lo).coerceAtLeast(1.0) * 0.3 else 0.0
                norm = ((vals[i] - base) / (top - base).coerceAtLeast(0.0001)).toFloat().coerceIn(0.03f, 1f)
                bottomNorm = 0f
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIndex(i)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxSize().padding0(), contentAlignment = Alignment.BottomCenter) {
                        BoxBar(norm, bottomNorm, if (selected) Accent else theme.ink.copy(alpha = 0.85f), theme.ink.copy(alpha = 0.07f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    fmt.dayLabel(d).take(1).let { if (fmt.dayLabel(d) == "Today") "T" else if (fmt.dayLabel(d) == "Tomorrow") fmt.weekday(d.date).take(1) else it },
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) theme.ink else theme.sub,
                )
            }
        }
    }
}

private fun Modifier.padding0() = this

@Composable
private fun BoxBar(top: Float, bottom: Float, color: Color, track: Color) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(50)).background(track))
        Column(Modifier.fillMaxSize()) {
            val topSpace = (1f - top).coerceIn(0f, 0.97f)
            val barH = (top - bottom).coerceAtLeast(0.04f).coerceAtMost(1f - topSpace)
            if (topSpace > 0f) Spacer(Modifier.weight(topSpace))
            Box(Modifier.weight(barH).fillMaxWidth().clip(RoundedCornerShape(50)).background(color))
            val rest = (1f - topSpace - barH)
            if (rest > 0.001f) Spacer(Modifier.weight(rest))
        }
    }
}
