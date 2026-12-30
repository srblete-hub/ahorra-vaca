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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.ActionPlan
import com.caudal.finanzas.domain.ActionTarget
import com.caudal.finanzas.domain.ForecastInput
import com.caudal.finanzas.domain.Forecaster
import com.caudal.finanzas.domain.LifeEvent
import com.caudal.finanzas.domain.LifeEventKind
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
 * al año, presupuesto sugerido de un toque, tus últimos 6 meses, tu semana y la entrada a "Tu futuro".
 */
@Composable
fun ActionPlanScreen(
    plan: ActionPlan,
    suggested: List<SuggestedLimit>,
    flows: List<MonthFlow>,
    week: WeekRecap,
    onApplyLimits: () -> Unit,
    onTarget: (ActionTarget) -> Unit,
    onForecast: () -> Unit,
    onBack: () -> Unit,
    states: Map<String, String> = emptyMap(),
    onState: (String, String?) -> Unit = { _, _ -> },
    flow: Pair<Double, List<com.caudal.finanzas.domain.MoneyFlow>>? = null,
    onWeek: () -> Unit = {},
    onLearn: () -> Unit = {},
    lessonsDone: Int = 0,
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
        item { PillButton("Ver tu semana en historias", Modifier.fillMaxWidth(), onWeek) }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).pressable(0.98f, onClick = onLearn).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Aprende", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink)
                    Text("Lecciones de 1 minuto; acierta y la vaca te da leche ($lessonsDone/${com.caudal.finanzas.domain.Lessons.ALL.size})", fontSize = 14.sp, color = P.muted)
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Vaca.Pasto).pressable(0.98f, onClick = onForecast).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Tu futuro", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Vaca.PradoOscuro)
                Text("Mira cómo cambia tu patrimonio si compras casa, tienes un hijo, cambias de trabajo o te jubilas, y qué probabilidad tienes de llegar a tu meta.", fontSize = 14.sp, lineHeight = 20.sp, color = Vaca.PradoOscuro.copy(alpha = 0.85f))
            }
        }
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

// ---------- Tu futuro ----------

/** Proyección del patrimonio con hitos de vida y probabilidad de llegar a tu meta (1.000 futuros posibles). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForecastScreen(
    base: ForecastInput, eventsA: List<LifeEvent>, target: Double, onSave: (List<LifeEvent>, Double) -> Unit, onBack: () -> Unit,
    eventsB: List<LifeEvent> = emptyList(), onSaveB: (List<LifeEvent>) -> Unit = {},
) {
    val money = LocalMoney.current
    var adding by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf(false) }
    // Plan A y plan B (como los escenarios de Origin) y ver los importes con inflación.
    var planB by remember { mutableStateOf(false) }
    var withInflation by remember { mutableStateOf(false) }
    val events = if (planB) eventsB else eventsA
    val save: (List<LifeEvent>, Double) -> Unit = { e, t -> if (planB) onSaveB(e) else onSave(e, t) }
    val other = remember(base, eventsA, eventsB, planB, target) { Forecaster.run(base.copy(events = if (planB) eventsA else eventsB, target = target)) }
    fun shown(v: Double, year: Int) = if (withInflation) Forecaster.nominal(v, year) else v
    val input = base.copy(events = events, target = target)
    val result = remember(input) { Forecaster.run(input) }
    val baseline = remember(base) { Forecaster.run(base.copy(events = emptyList(), target = target)) }
    PlanList("Tu futuro", onBack) {
        item {
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(P.chip).padding(4.dp)) {
                listOf(false to "Plan A", true to "Plan B").forEach { (b, label) ->
                    val on = planB == b
                    Text(
                        label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) P.ink else P.muted, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(CircleShape).background(if (on) P.bg else Color.Transparent).pressable(0.97f) { planB = b }.padding(vertical = 10.dp),
                    )
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("En ${result.years} años tendrías unos", fontSize = 14.sp, color = P.muted)
                Text(money.format(shown(result.p50.last(), result.years)), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = P.ink)
                Text("entre ${money.format(shown(result.p10.last(), result.years))} y ${money.format(shown(result.p90.last(), result.years))} según cómo vayan las cosas", fontSize = 13.sp, color = P.muted, textAlign = TextAlign.Center)
                if (eventsB.isNotEmpty() || planB) {
                    val diff = result.p50.last() - other.p50.last()
                    Text(
                        "${if (planB) "Plan B" else "Plan A"}: ${money.format(kotlin.math.abs(shown(diff, result.years)))} ${if (diff >= 0) "más" else "menos"} que ${if (planB) "el A" else "el B"}",
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (diff >= 0) P.gain else P.loss, modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    if (withInflation) "Con inflación del 3 % (euros de cada año) · tocar para euros de hoy" else "En euros de hoy · tocar para verlo con inflación del 3 %",
                    fontSize = 12.sp, color = Vaca.Prado, modifier = Modifier.padding(top = 4.dp).clip(CircleShape).pressable(0.97f) { withInflation = !withInflation }.padding(4.dp),
                )
            }
        }
        item { FanChart(result.p10, result.p50, result.p90, target) }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).pressable(0.98f) { editingTarget = true }.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (target > 0) "Llegar a ${money.format(target)}" else "No quedarte en negativo", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    Text(if (target > 0) "Tu meta · toca para cambiarla" else "Toca para ponerte una meta de patrimonio", fontSize = 13.sp, color = P.muted)
                }
                Text("${(result.successProbability * 100).toInt()} %", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = if (result.successProbability >= 0.7) P.gain else if (result.successProbability >= 0.4) Vaca.Prado else P.loss)
            }
        }
        if (events.isNotEmpty()) item {
            val diff = result.p50.last() - baseline.p50.last()
            Text(
                "Con tus hitos, a ${result.years} años tendrías ${money.format(kotlin.math.abs(diff))} ${if (diff >= 0) "más" else "menos"} que sin ellos.",
                fontSize = 15.sp, lineHeight = 20.sp, color = P.ink,
            )
        }
        item {
            Section("Tus hitos", "Añade lo que planeas y mira cómo cambia todo") {
                events.forEachIndexed { i, e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.kind.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                            Text((if (e.year == 0) "Este año" else "Dentro de ${e.year} ${if (e.year == 1) "año" else "años"}") + " · " + money.format(e.amount) + (if (e.kind.oneOff) "" else " al mes") + (if (!e.kind.oneOff && e.years > 0) " durante ${e.years} años" else ""), fontSize = 13.sp, color = P.muted)
                        }
                        Box(Modifier.size(32.dp).clip(CircleShape).background(P.chip).pressable(0.9f) { save(events.filterIndexed { j, _ -> j != i }, target) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, "Quitar", Modifier.size(16.dp), tint = P.muted)
                        }
                    }
                }
                PillButton("Añadir un hito", Modifier.fillMaxWidth()) { adding = true }
            }
        }
        // Desglose año a año (cada 5 años): patrimonio y lo que sobra ese año.
        item {
            Section("Año a año", "Lo más probable y lo que sobra cada año") {
                (0..result.years step 5).forEach { y ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (y == 0) "Hoy" else "+$y años", Modifier.weight(1f), fontSize = 15.sp, color = P.muted)
                        Text("${if (Forecaster.yearFlow(input, y) >= 0) "+" else "−"}${money.format(kotlin.math.abs(shown(Forecaster.yearFlow(input, y), y)))}/año", fontSize = 13.sp, color = P.muted)
                        Spacer(Modifier.width(12.dp))
                        Text(money.format(shown(result.p50[y], y)), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                    }
                }
            }
        }
        item {
            Text(
                "Supuestos: entran ${money.format(base.monthlyIncome)} y salen ${money.format(base.monthlySpend)} al mes (tu media); lo invertido rinde de media un 5 % al año con altibajos y lo ahorrado un 2 %; importes de hoy, sin inflación. Es una estimación, no una garantía ni una recomendación.",
                fontSize = 12.sp, lineHeight = 16.sp, color = P.muted,
            )
        }
    }
    if (adding) AddEventSheet(onDismiss = { adding = false }) { e -> save(events + e, target); adding = false }
    if (editingTarget) AmountSheet("Tu meta de patrimonio", target, onDismiss = { editingTarget = false }) { onSave(events, it); editingTarget = false }
}

@Composable
private fun FanChart(p10: List<Double>, p50: List<Double>, p90: List<Double>, target: Double) {
    val band = Vaca.Pasto; val line = Vaca.Prado; val goal = P.gain; val grid = P.line
    val maxV = maxOf(p90.max(), target, 1.0); val minV = minOf(p10.min(), 0.0)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(16.dp)) {
        Canvas(Modifier.fillMaxWidth().height(200.dp)) {
            val n = p50.size - 1
            fun x(i: Int) = size.width * i / n
            fun y(v: Double) = (size.height * (1 - (v - minV) / (maxV - minV))).toFloat()
            drawLine(grid, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), 1.dp.toPx())
            val area = Path().apply {
                moveTo(x(0), y(p90[0])); for (i in 1..n) lineTo(x(i), y(p90[i]))
                for (i in n downTo 0) lineTo(x(i), y(p10[i])); close()
            }
            drawPath(area, band)
            val mid = Path().apply { moveTo(x(0), y(p50[0])); for (i in 1..n) lineTo(x(i), y(p50[i])) }
            drawPath(mid, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            if (target > 0) drawLine(goal, Offset(0f, y(target)), Offset(size.width, y(target)), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("Hoy", "+10", "+20", "+30 años").forEachIndexed { i, l ->
                Text(l, Modifier.weight(1f), fontSize = 12.sp, color = P.muted, textAlign = when (i) { 0 -> TextAlign.Start; 3 -> TextAlign.End; else -> TextAlign.Center })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEventSheet(onDismiss: () -> Unit, onAdd: (LifeEvent) -> Unit) {
    var kind by remember { mutableStateOf(LifeEventKind.HOME) }
    var year by remember { mutableFloatStateOf(3f) }
    var amount by remember { mutableStateOf("") }
    var duration by remember { mutableFloatStateOf(0f) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Añadir un hito", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            LifeEventKind.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        val on = k == kind
                        Text(
                            k.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else P.ink, textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Vaca.Prado else P.card).pressable(0.97f) { kind = k }.padding(vertical = 12.dp),
                        )
                    }
                }
            }
            Text(if (year.toInt() == 0) "Este año" else "Dentro de ${year.toInt()} ${if (year.toInt() == 1) "año" else "años"}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Slider(year, { year = it }, valueRange = 0f..30f, steps = 29, colors = SliderDefaults.colors(thumbColor = Vaca.Prado, activeTrackColor = Vaca.Prado))
            OutlinedTextField(
                amount, { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                label = { Text(kind.amountLabel + if (kind.oneOff) "" else " (€/mes)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            if (!kind.oneOff && kind != LifeEventKind.RETIRE && kind != LifeEventKind.JOB) {
                Text(if (duration.toInt() == 0) "Para siempre" else "Durante ${duration.toInt()} ${if (duration.toInt() == 1) "año" else "años"}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                Slider(duration, { duration = it }, valueRange = 0f..30f, steps = 29, colors = SliderDefaults.colors(thumbColor = Vaca.Prado, activeTrackColor = Vaca.Prado))
            }
            val value = amount.replace(',', '.').toDoubleOrNull()
            PillButton("Añadir", Modifier.fillMaxWidth()) { if (value != null) onAdd(LifeEvent(kind, year.toInt(), value, duration.toInt())) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountSheet(title: String, current: Double, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(if (current > 0) current.toInt().toString() else "") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            OutlinedTextField(text, { text = it.filter { c -> c.isDigit() } }, label = { Text("Euros (0 = sin meta)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            PillButton("Guardar", Modifier.fillMaxWidth()) { onSave(text.toDoubleOrNull() ?: 0.0) }
        }
    }
}
