package com.caudal.finanzas.domain

import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/** Momentos de la vida que cambian tu dinero. */
enum class LifeEventKind(val label: String, val amountLabel: String, val oneOff: Boolean) {
    HOME("Comprar casa", "Entrada y gastos de compra", true),
    CHILD("Tener un hijo", "Lo que cuesta al mes", false),
    JOB("Cambiar de trabajo", "Cuánto más (o menos) cobrarás al mes", false),
    CAR("Comprar coche", "Lo que pagas al contado", true),
    WINDFALL("Dinero extra", "Herencia, premio, venta…", true),
    RETIRE("Jubilarme", "Pensión que esperas al mes", false),
    CUSTOM_IN("Ingreso extra al mes", "Cuánto entra de más al mes", false),
    CUSTOM_OUT("Gasto extra al mes", "Cuánto sale de más al mes (alquiler nuevo, préstamo…)", false),
}

/**
 * Un hito: en qué año desde hoy (0 = este año), el importe que pide (ver [LifeEventKind.amountLabel])
 * y, para los mensuales, cuántos años dura ([years] = 0, para siempre).
 */
data class LifeEvent(val kind: LifeEventKind, val year: Int, val amount: Double, val years: Int = 0) {
    fun encode() = "${kind.name}|$year|$amount|$years"
    /** ¿Está activo ese año? */
    fun activeIn(y: Int) = y >= year && (years <= 0 || y < year + years)

    companion object {
        fun parseAll(raw: String): List<LifeEvent> = raw.split(';').mapNotNull { p ->
            val f = p.split('|')
            if (f.size !in 3..4) return@mapNotNull null
            val kind = runCatching { LifeEventKind.valueOf(f[0]) }.getOrNull() ?: return@mapNotNull null
            LifeEvent(kind, f[1].toIntOrNull() ?: return@mapNotNull null, f[2].toDoubleOrNull() ?: return@mapNotNull null, f.getOrNull(3)?.toIntOrNull() ?: 0)
        }
        fun encodeAll(list: List<LifeEvent>) = list.joinToString(";") { it.encode() }
    }
}

data class ForecastInput(
    /** Patrimonio de hoy y la parte que está invertida (lo demás crece como ahorro). */
    val netWorth: Double,
    val invested: Double,
    val monthlyIncome: Double,
    val monthlySpend: Double,
    val events: List<LifeEvent>,
    val years: Int = 30,
    /** Meta de patrimonio (0 = sin meta: el éxito es no quedarse en negativo). */
    val target: Double = 0.0,
)

data class ForecastResult(val p10: List<Double>, val p50: List<Double>, val p90: List<Double>, val successProbability: Double) {
    val years get() = p50.size - 1
}

/**
 * Proyección del patrimonio año a año con 1.000 futuros posibles (Monte Carlo). Supuestos fijos y prudentes:
 * lo invertido rinde de media un 5 % al año con altibajos (desviación del 15 %) y lo ahorrado un 2 %; sin inflación
 * (importes de hoy). Cada año se suma lo que sobra (lo que entra menos lo que sale) con los hitos que toquen.
 * No es una recomendación ni una garantía: es para ver cómo cambian las cosas con cada decisión.
 */
object Forecaster {
    const val INVEST_MEAN = 0.05
    const val INVEST_SD = 0.15
    const val SAVINGS_RATE = 0.02
    /** Inflación para enseñar los importes "del futuro" (los cálculos van en euros de hoy). */
    const val INFLATION = 0.03

    /** Un importe en euros de hoy, pasado a euros de dentro de [years] años con un 3 % de inflación. */
    fun nominal(todayEuros: Double, years: Int) = todayEuros * Math.pow(1 + INFLATION, years.toDouble())

    /** Lo que sobra ese año, con los hitos ya aplicados. */
    fun yearFlow(input: ForecastInput, year: Int): Double {
        var income = input.monthlyIncome
        var spend = input.monthlySpend
        var oneOff = 0.0
        input.events.forEach { e ->
            when (e.kind) {
                LifeEventKind.CHILD -> if (e.activeIn(year)) spend += e.amount
                LifeEventKind.JOB -> if (year >= e.year) income += e.amount
                LifeEventKind.CUSTOM_IN -> if (e.activeIn(year)) income += e.amount
                LifeEventKind.CUSTOM_OUT -> if (e.activeIn(year)) spend += e.amount
                LifeEventKind.RETIRE -> if (year >= e.year) income = e.amount
                LifeEventKind.HOME, LifeEventKind.CAR -> if (year == e.year) oneOff -= e.amount
                LifeEventKind.WINDFALL -> if (year == e.year) oneOff += e.amount
            }
        }
        return (income - spend) * 12 + oneOff
    }

    fun run(input: ForecastInput, runs: Int = 1000, seed: Int = 7): ForecastResult {
        val rnd = Random(seed)
        val share = if (input.netWorth > 0) (input.invested / input.netWorth).coerceIn(0.0, 1.0) else 0.0
        val paths = Array(runs) { DoubleArray(input.years + 1) }
        var success = 0
        repeat(runs) { r ->
            var w = input.netWorth
            var ok = true
            paths[r][0] = w
            for (y in 1..input.years) {
                val ret = if (w > 0) share * (INVEST_MEAN + INVEST_SD * gauss(rnd)) + (1 - share) * SAVINGS_RATE else 0.0
                w = w * (1 + ret) + yearFlow(input, y - 1)
                if (w < 0) ok = false
                paths[r][y] = w
            }
            if (ok && (input.target <= 0 || w >= input.target)) success++
        }
        fun pct(q: Double) = (0..input.years).map { y -> paths.map { it[y] }.sorted()[((runs - 1) * q).toInt()] }
        return ForecastResult(pct(0.1), pct(0.5), pct(0.9), success.toDouble() / runs)
    }

    private fun gauss(r: Random): Double {
        val u1 = max(r.nextDouble(), 1e-12); val u2 = r.nextDouble()
        return sqrt(-2 * ln(u1)) * cos(2 * Math.PI * u2)
    }
}
