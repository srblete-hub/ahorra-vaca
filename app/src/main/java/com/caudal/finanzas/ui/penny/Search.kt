package com.caudal.finanzas.ui.penny

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.data.Income
import com.caudal.finanzas.domain.Classifier
import com.caudal.finanzas.domain.SpendSearch
import com.caudal.finanzas.domain.SpendTag
import com.caudal.finanzas.domain.spendTag
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MerchantLogo
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.glass
import com.caudal.finanzas.ui.pressable
import com.caudal.finanzas.ui.screens.dayLabel
import java.time.LocalDate

/** Un movimiento encaja si cada palabra está en el comercio, la categoría, la nota o el importe. */
internal fun matches(words: List<String>, note: String, tag: String, amount: Double): Boolean {
    val text = Classifier.normalize("$note $tag"); val num = "%.2f".format(ES, amount)
    return words.all { it in text || num.startsWith(it.replace('.', ',')) }
}

/** Buscar en todos tus movimientos, de cualquier mes. */
@Composable
fun SearchScreen(expenses: List<Expense>, incomes: List<Income>, onExpense: (Expense) -> Unit, onIncome: (Income) -> Unit, onBack: () -> Unit) {
    val p = P; val money = LocalMoney.current
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val words = query.trim().split(' ').map { w -> if (w.any(Char::isDigit)) w else Classifier.normalize(w) }.filter { it.isNotBlank() }
    val found = remember(words, expenses, incomes) {
        if (words.isEmpty()) emptyList<Any>()
        else (expenses.filter { matches(words, it.note + " " + it.rawText, it.spendTag().label, it.amount) } + incomes.filter { matches(words, it.note, "ingreso", it.amount) })
            .sortedByDescending { if (it is Expense) it.epochDay else (it as Income).epochDay }
    }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().imePadding().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).glass(CircleShape).height(56.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Search, null, Modifier.size(22.dp), tint = p.ink); Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Comercio, categoría o importe", fontSize = 17.sp, color = p.muted, maxLines = 1)
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(fontSize = 17.sp, color = p.ink), cursorBrush = SolidColor(Sky.Blue), modifier = Modifier.fillMaxWidth().focusRequester(focus))
                }
            }
            Spacer(Modifier.width(8.dp)); GlassCircle(Icons.Filled.Close, "Cerrar", size = 56.dp, onClick = onBack)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
            if (words.isEmpty()) item {
                Text("Prueba con", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.muted, modifier = Modifier.padding(vertical = 8.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (SpendTag.entries.map { it.label } + SpendSearch.TOPICS.filter { it.tag == null }.map { it.words.first() }).filter { l -> expenses.any { matches(listOf(Classifier.normalize(l)), it.note, it.spendTag().label, -1.0) } }.take(14).forEach { l ->
                        Text(l.replaceFirstChar { it.uppercase(ES) }, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = p.ink, modifier = Modifier.clip(CircleShape).background(p.chip).pressable(0.95f) { query = l }.padding(horizontal = 16.dp, vertical = 11.dp))
                    }
                }
            } else item {
                val out = found.filterIsInstance<Expense>().sumOf { it.amount }
                Column(Modifier.padding(vertical = 8.dp)) {
                    RollingText(money.format(out), 40f, p.ink)
                    Text(if (found.isEmpty()) "Nada coincide con «${query.trim()}»" else "gastado en ${found.count { it is Expense }} pagos" + found.count { it is Income }.let { if (it > 0) " · $it ingresos" else "" }, fontSize = 15.sp, color = p.muted)
                }
            }
            items(found.take(200)) { m ->
                val e = m as? Expense; val i = m as? Income; val year = LocalDate.ofEpochDay(e?.epochDay ?: i!!.epochDay).year
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).pressable(0.98f) { if (e != null) onExpense(e) else onIncome(i!!) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    MerchantLogo(e?.note ?: i!!.note, e?.spendTag() ?: SpendTag.OTHER, 44.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text((e?.note ?: i!!.note).ifBlank { if (e != null) "Pago" else "Ingreso" }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(dayLabel(e?.epochDay ?: i!!.epochDay) + (if (year != LocalDate.now().year) " $year" else "") + " · " + (e?.spendTag()?.label ?: "Ingreso"), fontSize = 14.5.sp, color = p.muted, maxLines = 1)
                    }
                    Text(if (e != null) money.format(e.amount) else "+" + money.format(i!!.amount), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (e != null) p.ink else p.gain)
                }
            }
        }
    }
}
