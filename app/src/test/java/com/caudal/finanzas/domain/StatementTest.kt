package com.caudal.finanzas.domain

import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.data.Income
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StatementTest {
    @Test fun santanderStyleCsvWithTitleLines() {
        val csv = """
            Movimientos de la cuenta ES12 0049 ****
            Fecha de descarga: 30/11/2026

            Fecha Operación;Fecha Valor;Concepto;Importe;Saldo
            28/11/2026;28/11/2026;COMPRA TARJ. MERCADONA S.A.;-23,45;1.234,56
            27/11/2026;27/11/2026;BIZUM DE JUANPA;15,00;1.258,01
            25/11/2026;26/11/2026;"RECIBO NETFLIX.COM";-13,99;1.243,01
        """.trimIndent()
        val rows = StatementParser.parse(csv.toByteArray(), "extracto.csv")
        assertEquals(3, rows.size)
        assertEquals(LocalDate.of(2026, 11, 28), rows[0].date)
        assertEquals(-23.45, rows[0].amount, 0.001)
        assertEquals(1234.56, rows[0].balance!!, 0.001)
        assertEquals(15.0, rows[1].amount, 0.001)
        assertEquals("RECIBO NETFLIX.COM", rows[2].concept)
    }

    @Test fun separateDebitAndCreditColumns() {
        val csv = "Fecha,Descripción,Cargo,Abono,Saldo\n03/11/2026,Nómina,,1650.00,2000.00\n04/11/2026,Zara,49.95,,1950.05\n"
        val rows = StatementParser.parse(csv.toByteArray())
        assertEquals(2, rows.size)
        assertEquals(1650.0, rows[0].amount, 0.001)
        assertEquals(-49.95, rows[1].amount, 0.001)
    }

    @Test fun headerlessFileIsDeducedByContent() {
        val csv = "01/11/2026;Cinesa Diagonal;-9,50;500,00\n02/11/2026;Ballenoil;-30,00;470,00\n03/11/2026;Bar Pepe;-4,20;465,80\n"
        val rows = StatementParser.parse(csv.toByteArray())
        assertEquals(3, rows.size)
        assertEquals("Ballenoil", rows[1].concept)
        assertEquals(465.80, rows[2].balance!!, 0.001)
    }

    @Test fun excelXlsx() {
        val shared = """<sst><si><t>Fecha</t></si><si><t>Concepto</t></si><si><t>Importe</t></si><si><t>Alcampo &amp; Co</t></si></sst>"""
        val sheet = """<worksheet><sheetData>
            <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c></row>
            <row r="2"><c r="A2"><v>46349</v></c><c r="B2" t="s"><v>3</v></c><c r="C2"><v>-41.3</v></c></row>
        </sheetData></worksheet>"""
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z ->
                z.putNextEntry(ZipEntry("xl/sharedStrings.xml")); z.write(shared.toByteArray()); z.closeEntry()
                z.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml")); z.write(sheet.toByteArray()); z.closeEntry()
            }
        }.toByteArray()
        val rows = StatementParser.parse(bytes, "movimientos.xlsx")
        assertEquals(1, rows.size)
        assertEquals(LocalDate.of(1899, 12, 30).plusDays(46349), rows[0].date)
        assertEquals("Alcampo & Co", rows[0].concept)
        assertEquals(-41.3, rows[0].amount, 0.001)
    }

    @Test fun compareFindsOnlyWhatIsMissing() {
        val d = LocalDate.of(2026, 11, 28)
        val rows = listOf(
            StatementRow(d, "MERCADONA", -23.45),
            StatementRow(d.minusDays(1), "BIZUM DE JUANPA", 15.0),
            StatementRow(d.minusDays(3), "NETFLIX", -13.99),
            StatementRow(d.minusDays(3), "NETFLIX", -13.99), // dos cargos iguales: solo uno estaba apuntado
        )
        // Mercadona apuntado con un día de diferencia (fecha valor); el Bizum ya entró como ingreso; un Netflix apuntado.
        val expenses = listOf(Expense(1, 1, 23.45, "Mercadona", d.minusDays(1).toEpochDay()), Expense(2, 1, 13.99, "Netflix", d.minusDays(3).toEpochDay()))
        val incomes = listOf(Income(1, null, 15.0, "Bizum de Juanpa", d.minusDays(1).toEpochDay(), null))
        val c = StatementMatcher.compare(rows, expenses, incomes, emptyList())
        assertEquals(3, c.matched)
        assertEquals(1, c.fresh.size)
        assertEquals("NETFLIX", c.fresh[0].concept)
    }

    @Test fun exportCsvOpensInExcel() {
        val csv = MovesExport.csv(listOf(Expense(1, 1, 12.5, "Cine", LocalDate.of(2026, 11, 20).toEpochDay(), tag = "LEISURE")), emptyList()) { "Santander" }
        assertTrue(csv.startsWith("﻿Fecha;Tipo;Concepto;Categoría;Cuenta;Importe"))
        assertTrue(csv.contains("2026-11-20;Gasto;\"Cine\";\"Ocio\";\"Santander\";-12,50"))
    }

    @Test fun balanceIsTheNewestLineWhateverTheOrder() {
        val d = LocalDate.of(2026, 11, 28)
        val newestFirst = listOf(StatementRow(d, "B", -5.0, 100.0), StatementRow(d, "A", -10.0, 105.0), StatementRow(d.minusDays(1), "C", -1.0, 115.0))
        assertEquals(100.0, StatementMatcher.lastBalance(newestFirst)!!, 0.001)
        assertEquals(100.0, StatementMatcher.lastBalance(newestFirst.reversed())!!, 0.001)
    }

    @Test fun eventsMatchPaymentByPaymentAndRepeatsAreFound() {
        val d = LocalDate.of(2026, 11, 20)
        val event = Expense(1, 2, 14.5, "Cine jueves", d.toEpochDay(), rawText = Events.encode(listOf(EventPart("Entradas", 8.5, "LEISURE", 1), EventPart("Palomitas", 6.0, "FOOD", 2))))
        val rows = listOf(StatementRow(d, "CINESA", -8.5), StatementRow(d, "CINESA BAR", -6.0))
        assertTrue(StatementMatcher.compare(rows, listOf(event), emptyList(), emptyList()).fresh.isEmpty())
        // Un gasto traído de un extracto anterior que repite uno de tarjeta.
        val card = Expense(2, 1, 23.45, "Mercadona", d.toEpochDay(), fromCard = true)
        val imported = Expense(3, 1, 23.45, "COMPRA TARJ MERCADONA", d.plusDays(1).toEpochDay(), sourceApp = "Extracto")
        assertEquals(listOf(imported), StatementMatcher.repeatedExpenses(listOf(card, imported)))
    }

    @Test fun availableTodaySubtractsHeldPayments() {
        val d = LocalDate.of(2026, 11, 28)
        val rows = listOf(StatementRow(d, "MERCADONA", -20.0, 1000.0), StatementRow(d.minusDays(1), "NOMINA", 1500.0, 1020.0))
        val inStatement = Expense(1, 1, 20.0, "Mercadona", d.toEpochDay(), accountId = 1, fromCard = true)
        val held = Expense(2, 1, 35.5, "Zara", d.plusDays(2).toEpochDay(), accountId = 1, fromCard = true) // aún no sale en el extracto
        val otherAccount = Expense(3, 1, 10.0, "Bar", d.plusDays(1).toEpochDay(), accountId = 9)
        val c = StatementMatcher.compare(rows, listOf(inStatement, held, otherAccount), emptyList(), emptyList(), accountId = 1, today = d.plusDays(2))
        assertEquals(1000.0, c.lastBalance!!, 0.001)
        assertEquals(listOf(held), c.pending)
        assertEquals(964.5, c.availableToday!!, 0.001)
        // Si el archivo pone su "Saldo disponible", manda ese.
        val c2 = StatementMatcher.compare(rows, listOf(inStatement, held), emptyList(), emptyList(), accountId = 1, declaredAvailable = 970.0, today = d.plusDays(2))
        assertEquals(970.0, c2.availableToday!!, 0.001)
    }

    @Test fun declaredAvailableAndHtmlXls() {
        val html = """<html><body><table>
            <tr><td>Saldo disponible:</td><td>1.234,56 €</td></tr>
            <tr><th>Fecha Operación</th><th>Concepto</th><th>Importe</th><th>Saldo</th></tr>
            <tr><td>28/11/2026</td><td>COMPRA ZARA</td><td>-49,95</td><td>1.284,51</td></tr>
        </table></body></html>"""
        val f = StatementParser.parseFile(html.toByteArray(), "movimientos.xls")
        assertEquals(1, f.rows.size)
        assertEquals(-49.95, f.rows[0].amount, 0.001)
        assertEquals(1234.56, f.declaredAvailable!!, 0.001)
    }
}
