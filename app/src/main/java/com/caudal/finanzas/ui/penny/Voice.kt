package com.caudal.finanzas.ui.penny

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Hablarle a la vaca: el dictado del propio móvil (gratis) pasa la voz a texto y lo va escribiendo en el mensaje.
 * La app no graba ni guarda el audio.
 */
class VoiceInput(private val context: Context, private val onText: (String) -> Unit) {
    var listening by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    /** Volumen de la voz, de 0 a 1, para que el botón se mueva al hablar. */
    var level by mutableFloatStateOf(0f); private set

    private var recognizer: SpeechRecognizer? = null
    private var before = ""

    /** Empieza a escuchar; lo dictado se añade detrás de lo que ya había escrito. */
    fun start(written: String) {
        cancel()
        error = null; before = written
        listening = true
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName),
            )
        }
    }

    /** Ya has terminado de hablar: se queda con lo dicho hasta ahora. */
    fun finish() { recognizer?.stopListening(); listening = false; level = 0f }

    /** Deja de escuchar sin esperar más texto. */
    fun cancel() { recognizer?.destroy(); recognizer = null; listening = false; level = 0f }

    fun fail(message: String) { cancel(); error = message }

    private fun heard(results: Bundle?) {
        val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        if (said.isNotBlank()) onText(join(before, said))
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResults(partialResults: Bundle?) = heard(partialResults)
        override fun onResults(results: Bundle?) { heard(results); cancel() }
        override fun onError(error: Int) = fail(message(error))
        override fun onRmsChanged(rmsdB: Float) { if (listening) level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
        override fun onEndOfSpeech() { listening = false; level = 0f }
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    companion object {
        fun join(written: String, said: String) = listOf(written.trim(), said.trim()).filter { it.isNotEmpty() }.joinToString(" ").take(1000)

        fun message(code: Int) = when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No te he oído. Toca el micrófono y prueba otra vez."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "El dictado del móvil necesita internet. Mira la conexión o escríbemelo."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> NO_PERMISSION
            12, 13 -> "Al dictado del móvil le falta el español. Descárgalo en los ajustes de voz del móvil."
            else -> "El micrófono no ha funcionado. Prueba otra vez."
        }
        const val NO_PERMISSION = "Para hablarme, dale permiso de micrófono a la app en los ajustes del móvil."
        const val NO_DICTATION = "Este móvil no tiene dictado por voz. Instala o activa la app de Google."
    }
}
