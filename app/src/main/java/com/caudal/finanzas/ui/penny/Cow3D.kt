package com.caudal.finanzas.ui.penny

import android.content.Context
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import com.caudal.finanzas.R
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Una pieza de la vaca: puntos, normales, colores y triángulos. La genera `tools/vaca3d/malla.mjs`. */
internal class CowMesh(val count: Int, val pos: FloatArray, val normal: FloatArray, val color: FloatArray, val ao: FloatArray, val index: ShortArray)

internal class CowModel(val mascot: CowMesh, val head: CowMesh, val body: CowMesh, val lying: CowMesh, val bottle: CowMesh, private val face: FloatArray) {
    /** Relieve de la cara: a qué profundidad está la piel en (x, y), para pintar ojos y boca encima. */
    fun faceZ(x: Float, y: Float): Float {
        val fx = ((x + 0.8f) / 0.05f).coerceIn(0f, 31.99f); val fy = ((y + 0.75f) / 0.05f).coerceIn(0f, 27.99f)
        val i = fx.toInt(); val j = fy.toInt(); val u = fx - i; val v = fy - j
        fun at(a: Int, b: Int) = face[b * 33 + a]
        return (at(i, j) * (1 - u) + at(i + 1, j) * u) * (1 - v) + (at(i, j + 1) * (1 - u) + at(i + 1, j + 1) * u) * v
    }

    companion object {
        @Volatile private var cached: CowModel? = null
        fun get(context: Context): CowModel = cached ?: synchronized(this) {
            cached ?: read(ByteBuffer.wrap(context.resources.openRawResource(R.raw.vaca3d).use { it.readBytes() })).also { cached = it }
        }

        private fun read(b: ByteBuffer): CowModel {
            fun mesh(): CowMesh {
                val n = b.short.toInt() and 0xFFFF; val t = b.short.toInt() and 0xFFFF
                val pos = FloatArray(n * 3); val nor = FloatArray(n * 3); val col = FloatArray(n * 3); val ao = FloatArray(n)
                for (i in 0 until n) {
                    for (k in 0..2) pos[i * 3 + k] = b.short / 8000f
                    for (k in 0..2) nor[i * 3 + k] = b.get() / 127f
                    for (k in 0..2) col[i * 3 + k] = (b.get().toInt() and 255) / 255f
                    ao[i] = (b.get().toInt() and 255) / 255f
                }
                return CowMesh(n, pos, nor, col, ao, ShortArray(t * 3) { b.short })
            }
            return CowModel(mesh(), mesh(), mesh(), mesh(), mesh(), FloatArray(33 * 29) { b.short / 8000f })
        }
    }
}

/** La expresión, en números que se pueden mezclar: así pasa de una cara a otra sin cambiar de dibujo. */
data class CowFace(
    /** Ojos abiertos (1) o cerrados (0). */
    val open: Float = 1f,
    /** Ojos sonrientes, en arco (^ ^). */
    val joy: Float = 0f,
    /** Párpado que corta el ojo por arriba, y su inclinación: positiva enfado, negativa pena. */
    val lid: Float = 0f, val tilt: Float = 0f,
    /** Ojos en cruz. */
    val cross: Float = 0f,
    /** Boca: 1 sonrisa, 0 recta, −1 triste. */
    val mouth: Float = 1f, val gape: Float = 0f,
    /** Hacia dónde mira. */
    val lookX: Float = 0f, val lookY: Float = 0f,
)

/** Dónde está la cabeza respecto al centro (cuerpo entero) y cómo gira cada cosa. En radianes. */
data class CowPose(val yaw: Float = 0f, val pitch: Float = 0f, val roll: Float = 0f, val headYaw: Float = 0f, val headRoll: Float = 0f, val headDrop: Float = 0f, val tail: Float = 0f, val squash: Float = 0f)

internal enum class CowKind { MASCOT, MILK, STANDING, LYING }

/** Dibuja la vaca en 3D en cada fotograma: coloca los puntos, los ilumina y pinta los triángulos de atrás adelante. */
internal class CowRenderer(private val model: CowModel) {
    private val cap = 24000
    private val xy = FloatArray(cap * 2); private val zs = FloatArray(cap); private val col = IntArray(cap)
    private val tris = ShortArray(20000 * 3); private val sorted = ShortArray(20000 * 3); private val depth = IntArray(20000)
    private val buckets = IntArray(BUCKETS + 1)
    private var verts = 0; private var nTri = 0
    private val mesh = Paint().apply { isDither = true }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = android.graphics.Path()
    // Colocación de la cabeza (3×4) y la general, para proyectar la cara.
    private val world = FloatArray(12); private val headM = FloatArray(12)
    private var ox = 0f; private var oy = 0f; private var unit = 1f; private var squashY = 1f; private var squashX = 1f; private var ground = 0f

    private fun rotation(out: FloatArray, yaw: Float, pitch: Float, roll: Float, scale: Float, tx: Float, ty: Float, tz: Float) {
        val cy = cos(yaw); val sy = sin(yaw); val cx = cos(pitch); val sx = sin(pitch); val cz = cos(roll); val sz = sin(roll)
        // giro del balanceo · cabeceo · guiñada
        val a = floatArrayOf(cy, 0f, sy, sx * sy, cx, -sx * cy, -cx * sy, sx, cx * cy)
        for (c in 0..2) {
            out[c] = (cz * a[c] - sz * a[3 + c]) * scale; out[4 + c] = (sz * a[c] + cz * a[3 + c]) * scale; out[8 + c] = a[6 + c] * scale
        }
        out[3] = tx; out[7] = ty; out[11] = tz
    }
    private fun mul(a: FloatArray, b: FloatArray, out: FloatArray) {
        for (r in 0..2) { for (c in 0..2) out[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c]; out[r * 4 + 3] = a[r * 4] * b[3] + a[r * 4 + 1] * b[7] + a[r * 4 + 2] * b[11] + a[r * 4 + 3] }
    }

    private fun screenX(x: Float, z: Float) = ox + x * squashX * unit * CAM / (CAM - z)
    private fun screenY(y: Float, z: Float) = oy - (ground + (y - ground) * squashY) * unit * CAM / (CAM - z)

    private fun add(m: CowMesh, t: FloatArray, tail: Float = 0f) {
        val base = verts; val s = kotlin.math.sqrt(t[0] * t[0] + t[4] * t[4] + t[8] * t[8])
        for (i in 0 until m.count) {
            val p = i * 3; var px = m.pos[p]; val py = m.pos[p + 1]; var pz = m.pos[p + 2]
            // La cola se balancea desde donde nace.
            if (tail != 0f && px > 1.42f) { val w = (px - 1.42f) * 2.2f; pz += tail * w; px -= kotlin.math.abs(tail) * w * 0.2f }
            val x = t[0] * px + t[1] * py + t[2] * pz + t[3]; val y = t[4] * px + t[5] * py + t[6] * pz + t[7]; val z = t[8] * px + t[9] * py + t[10] * pz + t[11]
            val a = m.normal[p]; val b = m.normal[p + 1]; val c = m.normal[p + 2]
            val nx = (t[0] * a + t[1] * b + t[2] * c) / s; val ny = (t[4] * a + t[5] * b + t[6] * c) / s; val nz = (t[8] * a + t[9] * b + t[10] * c) / s
            val v = base + i
            xy[v * 2] = screenX(x, z); xy[v * 2 + 1] = screenY(y, z); zs[v] = z
            // Arcilla mate: luz suave de arriba a la izquierda, sombra lavanda por abajo y un filo claro.
            val light = max(0f, (nx * -0.388f + ny * 0.733f + nz * 0.56f + 0.6f) / 1.6f)
            val up = ny * 0.5f + 0.5f; val occ = 0.6f + 0.4f * m.ao[i]; val rim = (1 - max(0f, nz)).let { it * it * it } * 0.16f
            var r = m.color[p] * ((0.64f + 0.20f * up) * occ * 0.76f + 0.60f * light) + rim * 0.5f
            var g = m.color[p + 1] * ((0.65f + 0.22f * up) * occ * 0.76f + 0.565f * light) + rim * 0.6f
            var bl = m.color[p + 2] * ((0.90f + 0.12f * up) * occ * 0.76f + 0.49f * light) + rim
            r = soft(r); g = soft(g); bl = soft(bl)
            col[v] = -0x1000000 or ((r * 255).toInt() shl 16) or ((g * 255).toInt() shl 8) or (bl * 255).toInt()
        }
        verts += m.count
        var i = 0
        while (i < m.index.size) {
            val a = base + m.index[i]; val b = base + m.index[i + 1]; val c = base + m.index[i + 2]; i += 3
            val cross = (xy[b * 2] - xy[a * 2]) * (xy[c * 2 + 1] - xy[a * 2 + 1]) - (xy[b * 2 + 1] - xy[a * 2 + 1]) * (xy[c * 2] - xy[a * 2])
            if (cross >= 0f) continue // de espaldas
            tris[nTri * 3] = a.toShort(); tris[nTri * 3 + 1] = b.toShort(); tris[nTri * 3 + 2] = c.toShort()
            depth[nTri] = (((zs[a] + zs[b] + zs[c]) / 3f + 3f) / 6f * (BUCKETS - 1)).toInt().coerceIn(0, BUCKETS - 1)
            nTri++
        }
    }
    private fun soft(v: Float) = min(1f, if (v > 0.92f) 0.92f + (v - 0.92f) * 0.45f else v)

    private fun flush(canvas: NativeCanvas) {
        buckets.fill(0)
        for (i in 0 until nTri) buckets[depth[i] + 1]++
        for (i in 1..BUCKETS) buckets[i] += buckets[i - 1]
        for (i in 0 until nTri) { val o = buckets[depth[i]]++; sorted[o * 3] = tris[i * 3]; sorted[o * 3 + 1] = tris[i * 3 + 1]; sorted[o * 3 + 2] = tris[i * 3 + 2] }
        canvas.drawVertices(NativeCanvas.VertexMode.TRIANGLES, verts * 2, xy, 0, null, 0, col, 0, sorted, 0, nTri * 3, mesh)
        verts = 0; nTri = 0
    }

    fun draw(canvas: NativeCanvas, w: Float, h: Float, kind: CowKind, face: CowFace, pose: CowPose) {
        ox = w / 2; squashY = 1f - pose.squash; squashX = 1f + pose.squash * 0.6f
        if (kind == CowKind.MASCOT || kind == CowKind.MILK) {
            unit = min(w / 2.96f, h / 2.45f); oy = h / 2; ground = -1.12f
            rotation(world, pose.yaw, pose.pitch, pose.roll, 1f, 0f, 0f, 0f)
            add(model.mascot, world)
            if (kind == CowKind.MILK) add(model.bottle, world)
            flush(canvas)
            world.copyInto(headM)
        } else {
            val lying = kind == CowKind.LYING
            unit = min(w / 4.0f, h / 2.76f); oy = h / 2 + unit * 0.06f; ground = -1.2f
            rotation(world, pose.yaw, pose.pitch, 0f, 1f, -0.12f, 0f, 0f)
            add(if (lying) model.lying else model.body, world, pose.tail)
            val local = FloatArray(12)
            rotation(local, -0.32f + pose.headYaw, 0f, pose.headRoll + (if (lying) 0.2f else 0f), 0.70f, if (lying) -0.92f else -0.80f, if (lying) -0.50f else 0.48f - pose.headDrop, 0.46f)
            mul(world, local, headM)
            add(model.head, headM)
            flush(canvas)
        }
        drawFace(canvas, face)
    }

    // ---------- La cara: trazos sobre la piel, siempre nítidos ----------
    private val pt = FloatArray(3)
    private fun project(x: Float, y: Float) {
        val z = model.faceZ(x, y) + 0.012f; val t = headM
        val wz = t[8] * x + t[9] * y + t[10] * z + t[11]
        pt[0] = screenX(t[0] * x + t[1] * y + t[2] * z + t[3], wz); pt[1] = screenY(t[4] * x + t[5] * y + t[6] * z + t[7], wz)
    }
    /** Cuánto mira hacia nosotros ese punto de la cara (0 = de perfil o por detrás). */
    private fun facing(x: Float, y: Float): Float {
        val e = 0.05f; val dx = (model.faceZ(x + e, y) - model.faceZ(x - e, y)) / (2 * e); val dy = (model.faceZ(x, y + e) - model.faceZ(x, y - e)) / (2 * e)
        val l = kotlin.math.sqrt(dx * dx + dy * dy + 1); val s = kotlin.math.sqrt(headM[0] * headM[0] + headM[4] * headM[4] + headM[8] * headM[8])
        val nz = (headM[8] * -dx / l + headM[9] * -dy / l + headM[10] / l) / s
        return ((nz - 0.08f) / 0.25f).coerceIn(0f, 1f)
    }
    private fun shape(n: Int, close: Boolean, at: (Float) -> Pair<Float, Float>) {
        path.rewind()
        for (i in 0..n) { val (x, y) = at(i / n.toFloat()); project(x, y); if (i == 0) path.moveTo(pt[0], pt[1]) else path.lineTo(pt[0], pt[1]) }
        if (close) path.close()
    }
    private fun oval(canvas: NativeCanvas, cx: Float, cy: Float, rx: Float, ry: Float, color: Int, alpha: Float) {
        if (alpha <= 0.01f || ry <= 0f) return
        shape(28, true) { t -> val a = t * 6.2832f; (cx + rx * cos(a)) to (cy + ry * sin(a)) }
        line.style = Paint.Style.FILL; line.color = color; line.alpha = (alpha * (color ushr 24)).toInt(); canvas.drawPath(path, line)
    }
    private fun stroke(canvas: NativeCanvas, width: Float, alpha: Float, n: Int = 14, at: (Float) -> Pair<Float, Float>) {
        if (alpha <= 0.01f) return
        shape(n, false, at)
        val s = kotlin.math.sqrt(headM[0] * headM[0] + headM[4] * headM[4] + headM[8] * headM[8])
        line.style = Paint.Style.STROKE; line.strokeWidth = width * unit * s; line.color = INK; line.alpha = (alpha * 255).toInt(); canvas.drawPath(path, line)
    }

    private fun drawFace(canvas: NativeCanvas, f: CowFace) {
        // Orificios del hocico.
        for (side in SIDES) oval(canvas, side * 0.18f, -0.20f, 0.06f, 0.075f, NOSTRIL, facing(side * 0.18f, -0.22f))
        val eyeY = 0.17f
        for (side in SIDES) {
            val cx = side * 0.40f; val vis = facing(cx, eyeY); if (vis <= 0f) continue
            if (side > 0) oval(canvas, cx, eyeY, 0.165f, 0.20f, WHITE, vis) // el ojo de la mancha necesita un claro
            val normal = (1 - f.joy) * (1 - f.cross)
            if (normal > 0.02f) {
                val ry = 0.125f * f.open.coerceIn(0f, 1.1f)
                val ex = cx + f.lookX * 0.045f; val ey = eyeY + f.lookY * 0.045f
                if (ry < 0.022f) stroke(canvas, 0.05f, vis * normal) { t -> (ex - 0.095f + 0.19f * t) to (ey - 0.035f * sin(t * 3.1416f)) }
                else {
                    // Óvalo cortado por el párpado.
                    val top = ry - f.lid * ry * 1.1f
                    shape(32, true) { t ->
                        val a = t * 6.2832f; val x = 0.085f * cos(a); val y = ry * sin(a)
                        (ex + x) to (ey + min(y, top + x * side * f.tilt * 0.55f))
                    }
                    line.style = Paint.Style.FILL; line.color = INK; line.alpha = (vis * normal * 255).toInt(); canvas.drawPath(path, line)
                    if (f.open > 0.4f && f.lid < 0.75f) oval(canvas, ex + 0.026f, ey + (if (f.lid > 0.2f) 0.0f else 0.045f), 0.026f, 0.036f * f.open, WHITE, vis * normal)
                    if (f.lid > 0.1f) stroke(canvas, 0.045f, vis * normal * (f.lid * 2.5f).coerceAtMost(1f)) { t -> val x = -0.12f + 0.24f * t; (ex + x) to (ey + top + 0.015f + x * side * f.tilt * 0.55f) }
                }
            }
            stroke(canvas, 0.055f, vis * f.joy) { t -> val a = 0.30f + t * 2.54f; (cx + 0.11f * cos(a)) to (eyeY - 0.06f + 0.115f * sin(a)) }
            if (f.cross > 0.02f) for (d in SIDES) stroke(canvas, 0.052f, vis * f.cross, 4) { t -> val u = -0.085f + 0.17f * t; (cx + u) to (eyeY + u * d) }
        }
        val mv = facing(0f, -0.40f)
        if (f.gape > 0.05f) oval(canvas, 0f, -0.44f, 0.07f, 0.055f * f.gape, INK, mv)
        stroke(canvas, 0.036f, mv * (1 - f.gape)) { t -> val u = t * 2 - 1; (u * 0.105f) to (-0.425f + f.mouth * 0.05f * (u * u - 0.5f)) }
    }

    private companion object {
        const val CAM = 9f; const val BUCKETS = 1024
        const val INK = 0xFF14161B.toInt(); const val WHITE = 0xFFFFFFFF.toInt(); const val NOSTRIL = 0xFFD4637E.toInt()
        val SIDES = floatArrayOf(-1f, 1f)
    }
}
