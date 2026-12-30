package com.caudal.finanzas.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.data.Settings
import com.caudal.finanzas.domain.Challenges
import com.caudal.finanzas.domain.Milk
import com.caudal.finanzas.domain.MilkWallet
import com.caudal.finanzas.domain.PetState
import com.caudal.finanzas.domain.Shop
import com.caudal.finanzas.domain.ShopItem
import com.caudal.finanzas.domain.ShopKind
import com.caudal.finanzas.domain.VacaPet
import com.caudal.finanzas.domain.Visits
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.RoundIconButton
import com.caudal.finanzas.ui.SerifDisplay
import com.caudal.finanzas.ui.Vaca
import com.caudal.finanzas.ui.pressable
import java.time.LocalDate
import java.time.YearMonth

/** Litros de leche que llevas (retos + logros + metas de racha − lo gastado). */
fun milkWallet(settings: Settings, achievementsUnlocked: Int): MilkWallet {
    val challengeLitres = settings.challengesDone.split(';').mapNotNull { Challenges.byId(it.substringBefore('|'))?.litres }.sum()
    val record = Visits.of(Visits.parse(settings.visitsRaw), LocalDate.now().toEpochDay()).record
    return Milk.wallet(challengeLitres, achievementsUnlocked, record, settings.milkSpent, com.caudal.finanzas.domain.Lessons.litres(settings.lessonsDone))
}

@Composable
private fun ScreenList(onBack: () -> Unit, title: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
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
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, fontFamily = SerifDisplay, letterSpacing = (-0.5).sp, color = P.ink)
            }
        }
        content()
    }
}

// ---------- Racha ----------

/** Racha de días seguidos entrando a la app: cada visita es un rato mirando tus cuentas. */
@Composable
fun StreakScreen(settings: Settings, onBack: () -> Unit) {
    val today = LocalDate.now()
    val s = Visits.of(Visits.parse(settings.visitsRaw), today.toEpochDay())
    val mood = moodFor(VacaPet.state(settings.petHealth))
    ScreenList(onBack, "Tu racha") {
        item {
            Box(
                Modifier.fillMaxWidth().height(256.dp).clip(RoundedCornerShape(32.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1AA0EA), Color(0xFF007ACC), Color(0xFF005C9C)))),
            ) {
                VacaCharacter(Modifier.align(Alignment.BottomEnd).offset(x = 40.dp, y = 28.dp).fillMaxWidth(0.68f), mood)
                Column(Modifier.padding(24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(32.dp), tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("${s.current}", fontSize = 56.sp, lineHeight = 56.sp, fontWeight = FontWeight.ExtraBold, fontFamily = SerifDisplay, color = Color.White)
                    }
                    Text(if (s.current == 1) "día seguido" else "días seguidos", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Text("Récord: ${s.record} ${if (s.record == 1) "día" else "días"}", fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
        item {
            Text(
                "Cuenta los días que entras a mirar tus cuentas. Un minuto al día basta: quien mira, gasta mejor. Si un día no entras, la racha vuelve a empezar y la vaca se pone triste.",
                fontSize = 14.sp, lineHeight = 20.sp, color = P.muted,
            )
        }
        item { VisitCalendar(s.days, YearMonth.from(today), today) }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Metas de racha", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink)
                Text("Cada meta te da leche, una sola vez.", fontSize = 14.sp, color = P.muted)
                Visits.GOALS.forEach { (days, litres) ->
                    val done = s.record >= days
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(if (done) Vaca.Pasto else P.chip),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) Icon(Icons.Filled.Check, "Conseguida", Modifier.size(24.dp), tint = Vaca.Tinta)
                            else Text("$days", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = P.muted)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("$days días seguidos", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                            if (!done && s.nextGoal == days) Text("Te faltan ${days - s.current}", fontSize = 14.sp, color = P.muted)
                        }
                        MilkChip(litres)
                    }
                }
            }
        }
    }
}

/** El mes con los días que has entrado marcados. */
@Composable
private fun VisitCalendar(days: Set<Long>, month: YearMonth, today: LocalDate) {
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val count = days.count { YearMonth.from(LocalDate.ofEpochDay(it)) == month }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.forLanguageTag("es-ES")).replaceFirstChar { it.uppercase() },
                Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink,
            )
            Text("$count ${if (count == 1) "día" else "días"}", fontSize = 14.sp, color = P.muted)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("L", "M", "X", "J", "V", "S", "D").forEach {
                Text(it, Modifier.weight(1f), fontSize = 12.sp, color = P.muted, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(8.dp))
        val cells = offset + month.lengthOfMonth()
        (0 until (cells + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                (0 until 7).forEach { col ->
                    val n = week * 7 + col - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..month.lengthOfMonth()) {
                            val d = month.atDay(n)
                            val visited = d.toEpochDay() in days
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape)
                                    .background(if (visited) Vaca.Prado else Color.Transparent)
                                    .then(if (d == today && !visited) Modifier.border(2.dp, Vaca.Prado, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (visited) Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(16.dp), tint = Color.White)
                                else Text("$n", fontSize = 14.sp, color = if (d.isAfter(today)) P.muted.copy(alpha = 0.5f) else P.muted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilkChip(litres: Int, dark: Boolean = false) {
    Row(
        Modifier.clip(CircleShape).background(if (dark) Vaca.Tinta else P.chip).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(Vaca.Heno), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.WaterDrop, null, Modifier.size(16.dp), tint = Color.White)
        }
        Spacer(Modifier.width(4.dp))
        Text("$litres l", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (dark) Color.White else P.ink)
    }
}

// ---------- Leche: dar de comer a la vaca y canjear ----------

@Composable
fun MilkScreen(settings: Settings, wallet: MilkWallet, onFeed: (Int) -> Unit, onBuy: (ShopItem) -> Unit, onUse: (ShopItem) -> Unit, onBack: () -> Unit, startTab: Int = 0, onPet: () -> Unit = {}) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    ScreenList(onBack, "Leche") {
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Vaca.Pasto).padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Tienes", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Vaca.Tinta.copy(alpha = 0.7f))
                    Text("${wallet.balance} ${if (wallet.balance == 1) "litro" else "litros"}", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold, fontFamily = SerifDisplay, color = Vaca.Tinta)
                    Text(
                        "Retos ${wallet.fromChallenges} l · Logros ${wallet.fromAchievements} l · Racha ${wallet.fromStreaks} l",
                        fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.7f),
                    )
                }
                VacaCharacter(Modifier.size(96.dp), VacaMood.HAPPY, milk = true)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(P.chip).padding(4.dp)) {
                listOf("La vaca", "Canjear").forEachIndexed { i, label ->
                    val on = tab == i
                    Box(
                        Modifier.weight(1f).clip(CircleShape).background(if (on) P.bg else Color.Transparent).pressable(0.97f) { tab = i }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (on) P.ink else P.muted) }
                }
            }
        }
        if (tab == 0) item { PradoEntry(settings.petHealth, onPet) }
        else {
            item { Text("Iconos para tu móvil", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink) }
            item {
                Text("Cambia el icono de la app en la pantalla de inicio. Al cambiarlo, el móvil puede tardar unos segundos en mostrarlo.", fontSize = 14.sp, color = P.muted)
            }
            Shop.ITEMS.filter { it.kind == ShopKind.ICON }.chunked(3).forEach { row ->
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { ShopTile(it, settings, wallet.balance, onBuy, onUse, Modifier.weight(1f)) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            item { Text("Estilos de la app", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = P.ink, modifier = Modifier.padding(top = 8.dp)) }
            Shop.ITEMS.filter { it.kind == ShopKind.STYLE }.forEach { item -> item { StyleRow(item, settings, wallet.balance, onBuy, onUse) } }
        }
    }
}

/** La entrada al prado: la vaca con su salud y el botón para ir a cuidarla. */
@Composable
private fun PradoEntry(health: Int, onPet: () -> Unit) {
    val state = VacaPet.state(health)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(P.card).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        VacaFullBody(Modifier.width(240.dp), moodFor(state), poseFor(state))
        Text(state.label, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = P.ink)
        Text("Salud $health/100", fontSize = 14.sp, color = P.muted)
        Spacer(Modifier.height(16.dp))
        Text(
            "Entrar al prado", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Vaca.Prado).pressable(0.97f, onClick = onPet).padding(vertical = 14.dp),
        )
    }
}

/** La vaca con su salud y los botones para darle leche (versión sencilla, sin el prado). */
@Composable
private fun PetCard(health: Int, balance: Int, onFeed: (Int) -> Unit) {
    val state = VacaPet.state(health)
    val shown by animateFloatAsState(health / 100f, tween(600), label = "salud")
    val barColor = when (state) {
        PetState.HAPPY -> Color(0xFF3FBF4F)
        PetState.OK -> Vaca.Prado
        PetState.LOW -> Color(0xFFF2B705)
        else -> Vaca.UbreFuerte
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(P.card).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        VacaCharacter(Modifier.size(200.dp), moodFor(state))
        Spacer(Modifier.height(8.dp))
        Text(state.label, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, fontFamily = SerifDisplay, color = P.ink)
        Text(
            when (state) {
                PetState.HAPPY -> "Está en plena forma. Sigue entrando cada día y gastando con cabeza."
                PetState.OK -> "Está bien, pero agradecería unos días buenos o un poco de leche."
                PetState.LOW -> "Está pachucha: últimamente faltas o se te va la mano. Dale leche para que se recupere."
                PetState.WEAK -> "Está muy débil. Necesita leche ya."
                PetState.FAINTED -> "Se ha desmayado. Dale leche para despertarla."
            },
            fontSize = 14.sp, lineHeight = 20.sp, color = P.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(16.dp).clip(CircleShape).background(P.chip)) {
                Box(Modifier.fillMaxWidth(shown.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(barColor))
            }
            Spacer(Modifier.width(12.dp))
            Text("$health/100", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = P.ink)
        }
        Spacer(Modifier.height(24.dp))
        val full = VacaPet.litresToFull(health)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5).forEach { l -> FeedButton("Dar $l l", "+${l * VacaPet.PER_LITRE}", l <= balance && full > 0, Modifier.weight(1f)) { onFeed(l) } }
            FeedButton("Llenar", if (full > 0) "$full l" else "Llena", full in 1..balance, Modifier.weight(1f), primary = true) { onFeed(full) }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Cada día que no entras le quita ${VacaPet.MISSED_DAY} puntos; cada día que te pasas de lo que te toca, ${VacaPet.OVER_DAY}. Los días buenos le suman ${VacaPet.GOOD_DAY}. Cada litro de leche recupera ${VacaPet.PER_LITRE}.",
            fontSize = 12.sp, lineHeight = 16.sp, color = P.muted, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FeedButton(label: String, sub: String, enabled: Boolean, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val bg = when { !enabled -> P.chip; primary -> Vaca.Prado; else -> Vaca.Pasto }
    val fg = when { !enabled -> P.muted; primary -> Color.White; else -> Vaca.PradoOscuro }
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(bg).pressable(0.96f, enabled = enabled, onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = fg)
        Text(sub, fontSize = 12.sp, color = fg.copy(alpha = 0.7f))
    }
}

@Composable
private fun ShopTile(item: ShopItem, settings: Settings, balance: Int, onBuy: (ShopItem) -> Unit, onUse: (ShopItem) -> Unit, modifier: Modifier) {
    val owned = Shop.owns(settings.owned, item)
    val inUse = settings.appIcon == item.id
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(P.card)
            .then(if (inUse) Modifier.border(2.dp, Vaca.Tinta, RoundedCornerShape(24.dp)) else Modifier)
            .pressable(0.97f, enabled = !inUse && (owned || item.price <= balance)) { if (owned) onUse(item) else onBuy(item) }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Color(item.color)), contentAlignment = Alignment.Center) {
            VacaCharacter(Modifier.size(48.dp), VacaMood.HAPPY)
        }
        Spacer(Modifier.height(8.dp))
        Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = P.ink, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        ShopStatus(item, owned, inUse, balance)
    }
}

@Composable
private fun StyleRow(item: ShopItem, settings: Settings, balance: Int, onBuy: (ShopItem) -> Unit, onUse: (ShopItem) -> Unit) {
    val owned = Shop.owns(settings.owned, item)
    val inUse = settings.style == item.id
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.card)
            .then(if (inUse) Modifier.border(2.dp, Vaca.Tinta, RoundedCornerShape(24.dp)) else Modifier)
            .pressable(0.98f, enabled = !inUse && (owned || item.price <= balance)) { if (owned) onUse(item) else onBuy(item) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color(item.color)).border(1.dp, P.line, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(Color(item.color2)))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Text(item.description, fontSize = 14.sp, color = P.muted, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        ShopStatus(item, owned, inUse, balance)
    }
}

@Composable
private fun ShopStatus(item: ShopItem, owned: Boolean, inUse: Boolean, balance: Int) {
    when {
        inUse -> Text("En uso", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = P.ink)
        owned -> Text("Usar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Vaca.Prado)
        item.price > balance -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, null, Modifier.size(12.dp), tint = P.muted)
            Spacer(Modifier.width(4.dp))
            Text("${item.price} l", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = P.muted)
        }
        else -> MilkChip(item.price, dark = true)
    }
}
