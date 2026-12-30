package com.caudal.finanzas.ui.penny

import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.caudal.finanzas.domain.Bills
import com.caudal.finanzas.domain.FinanceData
import com.caudal.finanzas.domain.NextCharge
import com.caudal.finanzas.domain.Pepe
import com.caudal.finanzas.domain.PepeBot
import com.caudal.finanzas.domain.SpendTag
import com.caudal.finanzas.domain.isSaving
import com.caudal.finanzas.pepe.PepeChart
import com.caudal.finanzas.pepe.PepeItem
import com.caudal.finanzas.pepe.PepeSession
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MCard
import com.caudal.finanzas.ui.MerchantLogo
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.floatShadow
import com.caudal.finanzas.ui.glass
import com.caudal.finanzas.ui.pressable

/** Pepe: arriba lo que ve en tus cuentas, abajo la conversación. */
@Composable
fun AssistantScreen(
    session: PepeSession, hasKey: Boolean, ctx: PepeBot.Ctx?, subs: List<NextCharge>, statusTop: Dp,
    onReview: () -> Unit, onSaveGoal: (Double, Int) -> Unit, onSetKey: () -> Unit, onHome: () -> Unit,
) {
    val p = P; val list = rememberLazyListState(); val items = session.items
    var input by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val voice = remember { VoiceInput(context) { input = it } }
    DisposableEffect(Unit) { onDispose { voice.cancel() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.cancel() }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) voice.start(input) else voice.fail(VoiceInput.NO_PERMISSION) }
    val talk = {
        when {
            voice.listening -> voice.finish()
            !SpeechRecognizer.isRecognitionAvailable(context) -> voice.fail(VoiceInput.NO_DICTATION)
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> voice.start(input)
            else -> askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val rules: (String) -> String = { q -> ctx?.let { PepeBot.answer(q, it) } ?: "Aún estoy cargando tus cuentas. Pregúntame en un momento." }
    val ask = { q: String -> session.ask(q, rules) }
    val cards = 1 + (if (ctx != null) 2 else 0) + (if (subs.isNotEmpty()) 1 else 0)
    LaunchedEffect(items.size, session.typing) { if (items.isNotEmpty()) list.animateScrollToItem(cards + items.size + 1) }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = statusTop + 152.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item(key = "titulo") {
                    Text(
                        buildAnnotatedString { append("¿Qué hacemos\n"); withStyle(SpanStyle(color = p.accent)) { append("con tu dinero?") } },
                        fontSize = 27.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                ctx?.d?.let { d ->
                    item(key = "puntos") { DotChartCard(d) }
                    if (subs.isNotEmpty()) item(key = "subs") { SubsRow(subs, onReview) }
                    item(key = "ahorro") { Projection(d, onSaveGoal) }
                }
                items(items) { m ->
                    when (m) {
                        is PepeItem.Said -> Bubble(m)
                        is PepeItem.Graph -> MonthBars(m.chart)
                        is PepeItem.Change -> ChangeCard(m, onAnswer = { session.answer(m, it) }, onUndo = { session.undo(m) })
                    }
                }
                item(key = "pensando") { if (session.typing) Thinking(session.doing) }
            }
            // Lo que puedes preguntarle.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasKey) Chip("Conectar la IA", accent = true, onClick = onSetKey)
                else Chip("Apunta un café de 1,50 €") { ask("Apunta un café de 1,50 €") }
                (listOf("¿Qué me he gastado este mes en gasolina?") + Pepe.QUESTIONS + listOf("¿Puedo gastarme 30 €?", "¿Cuánto gasto en comida?", "Mis suscripciones")).forEach { q -> Chip(q) { ask(q) } }
            }
            voice.error?.let { Text(it, fontSize = 13.sp, color = p.loss, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
                GlassCircle(Icons.Filled.Home, "Inicio", size = 54.dp, iconSize = 24.dp, onClick = onHome)
                Spacer(Modifier.width(10.dp))
                Row(Modifier.weight(1f).glass(RoundedCornerShape(27.dp)).heightIn(min = 54.dp).padding(start = 20.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
                        if (input.isEmpty()) Text(if (voice.listening) "Te escucho…" else "Pregunta a la vaca…", fontSize = 17.sp, color = p.muted)
                        BasicTextField(input, { input = it.take(1000) }, maxLines = 4, textStyle = TextStyle(fontSize = 17.sp, letterSpacing = (-0.2).sp, color = p.ink), cursorBrush = SolidColor(Sky.Blue), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Mensaje para la vaca" })
                    }
                    // Hablar en vez de escribir: lo que dices va saliendo en el mensaje.
                    Box(
                        Modifier.size(40.dp).graphicsLayer { val s = 1f + voice.level * 0.15f; scaleX = s; scaleY = s }.clip(CircleShape)
                            .background(if (voice.listening) p.loss else Color.Transparent).pressable(0.92f, onClick = talk),
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (voice.listening) Icons.Filled.Stop else Icons.Filled.Mic, if (voice.listening) "Terminar de hablar" else "Hablar", Modifier.size(24.dp), tint = if (voice.listening) Color.White else p.ink) }
                    Spacer(Modifier.width(4.dp))
                    val stop = session.typing && hasKey; val on = stop || (input.isNotBlank() && !session.typing)
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (on) p.brand else p.chip).pressable(0.92f, enabled = on) { if (stop) session.stop() else { voice.cancel(); ask(input); input = "" } },
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (stop) Icons.Filled.Stop else Icons.Filled.ArrowUpward, if (stop) "Parar" else "Enviar", Modifier.size(20.dp), tint = if (on) p.onBrand else p.muted) }
                }
            }
        }
        // Los mensajes se desvanecen al pasar por detrás de la cabecera.
        Box(Modifier.fillMaxWidth().height(statusTop + 148.dp).background(Brush.verticalGradient(0f to p.bg, 0.88f to p.bg, 1f to p.bg.copy(alpha = 0f))))
        Column(Modifier.fillMaxWidth().padding(top = statusTop + 68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Tu vaca", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.ink, modifier = Modifier.glass(CircleShape).padding(horizontal = 16.dp, vertical = 5.dp))
            Text(if (hasKey) "Contesta con IA y tus datos" else "Contesta con tus datos, sin salir del móvil", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.muted, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun Chip(text: String, accent: Boolean = false, onClick: () -> Unit) = Text(
    text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp, color = if (accent) P.accent else P.ink, maxLines = 1,
    modifier = Modifier.glass(CircleShape).pressable(0.95f, onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
)

@Composable
private fun Bubble(m: PepeItem.Said) {
    val p = P
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromPepe) Arrangement.Start else Arrangement.End) {
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(
                m.text, fontSize = 17.sp, lineHeight = 23.sp, letterSpacing = (-0.2).sp, fontWeight = if (m.fromPepe) FontWeight.Normal else FontWeight.Medium,
                color = if (m.error) p.loss else if (m.fromPepe) p.ink else p.onBrand,
                modifier = Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(20.dp)).background(if (m.fromPepe) p.chip else p.brand).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/** Tres puntos que laten y qué está mirando. */
@Composable
private fun Thinking(doing: String) {
    val t = rememberInfiniteTransition(label = "pensando")
    Row(Modifier.clip(RoundedCornerShape(20.dp)).background(P.chip).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i -> val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(500, delayMillis = i * 160), RepeatMode.Reverse), label = "punto$i"); Box(Modifier.size(8.dp).clip(CircleShape).background(P.muted.copy(alpha = a))) }
        if (doing.isNotEmpty()) Text(doing, fontSize = 15.sp, color = P.muted, modifier = Modifier.padding(start = 4.dp))
    }
}

/** Un cambio que Pepe propone: nada se guarda hasta que lo aceptas. */
@Composable
private fun ChangeCard(c: PepeItem.Change, onAnswer: (Boolean) -> Unit, onUndo: () -> Unit) {
    val p = P; val money = LocalMoney.current; val s = PepeItem.Change.State.entries; val pr = c.proposal
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (c.state == PepeItem.Change.State.DONE) Sky.Blue else Sky.Pink)); Spacer(Modifier.width(8.dp))
            Text(when (c.state) { s[0] -> "¿Lo hago?"; s[1] -> "Guardando…"; s[2] -> "Hecho"; s[3] -> "No se ha cambiado nada"; else -> "Deshecho" }, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.muted)
        }
        Text(pr.title, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp, color = p.ink, modifier = Modifier.padding(top = 8.dp))
        pr.amount?.let { RollingText(money.format(it), 38f, p.ink) }
        Text(pr.lines.joinToString(if (pr.lines.any { " · " in it }) "\n" else " · "), fontSize = 14.5.sp, lineHeight = 20.sp, color = p.muted)
        if (c.state == PepeItem.Change.State.ASKING) {
            pr.warning?.let { Text(it, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = p.loss, modifier = Modifier.padding(top = 8.dp)) }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InkPill(pr.confirm, Modifier.weight(1f), 48.dp) { onAnswer(true) }
                Box(Modifier.height(48.dp).clip(CircleShape).background(p.chip).pressable(0.96f) { onAnswer(false) }.padding(horizontal = 24.dp), contentAlignment = Alignment.Center) { Text("No", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.ink) }
            }
        } else if (c.state == PepeItem.Change.State.DONE) Row(
            Modifier.padding(top = 12.dp).clip(CircleShape).background(p.chip).pressable(0.96f, onClick = onUndo).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
        ) { Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(18.dp), tint = p.ink); Text("Deshacer", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.ink, modifier = Modifier.padding(start = 8.dp)) }
    }
}

/** Barras por meses que Pepe enseña al comparar. */
@Composable
private fun MonthBars(c: PepeChart) {
    val p = P; val money = LocalMoney.current; val max = c.bars.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    MCard(Modifier.semantics { contentDescription = c.title + ": " + c.bars.joinToString { "${it.first} ${money.format(it.second)}" } }) {
        Text(c.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.muted)
        RollingText(money.format(c.total), 38f, p.ink)
        Text("este mes", fontSize = 14.5.sp, color = p.muted)
        Row(Modifier.fillMaxWidth().height(120.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            c.bars.forEachIndexed { i, (m, v) ->
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().widthIn(max = 28.dp).fillMaxHeight((v / max).toFloat().coerceIn(0.06f, 1f)).clip(RoundedCornerShape(10.dp)).background(if (i == c.bars.lastIndex) Brush.verticalGradient(listOf(Sky.BlueLight, Sky.BluePale)) else SolidColor(p.chip)))
                    }
                    Text(m, fontSize = 12.sp, color = p.muted, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** Tus suscripciones en una línea, con "Revisar". */
@Composable
private fun SubsRow(subs: List<NextCharge>, onReview: () -> Unit) {
    val p = P; val money = LocalMoney.current; val shape = RoundedCornerShape(30.dp)
    Row(Modifier.fillMaxWidth().floatShadow(p, shape).clip(shape).background(p.card).padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            subs.take(3).forEach { c -> Box(Modifier.size(40.dp).clip(CircleShape).background(p.card).padding(2.dp)) { MerchantLogo(c.bill.name, SpendTag.SUBSCRIPTIONS, 36.dp) } }
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(if (subs.size == 1) "1 suscripción" else "${subs.size} suscripciones", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = p.ink, maxLines = 1)
            Text("${money.format(subs.sumOf { Bills.monthly(it.bill) })} al mes", fontSize = 14.sp, color = p.muted, maxLines = 1)
        }
        InkPill("Revisar", height = 42.dp, onClick = onReview)
    }
}

@Composable
private fun Projection(d: FinanceData, onSave: (Double, Int) -> Unit) {
    val spare = remember(d) { d.monthlyIncome - com.caudal.finanzas.domain.ActionPlanner.averageMonthlySpend(d) }
    if (spare < 10) return
    val best = d.accounts.filter { it.isSaving() && it.interestRate > 0 }.maxByOrNull { it.balance }
    ProjectionCard(d.wealth.savings, best?.interestRate ?: (com.caudal.finanzas.domain.ActionPlanner.DEFAULT_SAVINGS_RATE * 100), Math.floor(spare), best != null, onSave = onSave)
}
