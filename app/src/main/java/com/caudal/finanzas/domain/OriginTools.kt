package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Expense
import java.time.YearMonth

// Funciones que vienen de Origin, adaptadas a España, gratis y sin IA.

// ---------- Reglas ("Siempre que ponga… → categoría / ocultar") ----------

/** Si la descripción contiene [contains], el gasto va a [tag] y/o se oculta de tus números. */
data class SpendRule(val contains: String, val tag: SpendTag?, val hide: Boolean) {
    fun matches(note: String) = contains.isNotBlank() && Classifier.normalize(contains) in Classifier.normalize(note)
    fun encode() = "${contains.replace("|", " ").replace(";", " ")}|${tag?.name ?: ""}|${if (hide) 1 else 0}"
}

object SpendRules {
    /** Las reglas del usuario (las pone `Prefs` al leer los ajustes). */
    @Volatile var all: List<SpendRule> = emptyList()

    fun parse(raw: String): List<SpendRule> = raw.split(';').mapNotNull { p ->
        val f = p.split('|')
        if (f.size != 3 || f[0].isBlank()) null else SpendRule(f[0], SpendTag.of(f[1]), f[2] == "1")
    }
    fun encode(list: List<SpendRule>) = list.joinToString(";") { it.encode() }
    fun match(note: String): SpendRule? = all.firstOrNull { it.matches(note) }
    fun hides(e: Expense) = match(e.note)?.hide == true
}

// ---------- Cuentas fuera del patrimonio ----------

object HiddenAccounts {
    /** Cuentas que no cuentan para el patrimonio (las pone `Prefs`). */
    @Volatile var ids: Set<Long> = emptySet()
}

// ---------- Revisar movimientos nuevos ----------

object ReviewQueue {
    /** Gastos apuntados después de la última revisión (los más nuevos primero). */
    fun pending(expenses: List<Expense>, reviewedAt: Long): List<Expense> =
        if (reviewedAt <= 0) emptyList() else expenses.filter { it.createdAt > reviewedAt }.sortedByDescending { it.createdAt }
}

// ---------- Arrastre de límites al mes siguiente ----------

object Rollover {
    /**
     * Lo que se arrastra a este mes en un límite: lo que sobró el mes pasado (o lo que te pasaste, en negativo).
     * Con 100 € de límite y 80 gastados, este mes tienes 120; con 130 gastados, 70.
     */
    fun carried(d: FinanceData, tag: SpendTag, monthly: Double): Double {
        val prev = d.thisMonth.minusMonths(1)
        if (d.firstMonth?.let { prev.isBefore(it) } != false) return 0.0
        val spent = Budgeting.variable(d, prev).filter { it.spendTag() == tag }.sumOf { it.amount }
        return monthly - spent
    }

    /** Los límites de este mes con el arrastre ya sumado (nunca por debajo de 0). */
    fun apply(d: FinanceData, limits: Map<SpendTag, TagLimit>, tags: Set<SpendTag>): Map<SpendTag, TagLimit> =
        limits.mapValues { (tag, l) ->
            if (tag !in tags) l else TagLimit(maxOf(0.0, l.monthly + carried(d, tag, l.monthly)), weekly = false)
        }
}

// ---------- Darse de baja de suscripciones ----------

object CancelLinks {
    /** Páginas para darse de baja de las suscripciones más comunes en España. */
    private val LINKS = listOf(
        "netflix" to "https://www.netflix.com/cancelplan",
        "spotify" to "https://www.spotify.com/es/account/subscription/",
        "disney" to "https://www.disneyplus.com/es-es/account/subscription",
        "hbo" to "https://www.max.com/es/es/account",
        "max" to "https://www.max.com/es/es/account",
        "prime" to "https://www.amazon.es/mc/pipelines/cancellation",
        "amazon" to "https://www.amazon.es/mc/pipelines/cancellation",
        "apple" to "https://support.apple.com/es-es/118428",
        "icloud" to "https://support.apple.com/es-es/118428",
        "youtube" to "https://www.youtube.com/paid_memberships",
        "google one" to "https://one.google.com/settings",
        "dazn" to "https://www.dazn.com/es-ES/myaccount",
        "movistar" to "https://www.movistar.es/mimovistar-cliente/",
        "filmin" to "https://www.filmin.es/usuario/suscripcion",
        "skyshowtime" to "https://www.skyshowtime.com/es/account",
        "atresplayer" to "https://www.atresplayer.com/usuario/suscripciones/",
        "chatgpt" to "https://chatgpt.com/#settings/Subscription",
        "openai" to "https://chatgpt.com/#settings/Subscription",
        "claude" to "https://claude.ai/settings/billing",
        "playstation" to "https://www.playstation.com/es-es/support/subscriptions/cancel-playstation-plus/",
        "xbox" to "https://account.microsoft.com/services",
        "microsoft" to "https://account.microsoft.com/services",
        "adobe" to "https://account.adobe.com/plans",
        "canva" to "https://www.canva.com/settings/billing-and-teams",
        "duolingo" to "https://www.duolingo.com/settings/subscription",
        "audible" to "https://www.audible.es/account/overview",
        "kindle" to "https://www.amazon.es/kindle-dbs/ku/ku-central",
        "twitch" to "https://www.twitch.tv/subscriptions",
        "tinder" to "https://tinder.com/app/settings",
        "basic fit" to "https://www.basic-fit.com/es-es/mi-cuenta",
        "basic-fit" to "https://www.basic-fit.com/es-es/mi-cuenta",
    )

    fun url(name: String): String? {
        val n = Classifier.normalize(name)
        return LINKS.firstOrNull { (k, _) -> Classifier.normalize(k) in n }?.second
    }
}

// ---------- ¿Adónde va tu dinero? (flujo tipo Sankey) ----------

data class MoneyFlow(val label: String, val amount: Double, val kind: Int) // 0 = fijos, 1 = día a día, 2 = ahorro / sobra

object MoneyFlows {
    /** Lo que entró de media al mes y adónde fue: fijos, las categorías del día a día y lo que sobró. */
    fun of(d: FinanceData): Pair<Double, List<MoneyFlow>> {
        val months = d.closedMonths(3).ifEmpty { listOf(d.thisMonth) }
        val income = months.sumOf { d.receivedIn(it) } / months.size
        val fixed = months.sumOf { m -> d.spendingIn(m).filter { Budgeting.isFixed(it, d.bills) }.sumOf { it.amount } } / months.size
        val variable = byTag(months.flatMap { Budgeting.variable(d, it) }).map { (t, v) -> t to v / months.size }
        val top = variable.take(5); val rest = variable.drop(5).sumOf { it.second }
        val out = mutableListOf<MoneyFlow>()
        if (fixed > 0) out += MoneyFlow("Fijos (alquiler, recibos)", fixed, 0)
        top.forEach { (t, v) -> out += MoneyFlow(t.label, v, 1) }
        if (rest > 0) out += MoneyFlow("Otros", rest, 1)
        val left = income - out.sumOf { it.amount }
        if (left > 0) out += MoneyFlow("Te sobra", left, 2)
        return income to out
    }
}

// ---------- Avisos (bandeja) ----------

data class Notice(val at: Long, val title: String, val text: String)

object Notices {
    fun parse(raw: String): List<Notice> = raw.split('\n').mapNotNull { l ->
        val f = l.split('\u001F')
        if (f.size != 3) null else f[0].toLongOrNull()?.let { Notice(it, f[1], f[2]) }
    }
    fun add(raw: String, n: Notice, keep: Int = 60): String =
        (listOf(n) + parse(raw)).take(keep).joinToString("\n") { "${it.at}\u001F${it.title.replace('\n', ' ')}\u001F${it.text.replace('\n', ' ')}" }
}

// ---------- Aprende (lecciones cortas; acertar da leche) ----------

data class Lesson(val id: String, val title: String, val body: List<String>, val question: String, val options: List<String>, val correct: Int, val litres: Int = 1)

object Lessons {
    val ALL = listOf(
        Lesson(
            "colchon", "El colchón de emergencia",
            listOf("Es dinero apartado para sustos: una avería, quedarte sin trabajo, el dentista.", "Lo normal es tener de 3 a 6 meses de gastos, en una cuenta aparte a la que llegues rápido pero que no uses para el día a día."),
            "¿Cuántos meses de gastos se suele recomendar tener en el colchón?", listOf("Medio mes", "De 3 a 6 meses", "Dos años"), 1,
        ),
        Lesson(
            "50-30-20", "La regla 50/30/20",
            listOf("Una forma sencilla de repartir lo que cobras: 50 % para lo necesario (casa, súper, transporte), 30 % para tus gustos y 20 % para ahorrar o pagar deudas.", "No es una ley: es un punto de partida para ver si algo se te va de las manos."),
            "Según la regla 50/30/20, ¿qué parte va al ahorro?", listOf("El 20 %", "El 50 %", "Lo que sobre"), 0,
        ),
        Lesson(
            "interes-compuesto", "El interés compuesto",
            listOf("Cuando tus ahorros dan intereses y esos intereses también dan intereses, el dinero crece cada vez más rápido.", "1.000 € al 4 % son 1.040 € al año; a los 20 años, unos 2.191 €, sin poner nada más."),
            "¿Qué hace que el interés compuesto crezca cada vez más rápido?", listOf("Que los intereses también generan intereses", "Que el banco te regala dinero", "Que ahorras más cada mes"), 0,
        ),
        Lesson(
            "inflacion", "La inflación",
            listOf("Si los precios suben un 3 % al año, 100 € de hoy compran lo que 97 € dentro de un año.", "Por eso el dinero parado en una cuenta sin intereses pierde valor poco a poco."),
            "Si la inflación es del 3 % y tu cuenta da un 0 %, ¿qué pasa con tu dinero?", listOf("Gana valor", "Pierde poder de compra", "No cambia nada"), 1,
        ),
        Lesson(
            "tae-tin", "TAE y TIN",
            listOf("El TIN es el interés \"limpio\". La TAE incluye además comisiones y cada cuánto se pagan los intereses.", "Para comparar dos cuentas o dos préstamos, mira siempre la TAE."),
            "¿Qué número sirve para comparar préstamos o cuentas entre sí?", listOf("El TIN", "La TAE", "La cuota"), 1,
        ),
        Lesson(
            "suscripciones", "Las suscripciones que se olvidan",
            listOf("Son pagos pequeños que se renuevan solos y suman mucho: 5 suscripciones de 10 € son 600 € al año.", "Revisa cada pocos meses cuáles usas de verdad y date de baja del resto."),
            "5 suscripciones de 10 € al mes, ¿cuánto suman al año?", listOf("50 €", "120 €", "600 €"), 2,
        ),
        Lesson(
            "deudas", "Qué deuda pagar primero",
            listOf("Si tienes varias deudas, lo que más ahorra es pagar primero la que tiene el interés más alto (método avalancha).", "Otra opción es empezar por la más pequeña para ganar ánimo (bola de nieve): cuesta algo más, pero motiva."),
            "¿Qué deuda conviene pagar antes para ahorrar más en intereses?", listOf("La más pequeña", "La de interés más alto", "La más antigua"), 1,
        ),
        Lesson(
            "fondos-indexados", "Diversificar",
            listOf("No poner todos los huevos en la misma cesta: repartir lo que inviertes entre muchas empresas y países baja el riesgo de que una sola caída te hunda.", "Esto es educación financiera, no una recomendación de inversión."),
            "¿Para qué sirve diversificar?", listOf("Para ganar seguro", "Para bajar el riesgo de que una sola cosa te hunda", "Para pagar menos impuestos"), 1,
        ),
        Lesson(
            "impulso", "Las compras por impulso",
            listOf("Un truco que funciona: si algo no es necesario, espera 24 horas (o una semana si es caro) antes de comprarlo.", "Muchas veces, al día siguiente ya no te apetece tanto."),
            "¿Qué truco ayuda a evitar compras por impulso?", listOf("Comprar rápido antes de que se acabe", "Esperar 24 horas antes de comprar", "Pagar con tarjeta de crédito"), 1,
        ),
        Lesson(
            "nomina", "Pagarte a ti primero",
            listOf("Nada más cobrar, aparta lo que quieres ahorrar (mejor si es automático). Luego vive con el resto.", "Ahorrar \"lo que sobre\" a final de mes suele acabar en nada."),
            "¿Cuándo es mejor apartar el ahorro?", listOf("A final de mes, con lo que sobre", "Nada más cobrar", "Cuando haya una oferta"), 1,
        ),
    )

    fun parseDone(raw: String) = raw.split(',').filter { it.isNotBlank() }.toSet()
    /** Leche ganada con lecciones acertadas. */
    fun litres(done: Set<String>) = ALL.filter { it.id in done }.sumOf { it.litres }
}

// ---------- Reparto del patrimonio ----------

data class Slice2(val label: String, val amount: Double, val kind: Int)

object WealthSplit {
    fun of(w: Wealth): List<Slice2> = listOf(
        Slice2("En el banco", w.available, 0), Slice2("Ahorrado", w.savings, 1),
        Slice2("Invertido", w.invested, 2), Slice2("Bienes", w.assets, 3),
    ).filter { it.amount > 0.0 }
}

/** Mes con dos dígitos para guardar estados de acciones por mes. */
fun YearMonth.key() = "$year-${monthValue.toString().padStart(2, '0')}"
