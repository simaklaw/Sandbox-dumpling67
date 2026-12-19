#!/usr/bin/env python3
"""Точечные правки Physics.kt для ветки fix/cubes-physics.

Файл ~46 КБ, поэтому правим его по месту, а не перезаписываем целиком.

Что исправляется:

1. Инверсия нормали контакта «шар — многогранник».
   addSphereContact() получает внешнюю нормаль грани (hull → sphere), а
   решатель solveVelocity() применяет +c.n к телу a и −c.n к телу b, то есть
   ждёт нормаль, направленную от b к a. Для flip=false (a=sphere, b=hull)
   нужна +n, для flip=true (a=hull, b=sphere) нужна −n. В коде было наоборот
   в обоих случаях — отсюда ощущение, что фигурки притягиваются.

2. Звук столкновения считался по полной скорости тела (vel.len()), а не по
   скорости сближения вдоль нормали. Шар, который спокойно катится по полу
   или по кубику, «стучал» на каждом кадре.

3. Пара сфер в совпавших центрах не получала контакта вообще (d < 1e-6 ->
   return), из-за чего могла остаться склеенной навсегда.

Запуск (из корня репозитория, на ветке fix/cubes-physics):

    git switch fix/cubes-physics
    python3 tools/patch_cubes_physics.py

Скрипт ничего не коммитит и не отправляет в GitHub — только печатает diff.
"""

from difflib import unified_diff
from pathlib import Path
import subprocess

BRANCH = "fix/cubes-physics"
REL = "app/src/main/java/com/example/physlab/core/Physics.kt"
EXPECTED_SHA = "74a84ceff11bb439406d931aa1a6ecca5c433c8b"


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def replace(text, old, new, count=1):
    found = text.count(old)
    require(
        found == count,
        f"Ожидалось совпадений: {count}, найдено: {found}\n---\n{old}\n---",
    )
    return text.replace(old, new)


require(git("rev-parse", "--show-prefix") == "", "Запустите скрипт из корня репозитория.")
require(git("branch", "--show-current") == BRANCH, f"Нужна ветка {BRANCH}.")
require(not git("status", "--porcelain"), "Рабочая копия не пуста — сначала сохраните изменения.")

blob = git("rev-parse", "HEAD:" + REL)
require(
    blob == EXPECTED_SHA,
    f"Physics.kt изменился: {blob}\nОжидался: {EXPECTED_SHA}",
)

path = Path(REL)
before = path.read_text(encoding="utf-8")
text = before


# ---------------------------------------------------------------------------
# 1. Направление нормали контакта шар ↔ многогранник
# ---------------------------------------------------------------------------
text = replace(
    text,
    "        val sg = if (flip) 1f else -1f\n",
    """        // Решатель (solveVelocity) применяет +c.n к телу a и -c.n к телу b,
        // поэтому нормаль контакта обязана быть направлена от b к a.
        // Входная нормаль поверхности (nx, ny, nz) направлена от hull к sphere:
        //   flip = false -> a = sphere, b = hull  -> нужна +n
        //   flip = true  -> a = hull,   b = sphere -> нужна -n
        val sg = if (flip) -1f else 1f
""",
)


# ---------------------------------------------------------------------------
# 2a. Звук касания шара о плоскость — только по скорости сближения
# ---------------------------------------------------------------------------
text = replace(
    text,
    "                impact(a, a.vel.len(), px, py, pz)\n",
    "                impact(a, -vn, px, py, pz)   // vn < 0 — шар движется к плоскости\n",
)


# ---------------------------------------------------------------------------
# 2b. Звук касания многогранника о плоскость — скорость точки контакта
# ---------------------------------------------------------------------------
text = replace(
    text,
    """            if (out[deepest].depth > 0f)
                impact(a, a.vel.len(), out[deepest].p.x, out[deepest].p.y, out[deepest].p.z)
""",
    """            if (out[deepest].depth > 0f) {
                // Скорость сближения вдоль нормали в точке контакта, а не полная
                // скорость тела: иначе кубик, который просто скользит или катится
                // по полу, звучит как удар на каждом кадре.
                val p = out[deepest].p
                val rx = p.x - a.pos.x; val ry = p.y - a.pos.y; val rz = p.z - a.pos.z
                val cvx = a.vel.x + a.ang.y * rz - a.ang.z * ry
                val cvy = a.vel.y + a.ang.z * rx - a.ang.x * rz
                val cvz = a.vel.z + a.ang.x * ry - a.ang.y * rx
                impact(a, -(cvx * pl.n.x + cvy * pl.n.y + cvz * pl.n.z), p.x, p.y, p.z)
            }
""",
)


# ---------------------------------------------------------------------------
# 2c. Звук касания шара о многогранник — относительная скорость по нормали
# ---------------------------------------------------------------------------
text = replace(
    text,
    "        impact(s, s.vel.len(), px, py, pz)\n",
    """        // Относительная скорость сближения вдоль нормали (hull -> sphere):
        // abs(vel.len()) давала бы звук даже от спокойного качения.
        val rsx = px - s.pos.x; val rsy = py - s.pos.y; val rsz = pz - s.pos.z
        val rhx = px - h.pos.x; val rhy = py - h.pos.y; val rhz = pz - h.pos.z
        val vsx = s.vel.x + s.ang.y * rsz - s.ang.z * rsy
        val vsy = s.vel.y + s.ang.z * rsx - s.ang.x * rsz
        val vsz = s.vel.z + s.ang.x * rsy - s.ang.y * rsx
        val vhx = h.vel.x + h.ang.y * rhz - h.ang.z * rhy
        val vhy = h.vel.y + h.ang.z * rhx - h.ang.x * rhz
        val vhz = h.vel.z + h.ang.x * rhy - h.ang.y * rhx
        val approach =
            -((vsx - vhx) * nx + (vsy - vhy) * ny + (vsz - vhz) * nz)
        impact(s, approach, px, py, pz)
""",
)


# ---------------------------------------------------------------------------
# 3. Совпавшие центры двух сфер не давали контакта
# ---------------------------------------------------------------------------
text = replace(
    text,
    """            val d = tA.len(); val r = a.radius + b.radius
            if (d < 1e-6f) return
            tA.scl(1f / d)
""",
    """            val d = tA.len(); val r = a.radius + b.radius
            if (d < 1e-6f) {
                // Совпавшие центры: детерминированное направление по id, иначе
                // пара сфер остаётся «склеенной» навсегда.
                tA.set(if (a.id < b.id) 1f else -1f, 0f, 0f)
            } else tA.scl(1f / d)
""",
)


require(text != before, "Правки не изменили файл.")

diff = unified_diff(
    before.splitlines(keepends=True),
    text.splitlines(keepends=True),
    fromfile="a/" + REL,
    tofile="b/" + REL,
)

print("".join(diff))
path.write_text(text, encoding="utf-8")
print()
print(f"Готово: {REL} обновлён. Проверьте `git diff` и запустите тесты.")
print("Коммит и отправка в GitHub не выполнялись.")
