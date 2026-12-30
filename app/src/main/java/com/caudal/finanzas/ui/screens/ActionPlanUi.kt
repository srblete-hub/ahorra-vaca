package com.caudal.finanzas.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.ActionPlan
import com.caudal.finanzas.domain.ActionTarget
import com.caudal.finanzas.domain.MonthFlow
import com.caudal.finanzas.domain.SuggestedLimit
import com.caudal.finanzas.domain.WeekRecap
import com.caudal.finanzas.domain.spendTag
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.RoundIconButton
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.pressable
import java.time.format.TextStyle
import java.util.Locale

private val es = Locale.forLanguageTag("es-ES")

@Composable
private fun PlanList(title: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val status = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        Modifier.fillMaxSize().background(P.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = status + 16.dp, bottom = nav + 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
                Spacer(Modifier.width(16.dp))
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = P.ink)
            }
        }
        content()
    }
}

@Composable
private fun Section(title: String, sub: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink)
            sub?.let { Text(it, fontSize = 14.sp, color = P.muted) }
        }
        content()
    }
}

/** Píldora de botón lavanda. */
@Composable
private fun PillButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center,
        modifier = modifier.clip(CircleShape).background(Vaca.Prado).pressable(0.97f, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
    )
}

// ---------- Tu plan ----------

/**
 * Tu plan (como el de Origin, con reglas fijas): nota de salud con sus comprobaciones, acciones con lo que te ahorrarían
 * al año, presupuesto sugerido de un toque, tus últimos 6 meses y tu semana.
 */
@Composable
fun ActionPlanScreen(
    plan: ActionPlan,
    suggested: List<SuggestedLimit>,
    flows: List<MonthFlow>,
    week: WeekRecap,
    onApplyLimits: () -> Unit,
    onTarget: (ActionTarget) -> Unit,
    onBack: () -> Unit,
    states: Map<String, String> = emptyMap(),
    onState: (String, String?) -> Unit = { _, _ -> },
    flow: Pair<Double, List<com.caudal.finanzas.domain.MoneyFlow>>? = null,
) {
    val money = LocalMoney.current
    var showClosed by remember { mutableStateOf(false) }
    // Las hechas y descartadas se apartan (como en Origin); las "en marcha" siguen a la vista.
    val open = plan.actions.filter { states[it.id] != "done" && states[it.id] != "dismissed" }
    val closed = plan.actions.filter { states[it.id] == "done" || states[it.id] == "dismissed" }
    PlanList("Tu plan", onBack) {
        item {
            val n = open.size
            Text(
                if (n == 0) "Todo en orden: no hemos encontrado nada que mejorar ahora."
                else "Hemos encontrado $n ${if (n == 1) "acción" else "acciones"} que pueden ahorrarte hasta ${money.format(open.sumOf { it.yearly })} al año",
                fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = P.ink,
            )
        }
        item { HealthScoreCard(plan) }
        if (open.isNotEmpty()) item { Text("Qué hacer", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink) }
        (open + if (showClosed) closed else emptyList()).forEach { a ->
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            a.area.label + when (states[a.id]) { "doing" -> " · en marcha"; "done" -> " · hecha"; "dismissed" -> " · descartada"; else -> "" },
                            Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Prado,
                        )
                        if (a.yearly > 0) Text(
                            "${money.format(a.yearly)}/año", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = P.gain,
                            modifier = Modifier.clip(CircleShape).background(P.gain.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(a.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = P.ink)
                    Text(a.detail, fontSize = 14.sp, lineHeight = 20.sp, color = P.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (a.target != ActionTarget.NONE) Text(
                            "Ver", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Prado,
                            modifier = Modifier.clip(CircleShape).pressable(0.97f) { onTarget(a.target) }.padding(vertical = 4.dp),
                        )
                        val st = states[a.id]
                        if (st == null || st == "doing") {
                            if (st == null) Text("En marcha", fontSize = 15.sp, color = P.muted, modifier = Modifier.clip(CircleShape).pressable(0.97f) { onState(a.id, "doing") }.padding(vertical = 4.dp))
                            Text("Hecha", fontSize = 15.sp, color = P.accent, modifier = Modifier.clip(CircleShape).pressable(0.97f) { onState(a.id, "done") }.padding(vertical = 4.dp))
                            Text("Descartar", fontSize = 15.sp, color = P.muted, modifier = Modifier.clip(CircleShape).pressable(0.97f) { onState(a.id, "dismissed") }.padding(vertical = 4.dp))
                        } else Text("Volver a la lista", fontSize = 15.sp, color = Vaca.Prado, modifier = Modifier.clip(CircleShape).pressable(0.97f) { onState(a.id, null) }.padding(vertical = 4.dp))
                    }
                }
            }
        }
        if (closed.isNotEmpty()) item {
            Text(
                if (showClosed) "Ocultar hechas y descartadas" else "${closed.size} hechas o descartadas · ver",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Prado,
                modifier = Modifier.clip(CircleShape).pressable(0.97f) { showClosed = !showClosed }.padding(vertical = 4.dp),
            )
        }
        flow?.let { (inc, list) -> item { MoneyFlowCard(inc, list) } }
        if (suggested.isNotEmpty()) item {
            Section("Presupuesto sugerido", "Con tus últimos 6 meses: lo normal en cada cosa, con un 10 % menos en lo que no es necesario.") {
                suggested.take(8).forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.tag.label, Modifier.weight(1f), fontSize = 15.sp, color = P.ink)
                        Text("sueles ${money.format(s.usual)}", fontSize = 13.sp, color = P.muted)
                        Spacer(Modifier.width(12.dp))
                        Text(money.format(s.suggested), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    }
                }
                PillButton("Poner estos límites", Modifier.fillMaxWidth(), onApplyLimits)
            }
        }
        if (flows.isNotEmpty()) item { CashFlowCard(flows) }
        item { WeekCard(week) }
        item { Text("Son cálculos con tus datos y reglas fijas; no es asesoramiento financiero ni una recomendación.", fontSize = 12.sp, color = P.muted) }
    }
}

@Composable
private fun HealthScoreCard(plan: ActionPlan) {
    val shown by animateFloatAsState(plan.score / 100f, tween(800), label = "nota")
    val color = when { plan.score >= 75 -> P.gain; plan.score >= 50 -> Vaca.Prado; plan.score >= 30 -> Color(0xFFF2B705); else -> P.loss }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                val track = P.chip
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 10.dp.toPx()
                    drawArc(track, 135f, 270f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                    drawArc(color, 135f, 270f * shown, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text("${plan.score}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = P.ink)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Salud financiera", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = P.ink)
                Text("Cumples ${plan.passed} de ${plan.checks.size} comprobaciones", fontSize = 14.sp, color = P.muted)
            }
        }
        plan.checks.forEach { c ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.padding(top = 2.dp).size(24.dp).clip(CircleShape).background(if (c.ok) P.gain.copy(alpha = 0.15f) else P.loss.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(if (c.ok) Icons.Filled.Check else Icons.Filled.Close, null, Modifier.size(16.dp), tint = if (c.ok) P.gain else P.loss) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = P.ink)
                    Text(c.detail, fontSize = 13.sp, color = P.muted)
                }
            }
        }
    }
}

/** Entró, salió y sobró en cada uno de los últimos 6 meses. */
@Composable
private fun CashFlowCard(flows: List<MonthFlow>) {
    val money = LocalMoney.current
    val max = flows.maxOf { maxOf(it.income, it.spent) }.coerceAtLeast(1.0)
    Section("Tus últimos 6 meses", "Lo que entró, lo que salió y lo que sobró") {
        Row(Modifier.fillMaxWidth().height(144.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            flows.forEach { f ->
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f).fillMaxHeight((f.income / max).toFloat().coerceIn(0.03f, 1f)).clip(RoundedCornerShape(6.dp)).background(P.gain.copy(alpha = 0.8f)))
                    Box(Modifier.weight(1f).fillMaxHeight((f.spent / max).toFloat().coerceIn(0.03f, 1f)).clip(RoundedCornerShape(6.dp)).background(Vaca.Prado))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            flows.forEach { f ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(f.month.month.getDisplayName(TextStyle.SHORT, es).replace(".", ""), fontSize = 12.sp, color = P.muted)
                    Text((if (f.left >= 0) "+" else "−") + compact(kotlin.math.abs(f.left)), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (f.left >= 0) P.gain else P.loss)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(P.gain)); Spacer(Modifier.width(6.dp)); Text("Entró", fontSize = 13.sp, color = P.muted)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.size(10.dp).clip(CircleShape).background(Vaca.Prado)); Spacer(Modifier.width(6.dp)); Text("Salió", fontSize = 13.sp, color = P.muted)
            Spacer(Modifier.weight(1f))
            val total = flows.sumOf { it.left }
            Text("Sobró ${money.format(total)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (total >= 0) P.gain else P.loss)
        }
    }
}

private fun compact(v: Double) = when { v >= 1000 -> "${"%.1f".format(es, v / 1000)}k"; else -> "${v.toInt()}" }

@Composable
private fun WeekCard(w: WeekRecap) {
    val money = LocalMoney.current
    Section("Tu semana", "Los últimos 7 días, sin alquiler ni fijos") {
        Text(money.format(w.spent), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = P.ink)
        w.change?.let { c ->
            Text(
                if (c <= 0) "${(-c * 100).toInt()} % menos que la semana anterior" else "${(c * 100).toInt()} % más que la semana anterior",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (c <= 0) P.gain else P.loss,
            )
        }
        w.topTag?.let { Line("Donde más", "${it.label} · ${money.format(w.topTagAmount)}") }
        w.biggest?.let { Line("El gasto más grande", "${it.note.ifBlank { it.spendTag().label }} · ${money.format(it.amount)}") }
        Line("Días sin gastar", "${w.noSpendDays}")
        if (w.received > 0) Line("Entró", money.format(w.received))
    }
}


@Composable
private fun Line(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp, color = P.muted)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = P.ink)
    }
}

