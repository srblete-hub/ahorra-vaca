package com.caudal.finanzas.ui

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * El movimiento de la app, en un solo tono ("nítido") y en un solo sitio: al pulsar responde al instante,
 * lo que entra tarda un poco más que lo que sale, y los muelles no rebotan (es una app de dinero, no un juego).
 */
object Motion {
    /** Respuesta al dedo: rápida, sin esperar a soltar. */
    const val PRESS_MS = 120
    /** Lo que aparece (pantallas, tarjetas). */
    const val ENTER_MS = 220
    /** Lo que se va: siempre más rápido que lo que entra. */
    const val EXIT_MS = 160

    /** Muelle sin rebote para lo que se mueve en pantalla (indicadores, cambios de tamaño). */
    fun <T> settle() = spring<T>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
    fun <T> press() = tween<T>(PRESS_MS)

    /** "Quitar animaciones" en los ajustes de Android: entonces todo cambia sin moverse. */
    @Composable
    fun reduced(): Boolean {
        val cr = LocalContext.current.contentResolver
        return remember { runCatching { Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    }
}

/**
 * Pulsable con respuesta física: se hunde un poco en cuanto el dedo toca y vuelve al soltar.
 * [depth] = cuánto se encoge (0,98 tarjetas grandes; 0,92 botones pequeños). Mantiene el sombreado de Material.
 */
fun Modifier.pressable(depth: Float = 0.98f, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = Motion.reduced()
    val scale by animateFloatAsState(if (pressed && !reduce) depth else 1f, Motion.press(), label = "pulsar")
    this.graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), enabled = enabled, onClick = onClick)
}

/** Solo el encogimiento al pulsar, ligado a [source]; el clic va aparte (para que el sombreado respete las esquinas). */
fun Modifier.pressScale(source: MutableInteractionSource, depth: Float = 0.98f): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val reduce = Motion.reduced()
    val scale by animateFloatAsState(if (pressed && !reduce) depth else 1f, Motion.press(), label = "pulsar")
    this.graphicsLayer { scaleX = scale; scaleY = scale }
}
