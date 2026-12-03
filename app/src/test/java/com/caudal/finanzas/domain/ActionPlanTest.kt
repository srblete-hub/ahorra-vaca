package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Account
import com.caudal.finanzas.data.AccountType
import com.caudal.finanzas.data.Category
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.data.Income
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ActionPlanTest {
    private val today = LocalDate.of(2026, 12, 15)
    private fun day(d: LocalDate) = d.toEpochDay()

    /** 6 meses: cobra 2.000 €, gasta 1.200 € (600 de alquiler, 300 de súper, 200 de bares, 100 de Glovo). */
    private fun data(bank: Double = 8000.0, savings: Double = 1000.0): FinanceData {
        val expenses = mutableListOf<Expense>(); val incomes = mutableListOf<Income>()
        var id = 1L
        for (m in 1..6) {
            val start = today.minusMonths(m.toLong()).withDayOfMonth(1)
            incomes += Income(id++, null, 2000.0, "Nómina", day(start.plusDays(1)), 1)
            expenses += Expense(id++, 1, 600.0, "Alquiler piso", day(start.plusDays(2)))
            expenses += Expense(id++, 1, 300.0, "Mercadona", day(start.plusDays(5)))
            expenses += Expense(id++, 1, 200.0, "Bar Manolo cervezas", day(start.plusDays(10)))
            expenses += Expense(id++, 1, 100.0, "Glovo pedido", day(start.plusDays(12)))
        }
        expenses += Expense(id++, 1, 60.0, "Glovo pedido", day(today.minusDays(3)))
        return FinanceData(
            today,
            listOf(Account(1, "Santander", AccountType.BANK, bank), Account(2, "Ahorro", AccountType.BANK_SAVINGS, savings, interestRate = 3.0)),
            emptyList(), emptyList(), listOf(Category(1, "Gastos", 70.0)), expenses, incomes, emptyList(), emptyList(), emptyList(),
        )
    }

    @Test fun checksAndScore() {
        val plan = ActionPlanner.of(data(), emptyMap()) { "%.2f €".format(it) }
        val byTitle = plan.checks.associateBy { it.title }
        assertTrue(byTitle["Ahorras más del 10 % de lo que entra"]!!.ok) // 40 %
        assertTrue(byTitle["Gastas menos de lo que entra"]!!.ok)
        assertTrue(byTitle["La vivienda, por debajo del 30 %"]!!.ok) // 600 / 2000 = 30 %
        assertEquals(false, byTitle["Tienes límites por categoría"]!!.ok)
        assertEquals(false, byTitle["Tienes un colchón de 3 meses"]!!.ok) // 1.000 € < 3 × 1.200 €
        assertEquals((100.0 * plan.passed / plan.checks.size).toInt(), plan.score)
    }

    @Test fun idleCashInTheBankIsAnActionAtYourSavingsRate() {
        val plan = ActionPlanner.of(data(bank = 8000.0), emptyMap()) { "%.2f €".format(it) }
        val idle = plan.actions.first { it.area == ActionArea.RESERVES }
        // 8.000 − 1,5 × 1.200 (gasto medio) = 6.200 € parados; al 3 % de tu cuenta de ahorro = 186 € al año.
        assertEquals(186.0, idle.yearly, 0.5)
        assertTrue(ActionPlanner.of(data(bank = 1500.0), emptyMap()) { "" }.actions.none { it.area == ActionArea.RESERVES })
    }

    @Test fun deliveryIsAnAction() {
        val plan = ActionPlanner.of(data(), emptyMap()) { "%.2f €".format(it) }
        assertTrue(plan.actions.any { it.title.startsWith("Pedir comida") })
        assertTrue(plan.actions.zipWithNext().all { (a, b) -> a.yearly >= b.yearly }) // ordenadas de más a menos
    }

    @Test fun suggestedBudgetUsesTheMedianAndTrimsWhatIsNotNeeded() {
        val s = SuggestedBudget.of(data()).associateBy { it.tag }
        assertEquals(300.0, s[SpendTag.SUPER]!!.suggested, 0.01) // necesario: igual
        assertEquals(270.0, s[SpendTag.FOOD]!!.suggested, 0.01) // bares + Glovo 300 → −10 %
        assertTrue(SpendTag.HOME !in s) // el alquiler no lleva límite
    }

    @Test fun cashFlowHistoryHasSixMonths() {
        val f = CashFlowHistory.of(data())
        assertEquals(6, f.size)
        assertEquals(800.0, f.first().left, 0.01)
        assertEquals(today.withDayOfMonth(1).let { java.time.YearMonth.from(it) }, f.last().month)
    }

    @Test fun forecastGrowsAndEventsChangeIt() {
        val base = ForecastInput(10000.0, 2000.0, 2000.0, 1500.0, emptyList(), years = 30, target = 100000.0)
        val r = Forecaster.run(base)
        assertTrue(r.p10.last() <= r.p50.last() && r.p50.last() <= r.p90.last())
        assertTrue(r.p50.last() > 10000.0 + 500.0 * 12 * 30) // ahorra 500 €/mes durante 30 años y algo rinde
        val withHome = Forecaster.run(base.copy(events = listOf(LifeEvent(LifeEventKind.HOME, 5, 40000.0))))
        assertTrue(withHome.p50.last() < r.p50.last())
        assertTrue(withHome.successProbability <= r.successProbability)
        // Los hitos se guardan y se leen igual.
        val ev = listOf(LifeEvent(LifeEventKind.CHILD, 2, 400.0), LifeEvent(LifeEventKind.RETIRE, 30, 1200.0))
        assertEquals(ev, LifeEvent.parseAll(LifeEvent.encodeAll(ev)))
    }

    @Test fun weekRecapComparesWithThePreviousWeek() {
        val r = WeekRecaps.of(data())
        assertEquals(60.0, r.spent, 0.01)
        assertEquals(SpendTag.FOOD, r.topTag)
    }
}
