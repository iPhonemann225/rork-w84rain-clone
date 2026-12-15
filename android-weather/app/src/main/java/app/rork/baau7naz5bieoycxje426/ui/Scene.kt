package app.rork.baau7naz5bieoycxje426.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import app.rork.baau7naz5bieoycxje426.data.Sky
import kotlin.math.floor
import kotlin.math.sin

val Accent = Color(0xFFFF4A2B)

data class WTheme(
    val top: Color,
    val bottom: Color,
    val ink: Color,
    val sub: Color,
    val panel: Color,
    val dark: Boolean,
)

fun makeTheme(sky: Sky, isDay: Boolean): WTheme {
    if (!isDay) {
        val ink = Color.White
        return WTheme(Color(0xFF1B1D22), Color(0xFF0C0D10), ink, ink.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f), true)
    }
    return when (sky) {
        Sky.CLEAR, Sky.PARTLY -> {
            val ink = Color(0xFF16171A)
            WTheme(Color(0xFFF7F2EA), Color(0xFFEFE7DC), ink, ink.copy(alpha = 0.5f), Color.White.copy(alpha = 0.5f), false)
        }
        Sky.FOG -> {
            val ink = Color(0xFF16171A)
            WTheme(Color(0xFFE4E6E8), Color(0xFFD3D6DA), ink, ink.copy(alpha = 0.5f), Color.White.copy(alpha = 0.35f), false)
        }
        else -> {
            val ink = Color(0xFF14161A)
            WTheme(Color(0xFFC5CCD4), Color(0xFFA9B2BD), ink, ink.copy(alpha = 0.55f), Color.White.copy(alpha = 0.28f), false)
        }
    }
}

private fun fract(x: Double) = x - floor(x)

private fun DrawScope.blob(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float) {
    val c = Offset(cx, cy)
    scale(1f, ry / rx, pivot = c) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.55f), Color.Transparent),
                center = c, radius = rx,
            ),
            radius = rx, center = c,
        )
    }
}

@Composable
fun SceneBackground(sky: Sky, isDay: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val theme = makeTheme(sky, isDay)
    val top by animateColorAsState(theme.top, tween(900), label = "top")
    val bottom by animateColorAsState(theme.bottom, tween(900), label = "bottom")
    val inf = rememberInfiniteTransition(label = "drift")
    val drift by inf.animateFloat(
        -1f, 1f,
        infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d",
    )
    val wet = sky.isWet
    var t by remember { mutableDoubleStateOf(0.0) }
    if (wet) {
        LaunchedEffect(Unit) {
            while (true) {
                androidx.compose.runtime.withFrameNanos { t = it / 1e9 }
            }
        }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(top, bottom)))

        // Disc
        val night = !isDay
        val overcast = isDay && (sky == Sky.CLOUDY || sky == Sky.RAIN || sky == Sky.SNOW || sky == Sky.STORM || sky == Sky.FOG)
        val discSize = w * 0.95f * (if (night) 0.62f else 1f)
        val cx = w * 0.82f + drift * w * 0.012f
        val cy = h * 0.27f + drift * h * 0.006f
        val tl = Offset(cx - discSize / 2, cy - discSize / 2)
        val gc = Offset(tl.x + discSize * 0.35f, tl.y + discSize * 0.25f)
        val colors = when {
            night -> listOf(Color(0xFFF1F1F4), Color(0xFFB9BAC2), Color(0xFF74757E))
            overcast -> listOf(Color(0xFFE9EDF1), Color(0xFFB4BDC8))
            else -> listOf(Color(0xFFFFC25E), Color(0xFFF2762C), Color(0xFFE0451F))
        }
        if (!night && !overcast) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFFF9A3C).copy(alpha = 0.25f), Color.Transparent), Offset(cx, cy), discSize * 0.75f),
                discSize * 0.75f, Offset(cx, cy),
            )
        }
        drawCircle(
            Brush.radialGradient(colors, gc, discSize * 0.75f),
            discSize / 2, Offset(cx, cy),
        )

        // Clouds
        val cloudy = sky != Sky.CLEAR
        if (cloudy) {
            val base = when {
                night -> Color(0xFF3A3D46)
                sky == Sky.PARTLY -> Color.White
                else -> Color.White
            }
            val a = if (night) 0.35f else if (sky == Sky.PARTLY) 0.75f else 0.5f
            val dx = drift * w * 0.03f
            blob(w * 0.25f + dx, h * 0.2f, w * 0.38f, h * 0.06f, base, a)
            blob(w * 0.7f - dx, h * 0.33f, w * 0.45f, h * 0.07f, base, a)
            if (sky != Sky.PARTLY) {
                blob(w * 0.35f + dx, h * 0.42f, w * 0.5f, h * 0.06f, base, a * 0.8f)
            }
        }

        // Precipitation
        if (wet) {
            val snow = sky == Sky.SNOW
            val n = if (snow) 60 else 90
            val ink = if (night) Color.White else Color(0xFF14161A)
            for (i in 0 until n) {
                val seed = i * 12.9898
                val x = (fract(sin(seed) * 43758.5453) * w).toFloat()
                val speed = if (snow) 0.08 + fract(sin(seed * 2) * 4375.5) * 0.06 else 0.9 + fract(sin(seed * 2) * 4375.5) * 0.5
                val phase = fract(sin(seed * 3) * 9999.1)
                val p = fract(t * speed + phase).toFloat()
                val y = p * h
                if (snow) {
                    val sway = (sin(t * 0.8 + i) * 8).toFloat()
                    drawCircle(Color.White.copy(alpha = 0.85f), 2.5f + (i % 3), Offset(x + sway, y))
                } else {
                    drawLine(
                        ink.copy(alpha = 0.22f),
                        Offset(x, y), Offset(x - 5f, y + 22f), strokeWidth = 2f, cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
