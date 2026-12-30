package com.caudal.finanzas.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.domain.MoneyFlow
import com.caudal.finanzas.domain.Notice
import com.caudal.finanzas.domain.Slice2
import com.caudal.finanzas.domain.SpendRule
import com.caudal.finanzas.domain.SpendTag
import com.caudal.finanzas.domain.spendTag
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MerchantLogo
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.RoundIconButton
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.color
import com.caudal.finanzas.ui.icon
import com.caudal.finanzas.ui.pressable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val esLocale = Locale.forLanguageTag("es-ES")

@Composable
private fun Screen(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val status = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        Modifier.fillMaxSize().background(P.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = status + 16.dp, bottom = nav + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
                Spacer(Modifier.width(16.dp))
                Text(title, Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = P.ink)
                action?.invoke()
            }
        }
        content()
    }
}

@Composable
private fun Pill(label: String, modifier: Modifier = Modifier, dark: Boolean = true, onClick: () -> Unit) {
    Text(
        label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else Vaca.PradoOscuro, textAlign = TextAlign.Center,
        modifier = modifier.clip(CircleShape).background(if (dark) Vaca.Prado else Vaca.Pasto).pressable(0.97f, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
    )
}

/** Fila de categorías para elegir (con su icono y color). */
@Composable
fun TagPicker(selected: SpendTag?, onPick: (SpendTag) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpendTag.entries.forEach { t ->
            val on = t == selected
            Row(
                Modifier.clip(CircleShape).background(if (on) t.color().copy(alpha = 0.2f) else P.card)
                    .then(if (on) Modifier.border(2.dp, t.color(), CircleShape) else Modifier)
                    .pressable(0.96f) { onPick(t) }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(t.icon(), null, Modifier.size(16.dp), tint = t.color())
                Spacer(Modifier.width(6.dp))
                Text(t.label, fontSize = 13.sp, color = P.ink, maxLines = 1)
            }
        }
    }
}

// ---------- Revisar movimientos nuevos ----------

/** En Inicio: "Tienes N movimientos nuevos por revisar". */
@Composable
fun ReviewCard(count: Int, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Vaca.Pasto).pressable(0.98f, onClick = onOpen).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Vaca.Prado), contentAlignment = Alignment.Center) {
            Text("$count", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(if (count == 1) "1 movimiento nuevo por revisar" else "$count movimientos nuevos por revisar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Vaca.PradoOscuro)
            Text("Comprueba que la categoría está bien", fontSize = 13.sp, color = Vaca.PradoOscuro.copy(alpha = 0.8f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSheet(items: List<Expense>, onTag: (Expense, SpendTag) -> Unit, onOpen: (Expense) -> Unit, onDone: () -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    var editing by remember { mutableStateOf<Expense?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Por revisar", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            Text("Toca la categoría para cambiarla. Cuando esté todo bien, márcalo como revisado.", fontSize = 14.sp, color = P.muted)
            items.take(30).forEach { e ->
                val t = e.spendTag()
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.pressable(0.99f) { onOpen(e) }) {
                        MerchantLogo(e.note, t, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.note.ifBlank { t.label }, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(LocalDate.ofEpochDay(e.epochDay).format(DateTimeFormatter.ofPattern("d MMM", esLocale)).replace(".", ""), fontSize = 12.sp, color = P.muted)
                        }
                        Text("−" + money.format(e.amount), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    }
                    Row(
                        Modifier.clip(CircleShape).background(t.color().copy(alpha = 0.15f)).pressable(0.97f) { editing = if (editing == e) null else e }.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(t.icon(), null, Modifier.size(14.dp), tint = t.color()); Spacer(Modifier.width(6.dp))
                        Text(t.label, fontSize = 13.sp, color = P.ink)
                    }
                    if (editing == e) TagPicker(t) { onTag(e, it); editing = null }
                }
            }
            Pill("Todo revisado", Modifier.fillMaxWidth(), onClick = onDone)
        }
    }
}

// ---------- Reglas ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleSheet(initialText: String, initialTag: SpendTag?, onSave: (SpendRule) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(com.caudal.finanzas.domain.Merchants.clean(initialText)) }
    var tag by remember { mutableStateOf(initialTag) }
    var hide by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Crear una regla", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            Text("Siempre que la descripción contenga…", fontSize = 14.sp, color = P.muted)
            OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("Texto (p. ej. Mercadona)") })
            Text("…ponlo en", fontSize = 14.sp, color = P.muted)
            TagPicker(tag) { tag = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ocultarlo de mis números", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = P.ink)
                    Text("Se ve en la lista pero no cuenta (p. ej. pagos a tu propia tarjeta)", fontSize = 13.sp, color = P.muted)
                }
                Switch(hide, { hide = it }, colors = SwitchDefaults.colors(checkedTrackColor = Vaca.Prado))
            }
            Text("Se aplica a lo que ya tienes apuntado y a lo que entre a partir de ahora.", fontSize = 13.sp, color = P.muted)
            Pill("Guardar regla", Modifier.fillMaxWidth()) { if (text.isNotBlank() && (tag != null || hide)) onSave(SpendRule(text.trim(), tag, hide)) }
        }
    }
}

/** Lista de reglas en Ajustes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesSheet(rules: List<SpendRule>, onAdd: () -> Unit, onRemove: (SpendRule) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tus reglas", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            if (rules.isEmpty()) Text("Aún no tienes reglas. Créalas aquí o desde un gasto (\"Crear regla\").", fontSize = 14.sp, color = P.muted)
            rules.forEach { r ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("“${r.contains}”", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                        Text(listOfNotNull(r.tag?.let { "→ ${it.label}" }, if (r.hide) "oculto" else null).joinToString(" · "), fontSize = 13.sp, color = P.muted)
                    }
                    Box(Modifier.size(32.dp).clip(CircleShape).background(P.chip).pressable(0.9f) { onRemove(r) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, "Quitar regla", Modifier.size(16.dp), tint = P.muted)
                    }
                }
            }
            Pill("Nueva regla", Modifier.fillMaxWidth(), onClick = onAdd)
        }
    }
}

// ---------- Dividir un gasto en categorías ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitTagsSheet(e: Expense, onSave: (List<Pair<SpendTag, Double>>) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current
    val tags = remember { mutableStateListOf(e.spendTag(), SpendTag.OTHER) }
    val amounts = remember { mutableStateListOf("", "") }
    var picking by remember { mutableIntStateOf(-1) }
    val parsed = amounts.map { it.replace(',', '.').toDoubleOrNull() ?: 0.0 }
    val first = (e.amount - parsed.drop(1).sum())
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Dividir en categorías", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            Text("${e.note.ifBlank { "Gasto" }} · ${money.format(e.amount)}. La primera parte se lleva lo que quede.", fontSize = 14.sp, color = P.muted)
            tags.forEachIndexed { i, t ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).clip(CircleShape).pressable(0.97f) { picking = if (picking == i) -1 else i }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(t.icon(), null, Modifier.size(20.dp), tint = t.color()); Spacer(Modifier.width(8.dp))
                            Text(t.label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = P.ink)
                        }
                        if (i == 0) Text(money.format(first.coerceAtLeast(0.0)), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (first < 0) P.loss else P.ink)
                        else OutlinedTextField(
                            amounts[i], { amounts[i] = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.width(120.dp), placeholder = { Text("0,00") },
                        )
                    }
                    if (picking == i) TagPicker(t) { tags[i] = it; picking = -1 }
                }
            }
            Text(
                "+ Añadir otra parte", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Prado,
                modifier = Modifier.clip(CircleShape).pressable(0.97f) { tags += SpendTag.OTHER; amounts += "" }.padding(vertical = 4.dp),
            )
            Pill("Dividir", Modifier.fillMaxWidth()) {
                if (first > 0 && parsed.drop(1).all { it > 0 }) onSave(listOf(tags[0] to first) + tags.drop(1).zip(parsed.drop(1)))
            }
        }
    }
}

// ---------- Bandeja de avisos ----------

@Composable
fun InboxScreen(notices: List<Notice>, onClear: () -> Unit, onBack: () -> Unit) {
    Screen("Avisos", onBack, action = if (notices.isNotEmpty()) ({
        Text("Borrar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Prado, modifier = Modifier.clip(CircleShape).pressable(0.95f, onClick = onClear).padding(8.dp))
    }) else null) {
        if (notices.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.NotificationsNone, null, Modifier.size(48.dp), tint = P.muted)
                Spacer(Modifier.height(12.dp))
                Text("No hay avisos todavía", fontSize = 16.sp, color = P.muted)
                Text("Aquí quedan los avisos de cobros, límites, gastos grandes y resúmenes.", fontSize = 13.sp, color = P.muted, textAlign = TextAlign.Center)
            }
        }
        notices.forEach { n ->
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        Instant.ofEpochMilli(n.at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM · HH:mm", esLocale)).replace(".", ""),
                        fontSize = 12.sp, color = P.muted,
                    )
                    Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    if (n.text.isNotBlank()) Text(n.text, fontSize = 14.sp, lineHeight = 20.sp, color = P.muted)
                }
            }
        }
    }
}

// ---------- Reparto del patrimonio ----------

@Composable
fun AllocationCard(slices: List<Slice2>) {
    if (slices.isEmpty()) return
    val money = LocalMoney.current
    val colors = listOf(Vaca.Prado, Color(0xFF3CC98A), Color(0xFF5AA9FF), Color(0xFFF5C542))
    val total = slices.sumOf { it.amount }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Cómo está repartido", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = P.ink)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(120.dp)) {
                var start = -90f
                val sw = 20.dp.toPx()
                slices.forEach { s ->
                    val sweep = (s.amount / total * 360).toFloat()
                    drawArc(colors[s.kind % colors.size], start, sweep - 1.5f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                    start += sweep
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slices.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(colors[s.kind % colors.size]))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(s.label, fontSize = 14.sp, color = P.ink)
                            Text("${money.format(s.amount)} · ${(s.amount / total * 100).toInt()} %", fontSize = 12.sp, color = P.muted)
                        }
                    }
                }
            }
        }
    }
}

// ---------- ¿Adónde va tu dinero? ----------

/** Flujo tipo Sankey: de lo que entra a fijos, día a día y lo que sobra. */
@Composable
fun MoneyFlowCard(income: Double, flows: List<MoneyFlow>) {
    if (income <= 0 || flows.isEmpty()) return
    val money = LocalMoney.current
    val kindColor = listOf(Color(0xFFFF8FA3), Vaca.Prado, Color(0xFF3CC98A))
    val total = maxOf(income, flows.sumOf { it.amount })
    val inColor = Color(0xFF3CC98A)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("¿Adónde va tu dinero?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink)
        Text("Lo que entra de media al mes (${money.format(income)}) y adónde va", fontSize = 14.sp, color = P.muted)
        val rowH = 36.dp
        Box(Modifier.fillMaxWidth().height(rowH * flows.size)) {
            Canvas(Modifier.fillMaxSize()) {
                val h = size.height; val barW = 14.dp.toPx(); val leftX = 0f; val rightX = size.width * 0.42f
                val inH = (h * (income / total)).toFloat()
                drawRect(inColor, Offset(leftX, (h - inH) / 2), Size(barW, inH))
                var yIn = (h - inH) / 2
                val slot = h / flows.size
                flows.forEachIndexed { i, f ->
                    val bandH = (h * (f.amount / total)).toFloat().coerceAtLeast(2f)
                    val yOut = slot * i + (slot - bandH) / 2
                    val c = kindColor[f.kind]
                    val p = Path().apply {
                        moveTo(leftX + barW, yIn)
                        cubicTo((leftX + rightX) / 2, yIn, (leftX + rightX) / 2, yOut, rightX, yOut)
                        lineTo(rightX, yOut + bandH)
                        cubicTo((leftX + rightX) / 2, yOut + bandH, (leftX + rightX) / 2, yIn + bandH, leftX + barW, yIn + bandH)
                        close()
                    }
                    drawPath(p, c.copy(alpha = 0.35f))
                    drawRect(c, Offset(rightX, yOut), Size(barW / 2, bandH))
                    yIn += bandH
                }
            }
            Column(Modifier.fillMaxSize().padding(start = 0.dp)) {
                flows.forEach { f ->
                    Row(Modifier.fillMaxWidth().height(rowH), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.fillMaxWidth(0.46f))
                        Text(f.label, Modifier.weight(1f), fontSize = 13.sp, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(money.format(f.amount), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    }
                }
            }
        }
    }
}

// ---------- Tu cartera hoy ----------

/** Resumen del día de lo que tienes invertido: cuánto has ganado o perdido hoy y lo que más se ha movido. */
@Composable
fun MarketBriefCard(holdings: List<Triple<String, Double, Double?>>) {
    val withChange = holdings.filter { it.third != null && it.second > 0 }
    if (withChange.isEmpty()) return
    val money = LocalMoney.current
    val today = withChange.sumOf { (_, v, pct) -> v - v / (1 + pct!! / 100) }
    val total = holdings.sumOf { it.second }
    val top = withChange.maxByOrNull { kotlin.math.abs(it.third!!) }!!
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tu cartera hoy", fontSize = 14.sp, color = P.muted)
        Text((if (today >= 0) "+" else "−") + money.format(kotlin.math.abs(today)), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = if (today >= 0) P.gain else P.loss)
        Text("${if (today >= 0) "+" else ""}${"%.2f".format(esLocale, today / (total - today).coerceAtLeast(1.0) * 100)} % en 24 h · lo que más se ha movido: ${top.first} (${if (top.third!! >= 0) "+" else ""}${"%.1f".format(esLocale, top.third)} %)", fontSize = 14.sp, color = P.ink)
        Text("Solo para mirar: no es una recomendación de comprar ni vender.", fontSize = 12.sp, color = P.muted)
    }
}
