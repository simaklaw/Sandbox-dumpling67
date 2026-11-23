#!/usr/bin/env python3
"""build.py <папка_с_gltf> <out.js>: модели Quaternius (CC0, glTF со скиннингом) → plush_models.js для «Хваталки».

Берётся поза покоя (сырые позиции вершин), цвет «запекается» в вершины: из текстуры по UV или из baseColorFactor
материала (× COLOR_0, если есть). Выход — по одному base64-блоку на зверя: позиции uint16 в габарите модели,
нормали int8, цвета uint8 (sRGB), индексы uint16. Размер 15–45 КБ на модель, текстур в игре нет.
Нужны numpy и Pillow.
"""
import base64, io, json, struct, sys
from pathlib import Path
import numpy as np
from PIL import Image

NAMES = ['horse', 'alpaca', 'shiba', 'husky', 'deer']
DT = {5120: 'i1', 5121: 'u1', 5122: 'i2', 5123: 'u2', 5125: 'u4', 5126: 'f4'}
NC = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}


def lin2srgb(x):
    x = np.clip(x, 0, 1)
    return np.where(x <= 0.0031308, x * 12.92, 1.055 * np.power(x, 1 / 2.4) - 0.055)


def srgb2lin(x):
    return np.where(x <= 0.04045, x / 12.92, np.power((x + 0.055) / 1.055, 2.4))


def convert(path):
    j = json.load(open(path))
    buf = base64.b64decode(j['buffers'][0]['uri'].split(',', 1)[1])

    def acc(i):
        a = j['accessors'][i]
        v = j['bufferViews'][a['bufferView']]
        dt, nc = np.dtype('<' + DT[a['componentType']]), NC[a['type']]
        stride = v.get('byteStride') or dt.itemsize * nc
        off = v.get('byteOffset', 0) + a.get('byteOffset', 0)
        raw = np.frombuffer(buf, dtype=np.uint8, count=stride * (a['count'] - 1) + dt.itemsize * nc, offset=off)
        rows = np.lib.stride_tricks.as_strided(raw, shape=(a['count'], dt.itemsize * nc), strides=(stride, 1))
        out = np.ascontiguousarray(rows).view(dt).reshape(a['count'], nc).astype(np.float64)
        if a.get('normalized'):
            out /= np.iinfo(dt).max
        return out

    tex = None
    if j.get('images'):
        im = j['images'][0]
        if 'uri' in im:
            data = base64.b64decode(im['uri'].split(',', 1)[1])
        else:
            bv = j['bufferViews'][im['bufferView']]
            data = buf[bv.get('byteOffset', 0):bv.get('byteOffset', 0) + bv['byteLength']]
        tex = np.asarray(Image.open(io.BytesIO(data)).convert('RGB'), dtype=np.float64) / 255.0
    P, N, C, I = [], [], [], []
    base = 0
    for prim in j['meshes'][0]['primitives']:
        at = prim['attributes']
        pos, nor, idx = acc(at['POSITION']), acc(at['NORMAL']), acc(prim['indices']).astype(np.int64).ravel()
        mat = j['materials'][prim['material']]['pbrMetallicRoughness']
        if 'baseColorTexture' in mat and 'TEXCOORD_0' in at:
            uv = acc(at['TEXCOORD_0'])
            h, w = tex.shape[:2]
            x = np.clip((uv[:, 0] % 1.0) * w, 0, w - 1).astype(int)
            y = np.clip((uv[:, 1] % 1.0) * h, 0, h - 1).astype(int)
            col = tex[y, x]  # sRGB
        else:
            f = np.array(mat.get('baseColorFactor', [1, 1, 1, 1])[:3])
            lin = np.tile(f, (len(pos), 1))
            if 'COLOR_0' in at:
                lin = lin * acc(at['COLOR_0'])[:, :3]
            col = lin2srgb(lin)
        P.append(pos); N.append(nor); C.append(col); I.append(idx + base)
        base += len(pos)
    P, N, C, I = map(np.concatenate, (P, N, C, I))
    lo, hi = P.min(0), P.max(0)
    q = np.round((P - lo) / np.maximum(hi - lo, 1e-9) * 65535).astype('<u2')
    n = N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)
    nb = np.round(n * 127).astype('i1')
    cb = np.round(np.clip(C, 0, 1) * 255).astype('u1')
    blob = q.tobytes() + nb.tobytes() + cb.tobytes() + I.astype('<u2').tobytes()
    return {'min': [round(float(v), 4) for v in lo], 'max': [round(float(v), 4) for v in hi],
            'v': int(len(P)), 'i': int(len(I)), 'd': base64.b64encode(blob).decode()}


src, out = Path(sys.argv[1]), Path(sys.argv[2])
models = {n: convert(src / f'{n}.gltf') for n in NAMES}
js = ['// Сгенерировано tools/quaternius/build.py из паков Quaternius (CC0). Не править руками.',
      '// Формат блока d (base64): позиции uint16×3×v, нормали int8×3×v, цвета uint8×3×v (sRGB), индексы uint16×i.',
      'export const MODELS = {']
for n, m in models.items():
    js.append(f"  {n}: {json.dumps({k: m[k] for k in ('min', 'max', 'v', 'i')})[:-1]}, \"d\": \"{m['d']}\"}},")
js.append('};\n')
out.write_text('\n'.join(js), encoding='utf-8')
for n, m in models.items():
    print(n, m['v'], 'вершин', m['i'] // 3, 'треуг.', len(m['d']) // 1024, 'КБ')
