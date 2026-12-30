package com.caudal.finanzas.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.GoalStatus
import com.caudal.finanzas.ui.BigAmountInput
import com.caudal.finanzas.ui.BrandButton
import com.caudal.finanzas.ui.FieldLabel
import com.caudal.finanzas.ui.FormSheet
import com.caudal.finanzas.ui.IconTile
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MCard
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.ProgressLine
import com.caudal.finanzas.ui.SeriesColors
import com.caudal.finanzas.ui.TextInput
import com.caudal.finanzas.ui.currencySymbol
import com.caudal.finanzas.ui.editable
import com.caudal.finanzas.ui.toAmount
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

private val es = Locale.forLanguageTag("es-ES")
private val Amber = Color(0xFFFFB020)
private fun years(v: Double) = String.format(es, "%.1f", abs(v))

// ---------- Objetivo ----------

/** El objetivo: progreso, cuánto hace falta al mes, si llegas a tiempo, consejos y un botón para ajustar el reparto. */
@Composable
fun GoalCard(g: GoalStatus?, onEdit: () -> Unit, onApplyPct: ((Double) -> Unit)?) {
    val money = LocalMoney.current
    if (g == null) {
        MCard(onClick = onEdit, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Filled.Flag, SeriesColors[0], 40.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ponte un objetivo", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    Text("Ej.: 10.000 € ahorrados en 5 años. Te digo cuánto apartar y cómo llegar.", fontSize = 14.sp, color = P.muted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = P.muted)
            }
        }
        return
    }
    val color = if (g.onTrack) P.gain else Color(0xFFFF9F0A)
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Filled.Flag, color, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(g.goal.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                Text("${money.format(g.goal.target)} · para ${g.goal.deadline.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", es))}", fontSize = 14.sp, color = P.muted)
            }
            Text("Editar", fontSize = 14.sp, color = P.accent, modifier = Modifier.clip(CircleShape).clickable(onClick = onEdit).padding(8.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(money.format(g.current), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Text("  de ${money.format(g.goal.target)}", fontSize = 16.sp, color = P.muted, modifier = Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.weight(1f))
            Text("${(g.progress * 100).toInt()} %", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color)
        }
        Spacer(Modifier.height(8.dp))
        // Hitos del 25, 50 y 75 %.
        Box {
            ProgressLine(g.progress, color, height = 12.dp)
            Row(Modifier.fillMaxWidth().height(12.dp)) {
                listOf(0.25f, 0.25f, 0.25f, 0.25f).forEachIndexed { i, w ->
                    Box(Modifier.weight(w).fillMaxSize()) {
                        if (i > 0) Box(Modifier.width(2.dp).fillMaxSize().background(P.card))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row {
            GoalStat("Necesitas", money.format(g.requiredMonthly) + "/mes", Modifier.weight(1f))
            GoalStat("Tu ritmo", money.format(g.pace) + "/mes", Modifier.weight(1f))
            GoalStat(
                if (g.onTrack) "Llegas" else "Llegarías",
                g.eta?.format(DateTimeFormatter.ofPattern("MMM yyyy", es)) ?: "—", Modifier.weight(1f),
                color,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.12f)).padding(12.dp)) {
            Text(
                when {
                    g.done -> "¡Objetivo cumplido!"
                    g.onTrack -> "Vas a tiempo" + (g.monthsAhead?.takeIf { it > 0 }?.let { ": $it meses de adelanto." } ?: ".")
                    else -> "Vas con retraso: a este ritmo tendrías ${money.format(g.projected)} en la fecha."
                },
                fontSize = 16.sp, fontWeight = FontWeight.Medium, color = P.ink,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Consejos para llegar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
        g.tips.forEach { t ->
            Row(Modifier.padding(top = 8.dp)) {
                Icon(Icons.Filled.Lightbulb, null, Modifier.size(16.dp).padding(top = 2.dp), tint = Amber)
                Spacer(Modifier.width(8.dp))
                Text(t, fontSize = 14.sp, color = P.ink)
            }
        }
        if (onApplyPct != null && g.suggestedPct != null && !g.onTrack) {
            Spacer(Modifier.height(12.dp))
            BrandButton("Ajustar mi reparto al ${g.suggestedPct.toInt()} %", { onApplyPct(g.suggestedPct) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GoalStat(label: String, value: String, modifier: Modifier, color: Color = P.ink) {
    Column(modifier) {
        Text(label, fontSize = 14.sp, color = P.muted)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

@Composable
fun GoalSheet(name: String, target: Double, deadline: LocalDate?, currency: String, onSave: (String, Double, LocalDate) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var n by remember { mutableStateOf(name) }
    var amount by remember { mutableStateOf(target.editable()) }
    val today = LocalDate.now()
    var years by remember { mutableStateOf(deadline?.let { ((it.year - today.year) + (it.monthValue - today.monthValue) / 12.0).toInt().coerceAtLeast(1) } ?: 5) }
    val value = amount.toAmount()
    FormSheet("Tu objetivo", onDismiss, onPrimary = { onSave(n.trim().ifBlank { "Mi objetivo" }, value!!, today.plusYears(years.toLong())) }, primaryEnabled = value != null && value > 0, onDelete = onDelete) {
        Text("Pon una cantidad y un plazo. Ahorra, vaca calcula cuánto apartar al mes (con los intereses de tu cuenta de ahorro), te dice si vas a tiempo y cómo llegar antes.", fontSize = 14.sp, color = P.muted)
        BigAmountInput(amount, { amount = it }, currencySymbol(currency))
        TextInput(n, { n = it }, "Para qué (Entrada del piso, Colchón, Viaje…)")
        FieldLabel("¿En cuánto tiempo?")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3, 5, 10, 15).forEach { y ->
                Box(
                    Modifier.clip(CircleShape).background(if (y == years) P.brand else P.chip).clickable { years = y }.padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text("$y ${if (y == 1) "año" else "años"}", color = if (y == years) P.onBrand else P.ink, style = MaterialTheme.typography.labelLarge) }
            }
        }
        value?.let { Text("≈ ${LocalMoney.current.format(it / (years * 12))} al mes sin contar intereses", fontSize = 14.sp, color = P.gain) }
    }
}
