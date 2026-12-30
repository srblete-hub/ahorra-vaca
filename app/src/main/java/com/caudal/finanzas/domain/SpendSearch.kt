package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Expense
import java.time.LocalDate
import java.time.YearMonth

/** Un tema de búsqueda: sus palabras y marcas, y opcionalmente el tipo de gasto que también cuenta. */
data class SpendTopic(val label: String, val words: List<String>, val tag: SpendTag? = null)

/** Lo que llevas gastado en un tema. */
data class SpendSearchResult(
    val label: String,
    val items: List<Expense>,
    val thisMonth: Double,
    val thisYear: Double,
    val total: Double,
    val perMonth: List<Pair<YearMonth, Double>>,
) {
    val count get() = items.size
    val average get() = if (items.isEmpty()) 0.0 else total / items.size
    val last get() = items.maxByOrNull { it.epochDay }
}

/**
 * "¿Cuánto llevo gastado en…?": busca por el nombre del comercio y su texto, no por la etiqueta, así que
 * encuentra la gasolina aunque un repostaje esté apuntado como "Otros". Sin IA: listas de palabras y marcas.
 */
object SpendSearch {
    val TOPICS = listOf(
        SpendTopic("Gasolina", listOf("gasolin", "gasoil", "diesel", "carburante", "combustible", "repsol", "cepsa", "moeve", "galp", "shell", "bp", "ballenoil", "plenoil", "petroprix", "petronor", "esso", "q8", "tamoil", "meroil", "estacion de servicio", "waylet")),
        SpendTopic("Cine", listOf("cine", "cinesa", "yelmo", "kinepolis", "ocine", "odeon", "artesiete", "cinebox", "mk2", "verdi", "golem", "renoir", "palomitas")),
        SpendTopic("Comida a domicilio", listOf("glovo", "just eat", "uber eats", "deliveroo", "telepizza", "dominos", "domino s")),
        SpendTopic("Súper", emptyList(), SpendTag.SUPER),
        SpendTopic("Bares y restaurantes", emptyList(), SpendTag.FOOD),
        SpendTopic("Café", listOf("cafe", "cafes", "cafeteria", "starbucks", "costa coffee", "tim hortons", "granier")),
        SpendTopic("Taxi y Uber", listOf("taxi", "uber", "cabify", "bolt", "free now", "freenow")),
        SpendTopic("Parking", listOf("parking", "aparcamiento", "telpark", "empark", "saba", "parclick", "elparking", "zona azul")),
        SpendTopic("Ropa", emptyList(), SpendTag.CLOTHES),
        SpendTopic("Gimnasio", listOf("gym", "gimnasio", "basic fit", "basicfit", "mcfit", "altafit", "vivagym", "synergym", "go fit", "dreamfit", "fitness")),
        SpendTopic("Farmacia", listOf("farmacia", "parafarmacia", "mifarma", "atida", "promofarma", "dosfarma")),
        SpendTopic("Amazon", listOf("amazon", "amzn")),
        SpendTopic("Suscripciones", emptyList(), SpendTag.SUBSCRIPTIONS),
        SpendTopic("Viajes", emptyList(), SpendTag.TRAVEL),
        SpendTopic("Bizum enviados", listOf("bizum a")),
    )

    /** Busca una palabra dentro del texto: entera si es corta ("bp", "uber"), o dentro de otra si es larga ("gasolin" → "gasolinera"). */
    private fun hasWord(text: String, w: String): Boolean {
        val n = Classifier.normalize(w)
        if (n.isEmpty()) return false
        return if (n.length >= 5 || ' ' in n) n in text else " $n " in " $text "
    }

    private fun textOf(e: Expense) = Classifier.normalize(e.note + " " + Merchants.clean(e.note) + " " + e.rawText)

    fun matches(e: Expense, t: SpendTopic): Boolean =
        t.words.any { hasWord(textOf(e), it) } || (t.tag != null && e.spendTag() == t.tag)

    /** Un tema conocido si el texto lo nombra ("gasolina", "cine"); si no, búsqueda libre por texto. */
    fun topicFor(query: String): SpendTopic {
        val q = Classifier.normalize(query)
        TOPICS.firstOrNull { Classifier.normalize(it.label) == q || Classifier.normalize(it.label).startsWith(q) && q.length >= 3 }?.let { return it }
        TOPICS.firstOrNull { t -> t.words.any { Classifier.normalize(it) == q } }?.let { return it }
        SpendTag.entries.firstOrNull { Classifier.normalize(it.label) == q }?.let { return SpendTopic(it.label, emptyList(), it) }
        return SpendTopic(query.trim(), listOf(query.trim()))
    }

    /** El tema que nombra una frase ("¿cuánto llevo en gasolina?"), si es uno de los conocidos. Las marcas sueltas no cuentan: "Repsol" es solo Repsol. */
    fun topicIn(phrase: String): SpendTopic? {
        val q = " " + Classifier.normalize(phrase) + " "
        return TOPICS.firstOrNull { " " + Classifier.normalize(it.label) in q || it.label == "Gasolina" && FUEL.any { w -> " $w" in q } }
    }
    private val FUEL = listOf("gasolin", "gasoil", "diesel", "carburante", "combustible", "repost")

    fun of(d: FinanceData, t: SpendTopic): SpendSearchResult {
        val items = d.spending.filter { matches(it, t) }.sortedByDescending { it.epochDay }
        val m = YearMonth.from(d.today)
        fun inMonth(e: Expense, ym: YearMonth) = YearMonth.from(LocalDate.ofEpochDay(e.epochDay)) == ym
        return SpendSearchResult(
            t.label, items,
            items.filter { inMonth(it, m) }.sumOf { it.amount },
            items.filter { LocalDate.ofEpochDay(it.epochDay).year == d.today.year }.sumOf { it.amount },
            items.sumOf { it.amount },
            (5 downTo 0).map { k -> m.minusMonths(k.toLong()).let { ym -> ym to items.filter { inMonth(it, ym) }.sumOf { it.amount } } },
        )
    }
}
