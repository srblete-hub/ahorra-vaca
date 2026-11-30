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

class OthersAndSearchTest {
    private val today = LocalDate.of(2026, 11, 30)
    private val cats = listOf(Category(1, "Necesidades", 50.0), Category(2, "Ocio", 30.0))

    @Test fun othersMoneyIsHeldUntilSpentForThem() {
        val got = Income(1, null, 70.0, "Camisetas Juanpa", today.minusDays(2).toEpochDay(), 1, notMine = true)
        val mine = Income(2, null, 1650.0, "Nómina", today.minusDays(20).toEpochDay(), 1)
        assertEquals(70.0, OthersMoney.held(emptyList(), listOf(got, mine)), 0.001)
        val bought = Expense(1, 2, 45.0, "Camisetas", today.toEpochDay(), notMine = true)
        assertEquals(25.0, OthersMoney.held(listOf(bought), listOf(got)), 0.001)
        // No entra en tus números.
        assertEquals(1, OthersMoney.mineIncomes(listOf(got, mine)).size)
        assertTrue(OthersMoney.mine(listOf(bought)).isEmpty())
        assertEquals(listOf("Camisetas Juanpa"), OthersMoney.what(listOf(got)))
    }

    private fun data(e: List<Expense>) = FinanceData(today, listOf(Account(1, "Santander", AccountType.BANK, 900.0)), emptyList(), emptyList(), cats, e, emptyList(), emptyList(), emptyList(), emptyList())

    @Test fun searchFindsFuelEvenIfMislabelled() {
        var id = 1L
        val e = listOf(
            Expense(id++, 2, 30.0, "BALLENOIL GETAFE", today.toEpochDay(), tag = "OTHER"), // mal etiquetado
            Expense(id++, 1, 40.0, "Repsol", today.minusMonths(1).toEpochDay()),
            Expense(id++, 2, 9.5, "Cinesa Diagonal", today.toEpochDay()),
            Expense(id++, 2, 6.0, "Bar Pepe", today.toEpochDay()),
        )
        val fuel = SpendSearch.of(data(e), SpendSearch.topicFor("gasolina"))
        assertEquals(2, fuel.count)
        assertEquals(30.0, fuel.thisMonth, 0.001)
        assertEquals(70.0, fuel.total, 0.001)
        val cine = SpendSearch.of(data(e), SpendSearch.topicFor("Cine"))
        assertEquals(9.5, cine.total, 0.001)
        // Búsqueda libre por texto.
        assertEquals(6.0, SpendSearch.of(data(e), SpendSearch.topicFor("Pepe")).total, 0.001)
    }
}
