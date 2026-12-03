package com.caudal.finanzas.domain

import com.caudal.finanzas.data.AccountType
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.max

// ---------- Plan de acción (comprobaciones + acciones con euros) ----------

/** Una comprobación de salud: se cumple o no, con su porqué. */
data class HealthCheck(val title: String, val detail: String, val ok: Boolean)

enum class ActionArea(val label: String) {
    RESERVES("Reservas"), SPENDING("Gastos"), SUBSCRIPTIONS("Suscripciones"), FEES("Comisiones"), CASHFLOW("Flujo de caja"), HOUSING("Vivienda"),
}

/** Adónde lleva el botón de cada acción. */
enum class ActionTarget { WEALTH, SUBSCRIPTIONS, LIMITS, INSIGHTS, NONE }

/** Algo concreto que puedes hacer, con lo que te ahorraría (o ganarías) al año como mucho. */
data class MoneyAction(val area: ActionArea, val title: String, val detail: String, val yearly: Double, val target: ActionTarget) {
    /** Identificador estable (sin cifras) para guardar si la marcaste como hecha, en marcha o descartada. */
    val id get() = area.name + ":" + Classifier.normalize(title.filter { !it.isDigit() }).replace(" ", "")
}

data class ActionPlan(val score: Int, val checks: List<HealthCheck>, val actions: List<MoneyAction>) {
    val yearly get() = actions.sumOf { it.yearly }
    val passed get() = checks.count { it.ok }
}

object ActionPlanner {
    /** Si no tienes cuenta de ahorro con interés, se calcula con un 2 % (lo que suele dar una cuenta remunerada; no es una recomendación). */
    const val DEFAULT_SAVINGS_RATE = 0.02
    private val DELIVERY = listOf("glovo", "just eat", "uber eats", "deliveroo", "telepizza", "dominos", "domino s")

    /** Gasto medio al mes de los últimos meses cerrados (o lo de este mes llevado a mes entero). */
    fun averageMonthlySpend(d: FinanceData): Double {
        val closed = d.closedMonths(3).map { d.spentIn(it) }.filter { it > 0 }
        if (closed.isNotEmpty()) return closed.average()
        val day = d.today.dayOfMonth.coerceAtLeast(1)
        return d.spentIn(d.thisMonth) / day * d.thisMonth.lengthOfMonth()
    }

    private fun tagMonthly(d: FinanceData, tag: SpendTag): Double {
        val months = d.closedMonths(3).ifEmpty { listOf(d.thisMonth) }
        return months.sumOf { m -> d.spendingIn(m).filter { it.spendTag() == tag }.sumOf { it.amount } } / months.size
    }

    fun of(d: FinanceData, limits: Map<SpendTag, TagLimit>, fmt: (Double) -> String): ActionPlan {
        val income = d.monthlyIncome
        val spend = averageMonthlySpend(d)
        val checks = mutableListOf<HealthCheck>()
        fun pct(x: Double) = "${(x * 100).toInt()} %"

        if (income > 0) {
            val rate = (income - spend) / income
            checks += HealthCheck("Ahorras más del 10 % de lo que entra", "Ahora apartas el ${pct(rate.coerceAtLeast(0.0))} (te sobran ${fmt(max(0.0, income - spend))} al mes).", rate >= 0.10)
            checks += HealthCheck("Gastas menos de lo que entra", "Entran ${fmt(income)} y salen ${fmt(spend)} al mes.", spend < income)
            val home = tagMonthly(d, SpendTag.HOME)
            if (home > 0) checks += HealthCheck("La vivienda, por debajo del 30 %", "Se lleva el ${pct(home / income)} de lo que entra (${fmt(home)} al mes).", home / income <= 0.30)
            val car = tagMonthly(d, SpendTag.TRANSPORT)
            if (car > 0) checks += HealthCheck("El transporte, por debajo del 20 %", "Se lleva el ${pct(car / income)} de lo que entra (${fmt(car)} al mes).", car / income <= 0.20)
        }
        checks += HealthCheck("Tienes límites por categoría", if (limits.isEmpty()) "Pon un límite a lo que más se te va: abajo tienes uno sugerido." else "Tienes ${limits.size} ${if (limits.size == 1) "límite" else "límites"} este mes.", limits.isNotEmpty())
        if (spend > 0) {
            val day = d.today.dayOfMonth; val len = d.thisMonth.lengthOfMonth()
            val soFar = d.spentIn(d.thisMonth); val pace = spend * day / len
            checks += HealthCheck("Vas a buen ritmo este mes", "Llevas ${fmt(soFar)}; a estas alturas sueles llevar ${fmt(pace)}.", soFar <= pace * 1.1)
            val cushion = d.wealth.savings
            checks += HealthCheck("Tienes un colchón de 3 meses", "Tu ahorro (${fmt(cushion)}) cubre ${"%.1f".format(java.util.Locale.forLanguageTag("es-ES"), cushion / spend)} meses de gastos.", cushion >= spend * 3)
        }
        checks += HealthCheck("Sin deudas pendientes", if (d.wealth.debts > 0) "Debes ${fmt(d.wealth.debts)}." else "No debes nada.", d.wealth.debts <= 0.0)
        val score = if (checks.isEmpty()) 0 else (100.0 * checks.count { it.ok } / checks.size).toInt()

        val actions = mutableListOf<MoneyAction>()
        // Dinero parado en la cuenta del banco (sin interés) por encima de lo que necesitas para el día a día.
        val bank = d.accounts.filter { it.type == AccountType.BANK }
        val idle = bank.filter { it.interestRate <= 0.0 }.sumOf { it.balance } - d.othersHeld - max(spend * 1.5, 300.0)
        if (idle > 300) {
            val best = d.accounts.filter { it.isSavingAccount() && it.interestRate > 0 }.maxOfOrNull { it.interestRate }
            val rate = best?.let { it / 100 } ?: DEFAULT_SAVINGS_RATE
            val where = if (best != null) "tu cuenta de ahorro (al ${"%.2f".format(best)} %)" else "una cuenta de ahorro remunerada (hacia el ${(DEFAULT_SAVINGS_RATE * 100).toInt()} %)"
            actions += MoneyAction(
                ActionArea.RESERVES, "Tienes ${fmt(idle)} parados sin rentar",
                "En el banco hay unos ${fmt(idle)} más de lo que necesitas para mes y medio de gastos. En $where te darían unos ${fmt(idle * rate)} al año, con el mismo acceso.",
                idle * rate, ActionTarget.WEALTH,
            )
        }
        // Fugas: suscripciones, comisiones, compras repetidas y subidas de precio.
        val leaks = InvisibleMoney.find(d, fmt)
        val subs = leaks.filter { it.kind == LeakKind.SUBSCRIPTION }
        if (subs.isNotEmpty()) actions += MoneyAction(
            ActionArea.SUBSCRIPTIONS, "Revisa ${subs.size} ${if (subs.size == 1) "suscripción" else "suscripciones"}",
            "Te cuestan ${fmt(subs.sumOf { it.yearly })} al año: ${subs.take(3).joinToString(", ") { it.name }}${if (subs.size > 3) "…" else ""}. Cancela las que ya no uses.",
            subs.sumOf { it.yearly }, ActionTarget.SUBSCRIPTIONS,
        )
        val fees = leaks.filter { it.kind == LeakKind.FEE }
        if (fees.isNotEmpty()) actions += MoneyAction(
            ActionArea.FEES, "Pagas comisiones al banco",
            "Unos ${fmt(fees.sumOf { it.yearly })} al año en comisiones. Muchas cuentas no cobran mantenimiento: pregunta en tu banco o mira otra.",
            fees.sumOf { it.yearly }, ActionTarget.INSIGHTS,
        )
        leaks.filter { it.kind == LeakKind.PRICE_UP }.take(2).forEach { l ->
            actions += MoneyAction(ActionArea.SUBSCRIPTIONS, "${l.name} ha subido de precio", l.detail, l.yearly, ActionTarget.SUBSCRIPTIONS)
        }
        leaks.filter { it.kind == LeakKind.REPEATED }.take(2).forEach { l ->
            actions += MoneyAction(ActionArea.SPENDING, l.name, l.detail + ". Si lo reduces a la mitad, te ahorras lo que pone.", l.yearly / 2, ActionTarget.INSIGHTS)
        }
        // Comida a domicilio.
        val month = d.spending.filter { it.epochDay >= d.today.minusDays(30).toEpochDay() }
        val delivery = month.filter { e -> Classifier.normalize(e.note).let { n -> DELIVERY.any { it in n } } }.sumOf { it.amount }
        if (delivery >= 20) actions += MoneyAction(
            ActionArea.SPENDING, "Pedir comida te cuesta ${fmt(delivery)} al mes",
            "Son ${fmt(delivery * 12)} al año. Pidiendo la mitad de veces te ahorrarías unos ${fmt(delivery * 6)}.",
            delivery * 6, ActionTarget.LIMITS,
        )
        // Categorías que este mes van muy por encima de lo habitual.
        if (d.closedMonths(3).isNotEmpty()) {
            val day = d.today.dayOfMonth.coerceAtLeast(5); val len = d.thisMonth.lengthOfMonth()
            byTag(d.spendingIn(d.thisMonth).filter { !Budgeting.isFixed(it, d.bills) }).forEach { (tag, now) ->
                val usual = tagMonthly(d, tag); val projected = now / day * len
                if (usual > 0 && projected > usual * 1.3 && projected - usual > 40) actions += MoneyAction(
                    ActionArea.SPENDING, "${tag.label} va muy por encima de lo normal",
                    "A este ritmo acabarás el mes en ${fmt(projected)}; sueles gastar ${fmt(usual)}. Frenar ahora te ahorra unos ${fmt(projected - usual)} este mes.",
                    projected - usual, ActionTarget.LIMITS,
                )
            }
        }
        // Vivienda alta: aviso sin euros.
        if (income > 0) {
            val home = tagMonthly(d, SpendTag.HOME)
            if (home / income > 0.35) actions += MoneyAction(
                ActionArea.HOUSING, "La vivienda se lleva el ${pct(home / income)}",
                "Lo sano es no pasar del 30 %. No es fácil de cambiar, pero tenlo en cuenta si te mudas o renuevas el contrato.",
                0.0, ActionTarget.NONE,
            )
        }
        return ActionPlan(score, checks, actions.sortedByDescending { it.yearly })
    }

    private fun com.caudal.finanzas.data.Account.isSavingAccount() =
        type == AccountType.BANK_SAVINGS || type == AccountType.FUND || type == AccountType.HOME_SAVINGS
}

// ---------- Presupuesto sugerido ----------

data class SuggestedLimit(val tag: SpendTag, val usual: Double, val suggested: Double)

object SuggestedBudget {
    /**
     * Un límite por categoría a partir de tus últimos 6 meses cerrados: la mediana de cada mes, redondeada a 10 €,
     * y un 10 % menos en lo que no es necesario (para que el presupuesto ya lleve ahorro dentro). Sin fijos.
     */
    fun of(d: FinanceData): List<SuggestedLimit> {
        val months = d.closedMonths(6)
        if (months.isEmpty()) return emptyList()
        val perTag = SpendTag.entries.filter { it != SpendTag.OTHER && it != SpendTag.HOME && it != SpendTag.SUBSCRIPTIONS }.mapNotNull { tag ->
            val values = months.map { m -> d.spendingIn(m).filter { it.spendTag() == tag && !Budgeting.isFixed(it, d.bills) }.sumOf { it.amount } }.sorted()
            val median = if (values.size % 2 == 1) values[values.size / 2] else (values[values.size / 2 - 1] + values[values.size / 2]) / 2
            if (median < 15) null else {
                val target = if (tag.need) median else median * 0.9
                SuggestedLimit(tag, median, ceil(target / 10) * 10)
            }
        }
        return perTag.sortedByDescending { it.usual }
    }
}

// ---------- Últimos 6 meses ----------

data class MonthFlow(val month: YearMonth, val income: Double, val spent: Double) { val left get() = income - spent }

object CashFlowHistory {
    /** Del más antiguo al actual: lo que entró, lo que salió y lo que sobró cada mes. */
    fun of(d: FinanceData, n: Int = 6): List<MonthFlow> {
        val first = d.firstMonth ?: return emptyList()
        return (n - 1 downTo 0).map { d.thisMonth.minusMonths(it.toLong()) }.filter { !it.isBefore(first) }
            .map { MonthFlow(it, d.incomes.filter { i -> !i.notMine && d.inMonth(i.epochDay, it) }.sumOf { i -> i.amount }, d.spentIn(it)) }
    }
}

// ---------- Resumen de la semana ----------

data class WeekRecap(
    val spent: Double, val previous: Double, val received: Double, val noSpendDays: Int,
    val topTag: SpendTag?, val topTagAmount: Double, val biggest: com.caudal.finanzas.data.Expense?,
) {
    val change get() = if (previous > 0) (spent - previous) / previous else null
}

object WeekRecaps {
    /** Los últimos 7 días (hasta hoy) frente a los 7 anteriores. Sin alquiler ni fijos. */
    fun of(d: FinanceData): WeekRecap {
        val end = d.today.toEpochDay(); val start = end - 6
        val variable = d.spending.filter { !Budgeting.isFixed(it, d.bills) }
        val week = variable.filter { it.epochDay in start..end }
        val prev = variable.filter { it.epochDay in (start - 7)..(start - 1) }
        val top = byTag(week).firstOrNull()
        val byDay = week.groupBy { it.epochDay }
        return WeekRecap(
            week.sumOf { it.amount }, prev.sumOf { it.amount },
            d.incomes.filter { !it.notMine && it.epochDay in start..end }.sumOf { it.amount },
            (start..end).count { byDay[it].isNullOrEmpty() },
            top?.first, top?.second ?: 0.0, week.maxByOrNull { it.amount },
        )
    }

    /** El aviso del domingo por la tarde. */
    fun reminder(d: FinanceData, fmt: (Double) -> String): Reminder {
        val r = of(d)
        val title = "Tu semana: ${fmt(r.spent)} gastados"
        val parts = mutableListOf<String>()
        r.change?.let { c -> parts += if (c <= 0) "${(-c * 100).toInt()} % menos que la semana anterior." else "${(c * 100).toInt()} % más que la semana anterior." }
        r.topTag?.let { parts += "Donde más: ${it.label} (${fmt(r.topTagAmount)})." }
        if (r.noSpendDays > 0) parts += "${r.noSpendDays} ${if (r.noSpendDays == 1) "día" else "días"} sin gastar."
        return Reminder("week-${d.today.toEpochDay()}", title, parts.joinToString(" "))
    }
}
