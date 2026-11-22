#!/usr/bin/env python3
"""build.py <textured.glb> <out_dir> [target_tris=36000]: GLB (Meshy) → компактная модель для WebView.

Вход: GLB с KHR_mesh_quantization и текстурой цвета (EXT_texture_webp), ~156 тыс. треугольников.
Выход (в out_dir): alien3d.bin (позиции uint16, нормали int8, UV uint16, индексы uint16), alien3d.json (метаданные),
alien3d_tex.webp (цвет 1024², без нормалей и металличности: персонаж матовый).

Упрощение: квадрики (ошибка до плоскостей граней), схлопывание ребра u→v. Вершины на швах UV не двигаются и не
схлопываются, поэтому текстура не «едет»; проверка «переворота» граней и условие связности (link condition).
Нужны numpy и Pillow.
"""
import heapq
import io
import json
import struct
import sys

import numpy as np
from PIL import Image

src, out, target = sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 36000
b = open(src, 'rb').read()
cl, _ = struct.unpack('<II', b[12:20])
j = json.loads(b[20:20 + cl])
off = 20 + cl
bl, _ = struct.unpack('<II', b[off:off + 8])
bin_ = b[off + 8:off + 8 + bl]
acc, bv = j['accessors'], j['bufferViews']


def view(a, dt, comps):
    a = acc[a]
    v = bv[a['bufferView']]
    n = a['count'] * comps
    return np.frombuffer(bin_, dtype=dt, count=n, offset=v.get('byteOffset', 0) + a.get('byteOffset', 0))


prim = j['meshes'][0]['primitives'][0]['attributes']
raw_pos = view(prim['POSITION'], '<f4', 3).reshape(-1, 3).astype(np.float64)
raw_uv = view(prim['TEXCOORD_0'], '<u2', 2).reshape(-1, 2) / 65535.0
idx = view(j['meshes'][0]['primitives'][0]['indices'], '<u4', 1).reshape(-1, 3).astype(np.int64)
node = j['nodes'][0]
P = raw_pos * node['scale'][0] + np.array(node['translation'])
tt = j['materials'][0]['pbrMetallicRoughness']['baseColorTexture']['extensions']['KHR_texture_transform']
UV = raw_uv * np.array(tt['scale']) + np.array(tt['offset'])
nv, nf = len(P), len(idx)

# швы: одна и та же позиция у нескольких записей вершин
keys = {}
pid = np.empty(nv, dtype=np.int64)
for i, p in enumerate(map(tuple, raw_pos)):
    pid[i] = keys.setdefault(p, len(keys))
cnt = np.bincount(pid)
seam = cnt[pid] > 1

# квадрики
Q = np.zeros((nv, 4, 4))
for f in idx:
    p0, p1, p2 = P[f]
    n = np.cross(p1 - p0, p2 - p0)
    ar = np.linalg.norm(n)
    if ar < 1e-12:
        continue
    n /= ar
    pl = np.append(n, -n @ p0)
    K = np.outer(pl, pl) * ar * 0.5
    for v in f:
        Q[v] += K

fv = [list(map(int, f)) for f in idx]
alive = [True] * nf
vf = [set() for _ in range(nv)]
for fi, f in enumerate(fv):
    for v in f:
        vf[v].add(fi)
stamp = [0] * nv
valive = [True] * nv
Pl = [P[i].copy() for i in range(nv)]


def cost(u, v):
    h = np.append(Pl[v], 1.0)
    return float(h @ (Q[u] + Q[v]) @ h)


def neighbours(v):
    s = set()
    for fi in vf[v]:
        s.update(fv[fi])
    s.discard(v)
    return s


heap = []
for v in range(nv):
    for w in neighbours(v):
        if not seam[v]:
            heap.append((cost(v, w), v, w, stamp[v], stamp[w]))
heapq.heapify(heap)
tris = nf
rejected = 0
while tris > target and heap:
    c, u, v, su, sv = heapq.heappop(heap)
    if not (valive[u] and valive[v]) or stamp[u] != su or stamp[v] != sv or seam[u]:
        continue
    shared = [fi for fi in vf[u] if v in fv[fi]]
    nu, nvn = neighbours(u), neighbours(v)
    if len(shared) != 2 or len(nu & nvn) != 2:
        rejected += 1
        continue
    bad = False
    for fi in vf[u]:
        if fi in shared:
            continue
        a, bb, cc = fv[fi]
        old = np.cross(Pl[bb] - Pl[a], Pl[cc] - Pl[a])
        q = [Pl[v] if x == u else Pl[x] for x in (a, bb, cc)]
        new = np.cross(q[1] - q[0], q[2] - q[0])
        lo, ln = np.linalg.norm(old), np.linalg.norm(new)
        if ln < 1e-12 or lo < 1e-12 or (old @ new) / (lo * ln) < 0.35:
            bad = True
            break
    if bad:
        rejected += 1
        continue
    for fi in list(vf[u]):
        if fi in shared:
            alive[fi] = False
            tris -= 1
            for x in fv[fi]:
                vf[x].discard(fi)
        else:
            fv[fi] = [v if x == u else x for x in fv[fi]]
            vf[v].add(fi)
    vf[u] = set()
    valive[u] = False
    Q[v] += Q[u]
    stamp[v] += 1
    for w in neighbours(v):
        stamp[w] += 0
        if not seam[w]:
            heapq.heappush(heap, (cost(w, v), w, v, stamp[w], stamp[v]))
        if not seam[v]:
            heapq.heappush(heap, (cost(v, w), v, w, stamp[v], stamp[w]))
print('треугольников', tris, 'отклонено', rejected, 'очередь', len(heap))

faces = [f for fi, f in enumerate(fv) if alive[fi]]
used = sorted({x for f in faces for x in f})
remap = {v: i for i, v in enumerate(used)}
F = np.array([[remap[x] for x in f] for f in faces], dtype=np.int64)
Pn = np.array([Pl[v] for v in used])
UVn = UV[used]
# нормали: по позиции (швы получают одинаковую), площадь-взвешенно
pn = pid[used]
acc_n = np.zeros((pn.max() + 1, 3))
e1, e2 = Pn[F[:, 1]] - Pn[F[:, 0]], Pn[F[:, 2]] - Pn[F[:, 0]]
fn = np.cross(e1, e2)
for k in range(3):
    np.add.at(acc_n, pn[F[:, k]], fn)
N = acc_n[pn]
N /= np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-12)

lo, hi = Pn.min(0), Pn.max(0)
q = np.round((Pn - lo) / (hi - lo) * 65535).astype('<u2')
nrm = np.round(N * 127).astype('i1')
nrm4 = np.concatenate([nrm, np.zeros((len(nrm), 1), 'i1')], 1)
uvq = np.round(np.clip(UVn, 0, 1) * 65535).astype('<u2')
assert len(Pn) < 65536
blob = q.tobytes() + nrm4.tobytes() + uvq.tobytes() + F.astype('<u2').tobytes()
open(f'{out}/alien3d.bin', 'wb').write(blob)
json.dump({'verts': int(len(Pn)), 'tris': int(len(F)), 'min': lo.tolist(), 'max': hi.tolist()}, open(f'{out}/alien3d.json', 'w'))
ioff = bv[j['images'][0]['bufferView']]
img = Image.open(io.BytesIO(bin_[ioff.get('byteOffset', 0):ioff.get('byteOffset', 0) + ioff['byteLength']])).convert('RGB')
img.resize((1024, 1024), Image.LANCZOS).save(f'{out}/alien3d_tex.webp', 'WEBP', quality=88, method=6)
print('вершин', len(Pn), 'байт', len(blob))
