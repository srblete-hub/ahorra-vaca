package com.caudal.finanzas.ui.penny

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.Budgeting
import com.caudal.finanzas.domain.FinanceData
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MCard
import com.caudal.finanzas.ui.Motion
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.glass
import com.caudal.finanzas.ui.pressable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

internal val ES: Locale = Locale.forLanguageTag("es-ES")

/** Los colores vivos de la referencia, para rellenos y gráficos (no para texto pequeño). */
object Sky {
    val Blue = Color(0xFF0091EB); val BlueLight = Color(0xFF1AADF9); val BluePale = Color(0xFF7FCDFB)
    val Pink = Color(0xFFDE4376); val PinkDeep = Color(0xFFE2256A); val PinkPale = Color(0xFFF6A6C1)
    val Ink = Color(0xFF0B0D11)
    val Tiles = listOf(listOf(Color(0xFFF1729D), Color(0xFFDC3E75)), listOf(Color(0xFFA4A6EF), Color(0xFF7F81E5)), listOf(Color(0xFF57CDFB), Color(0xFF18ABFB)))
}

/** Botón redondo de cristal. */
@Composable
fun GlassCircle(icon: ImageVector, description: String, modifier: Modifier = Modifier, size: Dp = 48.dp, iconSize: Dp = 22.dp, dot: Boolean = false, tint: Color? = null, onClick: () -> Unit) {
    Box(modifier) {
        Box(
            (if (tint != null) Modifier.glass(CircleShape, tint) else Modifier.glass(CircleShape)).size(size).pressable(0.92f, onClick = onClick).semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(iconSize), tint = P.ink) }
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 2.dp).size(12.dp).clip(CircleShape).background(P.card).padding(2.dp).clip(CircleShape).background(Sky.Pink))
    }
}

/** Botón de menú: dos barras, como en la referencia. */
@Composable
fun MenuCircle(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = P
    Box(
        modifier.then(if (p.floating) Modifier.glass(CircleShape, Color(0xF2C4F3FD)) else Modifier.glass(CircleShape)).size(48.dp).pressable(0.92f, onClick = onClick).semantics { contentDescription = "Menú" },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(18.dp, 2.5.dp).clip(CircleShape).background(p.ink)); Box(Modifier.size(11.dp, 2.5.dp).clip(CircleShape).background(p.ink))
        }
    }
}

/** Botón principal: cápsula negra. [done] la vuelve azul con un visto. */
@Composable
fun InkPill(text: String, modifier: Modifier = Modifier, height: Dp = 52.dp, enabled: Boolean = true, done: Boolean = false, onClick: () -> Unit) {
    val p = P
    val bg by androidx.compose.animation.animateColorAsState(if (done) Color(0xFF007ACC) else if (enabled) p.brand else p.chip, tween(220), label = "botón")
    Row(
        modifier.heightIn(min = height).clip(CircleShape).background(bg).pressable(0.97f, enabled = enabled && !done, onClick = onClick).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (done) { Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = Color.White); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, maxLines = 1, color = if (done) Color.White else if (enabled) p.onBrand else p.muted)
    }
}

/** Importe que rueda cifra a cifra cuando cambia: la vieja sale por arriba y la nueva entra por abajo. */
@Composable
fun RollingText(value: String, size: Float, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.SemiBold) {
    val reduce = Motion.reduced()
    // Los importes largos se encogen para no salirse.
    val fs = if (value.length > 10) size * 10f / value.length else size
    Row(modifier.clearAndSetSemantics { text = AnnotatedString(value) }, verticalAlignment = Alignment.Bottom) {
        value.forEachIndexed { i, ch ->
            // Contando desde la derecha, para que las unidades sigan siendo las unidades al crecer.
            key(value.length - i) {
                AnimatedContent(
                    ch,
                    transitionSpec = {
                        val d = i * 40
                        if (reduce) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                        else (slideInVertically(tween(320, d)) { it / 2 } + fadeIn(tween(260, d))) togetherWith (slideOutVertically(tween(260, d)) { -it / 2 } + fadeOut(tween(200, d)))
                    },
                    label = "cifra",
                ) { c -> Text(c.toString(), fontSize = fs.sp, lineHeight = (fs * 1.15f).sp, fontWeight = weight, letterSpacing = (-fs * 0.035f).sp, color = color, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** Moneda azul que gira. */
@Composable
fun Coin(modifier: Modifier = Modifier, size: Dp = 24.dp, turn: () -> Float = { 0f }) {
    Box(
        modifier.graphicsLayer { rotationY = turn() * 360f }.size(size).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFF57CDFB), Sky.Blue))),
        contentAlignment = Alignment.Center,
    ) { Text("€", fontSize = (size.value * 0.55f).sp, lineHeight = (size.value * 0.7f).sp, fontWeight = FontWeight.Bold, color = Color.White) }
}
/** Lo gastado en cada cuarto de mes de los últimos seis, para el gráfico de puntos. */
data class DotMonth(val month: YearMonth, val total: Double, val weeks: List<Double>)

fun dotMonths(d: FinanceData, count: Int = 6): List<DotMonth> {
    val byMonth = d.spending.filter { !Budgeting.isFixed(it, d.bills) }.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) }
    return (count - 1 downTo 0).map { d.thisMonth.minusMonths(it.toLong()) }.map { m ->
        val l = byMonth[m].orEmpty()
        DotMonth(m, l.sumOf { it.amount }, (0..3).map { q -> l.filter { minOf((LocalDate.ofEpochDay(it.epochDay).dayOfMonth - 1) / 8, 3) == q }.sumOf { it.amount } })
    }
}

/**
 * El gráfico de puntos: seis meses, cada columna es una cuarta parte del mes y cada punto vale lo mismo.
 * Al arrastrar, una lente aumenta el mes que tocas y el número de arriba pasa a ser el de ese mes.
 */
@Composable
fun DotChartCard(d: FinanceData, modifier: Modifier = Modifier) {
    val p = P; val money = LocalMoney.current; val haptics = LocalHapticFeedback.current; val reduce = Motion.reduced()
    val months = remember(d) { dotMonths(d) }
    val rows = 8; val cols = months.size * 4
    val dot = remember(months) { niceStep(months.maxOf { m -> m.weeks.max() } / rows) }
    var drag by remember { mutableStateOf<Float?>(null) }
    val picked = drag?.let { (it * months.size).toInt().coerceIn(0, months.lastIndex) }
    LaunchedEffect(picked) { if (picked != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val lens by animateFloatAsState(if (drag != null) 1f else 0f, if (reduce) tween(0) else spring(0.7f, 400f), label = "lente")
    val grow = remember(months) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(months) { grow.animateTo(1f, tween(700)) }
    var lastX by remember { mutableFloatStateOf(1f) }
    val now = months.last(); val shown = months[picked ?: months.lastIndex]
    val before = months.getOrNull(months.lastIndex - 1)
    val name = { m: YearMonth -> m.month.getDisplayName(TextStyle.FULL, ES) }
    MCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Sky.Pink)); Spacer(Modifier.width(8.dp))
            Text("Lo que gastas al mes", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.muted)
        }
        RollingText(money.format(shown.total), 44f, p.ink, Modifier.padding(top = 4.dp))
        val delta = if (before != null && before.total > 0) now.total - before.weeksUntil(d.today.dayOfMonth, d) else null
        Text(
            if (picked != null) name(shown.month).replaceFirstChar { it.uppercase(ES) } + " de ${shown.month.year}"
            else when { delta == null -> "Este mes, sin alquiler ni fijos"; kotlin.math.abs(delta) < 1 -> "Igual que el mes pasado a estas alturas"; delta > 0 -> "${money.format(delta)} más que el mes pasado a estas alturas"; else -> "${money.format(-delta)} menos que el mes pasado a estas alturas" },
            fontSize = 15.sp, fontWeight = FontWeight.Medium, color = if (picked == null && delta != null && delta < -1) p.gain else p.loss,
        )
        Spacer(Modifier.height(16.dp))
        val empty = if (p.isDark) p.line else Color(0xFFDDDDDD)
        Canvas(
            Modifier.fillMaxWidth().height(116.dp)
                .semantics { contentDescription = "Gasto por meses: " + months.joinToString { "${name(it.month)}, ${money.format(it.total)}" } }
                .pointerInput(months) { detectTapGestures(onPress = { o -> lastX = (o.x / size.width).coerceIn(0f, 0.999f); drag = lastX; tryAwaitRelease(); drag = null }) }
                .pointerInput(months) {
                    detectHorizontalDragGestures(onDragStart = { lastX = (it.x / size.width).coerceIn(0f, 0.999f); drag = lastX }, onDragEnd = { drag = null }, onDragCancel = { drag = null }) { c, _ -> c.consume(); lastX = (c.position.x / size.width).coerceIn(0f, 0.999f); drag = lastX }
                },
        ) {
            val dx = size.width / cols; val dy = size.height / rows
            fun column(c: Int, zoom: Float, cx: Float, alpha: Float) {
                val m = months[c / 4]; val filled = ceil(m.weeks[c % 4] / dot * grow.value - 0.001).toInt().coerceIn(0, rows)
                for (r in 0 until rows) {
                    val y = size.height - (r + 0.5f) * dy; val t = (c / (cols - 1f) + r / (rows - 1f)) / 2
                    if (r < filled) drawCircle(lerp(Sky.PinkPale, Sky.PinkDeep, t), minOf(dx, dy) * 0.36f * zoom, Offset(cx, y), alpha)
                    else drawCircle(empty, 1.5.dp.toPx() * zoom, Offset(cx, y), alpha)
                }
            }
            for (c in 0 until cols) column(c, 1f, (c + 0.5f) * dx, if (picked != null && c / 4 > picked) 1f - 0.7f * lens else 1f)
            if (lens > 0.01f) {
                val w = 40.dp.toPx(); val x = (lastX * size.width - w / 2).coerceIn(0f, size.width - w); val r = CornerRadius(w / 2)
                val shape = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(x, 0f, x + w, size.height, r)) }
                clipPath(shape) {
                    drawRect(p.card.copy(alpha = 0.92f * lens), Offset(x, 0f), Size(w, size.height))
                    val mid = x + w / 2; val c0 = (mid / dx).toInt().coerceIn(0, cols - 1)
                    for (c in c0 - 1..c0 + 1) if (c in 0 until cols) column(c, 1.3f, mid + ((c + 0.5f) * dx - mid) * 1.3f, lens)
                }
                drawRoundRect(Brush.verticalGradient(listOf(Sky.PinkPale, Sky.Pink)), Offset(x, 0f), Size(w, size.height), r, lens, Stroke(1.5.dp.toPx()))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            months.forEachIndexed { i, m ->
                Text(m.month.month.getDisplayName(TextStyle.SHORT, ES).take(3), Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (picked == i) p.ink else p.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        if (!money.hidden) Text("Cada punto son ${"%,.0f".format(ES, dot)} €. Pasa el dedo para ver cada mes.", fontSize = 12.sp, color = p.muted, modifier = Modifier.padding(top = 8.dp))
    }
}
private fun DotMonth.weeksUntil(day: Int, d: FinanceData): Double =
    d.spendingIn(month).filter { !Budgeting.isFixed(it, d.bills) && LocalDate.ofEpochDay(it.epochDay).dayOfMonth <= day }.sumOf { it.amount }
/** Un valor redondo por punto: 1, 2, 5, 10, 20, 50… */
internal fun niceStep(raw: Double): Double {
    var k = 1.0
    while (true) { for (m in listOf(1.0, 2.0, 5.0)) if (m * k >= raw) return m * k; k *= 10 }
}

/** Lo que tendrías ahorrado: arrastra los años y, si te convence, se guarda como objetivo de verdad. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectionCard(savings: Double, rate: Double, monthly: Double, ownRate: Boolean, modifier: Modifier = Modifier, onSave: (Double, Int) -> Unit) {
    val p = P; val money = LocalMoney.current; val haptics = LocalHapticFeedback.current; val reduce = Motion.reduced()
    var years by remember { mutableFloatStateOf(2.5f) }
    var saved by remember { mutableStateOf(false) }
    val months = (years * 12).toInt()
    val end = remember(months, savings, monthly, rate) { com.caudal.finanzas.domain.InterestMath.project(savings, rate, monthly, months).finalBalance }
    LaunchedEffect(years) { saved = false }
    MCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Sky.Blue)); Spacer(Modifier.width(8.dp))
            Text("Si guardas lo que te sobra", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.muted)
        }
        RollingText(money.format(Math.floor(end)).substringBefore(",").let { if (money.hidden) it else "$it €" }, 44f, p.ink, Modifier.padding(top = 4.dp))
        Text("en ${"%.1f".format(ES, years).removeSuffix(",0")} ${if (years == 1f) "año" else "años"}", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.accent)
        Spacer(Modifier.height(16.dp))
        val reached by animateFloatAsState((years - 1) / 4f, if (reduce) tween(0) else spring(0.75f, 260f), label = "años")
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val n = 15; val step = size.width / n; val w = step * 0.72f
            for (i in 0 until n) {
                val t = i / (n - 1f); val k = ((reached * (n - 1) - i) + 1f).coerceIn(0f, 1f)
                val h = size.height * (0.2f + 0.8f * t * t * 0.5f + 0.4f * t).coerceAtMost(1f) * (0.92f + 0.08f * k)
                val o = Offset(i * step + (step - w) / 2, size.height - h)
                drawRoundRect(if (p.isDark) p.line else Color(0xFFE9EBEF), o, Size(w, h), CornerRadius(w / 2))
                if (k > 0f) drawRoundRect(Brush.verticalGradient(listOf(Sky.BlueLight, Sky.BluePale), o.y, size.height), o, Size(w, h), CornerRadius(w / 2), k)
            }
        }
        Slider(
            years, { v -> val s = Math.round(v * 2) / 2f; if (s != years) { years = s; haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } },
            valueRange = 1f..5f, steps = 7, modifier = Modifier.semantics { contentDescription = "Años ahorrando" },
            thumb = { Box(Modifier.shadow(6.dp, CircleShape).size(48.dp, 30.dp).clip(CircleShape).background(Color.White)) },
            track = {
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.chip)) { Box(Modifier.fillMaxWidth((years - 1) / 4f).fillMaxHeight().background(Sky.BlueLight)) }
            },
        )
        Text(
            "Metiendo ${money.format(monthly)} al mes (lo que te suele sobrar)" + (if (savings > 0) " sobre los ${money.format(savings)} que ya tienes" else "") + ", al ${"%.1f".format(ES, rate)} % " + if (ownRate) "de tu cuenta de ahorro." else "de ejemplo.",
            fontSize = 13.sp, lineHeight = 18.sp, color = p.muted,
        )
        Spacer(Modifier.height(16.dp))
        InkPill(if (saved) "Objetivo guardado" else "Guardarlo como objetivo", Modifier.fillMaxWidth(), done = saved) { saved = true; onSave(Math.floor(end), months) }
    }
}
