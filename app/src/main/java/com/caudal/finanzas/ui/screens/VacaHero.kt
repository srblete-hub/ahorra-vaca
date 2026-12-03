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
import androidx.compose.foundation.border
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.ui.Avatar
import com.caudal.finanzas.ui.Motion
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.SerifDisplay
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.pressable

/** Cara de la vaca: contenta, mosqueada (te has pasado hoy), normal, cansada (está pachucha) o desmayada. */
enum class VacaMood { HAPPY, GRUMPY, NEUTRAL, TIRED, FAINTED }

/** La cara según la salud de la vaca. */
fun moodFor(state: com.caudal.finanzas.domain.PetState, overToday: Boolean = false): VacaMood = when (state) {
    com.caudal.finanzas.domain.PetState.FAINTED -> VacaMood.FAINTED
    com.caudal.finanzas.domain.PetState.WEAK, com.caudal.finanzas.domain.PetState.LOW -> VacaMood.TIRED
    else -> if (overToday) VacaMood.GRUMPY else if (state == com.caudal.finanzas.domain.PetState.HAPPY) VacaMood.HAPPY else VacaMood.NEUTRAL
}

/**
 * La vaca de la marca como personaje: blandita, con volumen, manchas, cuernos y hocico rosa.
 * Respira despacio y parpadea de vez en cuando (quieta con "Quitar animaciones"). [milk] = sujeta una botella de leche.
 */
@Composable
fun VacaCharacter(modifier: Modifier = Modifier, mood: VacaMood = VacaMood.NEUTRAL, milk: Boolean = false) {
    val reduce = Motion.reduced()
    val t = rememberInfiniteTransition(label = "vaca")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "respira")
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable(keyframes { durationMillis = 4200; 1f at 0; 1f at 3900; 0.1f at 4020; 1f at 4200 }),
        label = "parpadea",
    )
    val b = if (reduce) 0f else breath
    val eyeOpen = if (reduce) 1f else blink
    Canvas(modifier.aspectRatio(1f)) {
        val k = size.minDimension / 100f
        translate((size.width - 100f * k) / 2, (size.height - 100f * k) / 2 + (1f - b) * 1.2f * k) {
            scale(k, k, pivot = Offset.Zero) {
                scale(1f, 1f + b * 0.02f, pivot = Offset(50f, 92f)) { drawVaca(mood, eyeOpen, milk) }
            }
        }
    }
}

private val Cream = Color(0xFFF3E3B5)
private val Pink = Color(0xFFF7B7C3)
private val PinkDeep = Color(0xFFE0607A)
private val Ink = Color(0xFF17150F)
private val SpotC = Color(0xFF2B2820)

private fun DrawScope.drawVaca(mood: VacaMood, eyeOpen: Float, milk: Boolean) {
    // Orejas, por detrás.
    for (side in listOf(-1f, 1f)) {
        rotate(side * 28f, Offset(50f + side * 37f, 42f)) {
            drawOval(Color(0xFFFFFDF8), Offset(50f + side * 37f - 9f, 36f), Size(18f, 11f))
            drawOval(Pink, Offset(50f + side * 37f - 6f, 38.5f), Size(12f, 6f))
        }
    }
    // Cuernos.
    for (side in listOf(-1f, 1f)) {
        val x = 50f + side * 15f
        // Cuerno en forma de cono, más lleno (igual que en el diseño de Figma).
        val horn = Path().apply {
            moveTo(50f + side * 21f, 27f); quadraticTo(50f + side * 24f, 16f, 50f + side * 28f, 11f)
            quadraticTo(50f + side * 19f, 13f, 50f + side * 12f, 24f); close()
        }
        drawPath(horn, Cream)
    }
    // Cuerpo: una judía blandita con volumen (luz arriba a la izquierda, sombra rosada abajo).
    val body = Path().apply {
        moveTo(50f, 20f)
        cubicTo(78f, 20f, 88f, 40f, 88f, 60f)
        cubicTo(88f, 82f, 72f, 94f, 50f, 94f)
        cubicTo(28f, 94f, 12f, 82f, 12f, 60f)
        cubicTo(12f, 40f, 22f, 20f, 50f, 20f)
        close()
    }
    drawPath(body, Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFF8EE), Color(0xFFF3DCD3)), center = Offset(38f, 38f), radius = 70f))
    clipPath(body) {
        // Manchas.
        drawPath(Path().apply { moveTo(62f, 18f); cubicTo(80f, 16f, 92f, 30f, 88f, 44f); cubicTo(84f, 52f, 72f, 46f, 68f, 38f); cubicTo(62f, 30f, 54f, 24f, 62f, 18f); close() }, SpotC)
        drawPath(Path().apply { moveTo(10f, 64f); cubicTo(18f, 58f, 28f, 66f, 26f, 76f); cubicTo(24f, 86f, 12f, 88f, 8f, 80f); close() }, SpotC)
        drawCircle(SpotC, 4.5f, Offset(30f, 32f))
        // Sombra suave de abajo, para el volumen.
        drawOval(Brush.verticalGradient(listOf(Color.Transparent, PinkDeep.copy(alpha = 0.18f)), startY = 78f, endY = 96f), Offset(10f, 76f), Size(80f, 22f))
    }
    // Brillo.
    rotate(-24f, Offset(32f, 30f)) { drawOval(Color.White.copy(alpha = 0.75f), Offset(24f, 26f), Size(16f, 7f)) }

    // Mejillas.
    drawCircle(Pink.copy(alpha = 0.55f), 5f, Offset(25f, 62f))
    drawCircle(Pink.copy(alpha = 0.55f), 5f, Offset(75f, 62f))

    // Ojos según el humor.
    val eyes = listOf(Offset(37f, 52f), Offset(63f, 52f))
    when (mood) {
        VacaMood.HAPPY -> eyes.forEach { e ->
            drawArc(Ink, 200f, 140f, false, Offset(e.x - 6f, e.y - 3f), Size(12f, 10f), style = Stroke(3.2f, cap = StrokeCap.Round))
        }
        VacaMood.GRUMPY -> eyes.forEachIndexed { i, e ->
            drawOval(Color.White, Offset(e.x - 7f, e.y - 6f * eyeOpen), Size(14f, 12f * eyeOpen))
            drawCircle(Ink, 3.4f, Offset(e.x + (if (i == 0) 1f else -1f), e.y + 1.5f))
            // Párpado a media asta, con la línea un poco inclinada (cara de "ya, claro").
            val lid = Path().apply {
                val tilt = if (i == 0) -1.5f else 1.5f
                moveTo(e.x - 8f, e.y - 7f); lineTo(e.x + 8f, e.y - 7f); lineTo(e.x + 8f, e.y + tilt); lineTo(e.x - 8f, e.y - tilt); close()
            }
            drawPath(lid, Color(0xFFFFF8EE))
            drawLine(Ink, Offset(e.x - 7.5f, e.y - (if (i == 0) -1.5f else 1.5f)), Offset(e.x + 7.5f, e.y + (if (i == 0) -1.5f else 1.5f)), 2.6f, cap = StrokeCap.Round)
        }
        VacaMood.NEUTRAL -> eyes.forEach { e ->
            drawOval(Ink, Offset(e.x - 4.6f, e.y - 5.4f * eyeOpen), Size(9.2f, 10.8f * eyeOpen))
            if (eyeOpen > 0.5f) drawCircle(Color.White, 1.6f, Offset(e.x - 1.6f, e.y - 2f))
        }
        // Pachucha: ojos caídos, medio cerrados, y ojeras.
        VacaMood.TIRED -> eyes.forEachIndexed { i, e ->
            drawArc(Ink, 20f, 140f, false, Offset(e.x - 6f, e.y - 6f), Size(12f, 10f), style = Stroke(3f, cap = StrokeCap.Round))
            drawArc(Color(0xFFB9A7C9), 20f, 140f, false, Offset(e.x - 5f, e.y + 1f), Size(10f, 6f), style = Stroke(1.6f, cap = StrokeCap.Round))
            val tilt = if (i == 0) 2f else -2f
            drawLine(Ink, Offset(e.x - 6f, e.y - 9f - tilt), Offset(e.x + 6f, e.y - 9f + tilt), 2f, cap = StrokeCap.Round)
        }
        // Desmayada: ojos en cruz.
        VacaMood.FAINTED -> eyes.forEach { e ->
            drawLine(Ink, Offset(e.x - 5f, e.y - 5f), Offset(e.x + 5f, e.y + 5f), 3f, cap = StrokeCap.Round)
            drawLine(Ink, Offset(e.x + 5f, e.y - 5f), Offset(e.x - 5f, e.y + 5f), 3f, cap = StrokeCap.Round)
        }
    }
    // Hocico.
    drawOval(Brush.verticalGradient(listOf(Pink, Color(0xFFF2A0AF)), startY = 62f, endY = 82f), Offset(33f, 62f), Size(34f, 20f))
    drawOval(PinkDeep.copy(alpha = 0.75f), Offset(40f, 69f), Size(5f, 6f))
    drawOval(PinkDeep.copy(alpha = 0.75f), Offset(55f, 69f), Size(5f, 6f))
    // Boca.
    when (mood) {
        VacaMood.HAPPY -> drawArc(Ink, 20f, 140f, false, Offset(45f, 80f), Size(10f, 6f), style = Stroke(2.2f, cap = StrokeCap.Round))
        VacaMood.GRUMPY -> drawLine(Ink, Offset(46f, 86f), Offset(54f, 86f), 2.2f, cap = StrokeCap.Round)
        VacaMood.NEUTRAL -> drawArc(Ink, 30f, 120f, false, Offset(46.5f, 81f), Size(7f, 4f), style = Stroke(2f, cap = StrokeCap.Round))
        VacaMood.TIRED -> drawArc(Ink, 200f, 140f, false, Offset(45f, 84f), Size(10f, 6f), style = Stroke(2.2f, cap = StrokeCap.Round))
        VacaMood.FAINTED -> drawOval(Ink, Offset(47f, 83f), Size(6f, 5f), style = Stroke(2f))
    }
    // Botella de leche entre las pezuñas.
    if (milk) {
        val bottle = Path().apply {
            moveTo(60f, 74f); lineTo(60f, 70f); quadraticTo(60f, 66f, 64f, 64f); lineTo(64f, 60f); lineTo(72f, 60f); lineTo(72f, 64f)
            quadraticTo(76f, 66f, 76f, 70f); lineTo(76f, 92f); quadraticTo(76f, 95f, 73f, 95f); lineTo(63f, 95f); quadraticTo(60f, 95f, 60f, 92f); close()
        }
        drawPath(bottle, Color.White)
        drawPath(bottle, Ink.copy(alpha = 0.12f), style = Stroke(0.8f))
        drawRoundRect(Vaca.Prado, Offset(63.5f, 57f), Size(9f, 4f), androidx.compose.ui.geometry.CornerRadius(1.5f))
        drawRoundRect(Pink, Offset(60f, 78f), Size(16f, 7f))
        // Pezuñas sujetándola.
        drawOval(Color(0xFFFFFDF8), Offset(54f, 80f), Size(10f, 8f))
        drawOval(Color(0xFFFFFDF8), Offset(72f, 80f), Size(10f, 8f))
        drawOval(SpotC, Offset(55.5f, 85.5f), Size(7f, 2.6f))
        drawOval(SpotC, Offset(73.5f, 85.5f), Size(7f, 2.6f))
    }
}

// ---------- Cabecera de Inicio ----------

/** La marca a la izquierda y la cápsula de acciones (ocultar importes, añadir, noticias, ajustes) a la derecha. */
@Composable
fun HomeTopBar(actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("ahorra, vaca", Modifier.weight(1f), fontSize = 26.sp, fontFamily = SerifDisplay, letterSpacing = (-0.3).sp, color = Color.White, maxLines = 1)
        actions()
    }
}

/** "Buenos días, (avatar) Pablo · ¿Seguimos con la racha?" en grande. */
@Composable
fun HomeGreeting(greeting: String, name: String, avatarVersion: Long, line: String) {
    // Como los titulares de Origin: serif, con el nombre en cursiva.
    val text = buildAnnotatedString {
        append("$greeting, ")
        if (name.isNotBlank()) {
            appendInlineContent("avatar", "[avatar]"); append(" ")
            withStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(name) }
            append(" ·\n")
        } else append("\n")
        append(line)
    }
    Text(
        text,
        fontSize = 36.sp, lineHeight = 40.sp, fontFamily = SerifDisplay, letterSpacing = (-0.4).sp, color = Color.White,
        inlineContent = mapOf(
            "avatar" to InlineTextContent(Placeholder(1.05.em, 1.05.em, PlaceholderVerticalAlign.TextCenter)) {
                Box(Modifier.fillMaxWidth().fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(Vaca.Pasto), contentAlignment = Alignment.Center) {
                    Avatar(name, avatarVersion, 28.dp)
                }
            },
        ),
    )
}

/** El cielo de Inicio (como el de Origin): azul con nubes suaves que se funde con el fondo oscuro. */
@Composable
fun SkyBackdrop(modifier: Modifier = Modifier) {
    val bg = P.bg
    val reduce = Motion.reduced()
    val t = rememberInfiniteTransition(label = "nubes")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "deriva")
    val d = if (reduce) 0f else drift
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(0f to Color(0xFF2F6FD0), 0.45f to Color(0xFF6FA8E8), 0.75f to Color(0xFF3A5E93), 1f to bg))
        // Nubes: óvalos blancos muy suaves que se mueven despacio.
        listOf(Triple(0.1f, 0.18f, 0.7f), Triple(0.55f, 0.32f, 0.9f), Triple(0.2f, 0.5f, 0.8f), Triple(0.75f, 0.12f, 0.6f)).forEachIndexed { i, (x, y, s) ->
            val w = size.width * 0.7f * s
            val cx = ((x + d * (0.3f + i * 0.08f)) % 1.3f - 0.15f) * size.width
            val cy = size.height * y
            drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), center = Offset(cx, cy), radius = w / 2), Offset(cx - w / 2, cy - w * 0.18f), Size(w, w * 0.36f))
            drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.25f), Color.Transparent), center = Offset(cx + w * 0.15f, cy - w * 0.08f), radius = w / 3), Offset(cx - w * 0.1f, cy - w * 0.25f), Size(w * 0.55f, w * 0.3f))
        }
    }
}

/** Tarjeta de cristal sobre el cielo, con el plan: "Hemos encontrado N acciones que podrían ahorrarte X €" (como Origin). */
@Composable
fun PlanGlassCard(actions: Int, yearly: String, nextTitle: String?, nextDetail: String?, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp)).pressable(0.98f, onClick = onClick).padding(20.dp),
    ) {
        val head = buildAnnotatedString {
            if (actions == 0) append("Todo en orden: ") else append("Hemos encontrado ")
            withStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) {
                append(if (actions == 0) "nada que mejorar" else "$actions ${if (actions == 1) "acción" else "acciones"}")
            }
            if (actions > 0) { append(" que podrían ahorrarte "); withStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(yearly) }; append(" al año") }
        }
        Text(head, fontSize = 26.sp, lineHeight = 30.sp, fontFamily = SerifDisplay, color = Color.White)
        if (nextTitle != null) {
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f)).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp)).padding(16.dp)) {
                Text("TU PRÓXIMA ACCIÓN", style = com.caudal.finanzas.ui.OverlineStyle, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.height(6.dp))
                Text(nextTitle, fontSize = 20.sp, fontFamily = SerifDisplay, color = Color.White)
                nextDetail?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Ver tu plan  →", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

/** Las dos tarjetas de arriba: tu racha (la vaca pone cara según cómo vas) y los litros de leche de tus retos. */
@Composable
fun HomeHeroCards(streakDays: Int, mood: VacaMood, litres: Int, onStreak: () -> Unit, onLitres: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(176.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.weight(1.25f).fillMaxHeight().clip(RoundedCornerShape(32.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF9CC8F5), Vaca.Prado, Color(0xFF1F4FB8))))
                .semantics { contentDescription = "Tu racha" }
                .pressable(0.98f, onClick = onStreak),
        ) {
            VacaCharacter(Modifier.align(Alignment.BottomCenter).offset(y = 24.dp).fillMaxWidth(0.95f), mood)
            Row(
                Modifier.padding(16.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(16.dp), tint = Color.White)
                Spacer(Modifier.width(4.dp))
                Text("$streakDays ${if (streakDays == 1) "día" else "días"}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        Box(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(32.dp)).background(P.chip)
                .semantics { contentDescription = "Tu leche" }
                .pressable(0.98f, onClick = onLitres),
        ) {
            VacaCharacter(Modifier.align(Alignment.BottomCenter).offset(y = 16.dp).fillMaxWidth(0.9f), VacaMood.HAPPY, milk = true)
            Row(
                Modifier.align(Alignment.TopEnd).padding(12.dp).clip(CircleShape).background(P.card).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(Vaca.Heno), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.WaterDrop, null, Modifier.size(12.dp), tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Text("$litres l", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = P.ink)
            }
        }
    }
}
