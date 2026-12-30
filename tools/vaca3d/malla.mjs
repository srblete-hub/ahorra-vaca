// Convierte la vaca (formas de render.mjs) en mallas 3D para la app: app/src/main/res/raw/vaca3d.bin
// Uso: node tools/vaca3d/malla.mjs
import { writeFileSync, mkdirSync } from 'node:fs';
const { min, max, abs, sqrt, sin, cos, hypot, floor } = Math;
const clamp = (x, a = 0, b = 1) => min(b, max(a, x));
const mix = (a, b, t) => a + (b - a) * t;
const smin = (a, b, k) => { const h = max(k - abs(a - b), 0) / k; return min(a, b) - h * h * k * .25; };
const ell = (x, y, z, a, b, c) => { const k0 = hypot(x / a, y / b, z / c), k1 = hypot(x / (a * a), y / (b * b), z / (c * c)); return k1 < 1e-6 ? -min(a, b, c) : k0 * (k0 - 1) / k1; };
const cone = (x, y, z, ax, ay, az, bx, by, bz, r1, r2) => { const dx = bx - ax, dy = by - ay, dz = bz - az, px = x - ax, py = y - ay, pz = z - az; const h = clamp((px * dx + py * dy + pz * dz) / (dx * dx + dy * dy + dz * dz)); return hypot(px - dx * h, py - dy * h, pz - dz * h) - mix(r1, r2, h); };
const C = { white: [252, 251, 254], spot: [50, 42, 50], pink: [255, 178, 194], cream: [252, 222, 160], hoof: [66, 54, 62], blue: [30, 145, 246], tip: [222, 178, 120] };

const earL = (x, y, z) => { const px = abs(x) - 1.06, py = y - .40, c = cos(.3), n = sin(.3); return [px * c - py * n, px * n + py * c, z + .02]; };
const skin = (x, y, z) => { const ax = abs(x); let d = smin(ell(x, y - .12, z, .93, .84, .80), ell(x, y + .28, z - .02, 1.02, .70, .84), .35); const e = earL(x, y, z); d = smin(d, ell(e[0], e[1], e[2], .37, .20, .14), .10); return smin(d, min(ell(x, y - .93, z - .16, .20, .16, .19), ell(ax - .17, y - .87, z - .20, .16, .13, .17)), .09); };
const horn = (x, y, z) => cone(abs(x), y, z, .47, .74, .02, .60, 1.10, .02, .155, .08);
const snout = (x, y, z) => ell(x, y + .27, z - .74, .50, .315, .27);
const feet = (x, y, z) => ell(abs(x) - .42, y + .93, z - .28, .27, .19, .30);
const arms = (x, y, z) => ell(abs(x) - .97, y + .42, z - .30, .17, .25, .19);
const wob = (x, y) => .05 * sin(x * 7 + 1) * cos(y * 6);
const spotA = (x, y, z) => max(hypot((x - .56) / 1.05, (y - .50) / .95) - .37 + wob(x, y), -.25 - z);
const spotB = (x, y) => hypot(x + .86, y + .52) - .27 + wob(x, y);
const spotC = (x, y, z) => max(hypot(x + .30, y - .15) - .42 + wob(x, y), z + .1); // detrás, se ve al girar
const spotD = (x, y, z) => max(hypot(x - .45, y + .40) - .30 + wob(x, y), z + .1);
const earBlack = (x, y, z) => { const e = earL(x, y, z); return x < 0 ? 1 : max(hypot(e[0] / .44, e[1] / .26) - 1, .84 - abs(x)); };
const earPink = (x, y, z) => { const e = earL(x, y, z); return max((hypot((e[0] - .04) / .23, e[1] / .105) - 1) * .1, .02 - z - .02); };
const headColor = (x, y, z) => {
  if (snout(x, y, z) < min(skin(x, y, z), horn(x, y, z))) return C.pink;
  if (horn(x, y, z) < skin(x, y, z)) { const t = clamp((y - .9) / .25); return C.cream.map((v, i) => mix(v, C.tip[i], t * .6)); }
  if (earPink(x, y, z) < 0 && abs(x) > .8) return C.pink;
  if (min(spotA(x, y, z), spotB(x, y), spotC(x, y, z), spotD(x, y, z), earBlack(x, y, z)) < 0) return C.spot;
  return C.white;
};
const headFields = [(x, y, z) => horn(x, y, z) - skin(x, y, z), (x, y, z) => snout(x, y, z) - skin(x, y, z), spotA, spotB, spotC, spotD, earBlack, earPink];
const bodyColor = (lying) => (x, y, z) => {
  const Y = lying ? y + .52 : y; const f = bodyF(lying); if (f.tuft(x, y, z) < 0) return C.spot; if (f.udder(x, y, z) < 0) return C.pink;
  if (f.hoof(x, y, z) < 0) return C.hoof; if (min(...f.spots.map(s => s(x, y, z))) < 0) return C.spot; return C.white;
};
const bodyF = (lying) => {
  const lo = lying ? .52 : 0, main = (x, y, z) => { const Y = y + lo; let d = smin(ell(x - .45, Y - .02, z + .25, 1.08, .70, .68), ell(x + .25, Y - .12, z + .12, .62, .62, .60), .3);
    if (lying) d = smin(d, min(ell(x + .55, y + 1.02, z - .42, .36, .17, .20), ell(x - 1.05, y + 1.0, z - .32, .42, .19, .24)), .12);
    else for (const [lx, lz] of [[-.28, .22], [0, -.55], [.98, .20], [1.18, -.55]]) d = smin(d, cone(x, y, z, lx, -.4, lz, lx, -1.02, lz, .25, .205), .14);
    return smin(d, min(cone(x, Y, z, 1.45, .25, -.25, 1.72, .02, -.22, .08, .07), cone(x, Y, z, 1.72, .02, -.22, 1.76, -.28, -.2, .07, .065)), .06); };
  const tuftD = (x, y, z) => ell(x - 1.77, y + lo + .40, z + .2, .13, .19, .13), udderD = (x, y, z) => lying ? 9 : ell(x - .62, y + .60, z + .02, .30, .17, .26);
  const w = (x, Y) => .05 * sin(x * 6) * cos(Y * 7);
  return { main, tuftD, udderD, d: (x, y, z) => min(main(x, y, z), tuftD(x, y, z), udderD(x, y, z)), tuft: (x, y, z) => tuftD(x, y, z) - main(x, y, z), udder: (x, y, z) => udderD(x, y, z) - main(x, y, z),
    hoof: (x, y, z) => lying ? (x < 0 ? max(x + .74, y + .72) : max(1.27 - x, y + .78)) : y + 1.04,
    spots: [(x, y, z) => hypot((x - .52) / 1.1, y + lo - .40) - .36 + w(x, y + lo), (x, y) => hypot(x - 1.32, (y + lo + .02) / 1.2) - .27 + w(x, y + lo), (x, y) => hypot(x - .28, y + lo + .42) - .17 + w(x, y + lo)] };
};
const bx = (x, y, z) => { const X = x - .46, Y = y + .62, r = hypot(X, z - 1.06); const q = (rr, y0, y1, e) => { const a = r - rr + e, b = abs(Y - (y0 + y1) / 2) - (y1 - y0) / 2 + e; return min(max(a, b), 0) + hypot(max(a, 0), max(b, 0)) - e; }; return [smin(q(.24, -.36, .16, .08), q(.115, .1, .36, .03), .12), q(.15, .33, .47, .05)]; };
const paws = (x, y, z) => min(ell(x - .14, y + .62, z - 1.08, .17, .14, .16), ell(x - .78, y + .62, z - 1.0, .17, .14, .17));

const hs = (x, y, z) => min(horn(x, y, z), snout(x, y, z));
const mesh = (lying) => { const f = bodyF(lying); return { d: f.d, col: bodyColor(lying), fields: [f.tuft, f.udder, f.hoof, ...f.spots], box: [[-1.15, -1.35, -1.15], [2.05, .95, .85]], cell: .085 }; };
const M = {
  mascota: { d: (x, y, z) => min(smin(smin(skin(x, y, z), feet(x, y, z), .10), arms(x, y, z), .12), hs(x, y, z)), col: (x, y, z) => y < -.9 && z > .05 && y + 1.0 - (z - .3) * .1 < 0 ? C.hoof : headColor(x, y, z), fields: [...headFields, (x, y, z) => z > .05 ? y + 1.0 - (z - .3) * .1 : 1], box: [[-1.5, -1.2, -.95], [1.5, 1.25, 1.1]], cell: .075 },
  cabeza: { d: (x, y, z) => min(skin(x, y, z), hs(x, y, z)), col: headColor, fields: headFields, box: [[-1.5, -1.1, -.95], [1.5, 1.25, 1.1]], cell: .085 },
  cuerpo: mesh(false), tumbada: mesh(true),
  biberon: { d: (x, y, z) => min(...bx(x, y, z), paws(x, y, z)), col: (x, y, z) => { const [b, c] = bx(x, y, z), p = paws(x, y, z); return p < min(b, c) ? C.white : c < b ? C.blue : abs(y + .72) < .085 ? C.pink : C.white; }, fields: [(x, y, z) => bx(x, y, z)[1] - bx(x, y, z)[0], (x, y, z) => paws(x, y, z) - min(...bx(x, y, z)), (x, y) => abs(y + .72) - .085], box: [[-.2, -1.15, .7], [1.1, 0, 1.4]], cell: .05 },
};

function build(m) {
  const [lo, hi] = m.box, s = m.cell, n = [0, 1, 2].map(i => Math.ceil((hi[i] - lo[i]) / s) + 1), id = (i, j, k) => i + n[0] * (j + n[1] * k), D = new Float32Array(n[0] * n[1] * n[2]);
  for (let k = 0; k < n[2]; k++) for (let j = 0; j < n[1]; j++) for (let i = 0; i < n[0]; i++) D[id(i, j, k)] = m.d(lo[0] + i * s, lo[1] + j * s, lo[2] + k * s);
  const grad = p => { const e = .012, g = [m.d(p[0] + e, p[1], p[2]) - m.d(p[0] - e, p[1], p[2]), m.d(p[0], p[1] + e, p[2]) - m.d(p[0], p[1] - e, p[2]), m.d(p[0], p[1], p[2] + e) - m.d(p[0], p[1], p[2] - e)], l = hypot(...g) || 1; return g.map(v => v / l); };
  const V = new Map(), P = [];
  const vert = (i, j, k) => { const key = id(i, j, k); if (V.has(key)) return V.get(key); let c = [0, 0, 0], w = 0;
    const cr = (a, b) => { const da = D[id(...a)], db = D[id(...b)]; if (da < 0 !== db < 0) { const t = da / (da - db); for (let q = 0; q < 3; q++) c[q] += a[q] + (b[q] - a[q]) * t; w++; } };
    for (let u = 0; u < 2; u++) for (let v = 0; v < 2; v++) { cr([i, j + u, k + v], [i + 1, j + u, k + v]); cr([i + u, j, k + v], [i + u, j + 1, k + v]); cr([i + u, j + v, k], [i + u, j + v, k + 1]); }
    let p = c.map((v, q) => lo[q] + v / w * s); for (let r = 0; r < 3; r++) { const d = m.d(...p), g = grad(p); p = p.map((v, q) => v - g[q] * clamp(d, -s / 2, s / 2)); } P.push(p); V.set(key, P.length - 1); return P.length - 1; };
  let T = []; const quad = (a, b, c, d, f) => { const [A, B, X, Y] = [a, b, c, d].map(q => P[q]); const t = [[A, B, X], [A, X, Y]]; for (const q of t) T.push(f ? q : [q[0], q[2], q[1]]); };
  for (let k = 1; k < n[2] - 1; k++) for (let j = 1; j < n[1] - 1; j++) for (let i = 1; i < n[0] - 1; i++) { const a = D[id(i, j, k)] < 0;
    if (a !== D[id(i + 1, j, k)] < 0) quad(vert(i, j - 1, k - 1), vert(i, j, k - 1), vert(i, j, k), vert(i, j - 1, k), a);
    if (a !== D[id(i, j + 1, k)] < 0) quad(vert(i - 1, j, k - 1), vert(i - 1, j, k), vert(i, j, k), vert(i, j, k - 1), a);
    if (a !== D[id(i, j, k + 1)] < 0) quad(vert(i - 1, j - 1, k), vert(i, j - 1, k), vert(i, j, k), vert(i - 1, j, k), a); }
  // Corta los triángulos por el borde de cada mancha, para que el color sea limpio.
  for (const f of m.fields) { const O = []; for (const t of T) { const v = t.map(p => f(...p)), neg = v.filter(q => q < 0).length; if (neg === 0 || neg === 3) { O.push(t); continue; }
    const o = v.findIndex(q => (q < 0) === (neg === 1)), a = t[o], b = t[(o + 1) % 3], c = t[(o + 2) % 3], cut = (p, q) => { let l = 0, h = 1; const sg = f(...p) < 0; for (let i = 0; i < 9; i++) { const g = (l + h) / 2; if (f(...p.map((x, z) => mix(x, q[z], g))) < 0 === sg) l = g; else h = g; } const g = clamp((l + h) / 2, .02, .98); return p.map((x, z) => mix(x, q[z], g)); };
    const ab = cut(a, b), ac = cut(a, c); O.push([a, ab, ac], [ab, b, c], [ab, c, ac]); } T = O; }
  const map = new Map(), vs = [], ix = [];
  const ao = (p, g) => { let o = 0; for (const [q, w] of [[.12, .5], [.3, .5]]) o += w * clamp(1 - m.d(p[0] + g[0] * q, p[1] + g[1] * q, p[2] + g[2] * q) / q); return clamp(1 - o * .9); };
  for (const t of T) { const ce = [0, 1, 2].map(q => (t[0][q] + t[1][q] + t[2][q]) / 3), col = m.col(...ce);
    if (hypot(...[0, 1, 2].map(q => t[0][q] - t[1][q])) < 1e-5) continue;
    for (const p of t) { const key = p.map(v => v.toFixed(4)).join() + col.map(v => v >> 3).join(); if (!map.has(key)) { const g = grad(p.map((v, q) => mix(v, ce[q], .15))); map.set(key, vs.length); vs.push([p, g, col, ao(p, g)]); } ix.push(map.get(key)); } }
  return { vs, ix };
}
const out = []; const u16 = v => { const b = Buffer.alloc(2); b.writeInt16BE(v); out.push(b); };
for (const [name, m] of Object.entries(M)) { const { vs, ix } = build(m); console.log(name, vs.length, 'vértices', ix.length / 3, 'triángulos'); u16(vs.length); u16(ix.length / 3); for (const [p, g, c, a] of vs) { p.forEach(v => u16(Math.round(v * 8000))); out.push(Buffer.from([...g.map(v => Math.round(v * 127) & 255), ...c.map(v => Math.round(v)), Math.round(a * 255)])); } ix.forEach(u16); }
// Relieve de la cara (para pintar ojos y boca encima): z en x −0,8…0,8, y −0,75…0,65, paso 0,05.
for (let j = 0; j <= 28; j++) for (let i = 0; i <= 32; i++) { const x = -.8 + i * .05, y = -.75 + j * .05; let z = 1.4; for (let q = 0; q < 80; q++) { const d = M.cabeza.d(x, y, z); if (d < .001 || z < -.5) break; z -= d * .8; } u16(Math.round(z * 8000)); }
mkdirSync('app/src/main/res/raw', { recursive: true }); const b = Buffer.concat(out); writeFileSync('app/src/main/res/raw/vaca3d.bin', b); console.log((b.length / 1024).toFixed(0) + ' KB');
