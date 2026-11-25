// Загрузчик и «скелетные» позы без костей: смещаем вершины по весам, посчитанным из координат.
import * as THREE from './three.module.min.js';
export async function loadAlien(base) {
  const meta = await (await fetch(base + 'alien3d.json')).json();
  const buf = await (await fetch(base + 'alien3d.bin')).arrayBuffer();
  const nv = meta.verts, nt = meta.tris;
  const q = new Uint16Array(buf, 0, nv * 3), nr = new Int8Array(buf, nv * 6, nv * 4);
  const uq = new Uint16Array(buf, nv * 10, nv * 2), ix = new Uint16Array(buf, nv * 14, nt * 3);
  const pos = new Float32Array(nv * 3), nor = new Float32Array(nv * 3), uv = new Float32Array(nv * 2);
  for (let i = 0; i < nv; i++) {
    for (let k = 0; k < 3; k++) {
      pos[i * 3 + k] = meta.min[k] + (meta.max[k] - meta.min[k]) * q[i * 3 + k] / 65535;
      nor[i * 3 + k] = Math.max(-1, nr[i * 4 + k] / 127);
    }
    uv[i * 2] = uq[i * 2] / 65535; uv[i * 2 + 1] = uq[i * 2 + 1] / 65535;
  }
  const g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.BufferAttribute(pos.slice(), 3));
  g.setAttribute('normal', new THREE.BufferAttribute(nor.slice(), 3));
  g.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
  g.setIndex(new THREE.BufferAttribute(ix, 1));
  const tex = await new THREE.TextureLoader().loadAsync(base + 'alien3d_tex.webp');
  tex.colorSpace = THREE.SRGBColorSpace; tex.flipY = false; tex.anisotropy = 4;
  const mat = new THREE.MeshStandardMaterial({ map: tex, roughness: 0.62, metalness: 0, side: THREE.DoubleSide });
  const mesh = new THREE.Mesh(g, mat);
  mesh.frustumCulled = false;
  return { mesh, rest: pos, restN: nor, meta };
}

// ───────────── позы без костей ─────────────
const sstep = (a, b, x) => { const t = Math.min(1, Math.max(0, (x - a) / (b - a))); return t * t * (3 - 2 * t); };
// Модель стоит в Т-позе (руки в стороны), поэтому «арм 0» = руки опущены: к любому углу прибавляем HANG.
const SHOULDER = 0.36, SH_Y = -0.225, NECK_Y = -0.15, HANG = 1.3;

/** Готовит веса: руки (±), голова с антеннами, антенны. Вызывать один раз после loadAlien. */
export function rigAlien(a) {
  const n = a.meta.verts, p = a.rest;
  const wArm = [new Float32Array(n), new Float32Array(n)]; // [правая(+x), левая(-x)]
  const wHead = new Float32Array(n), wAnt = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    const x = p[i * 3], y = p[i * 3 + 1], z = p[i * 3 + 2];
    const ax = Math.abs(x);
    const arm = sstep(0.36, 0.46, ax) * sstep(-0.08, -0.14, y) * sstep(-0.36, -0.30, y);
    wArm[x >= 0 ? 0 : 1][i] = arm;
    wHead[i] = sstep(-0.22, -0.08, y) * (1 - arm);
    wAnt[i] = sstep(0.7, 0.95, y) * sstep(0.1, 0.2, ax);
  }
  const list = (w) => { const r = []; for (let i = 0; i < n; i++) if (w[i] > 0.001) r.push(i); return Int32Array.from(r); };
  a.rig = { wArm, wHead, wAnt, iArm: [list(wArm[0]), list(wArm[1])], iHead: list(wHead), iAll: null };
  return a;
}

function rotZ(out, o, i, px, py, ang, w) { // повернуть позицию (и нормаль) вершины i вокруг оси z через точку (px,py)
  const c = Math.cos(ang * w), s = Math.sin(ang * w);
  const x = out[o][i * 3] - px, y = out[o][i * 3 + 1] - py;
  out[o][i * 3] = px + x * c - y * s; out[o][i * 3 + 1] = py + x * s + y * c;
}

/**
 * Поза: p = {armR, armL (рад, подъём руки), tilt (рад, наклон головы), yaw (рад, поворот головы),
 *   antR, antL (смещение кончика антенны), sy (сжатие по высоте 0.7..1.2), breathe}.
 */
export function poseAlien(a, p) {
  const g = a.mesh.geometry, pos = g.attributes.position.array, nor = g.attributes.normal.array;
  pos.set(a.rest); nor.set(a.restN);
  const R = a.rig, n = a.meta.verts;
  const arr = [pos, nor];
  // руки
  for (let s = 0; s < 2; s++) {
    const ang = (s === 0 ? 1 : -1) * ((p.arm?.[s] || 0) - HANG);
    const sx = s === 0 ? SHOULDER : -SHOULDER;
    for (const i of R.iArm[s]) {
      const w = R.wArm[s][i], c = Math.cos(ang * w), si = Math.sin(ang * w);
      let x = pos[i * 3] - sx, y = pos[i * 3 + 1] - SH_Y;
      pos[i * 3] = sx + x * c - y * si; pos[i * 3 + 1] = SH_Y + x * si + y * c;
      x = nor[i * 3]; y = nor[i * 3 + 1];
      nor[i * 3] = x * c - y * si; nor[i * 3 + 1] = x * si + y * c;
    }
  }
  // голова с антеннами: наклон и поворот вокруг шеи, затем качание антенн
  const tilt = p.tilt || 0, yaw = p.yaw || 0;
  if (tilt || yaw) {
    const ct = Math.cos(tilt), st = Math.sin(tilt), cy = Math.cos(yaw), sy2 = Math.sin(yaw);
    for (const i of R.iHead) {
      const w = R.wHead[i];
      const cw = Math.cos(tilt * w), sw = Math.sin(tilt * w), cyw = Math.cos(yaw * w), syw = Math.sin(yaw * w);
      let x = pos[i * 3], y = pos[i * 3 + 1] - NECK_Y, z = pos[i * 3 + 2];
      let nx = nor[i * 3], ny = nor[i * 3 + 1], nz = nor[i * 3 + 2];
      let x2 = x * cw - y * sw, y2 = x * sw + y * cw; x = x2; y = y2;
      let t = nx * cw - ny * sw; ny = nx * sw + ny * cw; nx = t;
      x2 = x * cyw + z * syw; z = -x * syw + z * cyw; x = x2;
      t = nx * cyw + nz * syw; nz = -nx * syw + nz * cyw; nx = t;
      pos[i * 3] = x; pos[i * 3 + 1] = y + NECK_Y; pos[i * 3 + 2] = z;
      nor[i * 3] = nx; nor[i * 3 + 1] = ny; nor[i * 3 + 2] = nz;
    }
  }
  if (p.antR || p.antL) {
    for (const i of R.iHead) {
      const w = R.wAnt[i]; if (w <= 0) continue;
      const side = a.rest[i * 3] >= 0 ? (p.antR || 0) : (p.antL || 0);
      pos[i * 3] += side * w * w; pos[i * 3 + 2] += side * 0.35 * w * w;
    }
  }
  // сжатие/растяжение всего тела относительно ступней
  const sy = p.sy || 1, k = 1 / Math.sqrt(sy);
  if (sy !== 1) for (let i = 0; i < n; i++) {
    pos[i * 3] *= k; pos[i * 3 + 2] *= k; pos[i * 3 + 1] = (pos[i * 3 + 1] + 0.95) * sy - 0.95;
  }
  g.attributes.position.needsUpdate = true; g.attributes.normal.needsUpdate = true;
}
