package com.caudal.finanzas.ui.penny

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import com.caudal.finanzas.ui.Motion
import com.caudal.finanzas.ui.screens.VacaMood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** La cara que toca a cada ánimo. */
internal fun faceOf(m: VacaMood) = when (m) {
    VacaMood.HAPPY -> CowFace(joy = 1f, mouth = 1.3f)
    VacaMood.NEUTRAL -> CowFace(mouth = 1f)
    VacaMood.GRUMPY -> CowFace(lid = 0.5f, tilt = 1f, mouth = 0f)
    VacaMood.TIRED -> CowFace(open = 0.9f, lid = 0.55f, tilt = -0.8f, mouth = -1.2f)
    VacaMood.FAINTED -> CowFace(cross = 1f, gape = 1f)
    VacaMood.THINKING -> CowFace(mouth = 0.2f, lookX = 0.8f, lookY = 0.9f)
}

/**
 * La vaca en 3D y viva: respira, parpadea, mira alrededor y pasa de una cara a otra con un muelle.
 * [spin] son vueltas (1 = una vuelta entera). Con "Quitar animaciones" se queda quieta.
 */
@Composable
internal fun Cow3D(kind: CowKind, mood: VacaMood, modifier: Modifier = Modifier, lively: Boolean = false, spin: () -> Float = { 0f }, squash: () -> Float = { 0f }) {
    val context = LocalContext.current
    val renderer = remember { CowRenderer(CowModel.get(context)) }
    val reduce = Motion.reduced()
    var ms by remember { mutableLongStateOf(0L) }
    val phase = remember { (Math.random() * 4000).toLong() }
    // La protagonista va a todos los fotogramas; las pequeñas, a la mitad, para no gastar batería.
    if (!reduce) LaunchedEffect(lively) { var n = 0; while (true) withInfiniteAnimationFrameMillis { if (lively || n++ % 2 == 0) ms = it } }
    val to = faceOf(mood)
    val soft = spring<Float>(dampingRatio = 0.7f, stiffness = 260f)
    val open by animateFloatAsState(to.open, soft, label = "ojos"); val joy by animateFloatAsState(to.joy, soft, label = "risa")
    val lid by animateFloatAsState(to.lid, soft, label = "párpado"); val tilt by animateFloatAsState(to.tilt, soft, label = "ceño")
    val cross by animateFloatAsState(to.cross, soft, label = "cruz"); val mouth by animateFloatAsState(to.mouth, soft, label = "boca"); val gape by animateFloatAsState(to.gape, soft, label = "abierta")
    val lookX by animateFloatAsState(to.lookX, soft, label = "mira"); val lookY by animateFloatAsState(to.lookY, soft, label = "mira arriba")
    val think by animateFloatAsState(if (mood == VacaMood.THINKING) 1f else 0f, soft, label = "piensa")
    // Un botecito al cambiar de cara.
    val pop = remember { Animatable(0f) }
    LaunchedEffect(mood) { if (ms != 0L) { pop.snapTo(0.10f); pop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 300f)) } }

    val bodyKind = kind == CowKind.STANDING || kind == CowKind.LYING
    // Se dibuja al doble y se reduce, para que el borde salga liso.
    Canvas(modifier.aspectRatio(if (bodyKind) 1.45f else 1.2f).smooth()) {
        val t = (ms + phase) / 1000f
        fun wave(period: Float, shift: Float = 0f) = if (reduce) 0f else sin((t / period + shift) * 2 * PI.toFloat())
        val blinkAt = t % 3.4f; val blink = if (reduce || blinkAt > 0.14f) 1f else abs(blinkAt - 0.07f) / 0.07f
        // Mira a un lado, al otro y abajo de vez en cuando.
        val look = if (reduce) 0 else (t / 2.6f).toInt() % 5
        val glance = when (look) { 1 -> -0.7f; 3 -> 0.7f; else -> 0f } * (1 - joy) * (1 - cross) * ((t % 2.6f) * 5f).coerceAtMost(1f) * ((2.6f - t % 2.6f) * 5f).coerceAtMost(1f)
        val awake = 1 - cross
        val face = CowFace(open * blink, joy, lid, tilt, cross, mouth, gape, lookX + glance, lookY)
        val pose = CowPose(
            yaw = spin() * 2 * PI.toFloat() + (glance * 0.16f + wave(7f) * 0.05f) * awake * (if (bodyKind) 0.3f else 1f),
            pitch = 0.05f, roll = (wave(6f) * 0.03f + think * wave(1.8f) * 0.09f) * awake,
            headYaw = glance * 0.18f, headRoll = wave(5f) * 0.03f * awake + lid * (1 - tilt.coerceAtLeast(0f)) * 0.08f, headDrop = if (tilt < 0) 0.42f * lid / 0.55f else 0f,
            tail = wave(2.4f) * 0.45f * (0.3f + 0.7f * awake), squash = -wave(3.4f) * 0.012f + pop.value + squash(),
        )
        drawIntoCanvas { renderer.draw(it.nativeCanvas, size.width, size.height, kind, face, pose) }
    }
}

/** Mide el doble por dentro y se enseña a la mitad: el borde de los triángulos queda liso. */
private fun Modifier.smooth(): Modifier = layout { m, c ->
    val p = m.measure(c.copy(minWidth = c.minWidth * 2, maxWidth = c.maxWidth * 2, minHeight = c.minHeight * 2, maxHeight = c.maxHeight * 2))
    layout(p.width / 2, p.height / 2) {
        p.placeWithLayer(-p.width / 4, -p.height / 4) { scaleX = 0.5f; scaleY = 0.5f; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    }
}

/** Sombra blanda en el suelo; se encoge cuando la vaca sube. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.floorShadow(center: Offset, width: Float, color: Color = Color(0xFF2E6FB8), alpha: Float = 0.28f) {
    val r = width / 2
    drawContext.canvas.save(); drawContext.transform.translate(center.x, center.y); drawContext.transform.scale(1f, 0.16f, Offset.Zero)
    drawRect(Brush.radialGradient(0f to color.copy(alpha = alpha), 0.6f to color.copy(alpha = alpha * 0.45f), 1f to Color.Transparent, center = Offset.Zero, radius = r), Offset(-r, -r), Size(r * 2, r * 2))
    drawContext.canvas.restore()
}
