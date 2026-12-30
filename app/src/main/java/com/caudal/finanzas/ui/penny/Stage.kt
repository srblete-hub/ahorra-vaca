package com.caudal.finanzas.ui.penny

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.Motion
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.floatShadow
import com.caudal.finanzas.ui.glass
import com.caudal.finanzas.ui.pressable
import com.caudal.finanzas.ui.screens.VacaMood
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Dónde está la vaca. Solo hay una: viaja de un sitio a otro en vez de aparecer dos veces. */
enum class CowSpot { HOME, PEPE, REVIEW, ISLAND, AWAY }

/** Lo que las pantallas le cuentan a la vaca: cuánto se ha bajado en Inicio, su ánimo y si la han tocado. */
class MascotStage {
    /** Píxeles que se ha desplazado Inicio; se lee al dibujar, así la vaca se mueve a la vez que la lista. */
    var homeScroll: () -> Float = { 0f }
    var homeMood by mutableStateOf(VacaMood.NEUTRAL)
    var happy by mutableStateOf(false)
        private set
    internal val squash = Animatable(0f)
    /** Se alegra un momento (la tocas, guardas algo…). */
    fun cheer(scope: CoroutineScope, ms: Long = 1200) {
        scope.launch { squash.snapTo(0.16f); squash.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 260f)) }
        scope.launch { happy = true; delay(ms); happy = false }
    }
}
val LocalMascot = staticCompositionLocalOf { MascotStage() }

/** Medidas de la portada: en pantallas bajas se encoge para que quepan las cuatro acciones. */
private const val COW_W = 236
internal val heroScale: Float @Composable get() = ((LocalConfiguration.current.screenHeightDp - 190) / 684f).coerceIn(0.72f, 1.08f)
private const val BUBBLE = 84; private const val COW_H = 212

/** La vaca que viaja: se coloca encima de todo y no recoge toques (los recoge el hueco de Inicio). */
@Composable
fun TravellingCow(spot: CowSpot, mood: VacaMood, stage: MascotStage, statusTop: Dp, sheetTop: Dp, modifier: Modifier = Modifier) {
    val reduce = Motion.reduced(); val f = heroScale
    var last by remember { mutableStateOf(if (spot == CowSpot.AWAY) CowSpot.HOME else spot) }
    if (spot != CowSpot.AWAY) last = spot
    val y = when (last) { CowSpot.HOME -> statusTop + (64 + BUBBLE * f).dp + (COW_H * f / 2).dp; CowSpot.PEPE -> statusTop + 36.dp; CowSpot.REVIEW -> sheetTop - 22.dp; else -> statusTop + 62.dp }
    val k = when (last) { CowSpot.HOME -> f; CowSpot.PEPE -> 0.34f; CowSpot.REVIEW -> 0.74f; else -> 0.44f }
    fun <T> move() = if (reduce) tween<T>(0) else spring<T>(dampingRatio = 0.72f, stiffness = 170f)
    val cy by androidx.compose.animation.core.animateDpAsState(y, move(), label = "vaca y")
    val scale by animateFloatAsState(if (spot == CowSpot.AWAY) 0f else k, move(), label = "vaca tamaño")
    // Entre Inicio y Pepe da una vuelta entera.
    val turn by animateFloatAsState(if (last == CowSpot.PEPE) 1f else 0f, if (reduce) tween(0) else tween(650), label = "vuelta")
    val follow by animateFloatAsState(if (last == CowSpot.HOME) 1f else 0f, move(), label = "sigue")
    if (spot == CowSpot.AWAY && scale < 0.01f) return
    Box(
        modifier.fillMaxWidth().height(COW_H.dp).graphicsLayer {
            translationY = (cy - (COW_H / 2).dp).toPx() - follow * stage.homeScroll()
            scaleX = scale; scaleY = scale; clip = false
        },
        contentAlignment = Alignment.Center,
    ) { Cow3D(CowKind.MASCOT, if (stage.happy) VacaMood.HAPPY else mood, Modifier.width(COW_W.dp), lively = true, spin = { turn }, squash = { stage.squash.value }) }
}

/** El cielo de Inicio. Sube con la lista. En los estilos oscuros es de noche. */
@Composable
fun SkyBackdrop(modifier: Modifier = Modifier) {
    val p = P; val reduce = Motion.reduced()
    var ms by remember { mutableLongStateOf(0L) }
    if (!reduce) LaunchedEffect(Unit) { var n = 0; while (true) withInfiniteAnimationFrameMillis { if (n++ % 3 == 0) ms = it } }
    val stops = if (p.isDark) listOf(0f to Color(0xFF12305F), 0.35f to Color(0xFF14284A), 0.7f to Color(0xFF101A2C), 1f to p.bg)
    else listOf(
        0f to Color(0xFF1DB3FA), 0.16f to Color(0xFF3FC5F6), 0.24f to Color(0xFF53CBFB), 0.32f to Color(0xFF73D1F9), 0.4f to Color(0xFF98D9FC), 0.48f to Color(0xFFB6E0FD),
        0.56f to Color(0xFFC8E8FC), 0.67f to Color(0xFFDCEFFB), 0.78f to Color(0xFFECF6FD), 0.89f to Color(0xFFF5FBFC), 1f to p.bg,
    )
    Canvas(modifier.fillMaxWidth().height(780.dp)) {
        drawRect(Brush.verticalGradient(*stops.toTypedArray()))
        // Una mancha de luz que se mueve despacio por la derecha.
        val t = ms / 1000f
        val c = Offset(size.width * (0.86f + 0.06f * sin(t / 9f * 2 * PI.toFloat())), 200.dp.toPx() + 14.dp.toPx() * sin(t / 13f * 2 * PI.toFloat()))
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = if (p.isDark) 0.08f else 0.42f), Color.Transparent), c, 170.dp.toPx()))
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = if (p.isDark) 0.04f else 0.2f), Color.Transparent), Offset(size.width * 0.08f, 330.dp.toPx()), 130.dp.toPx()))
    }
}

class QuickAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** La portada de Inicio: lo que dice la vaca, su hueco, lo que tienes en el banco y las cuatro acciones. */
@Composable
fun HomeHero(says: List<String>, available: Double, today: Double?, hidden: Boolean, onHide: () -> Unit, actions: List<QuickAction>, onCow: () -> Unit, onDetail: () -> Unit) {
    val p = P; val money = LocalMoney.current; val f = heroScale
    val haptics = LocalHapticFeedback.current
    var line by remember(says) { mutableIntStateOf(0) }
    LaunchedEffect(says) { if (says.size > 1) { delay(3200); line = 1 } }
    Column(Modifier.fillMaxWidth().padding(top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height((BUBBLE * f).dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            androidx.compose.animation.AnimatedContent(says.getOrElse(line) { "" }, label = "bocadillo") { text ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp, color = p.ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.floatShadow(p, RoundedCornerShape(24.dp), 10.dp).clip(RoundedCornerShape(24.dp)).background(p.card)
                            .pressable(0.98f) { if (says.size > 1) line = (line + 1) % says.size }.padding(horizontal = 18.dp, vertical = 11.dp),
                    )
                    Box(Modifier.padding(end = 96.dp, top = 3.dp).size(12.dp).clip(CircleShape).background(p.card))
                }
            }
        }
        Box(
            Modifier.size((COW_W * f).dp, (COW_H * f).dp).semantics { contentDescription = "Hablar con la vaca" }
                // Al tocarla se abre el chat: la misma vaca da la vuelta y sube a la cabecera.
                .pressable(1f) { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onCow() },
        ) {
            Canvas(Modifier.fillMaxSize()) { floorShadow(Offset(size.width / 2, size.height * 0.97f), 150.dp.toPx() * f, alpha = if (p.isDark) 0.5f else 0.3f, color = if (p.isDark) Color.Black else Color(0xFF2E6FB8)) }
        }
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("En el banco", fontSize = 17.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp, color = if (p.isDark) p.muted else Color(0xFF4B4E58))
            Box(Modifier.size(40.dp).clip(CircleShape).pressable(0.9f, onClick = onHide).semantics { contentDescription = if (hidden) "Mostrar importes" else "Ocultar importes" }, contentAlignment = Alignment.Center) {
                Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, null, Modifier.size(18.dp), tint = if (p.isDark) p.muted else Color(0xFF4B4E58))
            }
        }
        RollingText(money.format(available), 55f, p.ink, Modifier.pressable(0.98f, onClick = onDetail))
        if (today != null) Text(
            if (today >= 0) "Hoy te quedan ${money.format(today)}" else "Hoy te has pasado ${money.format(-today)}",
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, color = if (today >= 0) (if (p.isDark) p.gain else Color(0xFF0E6E3C)) else p.loss,
        )
        Spacer(Modifier.height((26 * f).dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            actions.forEach { a ->
                Column(Modifier.width(80.dp).pressable(0.94f, onClick = a.onClick).semantics(mergeDescendants = true) { contentDescription = a.label }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.glass(CircleShape).size(60.dp), contentAlignment = Alignment.Center) { Icon(a.icon, null, Modifier.size(22.dp), tint = p.ink) }
                    Text(a.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp, color = if (p.isDark) p.muted else Color(0xFF5A5C66), modifier = Modifier.padding(top = 8.dp), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Menú y avisos, siempre a mano arriba. */
@Composable
fun TopCircles(statusTop: Dp, unread: Boolean, fade: Boolean, onMenu: () -> Unit, onBell: () -> Unit, modifier: Modifier = Modifier) {
    val p = P; val stage = LocalMascot.current
    // Al bajar en Inicio, lo que pasa por detrás de los botones se funde con el fondo.
    if (fade) Canvas(Modifier.fillMaxWidth().height(statusTop + 84.dp)) {
        val a = ((stage.homeScroll() - 60.dp.toPx()) / 160.dp.toPx()).coerceIn(0f, 1f)
        if (a > 0f) drawRect(Brush.verticalGradient(0f to p.bg.copy(alpha = a), 0.72f to p.bg.copy(alpha = 0.94f * a), 1f to p.bg.copy(alpha = 0f)))
    }
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = statusTop + 8.dp)) {
        MenuCircle(onClick = onMenu); Spacer(Modifier.weight(1f))
        GlassCircle(Icons.Filled.NotificationsNone, "Avisos", dot = unread, onClick = onBell)
    }
}

/** Una confirmación grande: qué ha pasado, el número y, si se puede, deshacerlo. */
class IslandNote(val label: String, val amount: Double, val status: String, val undo: (() -> Unit)? = null)

/** La isla negra que se abre desde arriba. La vaca se asoma dentro (la pone [TravellingCow]). */
@Composable
fun Island(note: IslandNote?, statusTop: Dp, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val reduce = Motion.reduced(); val money = LocalMoney.current
    var shown by remember { mutableStateOf<IslandNote?>(null) }
    if (note != null) shown = note
    val open by animateFloatAsState(if (note != null) 1f else 0f, if (reduce) tween(150) else spring(0.78f, 230f), label = "isla")
    var count by remember { mutableStateOf(0.0) }
    LaunchedEffect(note) { if (note != null) { count = 0.0; delay(250); count = note.amount; delay(if (note.undo != null) 5200 else 3200); onClose() } }
    val n = shown ?: return
    if (open < 0.01f) return
    BoxWithConstraints(modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        val full = maxWidth - 24.dp; val h = statusTop + 224.dp + (if (n.undo != null) 40.dp else 0.dp)
        Column(
            Modifier.width(126.dp + (full - 126.dp) * open.coerceIn(0f, 1.03f)).height(36.dp + (h - 36.dp) * open.coerceIn(0f, 1.03f))
                .clip(RoundedCornerShape((18 + 34 * open).dp)).background(Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 1f to Color(0xFF093559)))
                .pressable(1f, onClick = onClose).graphicsLayer { alpha = ((open - 0.4f) / 0.6f).coerceIn(0f, 1f) }.wrapContentHeight(Alignment.Bottom, unbounded = true).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(n.label, fontSize = 17.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp, color = Color(0xFFB9BCC6), maxLines = 1)
            RollingText(money.format(count), 46f, Color.White, weight = FontWeight.Bold)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(Sky.Blue), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, Modifier.size(13.dp), tint = Color.White) }
                Text(n.status, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, color = Color.White, modifier = Modifier.padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            n.undo?.let { u ->
                Text("Deshacer", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF7FCDFB), modifier = Modifier.padding(top = 4.dp).clip(CircleShape).pressable(0.95f) { u(); onClose() }.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }
}

/** Monedas que saltan del botón a la vaca. Cambia [burst] para lanzarlas. */
@Composable
fun CoinFlight(burst: Int, toY: Dp, onLanded: () -> Unit, modifier: Modifier = Modifier) {
    if (Motion.reduced()) { LaunchedEffect(burst) { if (burst > 0) onLanded() }; return }
    val t = remember { Animatable(1f) }
    LaunchedEffect(burst) { if (burst > 0) { t.snapTo(0f); t.animateTo(1f, tween(900)); onLanded() } }
    if (t.value >= 1f) return
    BoxWithConstraints(modifier.fillMaxSize()) {
        val h = maxHeight; val w = maxWidth
        repeat(5) { i ->
            val k = ((t.value - i * 0.08f) / 0.68f).coerceIn(0f, 1f)
            if (k > 0f && k < 1f) Coin(
                Modifier.graphicsLayer {
                    val sway = sin(k * PI.toFloat()) * (i - 2) * 44.dp.toPx()
                    translationX = w.toPx() / 2 - 13.dp.toPx() + sway; translationY = (h * 0.84f).toPx() + ((toY - h * 0.84f).toPx()) * k * k
                    alpha = if (k > 0.9f) (1 - k) * 10 else 1f
                }, 26.dp, turn = { k * 2 },
            )
        }
    }
}
