package com.caudal.finanzas.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.domain.Budgeting
import com.caudal.finanzas.domain.FinanceData
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.pressable
import java.time.format.TextStyle
import java.util.Locale

/**
 * Lo gastado cada día de los últimos 7 (sin alquiler ni fijos), en barras lavanda como las de Aave:
 * la de hoy, o la que toques, en lavanda fuerte, con una tarjetita encima con el día y el importe.
 */
@Composable
fun DailySpendBars(d: FinanceData) {
    val money = LocalMoney.current
    val days = remember(d) {
        val spent = d.spending.filter { !Budgeting.isFixed(it, d.bills) }.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.amount } }
        (6 downTo 0).map { d.today.minusDays(it.toLong()) }.map { it to (spent[it.toEpochDay()] ?: 0.0) }
    }
    var picked by remember(d) { mutableIntStateOf(days.lastIndex) }
    val max = days.maxOf { it.second }.coerceAtLeast(1.0)
    val es = Locale.forLanguageTag("es-ES")
    val (day, value) = days[picked]
    Column(Modifier.fillMaxWidth()) {
        // La tarjetita flotante: qué día y cuánto.
        Row(
            Modifier.align(Alignment.CenterHorizontally).shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
                .clip(RoundedCornerShape(16.dp)).background(P.bg).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Vaca.Prado))
            Spacer(Modifier.width(8.dp))
            Text(
                (if (picked == days.lastIndex) "Hoy" else day.dayOfWeek.getDisplayName(TextStyle.FULL, es).replaceFirstChar { it.uppercase() }) +
                    " · " + (if (value > 0) "−" + money.format(value) else "sin gastos"),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = P.ink,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, (_, v) ->
                val on = i == picked
                val h by animateFloatAsState((v / max).toFloat().coerceIn(0.06f, 1f), tween(500), label = "barra")
                val c by animateColorAsState(if (on) Vaca.Prado else Vaca.Pasto, tween(180), label = "color")
                Box(
                    Modifier.weight(1f).fillMaxHeight(h).clip(RoundedCornerShape(12.dp)).background(c).pressable(0.96f) { picked = i },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEachIndexed { i, (date, _) ->
                Text(
                    date.dayOfWeek.getDisplayName(TextStyle.NARROW, es).uppercase(),
                    Modifier.weight(1f), fontSize = 12.sp, color = if (i == picked) P.ink else P.muted,
                    fontWeight = if (i == picked) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}
