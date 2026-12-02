package com.caudal.finanzas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VacaLifeTest {
    private val today = LocalDate.of(2026, 12, 1).toEpochDay()

    @Test fun streakCountsConsecutiveVisitsAndSurvivesUntilYouOpenToday() {
        val days = setOf(today - 1, today - 2, today - 3, today - 6, today - 7)
        val s = Visits.of(days, today)
        assertEquals(3, s.current) // hoy aún no has entrado: sigue viva desde ayer
        assertEquals(3, s.record)
        assertEquals(4, Visits.of(days + today, today).current)
        assertEquals(0, Visits.of(setOf(today - 2), today).current)
        assertEquals(7, s.nextGoal)
    }

    @Test fun visitsKeepOnlyTheLast400Days() {
        val raw = Visits.add("${today - 500},${today - 1}", today)
        assertEquals(setOf(today - 1, today), Visits.parse(raw))
    }

    @Test fun milkAddsChallengesAchievementsAndStreakGoals() {
        val w = Milk.wallet(challengeLitres = 6, achievementsUnlocked = 3, visitRecord = 14, spent = 10)
        assertEquals(6 + 3 * Milk.PER_ACHIEVEMENT + (1 + 3 + 5), w.earned)
        assertEquals(w.earned - 10, w.balance)
        assertEquals(0, Milk.wallet(0, 0, 0, 50).balance)
    }

    @Test fun cowLosesHealthWhenYouSkipOrOverspendAndMilkHeals() {
        val visits = setOf(today - 3, today - 1)
        // Días cerrados: -3 entraste y bien (+2), -2 no entraste (−12), -1 entraste pero te pasaste (−8).
        val marks = mapOf(today - 3 to DayMark.OK, today - 2 to DayMark.NO_SPEND, today - 1 to DayMark.OVER)
        val (h, last) = VacaPet.advance(80, today - 4, today, visits) { marks[it] }
        assertEquals(80 + 2 - 12 - 8, h)
        assertEquals(today - 1, last)
        assertEquals(PetState.OK, VacaPet.state(h))
        // Una semana sin entrar: se desmaya, pero no baja de 0.
        val (h2, _) = VacaPet.advance(30, today - 8, today, emptySet()) { null }
        assertEquals(0, h2)
        assertEquals(PetState.FAINTED, VacaPet.state(h2))
        assertEquals(20, VacaPet.litresToFull(0))
        assertEquals(6, VacaPet.litresToRevive(0)) // 6 l → 30 de salud: se levanta
        assertEquals(0, VacaPet.litresToRevive(45))
        assertEquals(25, VacaPet.feed(0, 5))
        assertEquals(100, VacaPet.feed(90, 5))
    }

    @Test fun aNewCowStartsTodayWithoutPenalties() {
        assertEquals(VacaPet.START to today - 1, VacaPet.advance(VacaPet.START, 0, today, emptySet()) { DayMark.OVER })
    }

    @Test fun thereAreAtLeast500DifferentPhrasesAndOneChangesEachDay() {
        assertTrue(HomePhrases.ALL.size >= 500)
        assertEquals(HomePhrases.ALL.size, HomePhrases.ALL.toSet().size)
        // Ninguna habla de la hora del día (el saludo es "Hola") y caben en tres líneas.
        assertTrue(HomePhrases.ALL.none { it.contains("Buenos días") || it.contains("Buenas noches") || it.contains("esta mañana") })
        assertTrue(HomePhrases.ALL.all { it.length <= 72 })
        // Un año entero sin repetir frase.
        val year = (0 until 365).map { DailyPhrase.of(LocalDate.of(2027, 1, 1).plusDays(it.toLong())) }
        assertEquals(365, year.toSet().size)
    }

    @Test fun shopHasFreeDefaults() {
        assertEquals(0, Shop.byId(Shop.DEFAULT_ICON)!!.price)
        assertEquals(0, Shop.byId(Shop.DEFAULT_STYLE)!!.price)
        assertTrue(Shop.owns(emptySet(), Shop.byId(Shop.DEFAULT_ICON)!!))
        assertTrue(!Shop.owns(emptySet(), Shop.byId("icon_oro")!!))
    }
}
