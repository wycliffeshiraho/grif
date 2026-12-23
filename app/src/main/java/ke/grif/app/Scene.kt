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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.delay
import kotlin.math.sin

// Small animal faces: 0 teddy bear, 1 wolf, 2 lion, 3 black panther.
private fun DrawScope.animal(x: Float, y: Float, u: Float, kind: Int) {
    val fur = listOf(Color(0xFFA9713F), Color(0xFF8C96A3), Color(0xFFE3A53C), Color(0xFF15151B))[kind]
    val dark = Color(0xFF2B1B12)
    fun dot(dx: Float, dy: Float, r: Float, c: Color) = drawCircle(c, u * r, Offset(x + u * dx, y + u * dy))
    dot(0f, 0f, 1.9f, Color.White.copy(alpha = 0.35f))
    if (kind == 2) for (i in 0..11) dot(1.3f * kotlin.math.cos(i * 0.5236f), 1.3f * sin(i * 0.5236f), 0.55f, Color(0xFF9A5418))
    for (side in listOf(-1f, 1f)) {
        if (kind == 1) drawPath(Path().apply {
            moveTo(x + side * u * 1.1f, y - u * 1.9f)
            lineTo(x + side * u * 1.1f, y - u * 0.3f)
            lineTo(x + side * u * 0.2f, y - u * 0.9f)
            close()
        }, fur)
        else dot(side * 0.85f, -0.85f, if (kind == 0) 0.55f else 0.4f, fur)
    }
    dot(0f, 0f, 1.15f, fur)
    dot(0f, 0.5f, 0.55f, if (kind == 3) Color(0xFF34343F) else Color(0xFFF3E2C7))
    for (side in listOf(-1f, 1f)) dot(side * 0.45f, -0.2f, 0.18f, if (kind == 3) Color(0xFFFFD43B) else dark)
    dot(0f, 0.3f, 0.2f, if (kind == 3) Color(0xFF8A6070) else dark)
}

@Composable
fun Backdrop(screen: String) {
    var world by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { world++; delay(1000) } }
    val city = screen == "settings"
    val night = androidx.compose.material3.MaterialTheme.colorScheme.background.red < 0.5f
    val tint by animateColorAsState(accents[world % accents.size], tween(1000, easing = LinearEasing), label = "world")
    val drift by rememberInfiniteTransition(label = "float").animateFloat(0f, 6.283f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "drift")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val u = w / 40
        if (city) {
            drawRect(if (night) Color(0xFF0B1020) else Color(0xFFDDE7F5))
            drawCircle(Color(0xFFE8E2C0), u * 3, Offset(w * 0.78f, h * 0.14f))
            for (i in 0..9) {
                val top = h * (0.62f + 0.04f * ((i * 7) % 5))
                drawRect(if (night) Color(0xFF1C2238) else Color(0xFFB7C4DA), Offset(i * w / 10, top), Size(w / 11, h - top))
                drawRect(Color(0xFFE0A940), Offset(i * w / 10 + u, top + u * 2), Size(u * 0.6f, u))
            }
        } else {
            drawRect(tint.copy(alpha = 0.16f))
            for (i in 0..2) drawCircle(tint.copy(alpha = 0.14f), u * (8 + i * 3), Offset(w * (0.2f + 0.35f * i), h * (0.25f + 0.25f * i) + u * sin(drift + i)))
        }
        for (i in 0..5) animal(w * (0.1f + 0.16f * i) + u * sin(drift + i * 2), h * (0.1f + 0.16f * ((i * 5) % 6)) + u * 2 * sin(drift + i), u, (i + if (screen == "home") 0 else 1) % 4)
    }
}

// Shares spare height between items, never closer than 12dp.
object Spread : androidx.compose.foundation.layout.Arrangement.Vertical {
    override val spacing = androidx.compose.ui.unit.Dp(12f)
    override fun androidx.compose.ui.unit.Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val used = sizes.sum()
        val gap = maxOf(spacing.roundToPx(), (totalSize - used) / (sizes.size + 1))
        var y = maxOf(0, (totalSize - used - gap * (sizes.size - 1)) / 2)
        for (i in sizes.indices) { outPositions[i] = y; y += sizes[i] + gap }
    }
}
