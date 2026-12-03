package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Account
import com.caudal.finanzas.data.AccountType
import com.caudal.finanzas.data.Category
import com.caudal.finanzas.data.Expense
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OriginToolsTest {
    @After fun reset() { SpendRules.all = emptyList(); HiddenAccounts.ids = emptySet() }

    @Test fun rulesWinOverTheGuessAndCanHide() {
        val e = Expense(1, 1, 12.0, "PAGO BIZUM A MAMA", LocalDate.of(2026, 12, 1).toEpochDay())
        val rules = listOf(SpendRule("bizum a mama", SpendTag.GIFTS, false), SpendRule("traspaso propio", null, true))
        assertEquals(rules, SpendRules.parse(SpendRules.encode(rules)))
        SpendRules.all = rules
        assertEquals(SpendTag.GIFTS, e.spendTag())
        assertTrue(SpendRules.hides(e.copy(note = "Traspaso propio a ahorro")))
        assertEquals(false, SpendRules.hides(e))
    }

    @Test fun rolloverAddsWhatWasLeftLastMonth() {
        val today = LocalDate.of(2026, 12, 10)
        val nov = LocalDate.of(2026, 11, 5).toEpochDay()
        val d = FinanceData(
            today, listOf(Account(1, "Banco", AccountType.BANK, 1000.0)), emptyList(), emptyList(), listOf(Category(1, "Gastos", 70.0)),
            listOf(Expense(1, 1, 80.0, "Zara", nov, tag = SpendTag.CLOTHES.name)), emptyList(), emptyList(), emptyList(), emptyList(),
        )
        val out = Rollover.apply(d, mapOf(SpendTag.CLOTHES to TagLimit(100.0, weekly = false), SpendTag.FOOD to TagLimit(50.0, weekly = false)), setOf(SpendTag.CLOTHES))
        assertEquals(120.0, out.getValue(SpendTag.CLOTHES).monthly, 0.01) // sobraron 20
        assertEquals(50.0, out.getValue(SpendTag.FOOD).monthly, 0.01) // sin arrastre
    }

    @Test fun cancelLinksForKnownSubscriptions() {
        assertNotNull(CancelLinks.url("NETFLIX.COM"))
        assertNotNull(CancelLinks.url("Spotify Premium"))
        assertNull(CancelLinks.url("Gimnasio del barrio"))
    }

    @Test fun inboxKeepsTheNewestFirst() {
        var raw = ""
        raw = Notices.add(raw, Notice(1, "Primero", "a"))
        raw = Notices.add(raw, Notice(2, "Segundo", "b"))
        assertEquals(listOf("Segundo", "Primero"), Notices.parse(raw).map { it.title })
        repeat(80) { raw = Notices.add(raw, Notice(it.toLong(), "n$it", "")) }
        assertEquals(60, Notices.parse(raw).size)
    }

    @Test fun lessonsGiveMilk() {
        assertTrue(Lessons.ALL.size >= 8)
        assertTrue(Lessons.ALL.all { it.correct in it.options.indices })
        assertEquals(2, Lessons.litres(setOf("colchon", "inflacion", "no-existe")))
        assertEquals(36, Milk.wallet(10, 10, 0, 0, lessonLitres = 6).earned) // 10 + 20 + 0 + 6
    }

    @Test fun assetsCountInNetWorthButNotAsCash() {
        val w = Wealth.of(
            listOf(Account(1, "Banco", AccountType.BANK, 1000.0), Account(2, "Piso", AccountType.PROPERTY, 150000.0), Account(3, "Hipoteca", AccountType.DEBT, 90000.0)),
            emptyList(), emptyList(),
        )
        assertEquals(1000.0, w.available, 0.01)
        assertEquals(150000.0, w.assets, 0.01)
        assertEquals(61000.0, w.total, 0.01)
        HiddenAccounts.ids = setOf(2L)
        assertEquals(-89000.0, Wealth.of(listOf(Account(1, "Banco", AccountType.BANK, 1000.0), Account(2, "Piso", AccountType.PROPERTY, 150000.0), Account(3, "Hipoteca", AccountType.DEBT, 90000.0)), emptyList(), emptyList()).total, 0.01)
    }

    @Test fun lifeEventsWithADuration() {
        val e = LifeEvent(LifeEventKind.CUSTOM_OUT, 2, 300.0, years = 3)
        assertEquals(listOf(false, false, true, true, true, false), (0..5).map { e.activeIn(it) })
        val base = ForecastInput(0.0, 0.0, 1000.0, 500.0, listOf(e))
        assertEquals(500.0 * 12, Forecaster.yearFlow(base, 1), 0.01)
        assertEquals(200.0 * 12, Forecaster.yearFlow(base, 3), 0.01)
        assertEquals(listOf(e), LifeEvent.parseAll(LifeEvent.encodeAll(listOf(e))))
        assertEquals(LifeEvent(LifeEventKind.HOME, 1, 5.0), LifeEvent.parseAll("HOME|1|5.0").single()) // formato antiguo
    }

    @Test fun reviewQueueOnlyAfterStarting() {
        val list = listOf(Expense(1, 1, 5.0, "a", 0, createdAt = 100), Expense(2, 1, 5.0, "b", 0, createdAt = 300))
        assertTrue(ReviewQueue.pending(list, 0).isEmpty())
        assertEquals(listOf(2L), ReviewQueue.pending(list, 200).map { it.id })
    }
}
