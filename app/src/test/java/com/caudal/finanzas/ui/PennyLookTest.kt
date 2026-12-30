package com.caudal.finanzas.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.caudal.finanzas.ui.penny.Cow3D
import com.caudal.finanzas.ui.penny.CowKind
import com.caudal.finanzas.ui.penny.matches
import com.caudal.finanzas.ui.penny.niceStep
import com.caudal.finanzas.ui.screens.VacaMood
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** La vaca 3D en todas sus caras, posturas y giros, para verla de un vistazo en screenshots/00_vaca3d.png. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h880dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class PennyLookTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun cowSheet() {
        compose.setContent {
            CaudalTheme {
                Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF53CBFB), Color(0xFFDCEFFB)))).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VacaMood.entries.chunked(2).forEach { r -> Row { r.forEach { Cow3D(CowKind.MASCOT, it, Modifier.width(190.dp)) } } }
                    Row { listOf(0.08f, 0.2f, 0.5f).forEach { a -> Cow3D(CowKind.MASCOT, VacaMood.NEUTRAL, Modifier.width(100.dp), spin = { a }) }; Cow3D(CowKind.MILK, VacaMood.HAPPY, Modifier.width(80.dp)) }
                    Row { Cow3D(CowKind.STANDING, VacaMood.HAPPY, Modifier.width(128.dp)); Cow3D(CowKind.STANDING, VacaMood.TIRED, Modifier.width(128.dp)); Cow3D(CowKind.LYING, VacaMood.FAINTED, Modifier.width(128.dp)) }
                }
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage((System.getProperty("screenshots.dir") ?: "build/screenshots") + "/00_vaca3d.png")
    }

    @Test fun dotStepsAreRound() {
        assertEquals(1.0, niceStep(0.0), 0.0); assertEquals(5.0, niceStep(2.1), 0.0); assertEquals(50.0, niceStep(21.0), 0.0); assertEquals(1000.0, niceStep(600.0), 0.0)
    }

    @Test fun searchMatchesNameCategoryAndAmount() {
        assertTrue(matches(listOf("mercad"), "Mercadona", "Supermercado", 23.45))
        assertTrue(matches(listOf("23,4"), "Mercadona", "Supermercado", 23.45))
        assertTrue(matches(listOf("23.45", "super"), "Mercadona", "Supermercado", 23.45))
        assertFalse(matches(listOf("lidl"), "Mercadona", "Supermercado", 23.45))
    }
}
