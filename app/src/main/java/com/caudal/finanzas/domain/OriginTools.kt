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

/** La leche que ya diste por buena en las lecciones (la pantalla se quitó; los litros ganados se conservan). */
object Lessons {
    private val IDS = setOf("colchon", "50-30-20", "interes-compuesto", "inflacion", "tae-tin", "suscripciones", "deudas", "fondos-indexados", "impulso", "nomina")
    fun litres(done: Set<String>) = done.count { it in IDS }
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
