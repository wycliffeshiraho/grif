package ke.grif.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.delay
import kotlin.math.sin

// Original artwork: a small caped hero with a mask.
private fun DrawScope.hero(x: Float, y: Float, u: Float, c: Color) {
    drawOval(c.copy(alpha = 0.6f), Offset(x - u * 1.4f, y), Size(u * 2.8f, u * 2.6f))
    drawRoundRect(c, Offset(x - u * 0.6f, y), Size(u * 1.2f, u * 2f), androidx.compose.ui.geometry.CornerRadius(u * 0.5f))
    drawCircle(Color(0xFFB97A56), u * 0.8f, Offset(x, y - u * 0.5f))
    drawRect(c, Offset(x - u * 0.8f, y - u * 0.8f), Size(u * 1.6f, u * 0.4f))
    drawCircle(Color.White, u * 0.13f, Offset(x - u * 0.3f, y - u * 0.6f))
    drawCircle(Color.White, u * 0.13f, Offset(x + u * 0.3f, y - u * 0.6f))
}

@Composable
fun Backdrop(screen: String) {
    var world by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { world++; delay(1000) } }
    val city = screen == "settings"
    val tint by animateColorAsState(accents[world % accents.size], tween(1000, easing = LinearEasing), label = "world")
    val drift by rememberInfiniteTransition(label = "float").animateFloat(0f, 6.283f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "drift")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val u = w / 40
        if (city) {
            drawRect(Color(0xFF0B1020))
            drawCircle(Color(0xFFE8E2C0), u * 3, Offset(w * 0.78f, h * 0.14f))
            for (i in 0..9) {
                val top = h * (0.62f + 0.04f * ((i * 7) % 5))
                drawRect(Color(0xFF1C2238), Offset(i * w / 10, top), Size(w / 11, h - top))
                drawRect(Color(0xFFE0A940), Offset(i * w / 10 + u, top + u * 2), Size(u * 0.6f, u))
            }
        } else {
            drawRect(tint.copy(alpha = 0.16f))
            for (i in 0..2) drawCircle(tint.copy(alpha = 0.14f), u * (8 + i * 3), Offset(w * (0.2f + 0.35f * i), h * (0.25f + 0.25f * i) + u * sin(drift + i)))
        }
        for (i in 0..3) hero(w * (0.12f + 0.25f * i) + u * sin(drift + i * 2), h * (0.2f + 0.2f * ((i * 3) % 4)) + u * 3 * sin(drift + i), u, accents[(i + if (screen == "home") 0 else 2) % accents.size])
    }
}
