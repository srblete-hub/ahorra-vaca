package com.caudal.finanzas.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.GoalStatus
import com.caudal.finanzas.ui.LocalMoney
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ES = Locale.forLanguageTag("es-ES")
private val Ink = Color(0xFF17150F)
private val Muted = Color(0xFF7C7566)
private val Chip = Color(0xFFEDE6D6)
private val Sparkle get() = com.caudal.finanzas.ui.Vaca.Prado
private val Serif @Composable get() = com.caudal.finanzas.ui.SerifDisplay
/** Euros sin céntimos, como en la referencia ("3.240 €"). */
private fun whole(v: Double) = String.format(ES, "%,.0f €", v)

/** Etiqueta pequeña con destello, como "✦ Mira suggests". */
@Composable
private fun SparkLabel(text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFDCEBD3), Color(0xFFEAF2E4))))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.caudal.finanzas.R.drawable.ic_pepe), null, Modifier.size(20.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 13.sp, color = Ink)
    }
}

@Composable
private fun PillButton(text: String, dark: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(CircleShape).background(if (dark) Ink else Chip).clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else Ink) }
}

/** Objetivo de ahorro al estilo de la referencia: cabecera bronce con el anillo, acciones y el detalle con las semanas. */
@Composable
fun SavingsGoalHero(
    g: GoalStatus, weekly: List<Pair<String, Double>>, thisWeek: Double?, locked: Boolean, weeklyTip: Boolean,
    onWithdraw: () -> Unit, onAdd: () -> Unit, onLock: () -> Unit, onWeeklyTip: (Boolean) -> Unit, onEdit: () -> Unit,
) {
    val money = LocalMoney.current
    val frac = if (g.goal.target > 0) (g.current / g.goal.target).coerceIn(0.0, 1.0) else 0.0
    val left = (g.goal.target - g.current).coerceAtLeast(0.0)
    val today = java.time.LocalDate.now()
    val eta = if (left <= 0) today else if (g.pace > 0) today.plusDays((left / g.pace * 30.4).toLong()) else null
    val fmtDate = DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", ES)
    val weeksDiff = eta?.let { java.time.temporal.ChronoUnit.WEEKS.between(it, g.goal.deadline) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Brush.verticalGradient(listOf(Color(0xFF0A7BC9), Color(0xFF0868AD), Color(0xFF06548D))))) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(g.goal.name.ifBlank { "Mi objetivo" }, fontSize = 32.sp, fontFamily = Serif, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
            Text("${whole(g.current)} de ${whole(g.goal.target)}", fontSize = 16.sp, color = Color.White.copy(alpha = 0.8f))
        }
        // Progreso con el anillo.
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.14f)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Progreso del objetivo", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color.White)
                Text(if (left <= 0) "¡Conseguido!" else "Te faltan ${whole(left)}", fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f))
            }
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(Color.White.copy(alpha = 0.25f), -90f, 360f, false, style = Stroke(5.dp.toPx()))
                    drawArc(Color.White, -90f, (360 * frac).toFloat(), false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                }
                Text("${(frac * 100).toInt()}%", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
        // Acciones.
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalAction(Icons.Filled.Remove, "Retirar", Modifier.weight(1f), enabled = !locked, onClick = onWithdraw)
            GoalAction(Icons.Filled.Add, "Añadir", Modifier.weight(1f), onClick = onAdd)
            GoalAction(if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen, if (locked) "Bloqueado" else "Bloquear", Modifier.weight(1f), onClick = onLock)
        }
        // Detalle en blanco.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Color.White).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().padding(bottom = 16.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 40.dp, height = 4.dp).clip(CircleShape).background(Color(0xFFEDE6D6)))
            }
            Row(Modifier.clickable(onClick = onEdit), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFDFF3FE)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Flag, null, Modifier.size(24.dp), tint = com.caudal.finanzas.ui.Vaca.Prado)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Fecha estimada", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Ink)
                    Text(
                        when {
                            eta == null -> "Aún no ahorras para él: empieza con algo cada semana"
                            weeksDiff == null || weeksDiff == 0L -> eta.format(fmtDate)
                            weeksDiff > 0 -> eta.format(fmtDate) + " · $weeksDiff ${if (weeksDiff == 1L) "semana" else "semanas"} antes"
                            else -> eta.format(fmtDate) + " · ${-weeksDiff} ${if (weeksDiff == -1L) "semana" else "semanas"} tarde"
                        },
                        fontSize = 14.sp, color = Muted,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(24.dp), tint = Ink)
            }
            Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(1.dp).background(Color(0xFFEDE6D6)))
            DetailRow(Icons.Filled.CalendarMonth, "Fecha de inicio", g.goal.start.format(DateTimeFormatter.ofPattern("d MMM yyyy", ES)))
            DetailRow(Icons.Filled.Schedule, "Quedan", "${java.time.temporal.ChronoUnit.DAYS.between(today, g.goal.deadline).coerceAtLeast(0)} días")
        }
    }
}

@Composable
private fun GoalAction(icon: ImageVector, label: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = if (enabled) 1f else 0.5f)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Chip), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(16.dp), tint = Ink) }
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Ink, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = Muted)
        Spacer(Modifier.width(16.dp))
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = Muted)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Ink)
    }
}

