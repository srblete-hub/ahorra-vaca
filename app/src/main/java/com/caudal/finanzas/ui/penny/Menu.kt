package com.caudal.finanzas.ui.penny

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.domain.spendTag
import com.caudal.finanzas.ui.EmptyState
import com.caudal.finanzas.ui.FormSheet
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MerchantLogo
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.pressable
import com.caudal.finanzas.ui.screens.dayLabel

class MenuEntry(val label: String, val icon: ImageVector, val onClick: () -> Unit)
class MenuGroup(val title: String, val entries: List<MenuEntry>)

/** Todo lo que no está en la barra, agrupado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuHub(groups: List<MenuGroup>, onDismiss: () -> Unit) {
    val p = P
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.bg, shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Menú", Modifier.weight(1f), fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp, color = p.ink)
                Box(Modifier.size(48.dp).clip(CircleShape).background(p.chip).pressable(0.92f, onClick = onDismiss), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, "Cerrar", Modifier.size(20.dp), tint = p.ink) }
            }
            groups.forEachIndexed { g, group ->
                Text(group.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.muted, modifier = Modifier.padding(top = 20.dp, bottom = 12.dp))
                group.entries.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        row.forEach { e ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).pressable(0.94f, onClick = e.onClick).semantics(mergeDescendants = true) { contentDescription = e.label }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(56.dp).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(Sky.Tiles[(2 - g % 3)])), contentAlignment = Alignment.Center) { Icon(e.icon, null, Modifier.size(24.dp), tint = Color.White) }
                                Text(e.label, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = p.ink, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** Dividir: primero, qué gasto. */
@Composable
fun SplitPickSheet(recent: List<Expense>, onPick: (Expense) -> Unit, onDismiss: () -> Unit) {
    val money = LocalMoney.current; val p = P
    FormSheet("¿Qué gasto divides?", onDismiss, primary = null) {
        if (recent.isEmpty()) EmptyState(Icons.AutoMirrored.Filled.CallSplit, "Sin gastos todavía", "Cuando apuntes un gasto, aquí podrás dividirlo con tus amigos.")
        recent.forEach { e ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).pressable(0.98f) { onPick(e) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                MerchantLogo(e.note, e.spendTag(), 44.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(e.note.ifBlank { "Pago" }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(dayLabel(e.epochDay), fontSize = 14.5.sp, color = p.muted)
                }
                Text(money.format(e.amount), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
            }
        }
    }
}
