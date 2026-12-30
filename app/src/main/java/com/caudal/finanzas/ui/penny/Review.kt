package com.caudal.finanzas.ui.penny

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.data.RecurringBill
import com.caudal.finanzas.domain.Bills
import com.caudal.finanzas.domain.CancelLinks
import com.caudal.finanzas.domain.NextCharge
import com.caudal.finanzas.domain.SpendTag
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MerchantLogo
import com.caudal.finanzas.ui.Motion
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.pressable
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Revisar suscripciones: marcas las que ya no quieres, te lleva a la página de baja y, cuando lo confirmas,
 * dejan de contarse y de descontarse en la app. La baja en el servicio la haces tú: la app no puede.
 */
@Composable
fun ReviewSheet(open: Boolean, subs: List<NextCharge>, today: LocalDate, top: Dp, onRemove: (List<RecurringBill>) -> Unit, onEdit: (RecurringBill) -> Unit, onAll: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val p = P; val money = LocalMoney.current; val reduce = Motion.reduced(); val context = LocalContext.current
    AnimatedVisibility(
        open, modifier.fillMaxSize(),
        enter = if (reduce) fadeIn() else slideInVertically(spring(0.82f, 260f)) { it }, exit = if (reduce) fadeOut() else slideOutVertically(tween(240)) { it },
    ) {
        BackHandler(onBack = onClose)
        var picked by remember { mutableStateOf(setOf<Long>()) }
        var gone by remember { mutableStateOf(setOf<Long>()) }
        var working by remember { mutableStateOf(false) }
        // Las que se van tachando salen de la lista real al final: se guarda cómo estaba.
        val list = remember { subs }
        val yearly = list.filter { it.bill.id in picked }.sumOf { Bills.monthly(it.bill) * 12 }
        LaunchedEffect(working) {
            if (!working) return@LaunchedEffect
            val out = list.map { it.bill }.filter { it.id in picked }
            out.forEach { gone = gone + it.id; delay(if (reduce) 0 else 250) }
            delay(if (reduce) 100 else 500)
            onRemove(out)
        }
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = top, bottom = 10.dp).navigationBarsPadding()
                    .clip(RoundedCornerShape(48.dp)).background(p.card).padding(horizontal = 22.dp, vertical = 26.dp),
            ) {
                Text(
                    buildAnnotatedString {
                        append(if (list.size == 1) "Pagas 1 suscripción\n" else "Pagas ${list.size} suscripciones\n")
                        withStyle(SpanStyle(color = p.loss)) { append(if (picked.isEmpty()) "¿Cuál te sobra?" else "Te ahorras ${money.format(yearly)} al año") }
                    },
                    fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, color = p.ink,
                )
                Column(Modifier.weight(1f).padding(top = 12.dp).verticalScroll(rememberScrollState())) {
                    list.forEachIndexed { i, c ->
                        val on = c.bill.id in picked; val out = c.bill.id in gone
                        val fade by animateFloatAsState(if (out) 0.4f else 1f, label = "fuera")
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).pressable(0.98f, enabled = !working) { picked = if (on) picked - c.bill.id else picked + c.bill.id }
                                .semantics { selected = on; role = Role.Checkbox }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                Box(Modifier.graphicsLayer { alpha = fade }) { MerchantLogo(c.bill.name, SpendTag.SUBSCRIPTIONS, 44.dp) }
                                if (on) Box(Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(p.card).padding(1.5.dp).clip(CircleShape).background(Sky.Blue), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, Modifier.size(12.dp), tint = Color.White) }
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(c.bill.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val days = c.daysFrom(today)
                                Text(if (out) "Fuera" else when (days) { 0 -> "Se cobra hoy"; 1 -> "Se cobra mañana"; else -> "Se cobra en $days días" }, fontSize = 14.5.sp, color = if (out) p.accent else p.muted, maxLines = 1)
                                val url = CancelLinks.url(c.bill.name)
                                if (on && !out) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    if (url != null) Link("Dar de baja") { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } }
                                    Link("Editar") { onEdit(c.bill) }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                RollingText(money.format(if (out) 0.0 else c.bill.amount), 17f, if (out) p.muted else p.ink)
                                Text(if (c.bill.yearly) "al año" else "al mes", fontSize = 13.sp, color = p.muted)
                            }
                        }
                    }
                }
                if (picked.isNotEmpty()) Text("Date de baja en su web y luego confírmalo aquí: dejarán de descontarse en la app.", fontSize = 13.sp, lineHeight = 18.sp, color = p.muted, modifier = Modifier.padding(vertical = 8.dp))
                InkPill(
                    if (picked.isEmpty()) "Marca las que no quieras" else if (picked.size == 1) "Ya la he dado de baja" else "Ya las he dado de baja",
                    Modifier.fillMaxWidth(), 58.dp, enabled = picked.isNotEmpty() && !working,
                ) { working = true }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) { Link("Ver todo y añadir", onAll); Link("Ahora no", onClose) }
            }
        }
    }
}

@Composable
private fun Link(text: String, onClick: () -> Unit) =
    Text(text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = P.accent, modifier = Modifier.clip(RoundedCornerShape(12.dp)).pressable(0.95f, onClick = onClick).padding(vertical = 8.dp, horizontal = 2.dp))
