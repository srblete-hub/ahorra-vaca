package com.caudal.finanzas.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.caudal.finanzas.ui.penny.Cow3D
import com.caudal.finanzas.ui.penny.CowKind

/** Cómo está de cuerpo entero: de pie, con la cabeza gacha (pachucha) o tumbada (desmayada). */
enum class VacaPose { STANDING, HEAD_DOWN, LYING }

/** La vaca de cuerpo entero en 3D: respira, mueve la cola y baja la cabeza cuando está pachucha. */
@Composable
fun VacaFullBody(modifier: Modifier = Modifier, mood: VacaMood = VacaMood.HAPPY, pose: VacaPose = VacaPose.STANDING) =
    Cow3D(if (pose == VacaPose.LYING) CowKind.LYING else CowKind.STANDING, mood, modifier, lively = true)


/** La postura según cómo está la vaca. */
fun poseFor(state: com.caudal.finanzas.domain.PetState): VacaPose = when (state) {
    com.caudal.finanzas.domain.PetState.FAINTED -> VacaPose.LYING
    com.caudal.finanzas.domain.PetState.WEAK, com.caudal.finanzas.domain.PetState.LOW -> VacaPose.HEAD_DOWN
    else -> VacaPose.STANDING
}
