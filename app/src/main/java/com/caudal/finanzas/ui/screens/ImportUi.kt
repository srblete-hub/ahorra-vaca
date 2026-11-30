package com.caudal.finanzas.ui.screens

import com.caudal.finanzas.ui.pressable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caudal.finanzas.data.Account
import com.caudal.finanzas.domain.Classifier
import com.caudal.finanzas.domain.Merchants
import com.caudal.finanzas.domain.StatementCompare
import com.caudal.finanzas.domain.StatementRow
import com.caudal.finanzas.ui.FormSheet
import com.caudal.finanzas.ui.LocalMoney
import com.caudal.finanzas.ui.MerchantLogo
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.Vaca

/**
 * Revisar un extracto del banco: cuántas líneas ya estaban apuntadas y cuáles faltan. Las que faltan se
 * pueden desmarcar antes de añadirlas. El saldo no se toca (el banco ya las cobró); si el extracto trae
 * el saldo final, se puede poner en la cuenta.
 */
@Composable
fun ImportStatementSheet(
    c: StatementCompare,
    accounts: List<Account>,
    defaultAccount: Long?,
    onImport: (List<StatementRow>, Long?, Double?) -> Unit,
    onSetBalance: (Account, Double) -> Unit,
    onDismiss: () -> Unit,
    onRemoveRepeated: (List<com.caudal.finanzas.data.Expense>, List<com.caudal.finanzas.data.Income>) -> Unit = { _, _ -> },
    /** Saldo que tenía la cuenta antes de poner el del extracto (null si no cambió). */
    balanceBefore: Double? = null,
) {
    val money = LocalMoney.current
    var chosen by remember { mutableStateOf(c.fresh.toSet()) }
    var accountId by remember { mutableStateOf(defaultAccount) }
    val account = accounts.firstOrNull { it.id == accountId }
    FormSheet(
        "Importar extracto", onDismiss,
        primary = if (chosen.isEmpty()) "Cerrar" else "Añadir ${chosen.size}",
        onPrimary = { if (chosen.isEmpty()) onDismiss() else onImport(c.fresh.filter { it in chosen }, accountId, null) },
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.chip).padding(16.dp)) {
            Text("${c.rows.size} movimientos en el archivo", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Text("${c.matched} ya estaban apuntados · ${c.fresh.size} nuevos", fontSize = 14.sp, color = P.muted)
            val from = c.rows.minOfOrNull { it.date }; val to = c.rows.maxOfOrNull { it.date }
            if (from != null && to != null) Text("Del ${from.dayOfMonth}/${from.monthValue}/${from.year} al ${to.dayOfMonth}/${to.monthValue}/${to.year}", fontSize = 14.sp, color = P.muted)
        }
        // De qué cuenta es el extracto.
        if (accounts.isNotEmpty()) {
            Text("Cuenta del extracto", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.filter { !it.isDebt() }.forEach { a ->
                    val on = a.id == accountId
                    Box(Modifier.clip(CircleShape).background(if (on) P.brand else P.chip).pressable(0.96f) { accountId = a.id }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(a.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (on) P.onBrand else P.ink)
                    }
                }
            }
        }
        // El saldo disponible real de hoy ya se ha puesto en la app al abrir el extracto.
        if (c.availableToday != null) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Vaca.Pasto).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, Modifier.size(24.dp), tint = Vaca.Prado)
                    Spacer(Modifier.width(8.dp))
                    Text("Saldo disponible hoy: ${money.format(c.availableToday)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Tinta)
                }
                Text(
                    when {
                        c.availableDeclared -> "Es el saldo disponible que pone el archivo."
                        c.pending.isEmpty() -> "Es el saldo del extracto: no hay pagos retenidos."
                        else -> "Saldo del extracto ${money.format(c.lastBalance ?: 0.0)} − ${money.format(c.pending.sumOf { it.amount })} retenidos " +
                            "(${c.pending.size} ${if (c.pending.size == 1) "pago" else "pagos"} de la app que aún no salen en el extracto)."
                    },
                    fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.8f),
                )
                c.pending.take(5).forEach { e -> Text("· ${e.note.ifBlank { "Pago" }} −${money.format(e.amount)}", fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (c.pending.size > 5) Text("y ${c.pending.size - 5} más", fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.8f))
                Text((balanceBefore?.let { "Antes tenías ${money.format(it)} en la app" } ?: "Ya coincidía con la app") + (account?.let { " · ${it.name}" } ?: ""), fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.7f))
            }
        } else {
            Text("Este extracto no trae el saldo: revisa después que el de la cuenta coincide con el del banco.", fontSize = 12.sp, color = P.muted)
        }
        // Repetidos de una importación anterior.
        val rep = c.repeatedExpenses.size + c.repeatedIncomes.size
        if (rep > 0) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Vaca.UbreSuave).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$rep ${if (rep == 1) "movimiento repetido" else "movimientos repetidos"} de antes", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Tinta)
                (c.repeatedExpenses.map { "${it.note} · −${money.format(it.amount)}" } + c.repeatedIncomes.map { "${it.note.ifBlank { "Ingreso" }} · +${money.format(it.amount)}" }).take(6).forEach {
                    Text(it, fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (rep > 6) Text("y ${rep - 6} más", fontSize = 12.sp, color = Vaca.Tinta.copy(alpha = 0.8f))
                Box(Modifier.clip(CircleShape).background(Vaca.UbreFuerte).pressable(0.96f) { onRemoveRepeated(c.repeatedExpenses, c.repeatedIncomes) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Quitar repetidos", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Vaca.Leche)
                }
            }
        }
        if (c.fresh.isEmpty()) {
            Text("Todo lo del extracto ya estaba apuntado. No falta nada.", fontSize = 16.sp, color = P.ink)
        } else {
            Text("Nuevos (toca para quitar alguno)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.chip).padding(vertical = 8.dp)) {
                c.fresh.forEach { r ->
                    val on = r in chosen
                    val note = Merchants.clean(r.concept).ifBlank { r.concept }
                    val tag = if (r.amount < 0) Classifier.classify(note) else null
                    Row(
                        Modifier.fillMaxWidth().clickable { chosen = if (on) chosen - r else chosen + r }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MerchantLogo(note, tag ?: com.caudal.finanzas.domain.SpendTag.OTHER, 40.dp)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(note, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (on) P.ink else P.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${r.date.dayOfMonth}/${r.date.monthValue} · ${tag?.label ?: "Ingreso"}", fontSize = 14.sp, color = P.muted)
                        }
                        Text(
                            (if (r.amount < 0) "−" else "+") + money.format(kotlin.math.abs(r.amount)), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            color = if (!on) P.muted else if (r.amount < 0) P.ink else P.gain,
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, if (on) "Se añade" else "No se añade", Modifier.size(24.dp), tint = if (on) Vaca.Prado else P.muted)
                    }
                }
            }
            Text("Los nuevos no restan del saldo uno a uno: el saldo de la cuenta queda como el del banco. Luego puedes cambiar la categoría de cualquiera.", fontSize = 12.sp, color = P.muted)
        }
    }
}

private fun Account.isDebt() = type == com.caudal.finanzas.data.AccountType.DEBT
