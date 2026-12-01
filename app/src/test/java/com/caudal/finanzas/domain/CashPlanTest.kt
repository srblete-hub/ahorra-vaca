package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Account
import com.caudal.finanzas.data.AccountType
import com.caudal.finanzas.data.Category
import com.caudal.finanzas.data.Income
import com.caudal.finanzas.data.IncomeSource
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CashPlanTest {
    /** El caso de Pablo: 292,63 € el 30 de noviembre, nómina el 2, colchón de 150 € y un YouTube del 22 que no se apuntó. */
    @Test fun incomeWhoseWindowPassedIsNotCountedAsComing() {
        val today = LocalDate.of(2026, 11, 30)
        val sources = listOf(
            IncomeSource(1, "Nómina", false, 1650.0, 2, 2, accountId = 1),
            IncomeSource(2, "YouTube", true, 400.0, 22, 22, accountId = 1),
        )
        // La nómina de noviembre ya entró (el 2).
        val incomes = listOf(Income(1, 1, 1650.0, "Nómina", LocalDate.of(2026, 11, 2).toEpochDay(), 1))
        val d = FinanceData(
            today, listOf(Account(1, "Santander", AccountType.BANK, 292.63)), emptyList(), emptyList(),
            listOf(Category(1, "Necesidades", 50.0)), emptyList(), incomes, sources, emptyList(), emptyList(),
        )
        val c = CashPlanner.of(d, 150.0)!!
        assertEquals(LocalDate.of(2026, 12, 2), c.payday)
        assertEquals(2, c.days)
        // (292,63 − 150) / 2 = 71,31 € al día; antes salían 217,76 € porque contaba el YouTube como si fuera a entrar hoy.
        assertEquals(71.315, c.perDayBefore, 0.01)
    }

    @Test fun googleIrelandIsTheYouTubePay() {
        val d22 = LocalDate.of(2026, 11, 22)
        assertEquals(true, YouTubeIncome.matches("TRANSFERENCIA DE GOOGLE IRELAND LIMITED", 312.45, d22))
        assertEquals(false, YouTubeIncome.matches("GOOGLE IRELAND LIMITED", 4.99, d22)) // poco: una devolución de Google Play
        assertEquals(false, YouTubeIncome.matches("GOOGLE IRELAND LIMITED", 312.45, LocalDate.of(2026, 11, 10))) // fuera del 21 al 24
        val sources = listOf(IncomeSource(1, "Nómina", false, 1650.0, 2, 2), IncomeSource(2, "YouTube", true, 400.0, 22, 22))
        assertEquals(2L, YouTubeIncome.source(sources)!!.id)
    }
}
