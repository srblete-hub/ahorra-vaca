package com.caudal.finanzas.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.caudal.finanzas.FinanceViewModel
import com.caudal.finanzas.pepe.PepeKey
import com.caudal.finanzas.pepe.PepeModel
import com.caudal.finanzas.ui.MCard
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.fieldColors
import com.caudal.finanzas.ui.penny.ES
import com.caudal.finanzas.ui.penny.InkPill
import com.caudal.finanzas.ui.pressable
import kotlinx.coroutines.launch

/** Ajustes → Pepe: tu clave de la API, qué modelo usa y cuánto llevas gastado. */
@Composable
fun PepeSettings(vm: FinanceViewModel) {
    val config by vm.pepeKey.config.collectAsStateWithLifecycle()
    val p = P; val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    MCard {
        Text(if (config.hasKey) "La IA de la vaca está conectada" else "Conecta la IA de la vaca", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = p.ink)
        Text(
            "Con tu clave de la API de Claude, la vaca entiende lo que le escribas, busca en tus movimientos y apunta, cambia o borra gastos cuando tú lo aceptas. Sin clave contesta con reglas, dentro del móvil.",
            fontSize = 14.sp, lineHeight = 20.sp, color = p.muted, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(16.dp))
        if (config.hasKey) {
            Text("Modelo", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.ink)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PepeModel.entries.forEach { m ->
                    val on = m == config.model
                    Text(m.label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = if (on) p.onBrand else p.ink, modifier = Modifier.clip(CircleShape).background(if (on) p.brand else p.chip).pressable(0.96f) { vm.pepeKey.setModel(m) }.padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
            Text(config.model.about, fontSize = 14.sp, lineHeight = 20.sp, color = p.muted, modifier = Modifier.padding(top = 8.dp))
            Text("Este mes llevas unos ${"%.2f".format(ES, config.spentThisMonth)} $ en preguntas (aproximado; lo exacto está en platform.claude.com).", fontSize = 14.sp, lineHeight = 20.sp, color = p.muted, modifier = Modifier.padding(vertical = 12.dp))
            Text("Quitar la clave", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.loss, modifier = Modifier.clip(RoundedCornerShape(12.dp)).pressable(0.96f) { vm.pepeKey.delete(); vm.pepe.clear(); message = null }.padding(vertical = 8.dp))
        } else {
            TextField(
                draft, { draft = it.trim(); message = null }, Modifier.fillMaxWidth(), label = { Text("Tu clave (sk-ant-…)") }, singleLine = true, shape = RoundedCornerShape(20.dp), colors = fieldColors(),
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            )
            Spacer(Modifier.height(12.dp))
            InkPill(if (busy) "Comprobando…" else "Comprobar y guardar", Modifier.fillMaxWidth(), enabled = draft.isNotEmpty() && !busy) {
                if (!PepeKey.looksValid(draft)) { message = "Eso no parece una clave. Empieza por sk-ant- y se copia entera desde platform.claude.com (las de administrador no valen)."; return@InkPill }
                busy = true
                scope.launch {
                    message = vm.pepeApi.check(draft, config.model) ?: if (vm.pepeKey.save(draft)) null else "Tu móvil no ha dejado guardar la clave de forma segura."
                    if (message == null) draft = ""
                    busy = false
                }
            }
        }
        message?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = p.loss, modifier = Modifier.padding(top = 12.dp)) }
        Text(
            "La clave se guarda cifrada en este móvil. Al preguntar se envían a Anthropic tu pregunta, un resumen de tus cuentas y los movimientos que haga falta mirar; los guarda hasta 30 días. Cada pregunta se paga aparte en tu cuenta de la API.",
            fontSize = 13.sp, lineHeight = 18.sp, color = p.muted, modifier = Modifier.padding(top = 12.dp),
        )
    }
}
