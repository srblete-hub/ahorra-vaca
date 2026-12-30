package com.caudal.finanzas.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Colores de la marca "Ahorra, vaca". Los que llevan texto encima cambian entre claro y oscuro. */
object Vaca {
    internal var dark by androidx.compose.runtime.mutableStateOf(false)
    val Leche = Color(0xFFF4F4F5)
    val Tinta = Color(0xFF0B0D11)
    /** Azul de los datos: barra elegida, anillos, enlaces. */
    val Prado get() = if (dark) Color(0xFF4F8CFF) else Color(0xFF007ACC)
    /** Texto sobre [Pasto]. */
    val PradoOscuro get() = if (dark) Color(0xFFA9C8FF) else Color(0xFF005C9C)
    /** Azul suave: fondos de iconos, barras sin elegir, píldoras. */
    val Pasto get() = if (dark) Color(0xFF172540) else Color(0xFFDFF3FE)
    val Ubre = Color(0xFFFF8FA3)
    val UbreFuerte get() = if (dark) Color(0xFFF87171) else Color(0xFFD02F63)
    val UbreSuave get() = if (dark) Color(0xFF3A1A20) else Color(0xFFFFE6ED)
    /** Dorado suave de la leche. */
    val Heno = Color(0xFFF5C542)
    val Mancha get() = if (dark) Color(0xFF1F1F22) else Color(0xFFE6E9EF)
}

// Las manchas de vaca (mismas formas que la presentación de la marca), en una caja de 320 × 200.
private val SPOTS = listOf(
    "M-10 18c22-14 64-12 78 8 12 18-4 40-26 46-20 6-30 22-50 18-20-4-24-58-2-72Z",
    "M206 -14c30-6 66 6 72 30 6 22-18 32-12 52 6 18-20 30-40 22-22-8-14-30-34-42-22-14-22-56 14-62Z",
    "M118 120c20-10 48-4 56 14 8 16-6 30-24 34-18 4-40-2-44-18-4-12 2-24 12-30Z",
    "M268 148c18-8 44 0 50 18 6 16-10 32-30 32s-36-10-36-24c0-12 6-20 16-26Z",
    "M30 168c10-6 26-4 30 6s-4 20-16 22-24-4-24-12 2-12 10-16Z",
)

/**
 * Las manchas, escaladas para cubrir la caja (como `slice` en SVG). Se mueven muy despacio: cada una
 * deriva unos pocos puntos, gira un pelo y se estira y encoge, así cambia de sitio y de forma sin llamar la atención.
 */
@Composable
fun Spots(modifier: Modifier = Modifier, tone: Color = Vaca.Mancha, still: Boolean = false) {
    val paths = remember { SPOTS.map { PathParser().parsePathString(it).toPath() } }
    val centers = remember(paths) { paths.map { it.getBounds().center } }
    val phase = if (still) 0f else {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "manchas")
        val v by t.animateFloat(
            0f, (2 * Math.PI).toFloat(),
            androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(18_000, easing = androidx.compose.animation.core.LinearEasing)),
            label = "fase",
        )
        v
    }
    Canvas(modifier) {
        val k = maxOf(size.width / 320f, size.height / 200f)
        translate((size.width - 320f * k) / 2, (size.height - 200f * k) / 2) {
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                paths.forEachIndexed { i, path ->
                    // Cada mancha con su propio ritmo (1 o 2 vueltas por ciclo) y desfase, para que no vayan a la par.
                    val a = phase * (1 + i % 2) + i * 1.3f
                    val dx = kotlin.math.sin(a) * 4f
                    val dy = kotlin.math.cos(a * 0.8f + i) * 3f
                    val sx = 1f + kotlin.math.sin(a + 0.7f) * 0.05f
                    val sy = 1f - kotlin.math.sin(a + 0.7f) * 0.04f
                    val c = centers[i]
                    withTransform({
                        translate(dx, dy)
                        rotate(kotlin.math.sin(a * 0.6f) * 4f, c)
                        scale(sx, sy, c)
                    }) { drawPath(path, tone) }
                }
            }
        }
    }
}

/**
 * La tarjeta del banco de la marca: tinta con manchas. Dentro, los colores del tema se invierten
 * (texto leche) para que cualquier contenido se lea sin tocarlo.
 */
@Composable
fun SpottedCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), content = content)
}
