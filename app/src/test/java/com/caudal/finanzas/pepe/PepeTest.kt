package com.caudal.finanzas.pepe

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.caudal.finanzas.data.Account
import com.caudal.finanzas.data.AccountType
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.data.FinanceDatabase
import com.caudal.finanzas.domain.SpendTag
import com.caudal.finanzas.domain.TagLimit
import com.caudal.finanzas.domain.spendTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Pepe con una API de mentira: qué manda, qué cambia y que nada se toque sin permiso. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PepeTest {
    private val dao = FinanceDatabase.get(ApplicationProvider.getApplicationContext()).dao()
    private val today = LocalDate.of(2026, 12, 30)
    private var limit: TagLimit? = null
    private val tools = FinanceTools(dao, { emptySet() }, { null }, { limit }, { _, l -> limit = l }, { "%.2f €".format(java.util.Locale.ROOT, it) }, { today })
    private fun json(s: String) = JSONObject(s)
    private suspend fun bank() = dao.accounts().first().first { it.name == "Santander" }.balance
    private suspend fun all() = dao.allExpenses().first()

    @Before fun seed() = runBlocking {
        all().forEach { dao.removeExpense(it) }; dao.accounts().first().forEach { dao.deleteAccount(it) }
        dao.upsertAccount(Account(name = "Santander", type = AccountType.BANK, balance = 1000.0))
        dao.upsertExpense(Expense(categoryId = 1, amount = 40.0, note = "Mercadona", epochDay = today.minusDays(3).toEpochDay()))
        dao.upsertExpense(Expense(categoryId = 1, amount = 60.0, note = "Mercadona", epochDay = today.minusMonths(1).toEpochDay()))
        Unit
    }

    @Test fun addExpenseOnlyAfterYesAndUndo() = runBlocking {
        val p = tools.run("apuntar_gasto", json("""{"importe":12.5,"concepto":"Mercadona"}""")).proposal!!
        assertEquals(1000.0, bank(), 0.001); assertEquals(2, all().size)
        val undo = p.run()
        assertEquals(987.5, bank(), 0.001)
        assertEquals(SpendTag.SUPER, all().first { it.amount == 12.5 }.spendTag())
        undo()
        assertEquals(1000.0, bank(), 0.001); assertEquals(2, all().size)
    }

    @Test fun changeAndDeleteGiveTheMoneyBack() = runBlocking {
        tools.run("apuntar_gasto", json("""{"importe":20,"concepto":"Cine"}""")).proposal!!.run()
        val id = all().first { it.note == "Cine" }.id
        val undo = tools.run("cambiar_gasto", json("""{"id":$id,"importe":25}""")).proposal!!.run()
        assertEquals(975.0, bank(), 0.001)
        undo(); assertEquals(980.0, bank(), 0.001)
        val back = tools.run("borrar_gastos", json("""{"ids":[$id]}""")).proposal!!.run()
        assertEquals(1000.0, bank(), 0.001); assertNull(dao.expense(id))
        back(); assertEquals(980.0, bank(), 0.001); assertNotNull(dao.expense(id))
    }

    @Test fun incomeLimitSearchAndMonths() = runBlocking {
        val undo = tools.run("apuntar_ingreso", json("""{"importe":50,"concepto":"Bizum de Juanpa"}""")).proposal!!.run()
        assertEquals(1050.0, bank(), 0.001); undo(); assertEquals(1000.0, bank(), 0.001)
        val un = tools.run("poner_limite", json("""{"categoria":"Supermercado","importe_al_mes":200}""")).proposal!!.run()
        assertEquals(200.0, limit!!.monthly, 0.0); un(); assertNull(limit)
        val r = json(tools.run("buscar_movimientos", json("""{"tipo":"gastos","desde":"2026-12-01","hasta":"2026-12-30","texto":"mercadona"}""")).text)
        assertEquals("40.00 €", r.getString("total")); assertEquals(1, r.getInt("cuantos"))
        val c = tools.run("gasto_por_meses", json("""{"meses":3}""")).chart!!
        assertEquals(listOf(0.0, 60.0, 40.0), c.bars.map { it.second })
    }

    /** "¿Qué me he gastado este mes en gasolina?": cuenta las gasolineras, no el metro ni el tren. */
    @Test fun gasolineByBrandNotByCategory() = runBlocking {
        dao.upsertExpense(Expense(categoryId = 1, amount = 52.0, note = "REPSOL E.S. 3421", epochDay = today.minusDays(5).toEpochDay(), tag = "OTHER"))
        dao.upsertExpense(Expense(categoryId = 1, amount = 30.5, note = "Cepsa", epochDay = today.minusDays(9).toEpochDay()))
        dao.upsertExpense(Expense(categoryId = 1, amount = 18.0, note = "Renfe", epochDay = today.minusDays(2).toEpochDay()))
        for (i in listOf("""{"tipo":"gastos","desde":"2026-12-01","hasta":"2026-12-30","texto":"gasolina"}""", """{"tipo":"gastos","desde":"2026-12-01","hasta":"2026-12-30","texto":"gasolinera","categoria":"Transporte"}"""))
            assertEquals("82.50 €", json(tools.run("buscar_movimientos", json(i)).text).getString("total"))
        assertEquals("52.00 €", json(tools.run("buscar_movimientos", json("""{"tipo":"gastos","desde":"2026-12-01","hasta":"2026-12-30","texto":"repsol"}""")).text).getString("total"))
        val d = com.caudal.finanzas.domain.FinanceData(today, dao.accounts().first(), emptyList(), emptyList(), dao.categories().first(), all(), emptyList(), emptyList(), emptyList(), emptyList())
        val a = com.caudal.finanzas.domain.PepeBot.answer("¿Qué me he gastado este mes en gasolina?", com.caudal.finanzas.domain.PepeBot.Ctx(d, null, null, "Pablo", { "%.2f €".format(java.util.Locale.ROOT, it) }, kotlin.random.Random(7)))
        assertTrue(a, a.contains("82.50 €") && a.contains("2 pagos"))
    }

    @Test fun badInputIsRejected() = runBlocking {
        for ((n, i) in listOf("apuntar_gasto" to """{"importe":-3,"concepto":"x"}""", "apuntar_gasto" to """{"importe":3,"concepto":"x","fecha":"2027-02-01"}""", "borrar_gastos" to """{"ids":[]}""", "borrar_gastos" to """{"ids":[99999]}""", "cambiar_categoria" to """{"ids":[1],"categoria":"Nada"}"""))
            try { tools.run(n, json(i)); fail("$n $i") } catch (e: IllegalArgumentException) { }
    }

    // ---------- La conversación ----------
    private fun text(t: String) = json("""{"stop_reason":"end_turn","usage":{"input_tokens":1000,"output_tokens":100},"content":[{"type":"text","text":"$t"}]}""")
    private fun use(name: String, input: String) = json("""{"stop_reason":"tool_use","content":[{"type":"thinking","thinking":"","signature":"abc"},{"type":"tool_use","id":"t1","name":"$name","input":$input}]}""")
    private class Screen(val yes: Boolean) : PepeScreen {
        var asked = 0
        override fun working(tool: String) {}
        override fun chart(c: PepeChart) {}
        override suspend fun decide(p: PepeProposal): Boolean { asked++; if (yes) p.run(); return yes }
    }
    private class Fake(vararg answers: Any) : PepeTransport {
        val left = answers.toMutableList(); val sent = mutableListOf<JSONObject>()
        override suspend fun send(body: JSONObject): JSONObject { sent += JSONObject(body.toString()); return when (val a = left.removeAt(0)) { is Exception -> throw a; else -> a as JSONObject } }
    }
    private fun messages(b: JSONObject) = b.getJSONArray("messages")

    @Test fun historyOnlyGrowsAndThinkingComesBackUntouched() = runBlocking {
        val api = Fake(use("apuntar_gasto", """{"importe":5,"concepto":"Café"}"""), text("Apuntado"), text("De nada"))
        val agent = PepeAgent(api, tools); val screen = Screen(true)
        assertEquals("Apuntado", agent.ask("apunta un café de 5", "N1", PepeModel.OPUS, screen))
        agent.ask("gracias", "N2", PepeModel.OPUS, screen)
        assertEquals(1, screen.asked); assertEquals(995.0, bank(), 0.001)
        for ((a, b) in api.sent.zipWithNext()) for (i in 0 until messages(a).length()) assertEquals(messages(a).get(i).toString(), messages(b).get(i).toString())
        val back = messages(api.sent[1]).getJSONObject(1).getJSONArray("content").getJSONObject(0)
        assertEquals("abc", back.getString("signature"))
        assertEquals("claude-opus-5-6", api.sent[0].getString("model"))
        assertFalse(api.sent[0].toString().contains("sk-ant"))
    }

    @Test fun noMeansNothingChanges() = runBlocking {
        val api = Fake(use("apuntar_gasto", """{"importe":5,"concepto":"Café"}"""), text("Vale"))
        PepeAgent(api, tools).ask("apunta 5", "N", PepeModel.OPUS, Screen(false))
        assertEquals(1000.0, bank(), 0.001)
        val result = messages(api.sent[1]).getJSONObject(2).getJSONArray("content").getJSONObject(0)
        assertTrue(result.getString("content").contains("ha dicho que no"))
    }

    @Test fun aCutQuestionIsDroppedButWhatWasDoneIsRemembered() = runBlocking {
        val api = Fake(use("apuntar_gasto", """{"importe":5,"concepto":"Café"}"""), PepeError("sin red"), text("Ya estaba"))
        val agent = PepeAgent(api, tools)
        try { agent.ask("apunta 5", "N", PepeModel.OPUS, Screen(true)); fail() } catch (e: PepeError) { }
        agent.ask("¿está?", "N", PepeModel.OPUS, Screen(true))
        val m = messages(api.sent[2])
        assertEquals(1, m.length()); assertTrue(m.getJSONObject(0).getString("content").contains("No lo repitas"))
    }

    @Test fun haikuGoesWithoutFallbacksAndIsCheap() = runBlocking {
        val api = Fake(text("Hola"), text("Hola"))
        PepeAgent(api, tools).ask("hola", "N", PepeModel.HAIKU, Screen(true)); PepeAgent(api, tools).ask("hola", "N", PepeModel.SONNET, Screen(true))
        assertEquals("claude-haiku-5-5", api.sent[0].getString("model"))
        assertFalse(api.sent[0].has("fallbacks")); assertTrue(api.sent[1].has("fallbacks"))
        assertEquals(0.00015, PepeAgent.cost(json("""{"input_tokens":1000,"output_tokens":100}"""), PepeModel.HAIKU), 1e-9)
        // Con más de 100.000 tokens, Haiku cuesta cinco veces más.
        assertEquals(0.1, PepeAgent.cost(json("""{"input_tokens":200000,"output_tokens":0}"""), PepeModel.HAIKU), 1e-9)
    }

    @Test fun refusalAndErrorsAreExplained() = runBlocking {
        try { PepeAgent(Fake(json("""{"stop_reason":"refusal","content":[]}""")), tools).ask("x", "N", PepeModel.OPUS, Screen(true)); fail() } catch (e: PepeError) { assertTrue(e.message!!.contains("no te puedo ayudar")) }
        assertTrue(PepeApi.explain(401, "").contains("clave")); assertTrue(PepeApi.explain(400, """{"error":{"message":"Your credit balance is too low"}}""").contains("saldo"))
        assertEquals(0.006, PepeAgent.cost(json("""{"input_tokens":1000,"output_tokens":100}"""), PepeModel.OPUS), 1e-9)
        assertTrue(PepeKey.looksValid("sk-ant-api03-" + "a".repeat(40))); assertFalse(PepeKey.looksValid("sk-ant-admin-" + "a".repeat(40))); assertFalse(PepeKey.looksValid("hola"))
        assertEquals(8, JSONArray(tools.schema.toString()).length())
    }
}
