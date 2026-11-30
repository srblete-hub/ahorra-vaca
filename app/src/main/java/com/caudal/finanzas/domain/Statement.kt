package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.data.Income
import com.caudal.finanzas.data.Transfer
import com.caudal.finanzas.payments.PaymentParser
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlin.math.abs

/** Una línea del extracto del banco: [amount] negativo = gasto, positivo = ingreso. */
data class StatementRow(val date: LocalDate, val concept: String, val amount: Double, val balance: Double? = null)

/**
 * Lee el extracto que descargas de tu banco (CSV o Excel .xlsx) sin IA: busca la fila de títulos
 * (Fecha, Concepto, Importe, Saldo…) o, si no la hay, deduce las columnas por lo que contienen.
 */
object StatementParser {
    private val DATE = Regex("^(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{2,4})$")
    private val ISO = Regex("^(\\d{4})-(\\d{2})-(\\d{2})")
    private val NUM = Regex("^[-+−]?\\s?[0-9][0-9.,\\s ]*$")

    fun parse(bytes: ByteArray, fileName: String = ""): List<StatementRow> = parseFile(bytes, fileName).rows

    /** Las líneas del extracto y, si lo trae (arriba suele poner "Saldo disponible: …"), el saldo disponible. */
    fun parseFile(bytes: ByteArray, fileName: String = ""): StatementFile {
        val table = table(bytes)
        return StatementFile(fromTable(table), declaredAvailable(table))
    }

    /** "Saldo disponible" escrito en el archivo (no la columna de saldo de cada operación). */
    fun declaredAvailable(table: List<List<String>>): Double? = table.take(40).firstNotNullOfOrNull { row ->
        val i = row.indexOfFirst { norm(it).contains("saldo disponible") || norm(it) == "disponible" }
        if (i < 0) null else {
            // El importe puede ir en la misma celda ("Saldo disponible: 1.234,56 €") o en las siguientes.
            Regex("[-−]?\\d[\\d.,]*").find(row[i].substringAfter(':', ""))?.value?.let(::amount)
                ?: row.drop(i + 1).firstNotNullOfOrNull { c -> amount(c) }
        }
    }

    private fun table(bytes: ByteArray): List<List<String>> {
        if (bytes.isEmpty()) return emptyList()
        val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val table = when {
            isZip -> xlsx(bytes)
            XlsReader.isXls(bytes) -> XlsReader.read(bytes) // Excel antiguo (.xls)
            else -> {
                val text = decode(bytes)
                // Muchos bancos dan una tabla web con extensión .xls.
                if (Regex("<t(able|r)[\\s>]", RegexOption.IGNORE_CASE).containsMatchIn(text)) html(text) else csv(text)
            }
        }
        return table
    }

    /** Tabla HTML (<tr><td>…): lo que exportan algunos bancos como "Excel". */
    fun html(text: String): List<List<String>> =
        Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(text).map { tr ->
            Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(tr.groupValues[1]).map { td ->
                unescape(td.groupValues[1].replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ").replace("&#160;", " ")).replace(Regex("\\s+"), " ").trim()
            }.toList()
        }.filter { it.isNotEmpty() }.toList()

    /** Por qué no se ha podido leer un archivo, en palabras para el usuario. */
    fun diagnose(bytes: ByteArray, fileName: String): String {
        val n = fileName.ifBlank { "el archivo" }
        val head = String(bytes.copyOf(minOf(bytes.size, 512)), Charsets.ISO_8859_1)
        return when {
            bytes.isEmpty() -> "No he podido abrir $n. Prueba a guardarlo primero en el móvil (Descargas) y abrirlo desde el botón + → Importar extracto del banco."
            head.startsWith("%PDF") -> "$n es un PDF. Descarga los movimientos en Excel desde el banco: el PDF no lo leo."
            bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() -> "Es un Excel (.xlsx), pero no encuentro las columnas de fecha e importe en su primera hoja."
            XlsReader.isXls(bytes) -> "Es un Excel antiguo (.xls), pero no encuentro las columnas de fecha e importe en su primera hoja."
            else -> "No reconozco el formato de $n (${bytes.size / 1024} KB). Prueba con el Excel o el CSV que descarga tu banco."
        }
    }

    /** UTF-8, y si no cuadra, Windows-1252 (muchos bancos exportan así). */
    private fun decode(b: ByteArray): String {
        val utf = String(b, Charsets.UTF_8)
        return if ('�' in utf) String(b, charset("windows-1252")) else utf.removePrefix("﻿")
    }

    fun csv(text: String): List<List<String>> {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val sample = lines.take(20).joinToString("\n")
        val sep = listOf(';', '\t', ',').maxByOrNull { c -> sample.count { it == c } } ?: ';'
        return lines.map { line ->
            val out = mutableListOf<String>(); val cur = StringBuilder(); var q = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                when {
                    c == '"' && q && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                    c == '"' -> q = !q
                    c == sep && !q -> { out += cur.toString().trim(); cur.clear() }
                    else -> cur.append(c)
                }
                i++
            }
            out += cur.toString().trim()
            out
        }
    }

    /** Excel .xlsx: es un zip con XML. Se lee la primera hoja con sus textos compartidos. */
    fun xlsx(bytes: ByteArray): List<List<String>> {
        val files = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name == "xl/sharedStrings.xml" || e.name.startsWith("xl/worksheets/sheet")) files[e.name] = z.readBytes().toString(Charsets.UTF_8)
            }
        }
        val shared = Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(files["xl/sharedStrings.xml"].orEmpty())
            .map { si -> Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL).findAll(si.groupValues[1]).joinToString("") { unescape(it.groupValues[1]) } }.toList()
        val sheet = files.keys.filter { it.startsWith("xl/worksheets/sheet") }.minOrNull()?.let { files[it] } ?: return emptyList()
        return Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(sheet).map { row ->
            val cells = sortedMapOf<Int, String>()
            Regex("<c ([^>]*?)(?:/>|>(.*?)</c>)", RegexOption.DOT_MATCHES_ALL).findAll(row.groupValues[1]).forEach { c ->
                val attrs = c.groupValues[1]
                val ref = Regex("r=\"([A-Z]+)\\d+\"").find(attrs)?.groupValues?.get(1) ?: return@forEach
                val col = ref.fold(0) { acc, ch -> acc * 26 + (ch - 'A' + 1) } - 1
                val inner = c.groupValues[2]
                val v = Regex("<v>(.*?)</v>").find(inner)?.groupValues?.get(1)
                    ?: Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL).find(inner)?.groupValues?.get(1)
                cells[col] = when {
                    "t=\"s\"" in attrs -> v?.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                    else -> unescape(v ?: "")
                }
            }
            val max = (cells.keys.maxOrNull() ?: -1)
            (0..max).map { cells[it] ?: "" }
        }.toList()
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")

    fun date(raw: String): LocalDate? {
        val s = raw.trim()
        DATE.find(s)?.let { m ->
            val (d, mo, y) = m.destructured
            val year = y.toInt().let { if (it < 100) 2000 + it else it }
            return runCatching { LocalDate.of(year, mo.toInt(), d.toInt()) }.getOrNull()
        }
        ISO.find(s)?.let { m -> return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull() }
        // Excel guarda las fechas como número de días desde 1899-12-30.
        s.toDoubleOrNull()?.takeIf { it in 30000.0..60000.0 }?.let { return LocalDate.of(1899, 12, 30).plusDays(it.toLong()) }
        return null
    }

    fun amount(raw: String): Double? {
        var s = raw.trim().replace("€", "").replace("EUR", "", ignoreCase = true).replace("−", "-").trim()
        if (s.isEmpty()) return null
        val neg = s.startsWith("-") || (s.startsWith("(") && s.endsWith(")"))
        s = s.trim('-', '+', '(', ')', ' ')
        if (!NUM.matches(s)) return null
        // Excel guarda los números con punto decimal ("-23.45"); un CSV español, con coma ("-23,45").
        val v = if (Regex("^\\d+\\.\\d+$").matches(s)) s.toDoubleOrNull() else PaymentParser.parseNumber(s)
        return v?.let { if (neg) -it else it }
    }

    private fun norm(s: String) = Classifier.normalize(s)

    fun fromTable(rows: List<List<String>>): List<StatementRow> {
        if (rows.isEmpty()) return emptyList()
        // 1. Fila de títulos: la primera que nombra una fecha y un importe/cargo.
        val headerIdx = rows.indexOfFirst { r ->
            val n = r.map(::norm)
            n.any { "fecha" in it || it == "date" } && n.any { it.contains("importe") || it.contains("cargo") || it.contains("amount") || it.contains("debe") }
        }
        var dateCol = -1; var textCol = -1; var amountCol = -1; var outCol = -1; var inCol = -1; var balCol = -1
        val body: List<List<String>>
        if (headerIdx >= 0) {
            val h = rows[headerIdx].map(::norm)
            dateCol = h.indexOfFirst { it.startsWith("fecha operacion") || it == "fecha" || it.startsWith("f operacion") }.takeIf { it >= 0 } ?: h.indexOfFirst { "fecha" in it || it == "date" }
            textCol = h.indexOfFirst { listOf("concepto", "descripcion", "movimiento", "detalle", "description", "comercio").any { k -> k in it } }
            amountCol = h.indexOfFirst { it == "importe" || it.startsWith("importe") || it == "amount" || it == "cantidad" }
            outCol = h.indexOfFirst { it == "cargo" || it == "cargos" || it == "debe" || it == "gastos" }
            inCol = h.indexOfFirst { it == "abono" || it == "abonos" || it == "haber" || it == "ingresos" }
            balCol = h.indexOfFirst { "saldo" in it || it == "balance" }
            body = rows.drop(headerIdx + 1)
        } else {
            // 2. Sin títulos: la columna con fechas, la de números (la de más a la izquierda es el importe, la siguiente el saldo) y la de más texto.
            body = rows
            val sample = rows.filter { r -> r.any { date(it) != null } }.take(30)
            if (sample.isEmpty()) return emptyList()
            val width = sample.maxOf { it.size }
            fun share(col: Int, test: (String) -> Boolean) = sample.count { col < it.size && test(it[col]) }.toDouble() / sample.size
            dateCol = (0 until width).firstOrNull { share(it) { s -> date(s) != null } > 0.7 } ?: return emptyList()
            val nums = (0 until width).filter { it != dateCol && share(it) { s -> amount(s) != null && date(s) == null } > 0.7 }
            amountCol = nums.firstOrNull() ?: return emptyList()
            balCol = nums.getOrNull(1) ?: -1
            textCol = (0 until width).filter { it != dateCol && it !in nums }.maxByOrNull { c -> sample.sumOf { r -> r.getOrNull(c)?.length ?: 0 } } ?: -1
        }
        if (dateCol < 0 || (amountCol < 0 && outCol < 0 && inCol < 0)) return emptyList()
        return body.mapNotNull { r ->
            val d = r.getOrNull(dateCol)?.let(::date) ?: return@mapNotNull null
            val amt = if (amountCol >= 0) r.getOrNull(amountCol)?.let(::amount) else {
                val o = r.getOrNull(outCol)?.let(::amount)?.let { -abs(it) }
                val i = r.getOrNull(inCol)?.let(::amount)?.let { abs(it) }
                o?.takeIf { it != 0.0 } ?: i
            }
            if (amt == null || amt == 0.0) return@mapNotNull null
            StatementRow(d, r.getOrNull(textCol)?.trim().orEmpty().ifBlank { "Movimiento" }, amt, r.getOrNull(balCol)?.let(::amount))
        }
    }
}

/** Resultado de comparar el extracto con lo apuntado. */
/** Un extracto leído: sus líneas y el saldo disponible si el archivo lo pone. */
data class StatementFile(val rows: List<StatementRow>, val declaredAvailable: Double?)

data class StatementCompare(
    val rows: List<StatementRow>,
    val fresh: List<StatementRow>,
    val matched: Int,
    val lastBalance: Double?,
    /** Pagos de la app en esa cuenta que aún no salen en el extracto: retenidos (se dejan). */
    val pending: List<Expense> = emptyList(),
    /** Saldo disponible real de hoy: el que pone el archivo, o el del extracto menos lo retenido. */
    val availableToday: Double? = null,
    /** El archivo traía su "Saldo disponible". */
    val availableDeclared: Boolean = false,
    /** Gastos de una importación anterior que repiten uno que ya estaba apuntado (se pueden quitar). */
    val repeatedExpenses: List<Expense> = emptyList(),
    /** Ingresos repetidos (mismo importe y fechas cercanas): el que se apuntó después. */
    val repeatedIncomes: List<Income> = emptyList(),
)

object StatementMatcher {
    /**
     * Cada línea del extracto busca un movimiento apuntado con el mismo importe (±1 céntimo) y fecha cercana
     * (±3 días: el banco a veces usa la fecha valor). Cada apuntado solo sirve para una línea.
     */
    const val DAYS = 4

    fun compare(
        rows: List<StatementRow>, expenses: List<Expense>, incomes: List<Income>, transfers: List<Transfer>,
        accountId: Long? = null, declaredAvailable: Double? = null, today: java.time.LocalDate = java.time.LocalDate.now(),
    ): StatementCompare {
        data class Known(val day: Long, val amount: Double, var used: Boolean = false, val expenseId: Long? = null)
        // Un evento ("Cine jueves") cuenta pago a pago: la entrada y las palomitas salen sueltas en el banco.
        val expenseAmounts = expenses.flatMap { e -> Events.parse(e.rawText)?.map { Known(e.epochDay, -it.amount, expenseId = e.id) } ?: listOf(Known(e.epochDay, -e.amount, expenseId = e.id)) }
        val known = expenseAmounts + incomes.map { Known(it.epochDay, it.amount) } +
            transfers.flatMap { listOf(Known(it.epochDay, -it.amount), Known(it.epochDay, it.amount)) }
        val fresh = mutableListOf<StatementRow>()
        var matched = 0
        rows.sortedBy { it.date }.forEach { r ->
            val day = r.date.toEpochDay()
            val hit = known.filter { !it.used && abs(it.amount - r.amount) < 0.011 && abs(it.day - day) <= DAYS }.minByOrNull { abs(it.day - day) }
            if (hit != null) { hit.used = true; matched++ } else fresh += r
        }
        // Retenidos: pagos de esa cuenta en la app, de los últimos días del extracto en adelante, que el banco aún no ha cargado.
        val last = lastBalance(rows)
        val lastDay = rows.maxOfOrNull { it.date }?.toEpochDay()
        val used = known.filter { it.used && it.expenseId != null }.mapNotNull { it.expenseId }.toSet()
        val pending = if (lastDay == null) emptyList() else expenses.filter { e ->
            e.id !in used && e.sourceApp != "Extracto" && (accountId == null || e.accountId == accountId) &&
                e.epochDay >= lastDay - DAYS && e.epochDay <= today.toEpochDay()
        }.sortedByDescending { it.epochDay }
        val available = declaredAvailable ?: last?.let { it - pending.sumOf { e -> e.amount } }
        return StatementCompare(
            rows, fresh.sortedByDescending { it.date }, matched, last, pending, available, declaredAvailable != null,
            repeatedExpenses(expenses), repeatedIncomes(incomes),
        )
    }

    /**
     * Saldo final del extracto: el de la línea más reciente. Si el archivo va de lo nuevo a lo viejo es la primera
     * con saldo; si va de lo viejo a lo nuevo, la última (dentro de un mismo día, el orden del archivo manda).
     */
    fun lastBalance(rows: List<StatementRow>): Double? {
        val withBalance = rows.filter { it.balance != null }
        if (withBalance.isEmpty()) return null
        val newestFirst = withBalance.first().date >= withBalance.last().date
        return (if (newestFirst) withBalance.first() else withBalance.last()).balance
    }

    /** Gastos traídos de un extracto que repiten otro apuntado (mismo importe, fechas cercanas). */
    fun repeatedExpenses(expenses: List<Expense>): List<Expense> {
        val others = expenses.filter { it.sourceApp != "Extracto" }.toMutableList()
        return expenses.filter { it.sourceApp == "Extracto" }.mapNotNull { imp ->
            val twin = others.firstOrNull { abs(it.amount - imp.amount) < 0.011 && abs(it.epochDay - imp.epochDay) <= DAYS }
            twin?.let { others.remove(it); imp }
        }
    }

    /** Ingresos repetidos: de cada pareja (mismo importe, fechas cercanas) se señala el que se apuntó después. */
    fun repeatedIncomes(incomes: List<Income>): List<Income> {
        val out = mutableListOf<Income>()
        val sorted = incomes.sortedBy { it.createdAt }
        val used = mutableSetOf<Long>()
        sorted.forEachIndexed { i, a ->
            if (a.id in used) return@forEachIndexed
            sorted.drop(i + 1).firstOrNull { b -> b.id !in used && abs(a.amount - b.amount) < 0.011 && abs(a.epochDay - b.epochDay) <= DAYS && b.sourceId == null }
                ?.let { b -> used += a.id; used += b.id; out += b }
        }
        return out
    }
}

/** Tus movimientos en un CSV que abre Excel (separado por ";", con coma decimal). */
object MovesExport {
    fun csv(expenses: List<Expense>, incomes: List<Income>, accountName: (Long?) -> String): String {
        val es = java.util.Locale.forLanguageTag("es-ES")
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        fun n(v: Double) = String.format(es, "%.2f", v)
        val rows = expenses.map { e -> Triple(e.epochDay, e.createdAt, listOf(LocalDate.ofEpochDay(e.epochDay).toString(), "Gasto", q(e.note), q(e.spendTag().label), q(accountName(e.accountId)), n(-e.amount))) } +
            incomes.map { i -> Triple(i.epochDay, i.createdAt, listOf(LocalDate.ofEpochDay(i.epochDay).toString(), "Ingreso", q(i.note), q("Ingreso"), q(accountName(i.accountId)), n(i.amount))) }
        return "﻿Fecha;Tipo;Concepto;Categoría;Cuenta;Importe\n" +
            rows.sortedWith(compareByDescending<Triple<Long, Long, List<String>>> { it.first }.thenByDescending { it.second }).joinToString("\n") { it.third.joinToString(";") } + "\n"
    }
}
