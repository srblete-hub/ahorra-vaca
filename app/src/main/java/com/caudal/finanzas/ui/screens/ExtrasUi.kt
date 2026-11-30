package com.caudal.finanzas.ui.screens

import com.caudal.finanzas.ui.pressable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.Challenge
import com.caudal.finanzas.domain.ChallengeStatus
import com.caudal.finanzas.domain.MonthCompare
import com.caudal.finanzas.domain.Trips
import com.caudal.finanzas.ui.BigAmountInput
import com.caudal.finanzas.ui.FormSheet
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.TextInput
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.color
import com.caudal.finanzas.ui.currencySymbol
import com.caudal.finanzas.ui.icon
import com.caudal.finanzas.ui.toAmount
import java.time.format.TextStyle
import java.util.Locale

private val ES = Locale.forLanguageTag("es-ES")

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(P.card).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
}

@Composable
private fun Header(icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, tint: Color, title: String, sub: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(24.dp), tint = tint) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = P.ink)
            Text(sub, fontSize = 14.sp, color = P.muted)
        }
    }
}

@Composable
private fun Pill(text: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (primary) Vaca.Prado else P.chip).pressable(0.96f, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (primary) Vaca.Leche else P.ink) }
}

/** Barra de progreso en segmentos (uno por día del reto o un 4 % del presupuesto). */
@Composable
private fun SegmentBar(filled: Int, total: Int, color: Color) {
    Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i -> Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (i < filled) color else P.chip)) }
    }
}

// ---------- Modo viaje ----------

@Composable
fun TripCard(s: Trips.Status, onEnd: () -> Unit) {
    val money = LocalMoney.current
    val over = s.left < 0
    CardBox {
        Header(Icons.Filled.Flight, Vaca.Pasto, Vaca.Prado, s.trip.name, "Modo viaje · ${if (s.daysLeft == 1) "último día" else "quedan ${s.daysLeft} días"}")
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(money.format(kotlin.math.abs(s.left)), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = if (over) Vaca.UbreFuerte else P.ink)
                Text(if (over) " por encima" else " te quedan", Modifier.padding(bottom = 4.dp), fontSize = 16.sp, color = P.muted)
            }
            Text("Llevas ${money.format(s.spent)} de ${money.format(s.trip.budget)}" + if (!over && s.daysLeft > 0) " · ${money.format(s.perDayLeft)} al día" else "", fontSize = 14.sp, color = P.muted)
        }
        SegmentBar(((s.spent / s.trip.budget.coerceAtLeast(1.0)) * 25).toInt().coerceIn(0, 25), 25, if (over) Vaca.Ubre else Vaca.Prado)
        Text("Lo que gastes estos días va aparte: no cuenta en tu media ni en lo que te queda cada día.", fontSize = 12.sp, color = P.muted)
        Row { Spacer(Modifier.weight(1f)); Pill("Terminar viaje", false, onEnd) }
    }
}

@Composable
fun TripSheet(currency: String, onStart: (String, Double, Int) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("4") }
    val value = amount.toAmount()
    val dayNum = days.toIntOrNull()?.takeIf { it in 1..90 }
    FormSheet("Modo viaje", onDismiss, primary = "Empezar viaje", onPrimary = { onStart(name, value!!, dayNum!!) }, primaryEnabled = value != null && value > 0 && dayNum != null) {
        Text("Pon un presupuesto para el viaje. Lo que gastes estos días irá aparte y no te estropeará la media del mes.", fontSize = 14.sp, color = P.muted)
        BigAmountInput(amount, { amount = it }, currencySymbol(currency))
        TextInput(name, { name = it }, "A dónde (Lisboa, el pueblo…)")
        TextInput(days, { days = it.filter(Char::isDigit).take(2) }, "Cuántos días, contando hoy", keyboardType = KeyboardType.Number)
        if (value != null && value > 0 && dayNum != null) Text("Unos ${LocalMoney.current.format(value / dayNum)} al día.", fontSize = 14.sp, color = P.ink)
    }
}

// ---------- Retos de la vaca ----------

@Composable
fun ChallengeCard(active: ChallengeStatus?, suggestions: List<Challenge>, litres: Int, onStart: (Challenge) -> Unit, onDrop: () -> Unit) {
    CardBox {
        Header(
            Icons.Filled.LocalDrink, Vaca.Pasto, Vaca.Prado, "Retos de la vaca",
            if (litres > 0) "La vaca te ha dado $litres ${if (litres == 1) "litro" else "litros"} de leche" else "Cumple uno y la vaca te da leche",
        )
        if (active != null) {
            val c = active.challenge
            Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            if (active.failedOn != null) {
                val dow = active.failedOn.dayOfWeek.getDisplayName(TextStyle.FULL, ES)
                Text("Se rompió el $dow ${active.failedOn.dayOfMonth}. No pasa nada: vuelve a intentarlo.", fontSize = 14.sp, color = Vaca.UbreFuerte)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Volver a empezar", true) { onStart(c) }
                    Pill("Elegir otro", false, onDrop)
                }
            } else {
                Text("Día ${active.day} de ${c.days} · ${c.hint}", fontSize = 14.sp, color = P.muted)
                SegmentBar(active.day - 1, c.days, Vaca.Prado)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Al acabar: ${c.litres} ${if (c.litres == 1) "litro" else "litros"} de leche", Modifier.weight(1f), fontSize = 14.sp, color = Vaca.Prado, fontWeight = FontWeight.Medium)
                    Pill("Dejarlo", false, onDrop)
                }
            }
        } else {
            suggestions.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = P.ink)
                        Text("${c.hint} · ${c.litres} ${if (c.litres == 1) "litro" else "litros"}", fontSize = 14.sp, color = P.muted)
                    }
                    Spacer(Modifier.width(8.dp))
                    Pill("Empezar", true) { onStart(c) }
                }
            }
        }
    }
}

// ---------- Hucha de redondeo ----------

@Composable
fun RoundUpCard(amount: Double, saved: Double, onMove: () -> Unit, onSkip: () -> Unit) {
    val money = LocalMoney.current
    CardBox {
        Header(Icons.Filled.Savings, Vaca.UbreSuave, Vaca.UbreFuerte, "Hucha de redondeo", if (saved > 0) "Llevas ${money.format(saved)} en la hucha" else "Los céntimos también cuentan")
        Text(
            "Si redondeas al euro tus gastos de la semana pasada salen ${money.format(amount)}. Pásalos al ahorro y ni lo notarás.",
            fontSize = 16.sp, color = P.ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Pasar ${money.format(amount)}", true, onMove)
            Pill("Esta semana no", false, onSkip)
        }
    }
}

// ---------- Comparar meses ----------

@Composable
fun MonthCompareCard(c: MonthCompare) {
    val money = LocalMoney.current
    val prev = c.month.minusMonths(1).month.getDisplayName(TextStyle.FULL, ES)
    val diff = c.now - c.before
    CardBox {
        Column {
            Text("Frente a $prev", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Text(
                (if (c.days != null) "Del 1 al ${c.days} de cada mes, sin fijos. " else "Mes completo, sin fijos. ") +
                    when {
                        kotlin.math.abs(diff) < 1 -> "Vas igual."
                        diff > 0 -> "Llevas ${money.format(diff)} más."
                        else -> "Llevas ${money.format(-diff)} menos."
                    },
                fontSize = 14.sp, color = P.muted,
            )
        }
        c.rows.take(6).forEach { (tag, now, before) ->
            val d = now - before
            val up = d > 0.5
            val down = d < -0.5
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(tag.color().copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                    Icon(tag.icon(), null, Modifier.size(24.dp), tint = tag.color())
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(tag.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = P.ink)
                    Text("${money.format(now)} · antes ${money.format(before)}", fontSize = 14.sp, color = P.muted)
                }
                if (up || down) Row(
                    Modifier.clip(CircleShape).background(if (up) Vaca.UbreSuave else Vaca.Pasto).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (up) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown, null, Modifier.size(16.dp), tint = if (up) Vaca.UbreFuerte else Vaca.Prado)
                    Spacer(Modifier.width(4.dp))
                    Text((if (up) "+" else "−") + money.format(kotlin.math.abs(d)), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (up) Vaca.UbreFuerte else Vaca.PradoOscuro)
                }
                else Text("Igual", fontSize = 14.sp, color = P.muted)
            }
        }
    }
}

// ---------- Revolut: ¿en qué lo gastaste? ----------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RevolutAskCard(e: com.caudal.finanzas.data.Expense, onPick: (com.caudal.finanzas.domain.SpendTag) -> Unit, onTransfer: () -> Unit) {
    val money = LocalMoney.current
    val options = listOf(
        com.caudal.finanzas.domain.SpendTag.FOOD, com.caudal.finanzas.domain.SpendTag.LEISURE, com.caudal.finanzas.domain.SpendTag.CLOTHES,
        com.caudal.finanzas.domain.SpendTag.SUPER, com.caudal.finanzas.domain.SpendTag.TRANSPORT, com.caudal.finanzas.domain.SpendTag.SHOPPING,
        com.caudal.finanzas.domain.SpendTag.TRAVEL, com.caudal.finanzas.domain.SpendTag.OTHER,
    )
    CardBox {
        Header(Icons.Filled.Savings, Vaca.Pasto, Vaca.Prado, "¿En qué gastaste lo de Revolut?", "${money.format(e.amount)} el ${e.epochDay.let { java.time.LocalDate.ofEpochDay(it) }.let { "${it.dayOfMonth}/${it.monthValue}" }}")
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { t ->
                Row(
                    Modifier.clip(CircleShape).background(t.color().copy(alpha = 0.13f)).clickable { onPick(t) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(t.icon(), null, Modifier.size(16.dp), tint = t.color())
                    Spacer(Modifier.width(8.dp))
                    Text(t.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = P.ink)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Si solo lo moviste a tu cuenta de Revolut, no es un gasto.", Modifier.weight(1f), fontSize = 12.sp, color = P.muted)
            Spacer(Modifier.width(8.dp))
            Pill("Era un traspaso", false, onTransfer)
        }
    }
}

// ---------- Tus límites por categoría ----------

/** Cuánto llevas en cada tipo de gasto este mes frente a tu límite (los que pusiste tú primero). */
@Composable
fun TagLimitsCard(items: List<com.caudal.finanzas.domain.TagBudget>, onEdit: (com.caudal.finanzas.domain.SpendTag) -> Unit) {
    val money = LocalMoney.current
    val shown = (items.filter { it.fixedByYou != null } + items.filter { it.fixedByYou == null && it.monthly > 0 }.sortedByDescending { it.spent / it.monthly })
        .distinctBy { it.tag }.take(5)
    if (shown.isEmpty()) return
    CardBox {
        Column {
            Text("Tus límites del mes", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
        }
        shown.forEach { b ->
            val frac = if (b.monthly > 0) b.spent / b.monthly else 0.0
            val over = frac > 1
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onEdit(b.tag) }.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(b.tag.color().copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                        Icon(b.tag.icon(), null, Modifier.size(16.dp), tint = b.tag.color())
                    }
                    Spacer(Modifier.width(16.dp))
                    Text(b.tag.label + if (b.fixedByYou != null) "" else " · sugerido", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = P.ink)
                    Text("${money.format(b.spent)} de ${money.format(b.monthly)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (over) Vaca.UbreFuerte else P.ink)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(P.chip)) {
                    Box(Modifier.fillMaxWidth(frac.coerceIn(0.0, 1.0).toFloat()).height(8.dp).clip(CircleShape).background(if (over) Vaca.Ubre else b.tag.color()))
                }
            }
        }
    }
}

// ---------- ¿Cuánto llevo gastado en…? ----------

/** Tarjeta de Inicio: temas a un toque (gasolina, cine…) o escribir cualquier cosa. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SpendSearchCard(onSearch: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    CardBox {
        Column {
            Text("¿Cuánto llevo gastado en…?", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Text("Busca por el comercio, aunque el pago esté mal etiquetado", fontSize = 14.sp, color = P.muted)
        }
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Gasolina", "Cine", "Comida a domicilio", "Café", "Taxi y Uber", "Parking", "Súper", "Ropa").forEach { t ->
                Box(Modifier.clip(CircleShape).background(P.chip).pressable(0.96f) { onSearch(t) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(t, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = P.ink)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextInput(q, { q = it }, "O escribe: Zara, palomitas, Juanpa…", Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Pill("Buscar", true) { if (q.isNotBlank()) onSearch(q) }
        }
    }
}

/** Resultado: cuánto este mes, este año y en total, con una barra por mes y los pagos. */
@Composable
fun SpendSearchSheet(r: com.caudal.finanzas.domain.SpendSearchResult, onOpen: (com.caudal.finanzas.data.Expense) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val es = Locale.forLanguageTag("es-ES")
    FormSheet("En ${r.label.lowercase(es)}", onDismiss, primary = "Hecho", onPrimary = onDismiss) {
        if (r.items.isEmpty()) {
            Text("No encuentro pagos de esto. Prueba con otra palabra (el nombre del comercio suele funcionar).", fontSize = 16.sp, color = P.ink)
            return@FormSheet
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Este mes" to r.thisMonth, "Este año" to r.thisYear, "En total" to r.total).forEach { (l, v) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(P.chip).padding(16.dp)) {
                    Text(l, fontSize = 12.sp, color = P.muted)
                    Text(money.format(v), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = P.ink, maxLines = 1)
                }
            }
        }
        Text(
            "${r.count} ${if (r.count == 1) "pago" else "pagos"} · media ${money.format(r.average)}" +
                (r.last?.let { " · el último, el ${java.time.LocalDate.ofEpochDay(it.epochDay).let { d -> "${d.dayOfMonth}/${d.monthValue}" }}" } ?: ""),
            fontSize = 14.sp, color = P.muted,
        )
        // Barras de los últimos 6 meses (el actual resaltado).
        val max = r.perMonth.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0
        Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            r.perMonth.forEachIndexed { i, (ym, v) ->
                val current = i == r.perMonth.lastIndex
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (v > 0) "${Math.round(v)}" else "", fontSize = 11.sp, color = if (current) Vaca.Prado else P.muted)
                    Box(Modifier.fillMaxWidth().height((72 * v / max).coerceAtLeast(4.0).dp).clip(RoundedCornerShape(8.dp)).background(if (current) Vaca.Prado else P.chip))
                    Text(ym.month.getDisplayName(TextStyle.SHORT, es).trimEnd('.'), fontSize = 11.sp, color = P.muted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.chip).padding(vertical = 8.dp)) {
            r.items.take(40).forEach { e ->
                val t = e.spendTagSafe()
                Row(Modifier.fillMaxWidth().clickable { onOpen(e) }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.caudal.finanzas.ui.MerchantLogo(e.note, t, 40.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(com.caudal.finanzas.domain.Merchants.clean(e.note).ifBlank { t.label }, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = P.ink, maxLines = 1)
                        Text(java.time.LocalDate.ofEpochDay(e.epochDay).let { "${it.dayOfMonth}/${it.monthValue}/${it.year}" } + " · " + t.label, fontSize = 14.sp, color = P.muted)
                    }
                    Text("−" + money.format(e.amount), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                }
            }
            if (r.items.size > 40) Text("y ${r.items.size - 40} más", fontSize = 14.sp, color = P.muted, modifier = Modifier.padding(16.dp))
        }
    }
}

private fun com.caudal.finanzas.data.Expense.spendTagSafe(): com.caudal.finanzas.domain.SpendTag =
    com.caudal.finanzas.domain.SpendTag.of(tag) ?: com.caudal.finanzas.domain.Classifier.guess(note) ?: com.caudal.finanzas.domain.SpendTag.OTHER
