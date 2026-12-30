package com.caudal.finanzas.domain

import java.time.LocalDate

// ---------- Racha de entradas ----------

/** Días seguidos que has entrado a mirar tus cuentas. */
data class VisitStreak(val current: Int, val record: Int, val days: Set<Long>, val nextGoal: Int?, val nextReward: Int?)

object Visits {
    /** Metas de racha y los litros de leche que da cada una. */
    val GOALS = listOf(3 to 1, 7 to 3, 14 to 5, 30 to 10, 60 to 15, 100 to 25, 180 to 40, 365 to 80)

    fun parse(raw: String): Set<Long> = raw.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()

    /** Añade hoy y guarda solo los últimos 400 días. */
    fun add(raw: String, today: Long): String = (parse(raw) + today).filter { it > today - 400 }.sorted().joinToString(",")

    fun of(days: Set<Long>, today: Long): VisitStreak {
        // Si hoy aún no has entrado, la racha sigue viva desde ayer.
        var day = if (today in days) today else today - 1
        var current = 0
        while (day in days) { current++; day-- }
        var record = 0; var run = 0; var prev: Long? = null
        for (d in days.sorted()) { run = if (prev != null && d == prev + 1) run + 1 else 1; record = maxOf(record, run); prev = d }
        val next = GOALS.firstOrNull { it.first > current }
        return VisitStreak(current, maxOf(record, current), days, next?.first, next?.second)
    }
}

// ---------- Leche ----------

/** Litros de leche: lo ganado con retos, logros y metas de racha, menos lo gastado en la tienda y en dar de comer a la vaca. */
data class MilkWallet(val fromChallenges: Int, val fromAchievements: Int, val fromStreaks: Int, val spent: Int, val fromLessons: Int = 0) {
    val earned get() = fromChallenges + fromAchievements + fromStreaks + fromLessons
    val balance get() = maxOf(0, earned - spent)
}

object Milk {
    /** Cada logro conseguido da 2 litros. */
    const val PER_ACHIEVEMENT = 2

    fun wallet(challengeLitres: Int, achievementsUnlocked: Int, visitRecord: Int, spent: Int, lessonLitres: Int = 0) = MilkWallet(
        challengeLitres, achievementsUnlocked * PER_ACHIEVEMENT,
        Visits.GOALS.filter { visitRecord >= it.first }.sumOf { it.second }, spent, lessonLitres,
    )
}

// ---------- La vaca (tamagotchi) ----------

enum class PetState(val label: String) { HAPPY("Feliz"), OK("Tranquila"), LOW("Pachucha"), WEAK("Muy débil"), FAINTED("Desmayada") }

object VacaPet {
    const val MAX = 100
    /** Salud al empezar. */
    const val START = 80
    /** Un día sin entrar a la app. */
    const val MISSED_DAY = 12
    /** Un día que te pasaste de lo que te tocaba gastar. */
    const val OVER_DAY = 8
    /** Un día bueno (entraste y no te pasaste). */
    const val GOOD_DAY = 2
    /** Lo que recupera cada litro de leche. */
    const val PER_LITRE = 5

    fun state(health: Int): PetState = when {
        health <= 0 -> PetState.FAINTED
        health < 15 -> PetState.WEAK
        health < 40 -> PetState.LOW
        health < 70 -> PetState.OK
        else -> PetState.HAPPY
    }

    /**
     * Pasa los días cerrados desde [lastDay] hasta ayer: resta por cada día sin entrar o en el que te pasaste,
     * suma un poco por los días buenos. Devuelve la salud nueva y el último día ya contado (ayer).
     * [lastDay] = 0 → la vaca acaba de llegar: empieza hoy.
     */
    fun advance(health: Int, lastDay: Long, today: Long, visits: Set<Long>, mark: (Long) -> DayMark?): Pair<Int, Long> {
        if (lastDay <= 0) return health to today - 1
        var h = health
        for (d in (lastDay + 1) until today) {
            val visited = d in visits
            if (!visited) h -= MISSED_DAY
            when (mark(d)) {
                DayMark.OVER -> h -= OVER_DAY
                DayMark.OK, DayMark.NO_SPEND -> if (visited) h += GOOD_DAY
                else -> {}
            }
            h = h.coerceIn(0, MAX)
        }
        return h to maxOf(lastDay, today - 1)
    }

    /** Salud con la que se levanta al revivirla. */
    const val REVIVE_TO = 30

    /** Litros para revivirla (dejarla en [REVIVE_TO]); 0 si no está por debajo. */
    fun litresToRevive(health: Int) = if (health >= REVIVE_TO) 0 else (REVIVE_TO - health + PER_LITRE - 1) / PER_LITRE

    /** Litros que hacen falta para dejarla al máximo. */
    fun litresToFull(health: Int) = (MAX - health + PER_LITRE - 1) / PER_LITRE

    /** Darle [litres] de leche (sin pasar de 100). */
    fun feed(health: Int, litres: Int) = (health + litres * PER_LITRE).coerceIn(0, MAX)
}

// ---------- Tienda de leche ----------

enum class ShopKind { ICON, STYLE }

/** Algo que se canjea por leche: un icono para la pantalla del móvil o un estilo para la app. */
data class ShopItem(val id: String, val kind: ShopKind, val name: String, val description: String, val price: Int, val color: Long, val color2: Long = color)

object Shop {
    const val DEFAULT_ICON = "icon_clasico"
    const val DEFAULT_STYLE = "style_pop"

    val ITEMS = listOf(
        ShopItem(DEFAULT_ICON, ShopKind.ICON, "Clásico", "El de siempre, verde prado", 0, 0xFF0B2E1D),
        ShopItem("icon_lima", ShopKind.ICON, "Lima", "Fondo lima muy vivo", 10, 0xFFA8F06A),
        ShopItem("icon_chicle", ShopKind.ICON, "Chicle", "Rosa chicle", 10, 0xFFFF7FC4),
        ShopItem("icon_azul", ShopKind.ICON, "Eléctrico", "Azul eléctrico", 15, 0xFF1D63E0),
        ShopItem("icon_noche", ShopKind.ICON, "Medianoche", "Negro total", 15, 0xFF141414),
        ShopItem("icon_oro", ShopKind.ICON, "Vaca de oro", "Para los que ahorran en serio", 40, 0xFFF2B705),
        ShopItem(DEFAULT_STYLE, ShopKind.STYLE, "Cielo", "Claro, con cielo azul y la vaca en 3D (el de por defecto)", 0, 0xFF53CBFB, 0xFF0091EB),
        ShopItem("style_origin", ShopKind.STYLE, "Medianoche", "Casi negro con letra serif, el estilo de antes", 0, 0xFF0A0A0B, 0xFF4F8CFF),
        ShopItem("style_lavanda", ShopKind.STYLE, "Lavanda", "Blanco y lavanda, en claro", 0, 0xFFFFFFFF, 0xFF7B6CF6),
        ShopItem("style_prado", ShopKind.STYLE, "Prado", "Crema y verde, el estilo de antes", 15, 0xFFF6F1E6, 0xFF2E6B3F),
        ShopItem("style_chicle", ShopKind.STYLE, "Chicle", "Todo en rosa", 20, 0xFFFFF0F7, 0xFFE0356F),
        ShopItem("style_limon", ShopKind.STYLE, "Limón", "Amarillo de verano", 20, 0xFFFFFBE0, 0xFF141414),
        ShopItem("style_noche", ShopKind.STYLE, "Noche", "Oscuro siempre, aunque el móvil vaya en claro", 25, 0xFF111111, 0xFFA8F06A),
    )

    fun byId(id: String) = ITEMS.firstOrNull { it.id == id }
    fun owns(owned: Set<String>, item: ShopItem) = item.price == 0 || item.id in owned
}

// ---------- Frase del día ----------

object DailyPhrase {
    /** Una frase distinta cada día, siempre la misma durante todo el día. */
    fun of(day: LocalDate): String = HomePhrases.ALL[Math.floorMod(day.toEpochDay() * 7919L, HomePhrases.ALL.size.toLong()).toInt()]
}
