package com.caudal.finanzas.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Lector mínimo del Excel antiguo (.xls, Excel 97–2003, formato BIFF8 dentro de un contenedor OLE2), sin librerías.
 * Lee la primera hoja: textos (tabla compartida y celdas de texto), números, RK, MULRK y resultados de fórmulas.
 * Es lo que exportan muchos bancos españoles como "Excel".
 */
object XlsReader {
    private val SIG = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())

    fun isXls(b: ByteArray) = b.size >= 512 && (0 until 8).all { b[it] == SIG[it] }

    fun read(bytes: ByteArray): List<List<String>> {
        val wb = workbookStream(bytes) ?: return emptyList()
        return cells(wb)
    }

    // ---------- Contenedor OLE2 (Compound File) ----------

    private fun workbookStream(b: ByteArray): ByteArray? {
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        val secSize = 1 shl bb.getShort(0x1E).toInt()
        val miniSize = 1 shl bb.getShort(0x20).toInt()
        val nFat = bb.getInt(0x2C)
        val dirStart = bb.getInt(0x30)
        val miniCutoff = bb.getInt(0x38)
        val miniFatStart = bb.getInt(0x3C)
        var difatNext = bb.getInt(0x44)
        fun off(sec: Int) = 512 + sec.toLong() * secSize
        fun intAt(pos: Long) = if (pos + 4 <= b.size) bb.getInt(pos.toInt()) else -2

        // Sectores de la FAT: los 109 de la cabecera y, si hay más, la cadena DIFAT.
        val fatSecs = mutableListOf<Int>()
        for (i in 0 until 109) { val s = bb.getInt(0x4C + i * 4); if (s >= 0) fatSecs += s }
        var guard = 0
        while (difatNext >= 0 && guard++ < 10000) {
            val base = off(difatNext)
            for (i in 0 until secSize / 4 - 1) { val s = intAt(base + i * 4); if (s >= 0) fatSecs += s }
            difatNext = intAt(base + secSize - 4)
        }
        val fat = IntArray(fatSecs.take(nFat.coerceAtLeast(fatSecs.size)).size * (secSize / 4))
        fatSecs.forEachIndexed { i, s -> for (j in 0 until secSize / 4) { val idx = i * (secSize / 4) + j; if (idx < fat.size) fat[idx] = intAt(off(s) + j * 4) } }

        fun chain(start: Int, table: IntArray): List<Int> {
            val out = mutableListOf<Int>(); var s = start; var g = 0
            while (s >= 0 && s < table.size && g++ < 1_000_000) { out += s; s = table[s] }
            return out
        }
        fun readChain(start: Int, size: Long): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            for (s in chain(start, fat)) {
                val o = off(s).toInt(); if (o >= b.size) break
                out.write(b, o, minOf(secSize, b.size - o))
            }
            return out.toByteArray().let { if (size in 0..it.size.toLong()) it.copyOf(size.toInt()) else it }
        }

        // Directorio: busca "Workbook" (o "Book").
        val dir = readChain(dirStart, -1)
        val db = ByteBuffer.wrap(dir).order(ByteOrder.LITTLE_ENDIAN)
        var rootStart = -1; var rootSize = 0L
        var target: Pair<Int, Long>? = null
        for (e in 0 until dir.size / 128) {
            val base = e * 128
            val nameLen = db.getShort(base + 64).toInt()
            if (nameLen <= 2) continue
            val name = String(dir, base, nameLen - 2, Charsets.UTF_16LE)
            val type = dir[base + 66].toInt()
            val start = db.getInt(base + 116)
            val size = db.getInt(base + 120).toLong() and 0xFFFFFFFFL
            if (type == 5) { rootStart = start; rootSize = size }
            if (type == 2 && (name == "Workbook" || name == "Book") && target == null) target = start to size
        }
        val (start, size) = target ?: return null
        if (size >= miniCutoff) return readChain(start, size)
        // Flujo pequeño: va en el "mini stream" de la raíz.
        val mini = readChain(rootStart, rootSize)
        val miniFatBytes = readChain(miniFatStart, -1)
        val mfb = ByteBuffer.wrap(miniFatBytes).order(ByteOrder.LITTLE_ENDIAN)
        val miniFat = IntArray(miniFatBytes.size / 4) { mfb.getInt(it * 4) }
        val out = java.io.ByteArrayOutputStream()
        for (s in chain(start, miniFat)) { val o = s * miniSize; if (o < mini.size) out.write(mini, o, minOf(miniSize, mini.size - o)) }
        return out.toByteArray().copyOf(size.toInt().coerceAtMost(out.size()))
    }

    // ---------- Registros BIFF8 ----------

    private fun cells(wb: ByteArray): List<List<String>> {
        val bb = ByteBuffer.wrap(wb).order(ByteOrder.LITTLE_ENDIAN)
        // Primero: todos los registros (tipo, datos).
        val recs = mutableListOf<Pair<Int, ByteArray>>()
        var p = 0
        while (p + 4 <= wb.size) {
            val type = bb.getShort(p).toInt() and 0xFFFF
            val len = bb.getShort(p + 2).toInt() and 0xFFFF
            if (p + 4 + len > wb.size) break
            recs += type to wb.copyOfRange(p + 4, p + 4 + len)
            p += 4 + len
        }
        val sst = readSst(recs)
        val grid = sortedMapOf<Int, java.util.TreeMap<Int, String>>()
        fun put(r: Int, c: Int, v: String) { grid.getOrPut(r) { java.util.TreeMap() }[c] = v }
        fun num(d: Double) = if (d == Math.floor(d) && kotlin.math.abs(d) < 1e15) d.toLong().toString() + ".0" else d.toString()
        fun rk(v: Int): Double {
            val d = if (v and 2 != 0) (v shr 2).toDouble() else java.lang.Double.longBitsToDouble((v.toLong() and 0xFFFFFFFCL) shl 32)
            return if (v and 1 != 0) d / 100 else d
        }
        var sheets = 0; var inSheet = false; var pendingFormula: Pair<Int, Int>? = null
        for ((type, d) in recs) {
            val r = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN)
            when (type) {
                0x0809 -> { // BOF: la primera hoja de cálculo
                    val kind = if (d.size >= 4) r.getShort(2).toInt() and 0xFFFF else 0
                    if (kind == 0x0010) { sheets++; inSheet = sheets == 1 }
                }
                0x000A -> if (inSheet) { inSheet = false } // EOF
                0x00FD -> if (inSheet && d.size >= 10) put(r.getShort(0).toInt() and 0xFFFF, r.getShort(2).toInt() and 0xFFFF, sst.getOrNull(r.getInt(6)) ?: "")
                0x0203 -> if (inSheet && d.size >= 14) put(r.getShort(0).toInt() and 0xFFFF, r.getShort(2).toInt() and 0xFFFF, num(r.getDouble(6)))
                0x027E -> if (inSheet && d.size >= 10) put(r.getShort(0).toInt() and 0xFFFF, r.getShort(2).toInt() and 0xFFFF, num(rk(r.getInt(6))))
                0x00BD -> if (inSheet && d.size >= 6) {
                    val row = r.getShort(0).toInt() and 0xFFFF; val first = r.getShort(2).toInt() and 0xFFFF
                    val n = (d.size - 6) / 6
                    for (i in 0 until n) put(row, first + i, num(rk(r.getInt(4 + i * 6 + 2))))
                }
                0x0204 -> if (inSheet && d.size >= 9) {
                    val cch = r.getShort(6).toInt() and 0xFFFF; val high = d[8].toInt() and 1 != 0
                    val s = if (high) String(d, 9, minOf(cch * 2, d.size - 9), Charsets.UTF_16LE) else String(d, 9, minOf(cch, d.size - 9), Charsets.ISO_8859_1)
                    put(r.getShort(0).toInt() and 0xFFFF, r.getShort(2).toInt() and 0xFFFF, s)
                }
                0x0006 -> if (inSheet && d.size >= 14) { // fórmula: resultado numérico, o el texto llega en el siguiente STRING
                    val row = r.getShort(0).toInt() and 0xFFFF; val col = r.getShort(2).toInt() and 0xFFFF
                    if ((r.getShort(12).toInt() and 0xFFFF) == 0xFFFF) { if (d[6].toInt() == 0) pendingFormula = row to col } else put(row, col, num(r.getDouble(6)))
                }
                0x0207 -> if (inSheet) pendingFormula?.let { (row, col) ->
                    if (d.size >= 3) {
                        val cch = r.getShort(0).toInt() and 0xFFFF; val high = d[2].toInt() and 1 != 0
                        put(row, col, if (high) String(d, 3, minOf(cch * 2, d.size - 3), Charsets.UTF_16LE) else String(d, 3, minOf(cch, d.size - 3), Charsets.ISO_8859_1))
                    }
                    pendingFormula = null
                }
            }
        }
        return grid.values.map { row -> val max = row.lastKey(); (0..max).map { row[it] ?: "" } }
    }

    /** Tabla de textos compartidos (SST), con sus registros CONTINUE, que pueden cortar un texto por la mitad. */
    private fun readSst(recs: List<Pair<Int, ByteArray>>): List<String> {
        val i = recs.indexOfFirst { it.first == 0x00FC }
        if (i < 0) return emptyList()
        val segs = mutableListOf(recs[i].second)
        var j = i + 1
        while (j < recs.size && recs[j].first == 0x003C) { segs += recs[j].second; j++ }
        var seg = 0; var pos = 8
        fun avail() = segs[seg].size - pos
        fun next(): Boolean { if (seg + 1 >= segs.size) return false; seg++; pos = 0; return true }
        fun u8(): Int { if (avail() < 1 && !next()) return 0; return segs[seg][pos++].toInt() and 0xFF }
        fun u16(): Int = u8() or (u8() shl 8)
        fun u32(): Int = u16() or (u16() shl 16)
        fun skip(n: Int) { var left = n; while (left > 0) { if (avail() <= 0 && !next()) return; val k = minOf(left, avail()); pos += k; left -= k } }
        val unique = ByteBuffer.wrap(segs[0], 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt()
        val out = ArrayList<String>(unique.coerceIn(0, 200_000))
        repeat(unique.coerceIn(0, 200_000)) {
            if (avail() <= 0 && !next()) return out
            val cch = u16(); var flags = u8()
            val rich = flags and 0x08 != 0; val ext = flags and 0x04 != 0
            val runs = if (rich) u16() else 0
            val extLen = if (ext) u32() else 0
            val sb = StringBuilder(); var left = cch
            while (left > 0) {
                if (avail() <= 0) { if (!next()) break; flags = u8() } // al continuar, nuevo byte de opciones
                val high = flags and 1 != 0
                val take = if (high) minOf(left, avail() / 2) else minOf(left, avail())
                if (take <= 0) { if (!next()) break; flags = u8(); continue }
                if (high) { sb.append(String(segs[seg], pos, take * 2, Charsets.UTF_16LE)); pos += take * 2 }
                else { sb.append(String(segs[seg], pos, take, Charsets.ISO_8859_1)); pos += take }
                left -= take
            }
            skip(runs * 4); skip(extLen)
            out += sb.toString()
        }
        return out
    }
}
