package com.caudal.finanzas.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.caudal.finanzas.ui.Motion
import kotlin.math.sin

/** Postura de la vaca de cuerpo entero. */
enum class VacaPose { STANDING, HEAD_DOWN, LYING }

private val Coat = Color(0xFFFFFDF8)
private val CoatShade = Color(0xFFE9DED3)
private val Patch = Color(0xFF26231D)
private val PatchShade = Color(0xFF14120E)
private val Muzzle = Color(0xFFF0B9BE)
private val MuzzleDeep = Color(0xFFD98C95)
private val Hoof = Color(0xFF4A4038)
private val HornC = Color(0xFFEADDB8)
private val Udder = Color(0xFFF4B6BF)
private val EyeInk = Color(0xFF15120E)

/**
 * La vaca de cuerpo entero (frisona de perfil, original): patas con pezuñas, ubre, cola que se mueve, cabeza negra
 * con lucero blanco y hocico rosa. Respira, mueve la cola, rumia y parpadea; [pose] según su salud
 * (de pie, cabeza gacha si está pachucha, tumbada si se ha desmayado). Lienzo de 200 × 140.
 */
@Composable
fun VacaFullBody(modifier: Modifier = Modifier, mood: VacaMood = VacaMood.HAPPY, pose: VacaPose = VacaPose.STANDING) {
    val reduce = Motion.reduced()
    val t = rememberInfiniteTransition(label = "vacaEntera")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "respira")
    val tail by t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "cola")
    val chew by t.animateFloat(0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "rumia")
    val blink by t.animateFloat(1f, 1f, infiniteRepeatable(keyframes { durationMillis = 4600; 1f at 0; 1f at 4300; 0.1f at 4420; 1f at 4600 }), label = "parpadeo")
    val b = if (reduce) 0f else breath
    val tl = if (reduce) 0f else tail
    val ch = if (reduce || pose == VacaPose.LYING) 0f else chew
    val eye = if (reduce) 1f else blink
    Canvas(modifier.aspectRatio(200f / 140f)) {
        val k = size.width / 200f
        scale(k, k, pivot = Offset.Zero) { drawCow(mood, pose, b, tl, ch, eye) }
    }
}

private fun DrawScope.drawCow(mood: VacaMood, pose: VacaPose, breath: Float, tail: Float, chew: Float, eye: Float) {
    val lying = pose == VacaPose.LYING
    val drop = if (lying) 26f else 0f
    // Sombra en el suelo.
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(24f, 122f), Size(160f, 14f))

    if (!lying) {
        // Patas del lado de allá (más oscuras).
        leg(50f, 84f, 124f, far = true)
        leg(134f, 86f, 124f, far = true)
    }

    translate(0f, drop) {
        // Cola (detrás del cuerpo): se balancea.
        val swing = sin(tail) * if (lying) 4f else 10f
        val tailPath = Path().apply { moveTo(42f, 52f); cubicTo(30f + swing * 0.3f, 62f, 28f + swing * 0.7f, 82f, 30f + swing, 100f) }
        drawPath(tailPath, CoatShade, style = Stroke(3.4f, cap = StrokeCap.Round))
        drawOval(Patch, Offset(26f + swing, 96f), Size(9f, 14f))

        // Cuerpo: un barril con volumen.
        val body = Path().apply {
            moveTo(40f, 60f)
            cubicTo(40f, 42f, 60f, 35f, 90f, 36f)
            cubicTo(118f, 37f, 140f, 39f, 150f, 52f)
            cubicTo(158f, 63f, 156f, 84f, 146f, 92f)
            cubicTo(128f, 101f, 70f, 101f, 52f, 94f)
            cubicTo(42f, 90f, 38f, 76f, 40f, 60f)
            close()
        }
        scale(1f, 1f + breath * 0.018f, pivot = Offset(95f, 96f)) {
            drawPath(body, Brush.radialGradient(listOf(Color.White, Coat, CoatShade), center = Offset(88f, 48f), radius = 80f))
            clipPath(body) {
                // Manchas de frisona.
                drawPath(Path().apply { moveTo(58f, 34f); cubicTo(80f, 30f, 96f, 40f, 92f, 56f); cubicTo(88f, 70f, 70f, 74f, 60f, 64f); cubicTo(50f, 56f, 46f, 40f, 58f, 34f); close() }, Patch)
                drawPath(Path().apply { moveTo(112f, 36f); cubicTo(130f, 34f, 146f, 44f, 142f, 60f); cubicTo(138f, 72f, 122f, 70f, 114f, 62f); cubicTo(106f, 54f, 102f, 40f, 112f, 36f); close() }, Patch)
                drawPath(Path().apply { moveTo(96f, 80f); cubicTo(108f, 74f, 124f, 80f, 122f, 92f); cubicTo(120f, 102f, 100f, 104f, 94f, 96f); close() }, Patch)
                drawPath(Path().apply { moveTo(36f, 70f); cubicTo(46f, 66f, 54f, 74f, 50f, 86f); cubicTo(46f, 96f, 34f, 94f, 32f, 84f); close() }, Patch)
                // Sombra de la barriga y brillo del lomo.
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x33000000)), startY = 76f, endY = 102f), Offset(30f, 76f), Size(140f, 30f))
                drawOval(Color.White.copy(alpha = 0.35f), Offset(70f, 37f), Size(50f, 8f))
            }
        }
        // Ubre.
        if (!lying) {
            drawOval(Udder, Offset(62f, 92f), Size(24f, 13f))
            for (x in listOf(66f, 72f, 78f)) drawRoundRect(MuzzleDeep, Offset(x, 103f), Size(3f, 5f), CornerRadius(1.5f))
        }
    }

    if (!lying) {
        // Patas del lado de acá.
        leg(62f, 88f, 126f, far = false)
        leg(124f, 90f, 126f, far = false)
    } else {
        // Patas dobladas bajo el cuerpo.
        drawRoundRect(Coat, Offset(54f, 116f), Size(30f, 9f), CornerRadius(4.5f)); drawRoundRect(Hoof, Offset(80f, 116f), Size(7f, 9f), CornerRadius(3f))
        drawRoundRect(Coat, Offset(118f, 116f), Size(28f, 9f), CornerRadius(4.5f)); drawRoundRect(Hoof, Offset(143f, 116f), Size(7f, 9f), CornerRadius(3f))
    }

    // Cabeza y cuello: rumia (sube y baja un pelo), gacha si está pachucha, apoyada en el suelo si está tumbada.
    val headAngle = when (pose) { VacaPose.STANDING -> chew * 1.5f; VacaPose.HEAD_DOWN -> 22f + chew; VacaPose.LYING -> 30f }
    translate(0f, drop * 0.85f) {
        rotate(headAngle, Offset(146f, 52f)) { head(mood, chew, eye) }
    }
}

/** Una pata con su rodilla y la pezuña. */
private fun DrawScope.leg(x: Float, top: Float, bottom: Float, far: Boolean) {
    val c = if (far) CoatShade else Coat
    val p = Path().apply {
        moveTo(x, top); lineTo(x + 11f, top); lineTo(x + 10f, bottom - 14f); quadraticTo(x + 11f, bottom - 10f, x + 10f, bottom - 6f)
        lineTo(x + 1f, bottom - 6f); quadraticTo(x, bottom - 10f, x + 1f, bottom - 14f); close()
    }
    drawPath(p, c)
    if (!far) drawPath(p, Color(0x14000000), style = Stroke(0.8f))
    drawRoundRect(if (far) Color(0xFF3A322B) else Hoof, Offset(x, bottom - 7f), Size(11.5f, 7f), CornerRadius(2.5f))
}

/** La cabeza: negra con lucero blanco, hocico rosa, oreja, cuerno y ojo según el humor. */
private fun DrawScope.head(mood: VacaMood, chew: Float, eye: Float) {
    // Cuello.
    drawPath(Path().apply { moveTo(136f, 42f); cubicTo(146f, 38f, 154f, 40f, 158f, 46f); lineTo(156f, 74f); cubicTo(148f, 78f, 140f, 72f, 138f, 64f); close() }, Patch)
    // Oreja de atrás y cuerno.
    drawPath(Path().apply { moveTo(158f, 36f); quadraticTo(162f, 24f, 168f, 22f); quadraticTo(166f, 30f, 164f, 38f); close() }, HornC)
    // Cabeza.
    val headPath = Path().apply {
        moveTo(152f, 38f)
        cubicTo(160f, 30f, 176f, 30f, 182f, 40f)
        cubicTo(188f, 50f, 192f, 62f, 190f, 70f)
        cubicTo(187f, 80f, 170f, 82f, 162f, 76f)
        cubicTo(154f, 70f, 148f, 52f, 152f, 38f)
        close()
    }
    drawPath(headPath, Brush.linearGradient(listOf(Patch, PatchShade), start = Offset(150f, 34f), end = Offset(190f, 80f)))
    clipPath(headPath) {
        // Lucero blanco por la frente y la cara.
        drawPath(Path().apply { moveTo(166f, 31f); cubicTo(174f, 34f, 178f, 44f, 180f, 56f); cubicTo(182f, 64f, 186f, 70f, 190f, 72f); lineTo(176f, 80f); cubicTo(172f, 66f, 168f, 50f, 162f, 38f); close() }, Coat)
    }
    // Oreja de delante.
    rotate(-28f, Offset(152f, 44f)) {
        drawOval(Patch, Offset(136f, 40f), Size(18f, 9f))
        drawOval(Muzzle.copy(alpha = 0.8f), Offset(139f, 42f), Size(12f, 5f))
    }
    // Hocico (se mueve un poco al rumiar).
    val jaw = chew * 1.2f
    drawOval(Brush.verticalGradient(listOf(Muzzle, MuzzleDeep), startY = 62f, endY = 82f), Offset(174f, 62f + jaw * 0.3f), Size(20f, 17f + jaw))
    drawOval(MuzzleDeep.copy(alpha = 0.9f), Offset(185f, 66f), Size(4f, 5f))
    drawArc(EyeInk.copy(alpha = 0.6f), 20f, 120f, false, Offset(177f, 74f + jaw), Size(10f, 4f), style = Stroke(1.2f, cap = StrokeCap.Round))
    // Ojo según el humor.
    // El ojo, sobre lo negro (a la izquierda del lucero).
    val e = Offset(160f, 50f)
    when (mood) {
        VacaMood.HAPPY -> drawArc(Color.White, 200f, 140f, false, Offset(e.x - 4.5f, e.y - 2f), Size(9f, 7f), style = Stroke(2.2f, cap = StrokeCap.Round))
        VacaMood.FAINTED -> {
            drawLine(Color.White, Offset(e.x - 4f, e.y - 4f), Offset(e.x + 4f, e.y + 4f), 2f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(e.x + 4f, e.y - 4f), Offset(e.x - 4f, e.y + 4f), 2f, cap = StrokeCap.Round)
        }
        VacaMood.TIRED -> {
            drawOval(Color.White, Offset(e.x - 4f, e.y - 1f), Size(8f, 4f))
            drawCircle(EyeInk, 1.8f, Offset(e.x, e.y + 1f))
            drawLine(Color.White.copy(alpha = 0.7f), Offset(e.x - 5f, e.y - 3f), Offset(e.x + 4f, e.y - 1f), 1.4f, cap = StrokeCap.Round)
        }
        VacaMood.GRUMPY -> {
            drawOval(Color.White, Offset(e.x - 4.5f, e.y - 2f), Size(9f, 6f))
            drawCircle(EyeInk, 2.2f, Offset(e.x + 0.5f, e.y + 1f))
            drawRect(Patch, Offset(e.x - 5f, e.y - 4f), Size(10f, 3.5f))
            drawLine(Color.White, Offset(e.x - 5f, e.y - 0.5f), Offset(e.x + 5f, e.y - 1.5f), 1.4f, cap = StrokeCap.Round)
        }
        VacaMood.NEUTRAL -> {
            drawOval(Color.White, Offset(e.x - 4.5f, e.y - 3.5f * eye), Size(9f, 7f * eye))
            drawCircle(EyeInk, 2.6f * eye.coerceAtLeast(0.3f), Offset(e.x + 0.5f, e.y))
            if (eye > 0.5f) drawCircle(Color.White, 0.9f, Offset(e.x - 0.5f, e.y - 1f))
        }
    }
    // Pestañas.
    if (mood != VacaMood.FAINTED) drawLine(Color.White.copy(alpha = 0.5f), Offset(e.x + 3f, e.y - 4f), Offset(e.x + 5f, e.y - 6f), 0.8f, cap = StrokeCap.Round)
}

/** La postura según cómo está la vaca. */
fun poseFor(state: com.caudal.finanzas.domain.PetState): VacaPose = when (state) {
    com.caudal.finanzas.domain.PetState.FAINTED -> VacaPose.LYING
    com.caudal.finanzas.domain.PetState.WEAK, com.caudal.finanzas.domain.PetState.LOW -> VacaPose.HEAD_DOWN
    else -> VacaPose.STANDING
}
