package com.caudal.finanzas.pepe

import com.caudal.finanzas.data.Account
import com.caudal.finanzas.data.AccountType
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.data.FinanceDao
import com.caudal.finanzas.data.Income
import com.caudal.finanzas.domain.Classifier
import com.caudal.finanzas.domain.SpendTag
import com.caudal.finanzas.domain.TagLimit
import com.caudal.finanzas.domain.spendTag
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Lo que Pepe puede mirar y tocar. Mirar es libre; todo cambio sale como [PepeProposal] y lo aceptas tú. */
class FinanceTools(
    private val dao: FinanceDao,
    private val hidden: () -> Set<Long>,
    /** Cuenta de la que salen los pagos (la de la tarjeta). */
    private val mainAccount: () -> Long?,
    private val limitOf: (SpendTag) -> TagLimit?,
    private val setLimit: (SpendTag, TagLimit?) -> Unit,
    private val fmt: (Double) -> String,
    private val today: () -> LocalDate = LocalDate::now,
) : PepeTools {
    private val es = Locale.forLanguageTag("es-ES")
    private val dayFmt = DateTimeFormatter.ofPattern("d 'de' MMMM", es)
    private val tags = SpendTag.entries.joinToString(", ") { it.label }

    private fun tool(name: String, description: String, required: List<String>, vararg props: Pair<String, JSONObject>) = JSONObject()
        .put("name", name).put("description", description)
        .put("input_schema", JSONObject().put("type", "object").put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } }).put("required", JSONArray(required)))
    private fun p(type: String, description: String) = JSONObject().put("type", type).put("description", description)
    private val ids = p("array", "Ids de los gastos, sacados de buscar_movimientos").put("items", JSONObject().put("type", "integer"))
    private val cat = p("string", "Una de: $tags")
    private val date = p("string", "Fecha AAAA-MM-DD")

    override val schema: JSONArray = JSONArray(
        listOf(
            tool(
                "buscar_movimientos", "Busca gastos o ingresos apuntados y devuelve el total, el reparto por categorías y la lista con ids. Úsala para cualquier pregunta sobre pagos concretos o periodos, y antes de cambiar o borrar.",
                listOf("tipo", "desde", "hasta"),
                "tipo" to p("string", "gastos o ingresos").put("enum", JSONArray(listOf("gastos", "ingresos"))),
                "desde" to date, "hasta" to date, "texto" to p("string", "Comercio, palabra del concepto o tema (gasolina, cine, café, parking, taxi…); de los temas la app ya conoce las marcas: gasolina encuentra Repsol o Cepsa"), "categoria" to cat,
            ),
            tool(
                "gasto_por_meses", "Total gastado en cada uno de los últimos meses, de todo o de una categoría o comercio. La app enseña además un gráfico. Úsala para comparar meses o ver la evolución.",
                listOf("meses"), "meses" to p("integer", "Cuántos meses, de 2 a 12, contando el actual"), "categoria" to cat, "texto" to p("string", "Comercio, palabra del concepto o tema (gasolina, cine, café, parking, taxi…); de los temas la app ya conoce las marcas: gasolina encuentra Repsol o Cepsa"),
            ),
            tool(
                "apuntar_gasto", "Apunta un gasto nuevo y lo descuenta de la cuenta. Llámala una vez por cada gasto.", listOf("importe", "concepto"),
                "importe" to p("number", "Euros, positivo"), "concepto" to p("string", "Nombre corto: el comercio o en qué"), "fecha" to date, "categoria" to cat,
                "cuenta" to p("string", "Nombre de la cuenta, solo si dice una distinta de la habitual"),
            ),
            tool(
                "apuntar_ingreso", "Apunta dinero que ha entrado y lo suma a la cuenta.", listOf("importe", "concepto"),
                "importe" to p("number", "Euros, positivo"), "concepto" to p("string", "De qué es"), "fecha" to date, "cuenta" to p("string", "Nombre de la cuenta, solo si dice una distinta de la habitual"),
            ),
            tool(
                "cambiar_gasto", "Corrige un gasto que ya existe. Manda solo lo que cambia.", listOf("id"),
                "id" to p("integer", "Id del gasto"), "importe" to p("number", "Nuevo importe"), "concepto" to p("string", "Nuevo concepto"), "fecha" to date, "categoria" to cat,
            ),
            tool("cambiar_categoria", "Pone la misma categoría a varios gastos a la vez.", listOf("ids", "categoria"), "ids" to ids, "categoria" to cat),
            tool("borrar_gastos", "Borra gastos y devuelve su dinero a la cuenta.", listOf("ids"), "ids" to ids),
            tool("poner_limite", "Fija cuánto quiere gastar al mes en una categoría. Con 0 se quita el límite.", listOf("categoria", "importe_al_mes"), "categoria" to cat, "importe_al_mes" to p("number", "Euros al mes")),
        ),
    )

    override suspend fun run(name: String, input: JSONObject): PepeResult = when (name) {
        "buscar_movimientos" -> search(input)
        "gasto_por_meses" -> months(input)
        "apuntar_gasto" -> addExpense(input)
        "apuntar_ingreso" -> addIncome(input)
        "cambiar_gasto" -> change(input)
        "cambiar_categoria" -> retag(input)
        "borrar_gastos" -> remove(input)
        "poner_limite" -> limit(input)
        else -> PepeResult("Esa herramienta no existe", error = true)
    }

    // ---------- Validar lo que manda el modelo ----------
    private fun str(o: JSONObject, k: String) = if (o.isNull(k)) null else o.optString(k).trim().takeIf { it.isNotEmpty() }
    private fun amount(o: JSONObject, k: String = "importe"): Double {
        val v = o.optDouble(k)
        require(!v.isNaN() && v > 0 && v < 1_000_000) { "$k tiene que ser un número mayor que 0" }
        return Math.round(v * 100) / 100.0
    }
    private fun day(o: JSONObject, k: String): LocalDate? = str(o, k)?.let {
        runCatching { LocalDate.parse(it) }.getOrNull() ?: throw IllegalArgumentException("$k tiene que ser AAAA-MM-DD")
    }
    private fun pastDay(o: JSONObject): LocalDate = (day(o, "fecha") ?: today()).also { require(!it.isAfter(today())) { "La fecha no puede ser futura; hoy es ${today()}" } }
    private fun tag(o: JSONObject): SpendTag? = str(o, "categoria")?.let { s ->
        SpendTag.entries.firstOrNull { Classifier.normalize(it.label) == Classifier.normalize(s) || it.name == s } ?: throw IllegalArgumentException("Categoría desconocida. Usa una de: $tags")
    }
    private suspend fun account(o: JSONObject): Account? {
        val all = dao.accounts().first()
        val wanted = str(o, "cuenta") ?: return all.firstOrNull { it.id == mainAccount() } ?: all.firstOrNull { it.type == AccountType.BANK }
        return all.firstOrNull { Classifier.normalize(wanted) in Classifier.normalize(it.name) } ?: throw IllegalArgumentException("No hay ninguna cuenta así. Tiene: ${all.joinToString { it.name }}")
    }
    private fun intList(o: JSONObject): List<Long> {
        val a = o.optJSONArray("ids") ?: JSONArray()
        return (0 until a.length()).map { a.optLong(it) }.distinct().also { require(it.isNotEmpty() && it.size <= 100) { "Manda entre 1 y 100 ids" } }
    }
    private suspend fun expense(id: Long): Expense = dao.expense(id) ?: throw IllegalArgumentException("No existe ningún gasto con id $id")

    /** Los gastos que cuentan en tus números: sin ocultos, sin dinero de otros y sin lo apartado para ahorrar. */
    private suspend fun spending(o: JSONObject): List<Expense> {
        val saving = dao.categories().first().filter { it.isSavings }.map { it.id }.toSet()
        val hide = hidden(); val text = str(o, "texto")?.let(Classifier::normalize)
        // Un tema manda sobre la categoría: un repostaje puede estar apuntado como "Otros".
        val topic = text?.let(com.caudal.finanzas.domain.SpendSearch::topicIn); val t = if (topic != null) null else tag(o)
        return dao.allExpenses().first().filter {
            it.id !in hide && !com.caudal.finanzas.domain.SpendRules.hides(it) && !it.notMine && it.categoryId !in saving && (t == null || it.spendTag() == t) && (if (topic != null) com.caudal.finanzas.domain.SpendSearch.matches(it, topic) else text == null || text in Classifier.normalize(it.note))
        }
    }
    private fun label(d: LocalDate) = if (d == today()) "hoy" else if (d == today().minusDays(1)) "ayer" else d.format(dayFmt)
    private fun label(e: Expense) = "${e.note.ifBlank { "Pago" }} · ${fmt(e.amount)} · ${label(LocalDate.ofEpochDay(e.epochDay))}"

    // ---------- Mirar ----------
    private suspend fun search(o: JSONObject): PepeResult {
        val from = requireNotNull(day(o, "desde")) { "Falta desde" }; val to = requireNotNull(day(o, "hasta")) { "Falta hasta" }
        require(!to.isBefore(from)) { "hasta es anterior a desde" }
        val range = from.toEpochDay()..to.toEpochDay()
        if (str(o, "tipo") == "ingresos") {
            val text = str(o, "texto")?.let(Classifier::normalize)
            val l = dao.incomes().first().filter { it.epochDay in range && !it.notMine && (text == null || text in Classifier.normalize(it.note)) }
            return PepeResult(
                JSONObject().put("total", fmt(l.sumOf { it.amount })).put("cuantos", l.size)
                    .put("lista", JSONArray(l.take(MAX).map { JSONObject().put("fecha", LocalDate.ofEpochDay(it.epochDay).toString()).put("importe", it.amount).put("concepto", it.note.take(80)) })).toString(),
            )
        }
        val l = spending(o).filter { it.epochDay in range }.sortedByDescending { it.epochDay }
        val byTag = JSONObject()
        l.groupBy { it.spendTag() }.map { (t, x) -> t to x.sumOf { it.amount } }.sortedByDescending { it.second }.forEach { (t, v) -> byTag.put(t.label, fmt(v)) }
        return PepeResult(
            JSONObject().put("total", fmt(l.sumOf { it.amount })).put("cuantos", l.size).put("por_categoria", byTag)
                .put("lista", JSONArray(l.take(MAX).map { JSONObject().put("id", it.id).put("fecha", LocalDate.ofEpochDay(it.epochDay).toString()).put("importe", it.amount).put("concepto", it.note.take(80)).put("categoria", it.spendTag().label) }))
                .apply { if (l.size > MAX) put("nota", "La lista enseña los $MAX más recientes; el total cuenta todos") }.toString(),
        )
    }

    private suspend fun months(o: JSONObject): PepeResult {
        val n = o.optInt("meses", 6).coerceIn(2, 12)
        val all = spending(o); val now = YearMonth.from(today())
        val list = (n - 1 downTo 0).map { now.minusMonths(it.toLong()) }.map { m -> m to all.filter { YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) == m }.sumOf { it.amount } }
        val name = str(o, "texto") ?: tag(o)?.label ?: "Todo lo gastado"
        val json = JSONObject().put("que", name).put("meses", JSONArray(list.map { (m, v) -> JSONObject().put("mes", m.toString()).put("total", fmt(v)) })).put("nota", "El último mes va por el día ${today().dayOfMonth}")
        return PepeResult(json.toString(), chart = PepeChart(name.replaceFirstChar { it.uppercase(es) }, list.last().second, list.map { (m, v) -> m.month.getDisplayName(TextStyle.SHORT, es).take(3) to v }))
    }

    // ---------- Cambiar (siempre con tu sí) ----------
    private suspend fun addExpense(o: JSONObject): PepeResult {
        val amount = amount(o); val note = requireNotNull(str(o, "concepto")) { "Falta el concepto" }.take(80); val d = pastDay(o)
        val history = dao.allExpenses().first(); val cats = dao.categories().first()
        val t = tag(o) ?: Classifier.classify(note, history)
        val acc = account(o)
        val bucket = Classifier.bucketFor(t, cats) ?: cats.firstOrNull { !it.isSavings }?.id ?: throw IllegalArgumentException("Primero hay que terminar la configuración de la app")
        val same = history.any { it.epochDay == d.toEpochDay() && Math.abs(it.amount - amount) < 0.005 }
        return PepeResult(
            "", PepeProposal(note, amount, listOf(t.label, label(d), acc?.name ?: "sin cuenta"), "Apuntar", if (same) "Ese día ya tienes un gasto de ${fmt(amount)}. Mira que no sea el mismo." else null) {
                val e = Expense(categoryId = bucket, amount = amount, note = note, epochDay = d.toEpochDay(), accountId = acc?.id, tag = t.name, createdAt = System.currentTimeMillis())
                val before = dao.allExpenses().first().map { it.id }.toSet()
                dao.saveExpense(e)
                val id = dao.allExpenses().first().first { it.id !in before && it.note == note && it.amount == amount }.id
                val undo: suspend () -> Unit = { dao.expense(id)?.let { dao.removeExpense(it) } }
                undo
            },
        )
    }

    private suspend fun addIncome(o: JSONObject): PepeResult {
        val amount = amount(o); val note = requireNotNull(str(o, "concepto")) { "Falta el concepto" }.take(80); val d = pastDay(o); val acc = account(o)
        return PepeResult(
            "", PepeProposal(note, amount, listOf("Ingreso", label(d), acc?.name ?: "sin cuenta"), "Apuntar") {
                val before = dao.incomes().first().map { it.id }.toSet()
                dao.saveIncome(Income(sourceId = null, amount = amount, note = note, epochDay = d.toEpochDay(), accountId = acc?.id))
                val id = dao.incomes().first().first { it.id !in before && it.note == note && it.amount == amount }.id
                val undo: suspend () -> Unit = { dao.income(id)?.let { dao.removeIncome(it) } }
                undo
            },
        )
    }

    private suspend fun change(o: JSONObject): PepeResult {
        val old = expense(o.optLong("id")); val cats = dao.categories().first(); val t = tag(o)
        val new = old.copy(
            amount = if (o.has("importe") && !o.isNull("importe")) amount(o) else old.amount, note = str(o, "concepto")?.take(80) ?: old.note,
            epochDay = if (str(o, "fecha") != null) pastDay(o).toEpochDay() else old.epochDay,
            tag = t?.name ?: old.tag, categoryId = t?.let { Classifier.bucketFor(it, cats) } ?: old.categoryId,
        )
        require(new != old) { "No hay nada que cambiar" }
        val lines = buildList {
            if (new.amount != old.amount) add("${fmt(old.amount)} → ${fmt(new.amount)}")
            if (new.note != old.note) add("antes: ${old.note}")
            if (new.epochDay != old.epochDay) add("${label(LocalDate.ofEpochDay(old.epochDay))} → ${label(LocalDate.ofEpochDay(new.epochDay))}")
            if (t != null) add("${old.spendTag().label} → ${t.label}")
        }
        return PepeResult("", PepeProposal(new.note.ifBlank { "Pago" }, new.amount, lines, "Cambiar") { dao.saveExpense(new); val undo: suspend () -> Unit = { if (dao.expense(old.id) != null) dao.saveExpense(old) }; undo })
    }

    private suspend fun retag(o: JSONObject): PepeResult {
        val t = requireNotNull(tag(o)) { "Falta la categoría" }; val list = intList(o).map { expense(it) }; val cats = dao.categories().first()
        return PepeResult(
            "", PepeProposal("${list.size} ${if (list.size == 1) "gasto" else "gastos"} a ${t.label}", list.sumOf { it.amount }, preview(list), "Cambiar") {
                list.forEach { dao.upsertExpense(it.copy(tag = t.name, categoryId = Classifier.bucketFor(t, cats) ?: it.categoryId)) }
                val undo: suspend () -> Unit = { list.forEach { e -> dao.expense(e.id)?.let { dao.upsertExpense(it.copy(tag = e.tag, categoryId = e.categoryId)) } } }
                undo
            },
        )
    }

    private suspend fun remove(o: JSONObject): PepeResult {
        val list = intList(o).map { expense(it) }
        val splits = dao.splits().first().filter { s -> list.any { it.id == s.expenseId } }
        return PepeResult(
            "", PepeProposal("Borrar ${if (list.size == 1) "un gasto" else "${list.size} gastos"}", list.sumOf { it.amount }, preview(list), "Borrar") {
                list.forEach { dao.removeExpense(it) }
                val undo: suspend () -> Unit = { list.forEach { dao.saveExpense(it) }; splits.forEach { dao.upsertSplit(it) } }
                undo
            },
        )
    }

    private fun preview(l: List<Expense>) = l.take(5).map(::label) + if (l.size > 5) listOf("y ${l.size - 5} más") else emptyList()

    private fun limit(o: JSONObject): PepeResult {
        val t = requireNotNull(tag(o)) { "Falta la categoría" }; val v = o.optDouble("importe_al_mes")
        require(!v.isNaN() && v >= 0 && v < 1_000_000) { "importe_al_mes tiene que ser 0 o más" }
        val old = limitOf(t)
        return PepeResult(
            "", PepeProposal(if (v == 0.0) "Quitar el límite de ${t.label}" else "Límite de ${t.label}", v.takeIf { it > 0 }, listOf(old?.let { "antes ${fmt(it.monthly)} al mes" } ?: "antes no tenía", "al mes"), if (v == 0.0) "Quitar" else "Poner") {
                setLimit(t, if (v == 0.0) null else TagLimit(v, false))
                val undo: suspend () -> Unit = { setLimit(t, old) }
                undo
            },
        )
    }

    private companion object { const val MAX = 60 }
}
