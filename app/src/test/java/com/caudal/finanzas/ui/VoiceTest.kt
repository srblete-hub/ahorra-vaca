package com.caudal.finanzas.ui

import android.os.Bundle
import android.os.Looper
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import com.caudal.finanzas.ui.penny.VoiceInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSpeechRecognizer

/** El micrófono del chat: lo que se dicta va saliendo en el mensaje. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VoiceTest {
    private var text = "Hola"
    private val voice = VoiceInput(ApplicationProvider.getApplicationContext()) { text = it }
    private fun said(s: String) = Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(s)) }
    private fun phone() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun speechIsWrittenAfterWhatWasThere() {
        voice.start(text); idle()
        assertTrue(voice.listening)
        phone().triggerOnPartialResults(said("cuánto llevo")); idle()
        assertEquals("Hola cuánto llevo", text)
        // Lo definitivo sustituye a lo provisional, no se repite.
        phone().triggerOnResults(said("cuánto llevo en gasolina")); idle()
        assertEquals("Hola cuánto llevo en gasolina", text)
        assertFalse(voice.listening); assertNull(voice.error)
    }

    @Test fun silenceKeepsTheTextAndSaysWhy() {
        voice.start(text); idle()
        phone().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH); idle()
        assertEquals("Hola", text); assertFalse(voice.listening)
        assertTrue(voice.error!!.startsWith("No te he oído"))
        voice.start(text); idle()
        assertNull("Al volver a hablar se quita el aviso", voice.error)
    }
}
