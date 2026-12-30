// Render 3D de la vaca (sin dependencias): formas blanditas unidas, luz suave y sombra lavanda.
// Uso: node render.mjs <carpeta de salida> <tamaño> [nombres…]
import { deflateSync } from 'node:zlib';
import { writeFileSync, mkdirSync } from 'node:fs';
import { Worker, isMainThread, workerData, parentPort } from 'node:worker_threads';
import { fileURLToPath } from 'node:url';

const { min, max, abs, sqrt, sin, cos, hypot, PI } = Math;
const clamp = (x, a = 0, b = 1) => min(b, max(a, x));
const mix = (a, b, t) => a + (b - a) * t;
const ss = (a, b, x) => { const t = clamp((x - a) / (b - a)); return t * t * (3 - 2 * t); };
const smin = (a, b, k) => { const h = max(k - abs(a - b), 0) / k; return min(a, b) - h * h * k * 0.25; };
const ell = (x, y, z, a, b, c) => { const k0 = hypot(x / a, y / b, z / c), k1 = hypot(x / (a * a), y / (b * b), z / (c * c)); return k1 < 1e-6 ? -min(a, b, c) : k0 * (k0 - 1) / k1; };
const cone = (x, y, z, ax, ay, az, bx, by, bz, r1, r2) => { const dx = bx - ax, dy = by - ay, dz = bz - az, px = x - ax, py = y - ay, pz = z - az; const h = clamp((px * dx + py * dy + pz * dz) / (dx * dx + dy * dy + dz * dz)); return hypot(px - dx * h, py - dy * h, pz - dz * h) - mix(r1, r2, h); };

const C = { white: [1, .99, .985], spot: [.20, .165, .19], pink: [1, .69, .75], deep: [.86, .37, .48], cream: [.99, .87, .62], ink: [.07, .06, .10], blue: [.10, .55, .96], hoof: [.27, .22, .25] };

// ---- Cabeza (espacio propio, radio ~1) ----
const ear = (x, y, z, s) => { const px = abs(x) - 1.06, py = y - .40, a = s.earDrop ?? .3, c = cos(a), n = sin(a); return [px * c - py * n, px * n + py * c, z + .02]; };
function headD(x, y, z, s) {
  const ax = abs(x);
  let d = smin(ell(x, y - .12, z, .93, .84, .80), ell(x, y + .28, z - .02, 1.02, .70, .84), .35);
  const e = ear(x, y, z, s); d = smin(d, ell(e[0], e[1], e[2], .37, .20, .13), .10);
  d = smin(d, min(ell(x, y - .93, z - .16, .20, .16, .19), ell(ax - .17, y - .87, z - .20, .16, .13, .17)), .09); // flequillo
  const horn = cone(ax, y, z, .47, .74, .02, .60, 1.10, .02, .155, .075);
  const snout = ell(x, y + .27, z - .74, .50, .315, .27);
  const nos = ell(ax - .18, y + .20, z - 1.0, .062, .078, .10);
  return [d, horn, -smin(-snout, nos, .05)];
}
const arc = (x, y, cx, cy, r, a0, a1, w) => { let a = Math.atan2(y - cy, x - cx); const m = (a0 + a1) / 2, h = (a1 - a0) / 2; let da = a - m; while (da > PI) da -= 2 * PI; while (da < -PI) da += 2 * PI; if (abs(da) <= h) return abs(hypot(x - cx, y - cy) - r) - w; const q = da > 0 ? a1 : a0; return hypot(x - cx - r * cos(q), y - cy - r * sin(q)) - w; };
const seg = (x, y, ax, ay, bx, by, w) => { const h = clamp(((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2)); return hypot(x - ax - (bx - ax) * h, y - ay - (by - ay) * h) - w; };
const paint = (c, col, d, aa) => { const t = 1 - ss(-aa, aa, d); for (let i = 0; i < 3; i++) c[i] = mix(c[i], col[i], t); return t; };
function headColor(x, y, z, k, s, aa) { // k: 0 piel, 1 cuerno, 2 hocico
  if (k === 1) { const c = [...C.cream]; const t = ss(.95, 1.15, y); return [mix(c[0], .86, t * .5), mix(c[1], .66, t * .5), mix(c[2], .42, t * .5), .25]; }
  const ax = abs(x); let c, gloss = .12;
  if (k === 2) {
    c = [...C.pink]; paint(c, C.deep, (hypot((ax - .18) / .062, (y + .20) / .078) - 1) * .06, aa);
    if (s.mouth === 'smile') paint(c, C.ink, arc(x, y, 0, -.34, .11, -2.75, -.40, .017), aa);
    if (s.mouth === 'flat') paint(c, C.ink, seg(x, y, -.09, -.43, .09, -.43, .017), aa);
    if (s.mouth === 'sad') paint(c, C.ink, arc(x, y, 0, -.52, .10, .5, 2.64, .017), aa);
    if (s.mouth === 'open') paint(c, C.ink, (hypot(x / .07, (y + .44) / .055) - 1) * .06, aa);
    return [...c, .2];
  }
  c = [...C.white];
  // Manchas: una sobre el ojo derecho, otra abajo a la izquierda.
  const wob = .05 * sin(x * 7 + 1) * cos(y * 6);
  paint(c, C.spot, hypot((x - .56) / 1.05, (y - .50) / .95) - .37 + wob, aa * 1.5);
  paint(c, C.spot, hypot(x + .86, y + .52) - .27 + wob, aa * 1.5);
  const e = ear(x, y, z, s);
  if (hypot(e[0] / .44, e[1] / .26) < 1 && ax > .8) { if (x > 0) paint(c, C.spot, .92 - ax, .05); if (z > 0) paint(c, C.pink, (hypot((e[0] - .03) / .22, e[1] / .095) - 1) * .1, aa * 1.5); }
  if (z > 0) {
    const b = 1 - ss(.02, .17, hypot(ax - .66, (y + .14) * 1.15)); for (let i = 0; i < 3; i++) c[i] = mix(c[i], [1, .60, .68][i], b * .6);
    const ey = .17, ex = ax - .40; let ink = C.ink;
    const onSpot = c[0] < .6; if (onSpot) paint(c, C.white, (hypot(ex / .165, (y - ey) / .20) - 1) * .15, aa); // ojo claro sobre la mancha
    if (s.eyes === 'open') { const t = paint(c, ink, (hypot(ex / .085, (y - ey) / .125) - 1) * .09, aa); if (t > .5) gloss = .5; paint(c, [1, 1, 1], hypot(x - Math.sign(x) * .40 + .028, y - ey - .05) - .030, aa); }
    if (s.eyes === 'happy') paint(c, ink, arc(ex, y, 0, ey - .055, .105, .35, 2.79, .027), aa);
    if (s.eyes === 'shut') paint(c, ink, arc(ex, y, 0, ey + .06, .105, -2.79, -.35, .025), aa);
    if (s.eyes === 'grumpy') { paint(c, ink, max((hypot(ex / .085, (y - ey + .02) / .115) - 1) * .09, y - ey - .02 - (ax - .40) * .35), aa); paint(c, ink, seg(ax, y, .27, ey + .02, .53, ey + .13, .024), aa); }
    if (s.eyes === 'tired') { paint(c, ink, max((hypot(ex / .085, (y - ey) / .12) - 1) * .09, y - ey + .005), aa); paint(c, ink, seg(ax, y, .29, ey + .05, .51, ey - .015, .024), aa); }
    if (s.eyes === 'cross') { paint(c, ink, min(seg(ex, y, -.08, ey - .08, .08, ey + .08, .026), seg(ex, y, -.08, ey + .08, .08, ey - .08, .026)), aa); }
  }
  return [...c, gloss];
}

// ---- Escenas: [distancia, material] ----
const front = s => ({
  cy: -.02, h: 3.0,
  map(x, y, z) {
    const h = headD(x, y, z, s); const ax = abs(x);
    let d = smin(h[0], ell(ax - .42, y + .93, z - .28, .27, .19, .30), .10), k = 0;
    if (!s.milk) d = smin(d, ell(ax - .97, y + .42, z - .30, .17, .25, .19), .12);
    if (h[1] < d) { d = h[1]; k = 1; } if (h[2] < d) { d = h[2]; k = 2; }
    if (s.milk) {
      const bx = x - .46, by = y + .62, bz = z - 1.06, r = hypot(bx, bz);
      const q = (rr, y0, y1, e) => { const a = r - rr + e, b = abs(by - (y0 + y1) / 2) - (y1 - y0) / 2 + e; return min(max(a, b), 0) + hypot(max(a, 0), max(b, 0)) - e; };
      const b = smin(q(.24, -.36, .16, .08), q(.115, .1, .36, .03), .12), cap = q(.145, .33, .45, .04);
      if (b < d) { d = b; k = 3; } if (cap < d) { d = cap; k = 4; }
      const paw = min(ell(x - .14, y + .62, z - 1.08, .17, .14, .16), ell(x - .78, y + .62, z - 1.0, .17, .14, .17)); if (paw < d) { d = paw; k = 5; }
    }
    return [d, k];
  },
  color(x, y, z, k, aa) {
    if (k === 3) { const c = [1, 1, 1]; paint(c, C.pink, abs(y + .72) - .085, aa); return [...c, .45]; }
    if (k === 4) return [...C.blue, .35]; if (k === 5) return [...C.white, .12];
    const c = headColor(x, y, z, k, s, aa); if (k === 0 && y < -.9 && z > .05) { const cc = c.slice(0, 3); paint(cc, C.hoof, y + 1.0 - (z - .3) * .10, aa); return [...cc, .2]; } return c;
  },
});
const full = s => {
  const S = .70, [hx, hy, hz] = s.head, yaw = -.32, roll = s.roll ?? 0, cyaw = cos(yaw), syaw = sin(yaw), cr = cos(roll), sr = sin(roll), low = s.lying ? .52 : 0;
  const loc = (x, y, z) => { x = (x - hx) / S; y = (y - hy) / S; z = (z - hz) / S; const x1 = x * cyaw - z * syaw, z1 = x * syaw + z * cyaw; return [x1 * cr + y * sr, -x1 * sr + y * cr, z1]; };
  return {
    cy: -.02, h: 2.75, w: 1.42,
    map(x, y, z) {
      const l = loc(x, y, z), h = headD(...l, s), Y = y + low;
      let d = smin(ell(x - .45, Y - .02, z + .25, 1.08, .70, .68), ell(x + .25, Y - .12, z + .12, .62, .62, .60), .3), k = 6;
      if (s.lying) { d = smin(d, min(ell(x + .55, y + 1.02, z - .42, .36, .17, .20), ell(x - 1.05, y + 1.0, z - .32, .42, .19, .24)), .12); }
      else for (const [lx, lz] of [[-.28, .22], [.0, -.55], [.98, .20], [1.18, -.55]]) d = smin(d, cone(x, y, z, lx, -.4, lz, lx, -1.02, lz, .25, .205), .14);
      const tail = min(cone(x, Y, z, 1.45, .25, -.25, 1.72, .02, -.22, .06, .05), cone(x, Y, z, 1.72, .02, -.22, 1.76, -.28, -.2, .05, .05)); d = smin(d, tail, .06);
      const tuft = ell(x - 1.77, Y + .40, z + .2, .12, .18, .12); if (tuft < d) { d = tuft; k = 7; }
      const ud = ell(x - .62, Y + .60, z + .02, .30, .17, .26); if (ud < d && !s.lying) { d = ud; k = 8; }
      const hd = h[0] * S; if (hd < d) { d = smin(hd, d, .10); k = 0; } else if (k === 6) d = smin(hd, d, .10);
      if (h[1] * S < d) { d = h[1] * S; k = 1; } if (h[2] * S < d) { d = h[2] * S; k = 2; }
      return [d, k];
    },
    color(x, y, z, k, aa) {
      if (k < 3) return headColor(...loc(x, y, z), k, s, aa / S);
      if (k === 7) return [...C.spot, .1]; if (k === 8) return [...C.pink, .15];
      const c = [...C.white], Y = y + low, w = .05 * sin(x * 6) * cos(Y * 7);
      paint(c, C.spot, hypot((x - .52) / 1.1, (Y - .40)) - .36 + w, aa * 1.5); paint(c, C.spot, hypot(x - 1.32, (Y + .02) / 1.2) - .27 + w, aa * 1.5); paint(c, C.spot, hypot(x - .28, (Y + .42)) - .17 + w, aa * 1.5);
      if (s.lying) { paint(c, C.hoof, min(x + .74, 9), aa); if (x > 1.27 && y < -.78) paint(c, C.hoof, 1.29 - x, aa); } else paint(c, C.hoof, y + 1.04, aa);
      return [...c, .12];
    },
  };
};
export const SCENES = {
  vaca_feliz: front({ eyes: 'happy', mouth: 'smile' }), vaca_normal: front({ eyes: 'open', mouth: 'smile' }), vaca_parpadeo: front({ eyes: 'shut', mouth: 'smile' }),
  vaca_enfadada: front({ eyes: 'grumpy', mouth: 'flat' }), vaca_cansada: front({ eyes: 'tired', mouth: 'sad', earDrop: .62 }), vaca_desmayada: front({ eyes: 'cross', mouth: 'open', earDrop: .7 }),
  vaca_leche: front({ eyes: 'happy', mouth: 'smile', milk: true }),
  cuerpo_feliz: full({ eyes: 'happy', mouth: 'smile', head: [-.82, .50, .42] }), cuerpo_normal: full({ eyes: 'open', mouth: 'smile', head: [-.82, .50, .42] }), cuerpo_parpadeo: full({ eyes: 'shut', mouth: 'smile', head: [-.82, .50, .42] }),
  cuerpo_cansado: full({ eyes: 'tired', mouth: 'sad', head: [-.98, .02, .50], earDrop: .62, roll: .10 }),
  cuerpo_desmayado: full({ eyes: 'cross', mouth: 'open', head: [-.95, -.52, .52], earDrop: .7, roll: .22, lying: true }),
};

// ---- Trazado ----
const norm = (x, y, z) => { const l = hypot(x, y, z); return [x / l, y / l, z / l]; };
const KEY = norm(-.45, .85, .65);
const AO = []; for (let i = 0; i < 9; i++) { const t = (i + .5) / 9, a = i * 2.39996; const r = sqrt(t), h = sqrt(1 - t); AO.push([r * cos(a), r * sin(a), h]); }
function render(sc, H) {
  const W = Math.round(H * (sc.w ?? 1)), SS = 2, out = Buffer.alloc(W * H * 4), cam = 9, unit = sc.h / H, D = (x, y, z) => sc.map(x, y, z)[0];
  for (let py = 0; py < H; py++) for (let px = 0; px < W; px++) {
    let R = 0, G = 0, B = 0, A = 0;
    for (let s = 0; s < SS * SS; s++) {
      const sx = (px + ((s % SS) + .5) / SS - W / 2) * unit + (sc.w ? .10 : 0), sy = (H / 2 - py - ((s / SS | 0) + .5) / SS) * unit + sc.cy;
      const [dx, dy, dz] = norm(sx - (sc.w ? .10 : 0), sy - (sc.cy + .5), -cam), ox = sc.w ? .10 : 0, oy = sc.cy + .5; let t = 7, hit = false, x, y, z;
      for (let i = 0; i < 90 && t < 12; i++) { x = ox + dx * t; y = oy + dy * t; z = cam + dz * t; const d = D(x, y, z); if (d < .0015) { hit = true; break; } t += d * .85; }
      if (!hit) continue;
      const e = .004, n = norm(D(x + e, y, z) - D(x - e, y, z), D(x, y + e, z) - D(x, y - e, z), D(x, y, z + e) - D(x, y, z - e));
      const c = sc.color(x, y, z, sc.map(x, y, z)[1], unit * .5);
      // Sombra blanda y luz ambiente tapada por lo que hay cerca.
      let sh = 1; for (let q = .05, i = 0; i < 16 && q < 2.2; i++) { const d = D(x + n[0] * .02 + KEY[0] * q, y + n[1] * .02 + KEY[1] * q, z + n[2] * .02 + KEY[2] * q); sh = min(sh, 6 * d / q); if (sh < .02) break; q += clamp(d, .04, .25); } sh = ss(0, 1, max(sh, 0));
      const tx = norm(...(abs(n[1]) < .9 ? [n[2], 0, -n[0]] : [0, -n[2], n[1]])), ty = [n[1] * tx[2] - n[2] * tx[1], n[2] * tx[0] - n[0] * tx[2], n[0] * tx[1] - n[1] * tx[0]];
      let occ = 0; for (const a of AO) { const r = [0, 1, 2].map(i => tx[i] * a[0] + ty[i] * a[1] + n[i] * a[2]); for (const q of [.1, .28]) { occ += clamp(1 - D(x + r[0] * q, y + r[1] * q, z + r[2] * q) / q) * (q < .2 ? .55 : .45); } }
      const ao = clamp(1 - occ / AO.length * 1.0), ndl = n[0] * KEY[0] + n[1] * KEY[1] + n[2] * KEY[2], wrap = clamp((ndl + .55) / 1.55);
      const l = clamp(wrap * mix(.55, 1, sh)) , up = n[1] * .5 + .5;
      const f = (1 - clamp(-(n[0] * dx + n[1] * dy + n[2] * dz))) ** 3;
      const hx = norm(KEY[0] - dx, KEY[1] - dy, KEY[2] - dz), sp = clamp(n[0] * hx[0] + n[1] * hx[1] + n[2] * hx[2]) ** 40 * sh * c[3];
      const amb = [mix(.66, .86, up), mix(.67, .89, up), mix(.90, 1.02, up)], key = [.60, .565, .49];
      const px3 = [0, 1, 2].map(i => { let v = c[i] * (amb[i] * mix(.60, 1, ao) * .74 + key[i] * l * 1.02) + sp + f * [.10, .12, .22][i]; return clamp(v / (1 + max(0, v - .92) * .6)); });
      R += px3[0]; G += px3[1]; B += px3[2]; A++;
    }
    const o = (py * W + px) * 4; if (A) { out[o] = R / A * 255; out[o + 1] = G / A * 255; out[o + 2] = B / A * 255; out[o + 3] = A / (SS * SS) * 255; }
  }
  return { W, H, out };
}
const crcT = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = b => { let c = ~0; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return ~c >>> 0; };
const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), l = Buffer.alloc(4), c = Buffer.alloc(4); l.writeUInt32BE(d.length); c.writeUInt32BE(crc(b)); return Buffer.concat([l, b, c]); };
export function png(W, H, px) { const raw = Buffer.alloc(H * (W * 4 + 1)); for (let y = 0; y < H; y++) px.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4); const h = Buffer.alloc(13); h.writeUInt32BE(W); h.writeUInt32BE(H, 4); h[8] = 8; h[9] = 6; return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', h), chunk('IDAT', deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]); }

if (isMainThread) {
  const [dir, size, ...names] = process.argv.slice(2); mkdirSync(dir, { recursive: true });
  const list = names.length ? names : Object.keys(SCENES), t0 = Date.now(); let running = 0; const results = {};
  const next = () => { while (running < 6 && list.length) { const n = list.shift(); running++; const w = new Worker(fileURLToPath(import.meta.url), { workerData: { n, size: +size } }); w.on('error', e => { throw e; }); w.on('message', r => { results[n] = r; writeFileSync(`${dir}/${n}.png`, png(r.W, r.H, Buffer.from(r.out))); running--; next(); }); }
    if (!running && !list.length) { // hoja de contacto sobre cielo
      const k = Object.values(results), cols = 4, cw = max(...k.map(r => r.W)), ch = max(...k.map(r => r.H)), W = cw * min(cols, k.length), H = ch * Math.ceil(k.length / cols), o = Buffer.alloc(W * H * 4);
      for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const v = (y % ch) / ch, i = (y * W + x) * 4; o[i] = mix(60, 235, v); o[i + 1] = mix(190, 247, v); o[i + 2] = 254; o[i + 3] = 255; }
      k.forEach((r, j) => { const X = (j % cols) * cw, Y = (j / cols | 0) * ch, s = Buffer.from(r.out); for (let y = 0; y < r.H; y++) for (let x = 0; x < r.W; x++) { const a = (y * r.W + x) * 4, b = ((Y + y) * W + X + x) * 4, t = s[a + 3] / 255; for (let c = 0; c < 3; c++) o[b + c] = mix(o[b + c], s[a + c], t); } });
      writeFileSync(`${dir}/hoja.png`, png(W, H, o)); console.log(((Date.now() - t0) / 1000).toFixed(1) + ' s');
    } };
  next();
} else { parentPort.postMessage(render(SCENES[workerData.n], workerData.size)); }
