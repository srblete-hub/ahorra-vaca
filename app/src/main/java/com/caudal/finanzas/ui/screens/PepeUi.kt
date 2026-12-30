package com.caudal.finanzas.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.caudal.finanzas.R
import com.caudal.finanzas.domain.Pepe
import com.caudal.finanzas.domain.PepeBot
import com.caudal.finanzas.ui.BrandButton
import com.caudal.finanzas.ui.MCard
import com.caudal.finanzas.ui.P
import com.caudal.finanzas.ui.TextInput

/** Tarjeta de Inicio: Pepe, el pastor, y sus preguntas rápidas. Contesta en su pestaña. */
@Composable
fun PepeCard(tip: String? = null, onAsk: (String) -> Unit) {
    var own by remember { mutableStateOf("") }
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_pepe), "Pepe, el pastor", Modifier.size(64.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Pregúntale a Pepe", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = P.ink)
                Column(
                    Modifier.padding(top = 4.dp).clip(RoundedCornerShape(16.dp)).background(if (tip != null) com.caudal.finanzas.ui.Vaca.Pasto else P.chip)
                        .clickable(enabled = tip != null) { onAsk("") }.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    if (tip != null) Text("Pepe tiene algo que contarte", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = com.caudal.finanzas.ui.Vaca.PradoOscuro)
                    Text(
                        tip ?: "¿Te echo una mano con tus cuentas? Como con el rebaño: ni una oveja suelta.", fontSize = 14.sp,
                        color = P.ink, maxLines = 3,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pepe.QUESTIONS.forEach { q ->
                Text(
                    q, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = P.ink,
                    modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(P.chip).clickable { onAsk(q) }.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        TextInput(own, { own = it }, "O pregúntale lo que quieras")
        Spacer(Modifier.height(8.dp))
        BrandButton("Preguntar a Pepe", { onAsk(own); own = "" }, Modifier.fillMaxWidth(), enabled = own.isNotBlank())
        Text("Pepe te contesta con tus números.", fontSize = 12.sp, color = P.muted, modifier = Modifier.padding(top = 8.dp))
    }
}
