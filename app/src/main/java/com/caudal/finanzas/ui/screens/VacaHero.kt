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

/** Cara de la vaca: contenta, mosqueada (te has pasado hoy), normal, cansada (está pachucha) desmayada o pensando. */
enum class VacaMood { HAPPY, GRUMPY, NEUTRAL, TIRED, FAINTED, THINKING }

/** La cara según la salud de la vaca. */
fun moodFor(state: com.caudal.finanzas.domain.PetState, overToday: Boolean = false): VacaMood = when (state) {
    com.caudal.finanzas.domain.PetState.FAINTED -> VacaMood.FAINTED
    com.caudal.finanzas.domain.PetState.WEAK, com.caudal.finanzas.domain.PetState.LOW -> VacaMood.TIRED
    else -> if (overToday) VacaMood.GRUMPY else if (state == com.caudal.finanzas.domain.PetState.HAPPY) VacaMood.HAPPY else VacaMood.NEUTRAL
}

/** La vaca de la marca en 3D (modelo propio, `ui/penny/Cow3D.kt`). [milk] = sujeta una botella de leche. */
@Composable
fun VacaCharacter(modifier: Modifier = Modifier, mood: VacaMood = VacaMood.NEUTRAL, milk: Boolean = false) =
    com.caudal.finanzas.ui.penny.Cow3D(if (milk) com.caudal.finanzas.ui.penny.CowKind.MILK else com.caudal.finanzas.ui.penny.CowKind.MASCOT, mood, modifier)

// ---------- Cabecera de Inicio ----------

/** Tu plan: cuántas acciones hay, lo que suman al año y la siguiente. */
@Composable
fun PlanGlassCard(actions: Int, yearly: String, nextTitle: String?, nextDetail: String?, onClick: () -> Unit) {
    com.caudal.finanzas.ui.MCard(onClick = onClick) {
        Text(
            buildAnnotatedString {
                if (actions == 0) append("Todo en orden: nada que mejorar") else {
                    append("Tienes $actions ${if (actions == 1) "mejora" else "mejoras"} a mano\n")
                    withStyle(androidx.compose.ui.text.SpanStyle(color = P.accent)) { append("${if (actions == 1) "Te ahorra" else "Te ahorran"} $yearly al año") }
                }
            },
            fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, color = P.ink,
        )
        if (nextTitle != null) {
            Spacer(Modifier.height(16.dp))
            Text(nextTitle, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = P.ink)
            nextDetail?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = P.muted, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.clip(CircleShape).background(P.brand).padding(horizontal = 18.dp, vertical = 10.dp)) { Text("Ver tu plan", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.onBrand) }
    }
}

/** Las dos tarjetas de arriba: tu racha (la vaca pone cara según cómo vas) y los litros de leche de tus retos. */
@Composable
fun HomeHeroCards(streakDays: Int, mood: VacaMood, litres: Int, onStreak: () -> Unit, onLitres: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(176.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.weight(1.25f).fillMaxHeight().clip(RoundedCornerShape(32.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7FD4FB), Color(0xFF1AADF9), Color(0xFF0091EB))))
                .semantics { contentDescription = "Tu racha" }
                .pressable(0.98f, onClick = onStreak),
        ) {
            VacaCharacter(Modifier.align(Alignment.BottomCenter).offset(y = 14.dp).fillMaxWidth(0.92f), mood)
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
            VacaCharacter(Modifier.align(Alignment.BottomCenter).offset(y = 6.dp).fillMaxWidth(0.94f), VacaMood.HAPPY, milk = true)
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
