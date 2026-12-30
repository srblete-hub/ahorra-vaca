package com.caudal.finanzas.pepe

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo que se ve en el chat, en orden. */
sealed interface PepeItem {
    data class Said(val fromPepe: Boolean, val text: String, val error: Boolean = false) : PepeItem
    data class Graph(val chart: PepeChart) : PepeItem
    class Change(val proposal: PepeProposal) : PepeItem {
        enum class State { ASKING, SAVING, DONE, REJECTED, UNDONE }
        var state by mutableStateOf(State.ASKING)
        internal val answer = CompletableDeferred<Boolean>()
        internal var undo: (suspend () -> Unit)? = null
    }
}

/**
 * La conversación con Pepe, viva mientras la app esté abierta. Con tu clave contesta la API y puede proponer cambios;
 * sin clave contestan las reglas de siempre, dentro del móvil.
 */
class PepeSession(
    private val scope: CoroutineScope,
    private val key: PepeKey,
    transport: PepeTransport,
    tools: PepeTools,
    private val numbers: () -> String,
) {
    val items = mutableStateListOf<PepeItem>()
    var typing by mutableStateOf(false)
        private set
    /** Qué está haciendo ("Mirando tus gastos…"). */
    var doing by mutableStateOf("")
        private set
    private var job: Job? = null
    private var model = key.config.value.model
    private val agent = PepeAgent(transport, tools) { key.addSpent(PepeAgent.cost(it, model)) }

    private val screen = object : PepeScreen {
        override fun working(tool: String) { doing = when (tool) { "buscar_movimientos" -> "Mirando tus movimientos…"; "gasto_por_meses" -> "Comparando meses…"; else -> "Preparando el cambio…" } }
        override fun chart(c: PepeChart) { items += PepeItem.Graph(c) }
        override suspend fun decide(p: PepeProposal): Boolean {
            val card = PepeItem.Change(p); items += card
            typing = false
            val yes = try { card.answer.await() } catch (e: CancellationException) { card.state = PepeItem.Change.State.REJECTED; throw e }
            typing = true; doing = ""
            if (!yes) { card.state = PepeItem.Change.State.REJECTED; return false }
            val outer = currentCoroutineContext().job
            card.state = PepeItem.Change.State.SAVING
            // Una vez aceptado, se guarda entero aunque pares la respuesta.
            withContext(NonCancellable) {
                try { card.undo = p.run() } catch (e: Exception) { card.state = PepeItem.Change.State.REJECTED; throw PepeError("No he podido guardar ese cambio. No se ha tocado nada.") }
                card.state = PepeItem.Change.State.DONE
                if (outer.isCancelled) agent.note("Ya hecho en una pregunta que se cortó: ${p.title}. No lo repitas.")
            }
            return true
        }
    }

    /** Pregunta algo. [rules] es la respuesta sin conexión, por si no hay clave. */
    fun ask(question: String, rules: (String) -> String) {
        if (question.isBlank() || job?.isActive == true) return
        items += PepeItem.Said(false, question.trim())
        val config = key.config.value
        job = scope.launch {
            typing = true; doing = ""
            try {
                if (!config.hasKey) { val text = rules(question); delay((700L + text.length * 8L).coerceAtMost(1800L)); items += PepeItem.Said(true, text); return@launch }
                // Lo pensado por un modelo no lo puede leer otro: al cambiar se empieza de cero.
                if (config.model != model) { model = config.model; agent.reset() }
                items += PepeItem.Said(true, agent.ask(question, numbers(), model, screen))
            } catch (e: PepeError) {
                items += PepeItem.Said(true, e.message.orEmpty(), error = true)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                items += PepeItem.Said(true, "Algo ha fallado y no he podido contestar. Prueba otra vez.", error = true)
            } finally { typing = false; doing = "" }
        }
    }

    fun answer(c: PepeItem.Change, yes: Boolean) { c.answer.complete(yes) }
    fun stop() { job?.cancel() }
    /** Algo que Pepe cuenta por su cuenta (saludo o consejo de las reglas). */
    fun say(text: String) { items += PepeItem.Said(true, text) }

    fun undo(c: PepeItem.Change) {
        val back = c.undo ?: return
        c.undo = null
        scope.launch {
            try { back(); c.state = PepeItem.Change.State.UNDONE; agent.note("El usuario ha deshecho este cambio: ${c.proposal.title}.") }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { c.undo = back; items += PepeItem.Said(true, "No he podido deshacerlo.", error = true) }
        }
    }

    fun clear() { stop(); items.clear(); agent.reset() }
}
