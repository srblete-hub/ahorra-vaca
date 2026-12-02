package com.caudal.finanzas.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.caudal.finanzas.domain.MilkWallet
import com.caudal.finanzas.domain.PetState
import com.caudal.finanzas.domain.VacaPet
import com.caudal.finanzas.domain.VisitStreak
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.Motion
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.pressable
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlin.random.Random

/** Lo que llevas gastado hoy (sin fijos) frente a lo que te toca: decide cómo amanece la vaca mañana. */
data class PetToday(val spent: Double, val allowance: Double) { val over get() = spent > allowance }

/** Una forma de ganar leche ahora mismo, con su progreso. */
data class PetQuest(val title: String, val detail: String, val litres: Int, val progress: Float, val actionLabel: String? = null, val action: (() -> Unit)? = null)

private val Muus = listOf("¡Muu!", "Muuu ♥", "¿Me das leche?", "¡Qué gustito!", "Hoy, gastos con cabeza", "Muu muu", "¡Gracias por venir!")

/**
 * El prado: la vaca como un juego. El tiempo del prado sigue su salud (sol si está feliz, lluvia si está débil,
 * tormenta si se desmaya). Se le da leche arrastrando la botella hasta ella; responde con corazones y un salto.
 * Tocarla la acaricia. Abajo, cómo vas hoy y misiones para ganar más leche.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetGameScreen(
    health: Int,
    wallet: MilkWallet,
    visits: VisitStreak,
    today: PetToday?,
    quests: List<PetQuest>,
    onFeed: (Int) -> Unit,
    onShop: () -> Unit,
    onBack: () -> Unit,
) {
    val state = VacaPet.state(health)
    val haptics = LocalHapticFeedback.current
    val reduce = Motion.reduced()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val status = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var cowBounds by remember { mutableStateOf(Rect.Zero) }
    var bottleBounds by remember { mutableStateOf(Rect.Zero) }
    val particles = remember { mutableStateListOf<Particle>() }
    var bubble by remember { mutableStateOf<String?>(null) }
    var bubbleKey by remember { mutableIntStateOf(0) }
    var showQuests by remember { mutableStateOf(false) }
    val jump = remember { Animatable(0f) }

    // Cuánta leche da cada toque de botella.
    val toFull = VacaPet.litresToFull(health)
    val toRevive = VacaPet.litresToRevive(health)
    val options = buildList {
        if (state == PetState.FAINTED) add("Revivir" to toRevive)
        add("1 l" to 1); add("5 l" to 5)
        if (toFull > 0 && state != PetState.FAINTED) add("Llenar" to toFull)
    }.filter { it.second > 0 }
    var picked by remember(state) { mutableIntStateOf(0) }
    val amount = options.getOrNull(picked)?.second ?: 0
    val canFeed = amount in 1..wallet.balance && toFull > 0

    fun burst(n: Int, kind: Int) {
        if (cowBounds == Rect.Zero) return
        repeat(n) { i ->
            particles += Particle(Random.nextLong(), kind, cowBounds.center + Offset((Random.nextFloat() - 0.5f) * cowBounds.width * 0.6f, -cowBounds.height * 0.1f), i * 60)
        }
    }
    fun feed() {
        if (!canFeed) { haptics.performHapticFeedback(HapticFeedbackType.LongPress); bubble = if (wallet.balance < amount) "No tienes leche… ¡completa un reto!" else "Ya estoy llena ♥"; bubbleKey++; return }
        onFeed(amount)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        burst(if (amount >= 5) 10 else 5, 0); burst(4, 1)
        bubble = if (state == PetState.FAINTED) "¡He vuelto! Gracias ♥" else listOf("¡Ñam!", "¡Qué rica!", "Muuu ♥").random(); bubbleKey++
        if (!reduce) scope.launch { jump.snapTo(0f); jump.animateTo(1f, tween(180)); jump.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF8EC5FF))) {
        MeadowScene(state, Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().padding(top = status + 16.dp)) {
            // ---------- Cabecera: volver, salud y leche ----------
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onBack)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.9f)).pressable(0.96f, onClick = onShop).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Vaca.Heno), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.WaterDrop, null, Modifier.size(18.dp), tint = Color.White)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${wallet.balance} l", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Vaca.Tinta)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.Storefront, "Canjear", Modifier.size(20.dp), tint = Vaca.Prado)
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.88f)).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(state.label, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Vaca.Tinta)
                        Text("${visits.days.size} ${if (visits.days.size == 1) "día" else "días"} en el prado · racha de ${visits.current}", fontSize = 12.sp, color = Color(0xFF6B6B73))
                    }
                    Hearts(health)
                }
                Spacer(Modifier.height(12.dp))
                HealthBar(health)
            }

            // ---------- La vaca en el prado ----------
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val t = rememberInfiniteTransition(label = "prado")
                val sway by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "balanceo")
                val s = if (reduce) 0f else sway
                Box(
                    Modifier.width(344.dp).align(Alignment.BottomCenter).padding(bottom = 8.dp)
                        .offset { IntOffset((s * 3.dp.toPx()).roundToInt(), (-jump.value * 48.dp.toPx()).roundToInt()) }
                        .onGloballyPositioned { cowBounds = it.boundsInRoot() }
                        .semantics { contentDescription = "La vaca" }
                        .pointerInput(state) {
                            detectTapGestures {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                burst(3, 0)
                                bubble = if (state == PetState.FAINTED) "Zzz… (dame leche)" else Muus.random(); bubbleKey++
                            }
                        },
                ) { VacaFullBody(Modifier.fillMaxWidth(), moodFor(state, today?.over == true), poseFor(state)) }
                if (state == PetState.FAINTED) Zzz(Modifier.align(Alignment.BottomCenter).offset(x = 120.dp, y = (-120).dp))
                bubble?.let { b ->
                    LaunchedEffect(bubbleKey) { kotlinx.coroutines.delay(2200); bubble = null }
                    Text(
                        b, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Vaca.Tinta,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                            .shadow(6.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            // ---------- Panel de abajo: dar leche ----------
            Column(
                Modifier.fillMaxWidth().background(P.bg, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = nav + 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // La botella: se arrastra hasta la vaca (o se toca).
                    DraggableBottle(
                        enabled = canFeed,
                        onBounds = { bottleBounds = it },
                        onDrop = { center -> if (cowBounds.inflate(with(density) { 24.dp.toPx() }).contains(center)) feed() },
                        onTap = { feed() },
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                state == PetState.FAINTED -> "Se ha desmayado"
                                toFull == 0 -> "Está llena"
                                else -> "Dale leche"
                            },
                            fontSize = 18.sp, fontWeight = FontWeight.Bold, color = P.ink,
                        )
                        Text(
                            when {
                                wallet.balance == 0 -> "No te queda leche: gánala con retos, logros y tu racha."
                                state == PetState.FAINTED -> "Con $toRevive l se levanta. Arrastra la botella hasta ella."
                                else -> "Arrastra la botella hasta la vaca. Cada litro le da ${VacaPet.PER_LITRE} de salud."
                            },
                            fontSize = 13.sp, lineHeight = 18.sp, color = P.muted,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEachIndexed { i, (label, l) ->
                        val on = i == picked
                        val affordable = l <= wallet.balance
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if (on) Vaca.Prado else P.card)
                                .pressable(0.96f) { picked = i }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else if (affordable) P.ink else P.muted)
                            Text(if (label == "1 l" || label == "5 l") "+${l * VacaPet.PER_LITRE}" else "$l l", fontSize = 12.sp, color = if (on) Color.White.copy(alpha = 0.8f) else P.muted)
                        }
                    }
                }
                today?.let { TodayLine(it) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Vaca.Pasto).pressable(0.98f) { showQuests = true }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.WaterDrop, null, Modifier.size(20.dp), tint = Vaca.PradoOscuro)
                    Spacer(Modifier.width(8.dp))
                    Text("Gana más leche", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Vaca.PradoOscuro)
                    Text("${quests.size} misiones", fontSize = 13.sp, color = Vaca.PradoOscuro.copy(alpha = 0.8f))
                }
            }
        }

        // Partículas (corazones y gotas) por encima de todo.
        particles.toList().forEach { p -> androidx.compose.runtime.key(p.id) { ParticleView(p) { particles.remove(p) } } }
    }

    if (showQuests) ModalBottomSheet(onDismissRequest = { showQuests = false }, containerColor = P.bg) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Gana más leche", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.ink)
            Text("La leche es lo que salva a la vaca los días que se te va la mano. Guárdala para cuando la necesite.", fontSize = 14.sp, lineHeight = 20.sp, color = P.muted)
            quests.forEach { q -> QuestRow(q) { showQuests = false } }
        }
    }
}


// ---------- Escena ----------

/** El cielo, el sol o la luna, las nubes, la lluvia y la colina: cambian con la salud de la vaca y la hora. */
@Composable
private fun MeadowScene(state: PetState, modifier: Modifier) {
    val reduce = Motion.reduced()
    val t = rememberInfiniteTransition(label = "cielo")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "nubes")
    val rain by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "lluvia")
    val hour = remember { LocalTime.now().hour }
    val night = hour >= 21 || hour < 7
    val gloom = when (state) { PetState.HAPPY -> 0f; PetState.OK -> 0.2f; PetState.LOW -> 0.45f; PetState.WEAK -> 0.7f; PetState.FAINTED -> 0.9f }
    val skyTop = lerp(if (night) Color(0xFF1B1F4A) else Color(0xFF7FB8FF), Color(0xFF4B4F63), gloom)
    val skyBottom = lerp(if (night) Color(0xFF3A3F7A) else Color(0xFFDCEBFF), Color(0xFF8A8FA0), gloom)
    val grassA = lerp(Color(0xFF8ED06A), Color(0xFF6E7F66), gloom)
    val grassB = lerp(Color(0xFF6FBF52), Color(0xFF59695A), gloom)
    val d = if (reduce) 0f else drift
    val r = if (reduce) 0f else rain
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom)))
        if (night) for (i in 0 until 40) {
            val x = (i * 97 % 100) / 100f * size.width; val y = (i * 53 % 60) / 100f * size.height
            drawCircle(Color.White.copy(alpha = 0.3f + (i % 3) * 0.2f), 1.5f + (i % 2), Offset(x, y))
        }
        // Sol o luna (con cielo despejado).
        if (gloom < 0.5f) {
            val c = Offset(size.width * 0.82f, size.height * 0.34f)
            if (night) { drawCircle(Color(0xFFF4F1DE), 40f, c); drawCircle(skyTop, 34f, c + Offset(16f, -10f)) }
            else { drawCircle(Color(0x55FFE9A8), 90f, c); drawCircle(Color(0xFFFFD45C), 52f, c) }
        }
        // Nubes: más y más oscuras cuanto peor está la vaca.
        val clouds = 2 + (gloom * 6).toInt()
        val cloudColor = lerp(Color.White, Color(0xFF9EA3B0), gloom)
        for (i in 0 until clouds) {
            val w = size.width * (0.28f + (i % 3) * 0.06f)
            val x = ((i * 0.37f + d * (0.5f + i % 2 * 0.3f)) % 1.3f - 0.2f) * size.width
            val y = size.height * (0.12f + (i % 4) * 0.07f)
            drawOval(cloudColor.copy(alpha = 0.9f), Offset(x, y), Size(w, w * 0.32f))
            drawOval(cloudColor.copy(alpha = 0.9f), Offset(x + w * 0.2f, y - w * 0.14f), Size(w * 0.55f, w * 0.36f))
        }
        // Lluvia si está débil o desmayada.
        if (state == PetState.WEAK || state == PetState.FAINTED) {
            val n = if (state == PetState.FAINTED) 90 else 50
            for (i in 0 until n) {
                val x = (i * 37 % 100) / 100f * size.width
                val y = ((i * 61 % 100) / 100f + r) % 1f * size.height * 0.75f
                drawLine(Color(0x99D6E4FF), Offset(x, y), Offset(x - 6f, y + 22f), 2.5f, cap = StrokeCap.Round)
            }
        }
        // Colinas.
        val hill = Path().apply {
            moveTo(0f, size.height * 0.62f)
            cubicTo(size.width * 0.3f, size.height * 0.52f, size.width * 0.6f, size.height * 0.6f, size.width, size.height * 0.55f)
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(hill, grassB)
        val hill2 = Path().apply {
            moveTo(0f, size.height * 0.7f)
            cubicTo(size.width * 0.35f, size.height * 0.62f, size.width * 0.7f, size.height * 0.68f, size.width, size.height * 0.64f)
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(hill2, grassA)
        // Flores cuando está feliz.
        if (state == PetState.HAPPY || state == PetState.OK) for (i in 0 until 14) {
            val x = (i * 71 % 100) / 100f * size.width; val y = size.height * (0.7f + (i * 13 % 10) / 100f)
            drawCircle(listOf(Color.White, Color(0xFFFFD45C), Color(0xFFFF9FC8))[i % 3], 5f, Offset(x, y))
        }
    }
}

// ---------- Piezas ----------

@Composable
private fun GlassButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)).pressable(0.9f, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(22.dp), tint = Vaca.Tinta)
    }
}

/** Cinco corazones, 20 de salud cada uno. */
@Composable
private fun Hearts(health: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        (0 until 5).forEach { i ->
            val full = health >= (i + 1) * 20 - 10
            Icon(if (full) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null, Modifier.size(22.dp), tint = if (full) Color(0xFFFF5A7A) else Color(0xFFC9C9D1))
        }
    }
}

@Composable
private fun HealthBar(health: Int) {
    val shown by animateFloatAsState(health / 100f, tween(700), label = "salud")
    val color = when (VacaPet.state(health)) {
        PetState.HAPPY -> Color(0xFF3CC98A); PetState.OK -> Vaca.Prado; PetState.LOW -> Color(0xFFF2B705); else -> Vaca.UbreFuerte
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(12.dp).clip(CircleShape).background(Color(0xFFE6E6EC))) {
            Box(Modifier.fillMaxWidth(shown.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
        }
        Spacer(Modifier.width(8.dp))
        Text("$health/100", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Vaca.Tinta)
    }
}

@Composable
private fun Zzz(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "zzz")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "z")
    Box(modifier) {
        listOf(0f, 0.33f, 0.66f).forEachIndexed { i, ph ->
            val p = (a + ph) % 1f
            Text("z", fontSize = (16 + i * 6).sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 1f - p),
                modifier = Modifier.offset(x = (p * 24).dp, y = (-p * 56).dp))
        }
    }
}

/** La botella de leche: se arrastra con el dedo y vuelve a su sitio al soltarla. */
@Composable
private fun DraggableBottle(enabled: Boolean, onBounds: (Rect) -> Unit, onDrop: (Offset) -> Unit, onTap: () -> Unit) {
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var home by remember { mutableStateOf(Rect.Zero) }
    val lifted = drag.value != Offset.Zero
    Box(
        Modifier.size(64.dp).zIndex(10f)
            .offset { IntOffset(drag.value.x.roundToInt(), drag.value.y.roundToInt()) }
            .onGloballyPositioned { if (drag.value == Offset.Zero) { home = it.boundsInRoot(); onBounds(home) } }
            .graphicsLayer { scaleX = if (lifted) 1.15f else 1f; scaleY = if (lifted) 1.15f else 1f; rotationZ = if (lifted) -12f else 0f }
            .shadow(if (lifted) 12.dp else 4.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp)).background(if (enabled) Vaca.Pasto else P.card)
            .semantics { contentDescription = "Botella de leche" }
            .pointerInput(enabled) {
                detectTapGestures { onTap() }
            }
            .pointerInput(enabled) {
                detectDragGestures(
                    onDrag = { change, amount -> change.consume(); scope.launch { drag.snapTo(drag.value + amount) } },
                    onDragEnd = {
                        val center = home.center + drag.value
                        onDrop(center)
                        scope.launch { drag.animateTo(Offset.Zero, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(Offset.Zero) } },
                )
            },
        contentAlignment = Alignment.Center,
    ) { MilkBottle(Modifier.size(44.dp), full = enabled) }
}

@Composable
private fun MilkBottle(modifier: Modifier, full: Boolean) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val body = Path().apply {
            moveTo(w * 0.25f, h * 0.45f); quadraticTo(w * 0.25f, h * 0.32f, w * 0.38f, h * 0.27f); lineTo(w * 0.38f, h * 0.16f)
            lineTo(w * 0.62f, h * 0.16f); lineTo(w * 0.62f, h * 0.27f); quadraticTo(w * 0.75f, h * 0.32f, w * 0.75f, h * 0.45f)
            lineTo(w * 0.75f, h * 0.9f); quadraticTo(w * 0.75f, h * 0.97f, w * 0.68f, h * 0.97f); lineTo(w * 0.32f, h * 0.97f)
            quadraticTo(w * 0.25f, h * 0.97f, w * 0.25f, h * 0.9f); close()
        }
        drawPath(body, if (full) Color.White else Color(0xFFF0F0F3))
        drawPath(body, Color(0x22000000), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
        drawRoundRect(Vaca.Prado, Offset(w * 0.35f, h * 0.06f), Size(w * 0.3f, h * 0.12f), androidx.compose.ui.geometry.CornerRadius(4f))
        drawRect(Color(0xFFF7B7C3), Offset(w * 0.25f, h * 0.56f), Size(w * 0.5f, h * 0.18f))
    }
}

private data class Particle(val id: Long, val kind: Int, val start: Offset, val delayMs: Int)

/** Un corazón (kind 0) o una gota (kind 1) que sube y se desvanece. */
@Composable
private fun ParticleView(p: Particle, onDone: () -> Unit) {
    val prog = remember { Animatable(0f) }
    val dx = remember { (Random.nextFloat() - 0.5f) * 160f }
    LaunchedEffect(p.id) { kotlinx.coroutines.delay(p.delayMs.toLong()); prog.animateTo(1f, tween(1100)); onDone() }
    val density = LocalDensity.current
    val sizeDp = if (p.kind == 0) 28.dp else 20.dp
    val half = with(density) { sizeDp.toPx() / 2 }
    Icon(
        if (p.kind == 0) Icons.Filled.Favorite else Icons.Filled.WaterDrop, null,
        Modifier.zIndex(20f).offset { IntOffset((p.start.x - half + dx * prog.value).roundToInt(), (p.start.y - half - prog.value * 260f).roundToInt()) }
            .size(sizeDp).graphicsLayer { alpha = if (prog.value == 0f) 0f else 1f - prog.value; scaleX = 0.6f + prog.value * 0.6f; scaleY = scaleX },
        tint = if (p.kind == 0) Color(0xFFFF5A7A) else Color.White,
    )
}

@Composable
private fun TodayLine(t: PetToday) {
    val money = LocalMoney.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (t.over) Vaca.UbreSuave else P.card).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (t.over) "Hoy llevas ${money.format(t.spent)} de ${money.format(t.allowance)}: si no frenas, mañana la vaca perderá ${VacaPet.OVER_DAY} de salud."
            else "Hoy vas bien: llevas ${money.format(t.spent)} de ${money.format(t.allowance)}. Si sigues así, mañana gana ${VacaPet.GOOD_DAY}.",
            fontSize = 13.sp, lineHeight = 18.sp, color = if (t.over) Vaca.UbreFuerte else P.ink,
        )
    }
}

@Composable
private fun QuestRow(q: PetQuest, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(q.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                Text(q.detail, fontSize = 13.sp, color = P.muted)
            }
            Row(Modifier.clip(CircleShape).background(P.bg).padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(Vaca.Heno), contentAlignment = Alignment.Center) { Icon(Icons.Filled.WaterDrop, null, Modifier.size(12.dp), tint = Color.White) }
                Spacer(Modifier.width(4.dp))
                Text("+${q.litres} l", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = P.ink)
            }
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(P.chip)) {
            Box(Modifier.fillMaxWidth(q.progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Vaca.Prado))
        }
        if (q.action != null && q.actionLabel != null) Text(
            q.actionLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Vaca.Prado).pressable(0.97f) { q.action.invoke(); onAction() }.padding(vertical = 10.dp),
        )
    }
}
