from pathlib import Path
from difflib import unified_diff
from textwrap import indent
import subprocess

BRANCH = "fix/playroom-motion"
BASE = "app/src/main/java/com/example/"
TEST = "app/src/test/java/com/example/"

originals = {}
changes = {}


def git(*args):
    return subprocess.check_output(
        ["git", *args],
        text=True
    ).strip()


def require(condition, message):
    if not condition:
        raise SystemExit(message)


require(
    git("rev-parse", "--show-prefix") == "",
    "Запустите скрипт из корня репозитория."
)

require(
    git("branch", "--show-current") == BRANCH,
    f"Необходима рабочая ветка {BRANCH}."
)

require(
    not git("status", "--porcelain"),
    "Рабочая копия содержит изменения. Сначала сохраните их."
)


def read_source(relative_path, expected_sha):
    path = BASE + relative_path

    require(
        git("rev-parse", "HEAD:" + path) == expected_sha,
        f"Изменилась исходная версия: {path}"
    )

    content = Path(path).read_text(encoding="utf-8")
    originals[path] = content

    return path, content


def replace(text, old, new, count=1):
    actual = text.count(old)

    require(
        actual == count,
        f"Ожидалось совпадений: {count}, найдено: {actual}\n{old}"
    )

    return text.replace(old, new)


def section(text, start, end):
    require(
        text.count(start) == 1,
        f"Неоднозначное начало блока: {start}"
    )

    i = text.index(start)
    j = text.index(end, i + len(start))

    return text[i:j]


def replace_lines(text, start, end, content):
    i = text.index(start)
    j = text.index(end, i + len(start))

    first = text.rfind("\n", 0, i) + 1
    last = text.rfind("\n", 0, j) + 1

    padding = text[first:i]

    require(
        not padding.strip(),
        f"Неожиданный формат блока: {start}"
    )

    return (
        text[:first]
        + indent(content.strip("\n") + "\n", padding)
        + text[last:]
    )


def new_file(path, content):
    require(
        not Path(path).exists(),
        f"Файл уже существует: {path}"
    )

    changes[path] = content.strip("\n") + "\n"


# ============================================================
# 1. КУБИКИ: КОНТАКТЫ, НАПРАВЛЕНИЕ ИМПУЛЬСА, ЗВУКИ
# ============================================================

physics_path, physics = read_source(
    "physlab/core/Physics.kt",
    "74a84ceff11bb439406d931aa1a6ecca5c433c8b"
)

physics = replace(
    physics,
    "val sg = if (flip) 1f else -1f",
    """// Нормаль решателя направлена от b к a.
        // Входная нормаль поверхности направлена от hull к sphere.
        val sg = if (flip) -1f else 1f"""
)

# При совпадении центров два шара не должны навсегда
# оставаться внутри друг друга.

physics = replace(
    physics,
    """if (d < 1e-6f) return
            tA.scl(1f / d)""",
    """if (d < 1e-6f) {
                tA.set(if (a.id < b.id) 1f else -1f, 0f, 0f)
            } else {
                tA.scl(1f / d)
            }"""
)

# Звуковой эффект только при сближении шаров.

physics = replace(
    physics,
    "impact(a, abs(rel), px, py, pz)",
    "impact(a, rel, px, py, pz)"
)

# Качение по поверхности не является ударом.

physics = replace(
    physics,
    "impact(a, a.vel.len(), px, py, pz)",
    "impact(a, -vn, px, py, pz)"
)

# Для многогранника учитываем движение точки контакта,
# включая вращение тела.

physics = replace(
    physics,
    """if (out[deepest].depth > 0f)
                impact(a, a.vel.len(), out[deepest].p.x, out[deepest].p.y, out[deepest].p.z)""",
    """if (out[deepest].depth > 0f) {
                val p = out[deepest].p
                val v = a.velAt(tA.set(p).sub(a.pos), tB)
                impact(a, -v.dot(pl.n), p.x, p.y, p.z)
            }"""
)

# Шар и многогранник: важна относительная скорость
# сближения по нормали, а не полная скорость шара.

physics = replace(
    physics,
    "impact(s, s.vel.len(), px, py, pz)",
    """val vh = h.velAt(tA.set(px, py, pz).sub(h.pos), tB)
        val vs = s.velAt(tA.set(px, py, pz).sub(s.pos), tC)
        val approach =
            (vh.x - vs.x) * nx +
            (vh.y - vs.y) * ny +
            (vh.z - vs.z) * nz
        impact(s, approach, px, py, pz)"""
)

changes[physics_path] = physics


# ============================================================
# 2. КУБИКИ: СОГЛАСОВАННЫЙ ОБХОД ВЕРШИН
# ============================================================

shapes_path, shapes = read_source(
    "physlab/core/Shapes.kt",
    "fb84d6e42fa9544d9df44e2ec1c146bec46d6019"
)

shapes = replace(
    shapes,
    """if (out.x * cx * k + out.y * cy * k + out.z * cz * k < 0f) out.neg()""",
    """if (out.x * cx * k + out.y * cy * k + out.z * cz * k < 0f) {
            // Нормаль и направление обхода должны быть согласованы.
            out.neg()
            idx.reverse()
        }"""
)

changes[shapes_path] = shapes


# ============================================================
# 3. ДАМПЛИНГ: НЕПРЕРЫВНАЯ ОПОРНАЯ ПОВЕРХНОСТЬ
# ============================================================

runner_path, runner = read_source(
    "physics/runner/PelmenRunnerPhysicsEngine.kt",
    "0b987f662d570d3dd31ccc67288d9c560a62b0e6"
)

track = section(
    runner,
    "private fun generateTrackAhead(targetX: Float)",
    "fun buildGroundSegment("
)

updated_track = track


def continuous_ground(text, first_end, second_start,
                      ice=False, count=1):

    args = (
        "groundY, isIceChamberGround = true"
        if ice else "groundY"
    )

    text = replace(
        text,
        f"buildGroundSegment(nextSpawnX, nextSpawnX + {first_end}, {args})",
        f"buildGroundSegment(nextSpawnX, endX, {args})",
        count
    )

    old_second = (
        f"buildGroundSegment(nextSpawnX + "
        f"{second_start}, endX, {args})"
    )

    require(
        text.count(old_second) == 1,
        f"Не найдена вторая часть пола: {old_second}"
    )

    lines = text.splitlines(keepends=True)

    return "".join(
        line for line in lines
        if line.strip() != old_second
    )


# Кухня: непрерывный пол под поднятой платформой.

updated_track = continuous_ground(
    updated_track,
    "segmentLength * 0.25f",
    "segmentLength * 0.75f"
)

# Ледяная камера: непрерывный ледяной пол.

updated_track = continuous_ground(
    updated_track,
    "segmentLength * 0.3f",
    "segmentLength * 0.8f",
    ice=True
)

# Ледяная камера: устранение двух разрывов по 0,5 м.

for old_end, new_end in [
    ("4f", "4.5f"),
    ("3f", "3.5f")
]:
    updated_track = replace(
        updated_track,
        f"buildGroundSegment(nextSpawnX, nextSpawnX + {old_end}, groundY, isIceChamberGround = true)",
        f"buildGroundSegment(nextSpawnX, nextSpawnX + {new_end}, groundY, isIceChamberGround = true)"
    )

# Облачная чайная: непрерывная земля под лестницей.

updated_track = continuous_ground(
    updated_track,
    "4f",
    "segmentLength * 0.8f"
)

# Облачная чайная и облачная кухня:
# две дополнительные поднятые платформы.

updated_track = replace(
    updated_track,
    "buildGroundSegment(nextSpawnX, nextSpawnX + 3f, groundY)",
    "buildGroundSegment(nextSpawnX, endX, groundY)",
    2
)

for length in ("0.65f", "0.5f"):
    old = (
        "buildGroundSegment(nextSpawnX + 4f + "
        f"segmentLength * {length}, endX, groundY)"
    )

    require(
        updated_track.count(old) == 1,
        f"Не найден ожидаемый участок: {old}"
    )

    updated_track = "".join(
        line for line in updated_track.splitlines(keepends=True)
        if line.strip() != old
    )

runner = replace(runner, track, updated_track)

changes[runner_path] = runner


# ============================================================
# 4. СТРЕЛЬБА: ОТДЕЛЬНЫЙ МОДУЛЬ БАЛЛИСТИКИ
# ============================================================

screen_path, screen = read_source(
    "ui/screens/ScarecrowArcheryScreen.kt",
    "6034eebf482931587531129382567bf78c076533"
)

old_logic = section(
    screen,
    "// Физика в dp:",
    "@Composable\nfun ScarecrowArcheryScreen("
)

screen_constants = section(
    old_logic,
    "private const val ARROW_LEN_DP",
    "/** Минимальное расстояние"
)

logic = replace(old_logic, screen_constants, "")

# Оставляем константы визуализации внутри экрана.

screen = replace(
    screen,
    old_logic,
    screen_constants.rstrip() + "\n\n"
)

# Открываем только функции, необходимые экрану и тестам.

for name in ("GRAVITY_DP", "MAX_PULL_DP", "MIN_PULL_DP"):
    logic = replace(
        logic,
        f"private const val {name}",
        f"const val {name}"
    )

for name in ("upwardPull", "aimPull", "hitZoneAt"):
    logic = replace(
        logic,
        f"private fun {name}(",
        f"fun {name}("
    )

# Стойка остаётся в дизайне, но не блокирует полёт.

logic = replace(
    logic,
    """    if (abs(lx) <= 14f * u && ly in (118f * u)..(200f * u)) return HitZone.BODY
""",
    ""
)

logic = replace(
    logic,
    "// туловище и шест",
    "// Туловище. Декоративная стойка не является мишенью."
)

# Помощь прицеливания использует ту же аналитическую
# траекторию, что и реальный полёт.

logic = replace_lines(
    logic,
    "var p = start",
    "return best",
    """
for (i in 1..216) {
    val t = i / 90f
    val p = positionAt(start, v0, g, t)
    val dx = p.x - target.x - targetVx * t
    val dy = p.y - target.y
    val d = hypot(dx, dy)
    if (d < best) best = d

    // Обе составляющие расстояния уже увеличиваются.
    if (dy >= 0f && v0.y + g * t >= 0f &&
        dx * (v0.x - targetVx) >= 0f) break
}
"""
)

extra_logic = """
data class Shot(
    val start: Offset,
    val velocity: Offset,
    val gravity: Float,
    val pull: Offset,
    val power: Float
)

fun targetScale(
    width: Float,
    height: Float,
    density: Float
): Float {
    if (width <= 0f || height <= 0f || density <= 0f)
        return 0f

    return minOf(
        1.25f,
        width / (320f * density),
        height / (720f * density)
    )
}

fun positionAt(
    start: Offset,
    velocity: Offset,
    gravity: Float,
    time: Float
): Offset = Offset(
    start.x + velocity.x * time,
    start.y + velocity.y * time +
        0.5f * gravity * time * time
)

fun prepare(
    bow: Offset,
    drag: Offset,
    density: Float,
    target: Offset,
    targetVx: Float,
    targetScale: Float
): Shot? {
    if (density <= 0f || bow == Offset.Zero) return null

    val length = drag.getDistance()

    if (!length.isFinite() ||
        length < MIN_PULL_DP * density
    ) return null

    val pull = upwardPull(aimPull(drag) / length)

    val power = (
        length / (MAX_PULL_DP * density)
    ).coerceIn(0f, 1f)

    val g = GRAVITY_DP * density
    val start = bow - pull * (20f * density / 2.75f)
    val initial = -pull * launchSpeed(power, g, bow.y)

    val velocity = if (
        target != Offset.Zero && targetScale > 0f
    ) {
        assistLaunch(
            start,
            initial,
            g,
            target + Offset(0f, -10f * density * targetScale),
            targetVx,
            110f * density
        )
    } else initial

    return Shot(start, velocity, g, pull, power)
}
"""

module = (
    "package com.example.screens.Archery\n\n"
    "import androidx.compose.ui.geometry.Offset\n"
    "import androidx.compose.ui.geometry.lerp\n"
    "import kotlin.math.*\n\n"
    "internal object ArcheryFlight {\n"
    + indent(logic.rstrip(), "    ")
    + "\n\n"
    + indent(extra_logic.strip(), "    ")
    + "\n}\n"
)

new_file(
    BASE + "screens/Archery/ArcheryFlight.kt",
    module
)


# ============================================================
# 5. ПОДКЛЮЧЕНИЕ БАЛЛИСТИКИ К ЭКРАНУ
# ============================================================

imports = "import com.example.screens.Archery.*\n"

for member in (
    "GRAVITY_DP",
    "MAX_PULL_DP",
    "MIN_PULL_DP",
    "aimPull",
    "upwardPull",
    "hitZoneAt"
):
    imports += (
        "import com.example.screens.Archery."
        f"ArcheryFlight.{member}\n"
    )

screen = replace(
    screen,
    "import com.example.screens.Archery.*\n",
    imports
)

screen = replace(
    screen,
    "scarecrowScale = (width / (320f * density)).coerceIn(0.85f, 1.25f)",
    "scarecrowScale = ArcheryFlight.targetScale(width, height, density)"
)

# Расчёт в одном месте, повторно используется в отрисовке
# и обработчике отпускания тетивы.

anchor = (
    "    var scarecrowScale by remember "
    "{ mutableFloatStateOf(1f) }"
)

screen = replace(
    screen,
    anchor,
    anchor + """

    val pendingShot by remember(dens) {
        derivedStateOf {
            if (!isDraggingBow || reloadSec > 0f) null
            else ArcheryFlight.prepare(
                bowCenterPx,
                bowDragOffsetPx,
                dens,
                scarecrowCenterPx,
                scarecrowVxPx,
                scarecrowScale
            )
        }
    }"""
)

screen = replace(
    screen,
    "                    val minPullDistPx = MIN_PULL_DP.dp.toPx()\n",
    ""
)

screen = screen.replace(
    ".pointerInput(Unit) {",
    ".pointerInput(dens) {",
    2
)

screen = replace_lines(
    screen,
    "val aimed = aimPull(bowDragOffsetPx)",
    "vibAmpPx = pullDistance * 0.55f",
    """
val shot = pendingShot
if (shot != null) {
    shoot(shot.start, shot.velocity, shot.power)
    vibDir = shot.pull
"""
)

screen = replace_lines(
    screen,
    "if (isDraggingBow && pullDist >= 20.dp.toPx()) {",
    "drawPlasticineBow(",
    """
pendingShot?.let { shot ->
    drawDottedTrajectory(
        startPos = shot.start,
        initialVelocity = shot.velocity,
        gravity = shot.gravity,
        power = shot.power
    )
}

"""
)

screen = replace_lines(
    screen,
    "arrow.velocity = Offset(arrow.velocity.x, arrow.velocity.y + g * sdt)",
    "if (scarecrowCenterPx != Offset.Zero) {",
    """
arrow.position = ArcheryFlight.positionAt(
    arrow.position,
    arrow.velocity,
    g,
    sdt
)
arrow.velocity = Offset(
    arrow.velocity.x,
    arrow.velocity.y + g * sdt
)
"""
)

changes[screen_path] = screen


# ============================================================
# 6. РЕГРЕССИОННЫЕ АВТОТЕСТЫ
# ============================================================

new_file(
    TEST + "motion/PlayroomMotionTest.kt",
    """
package com.example.motion

import androidx.compose.ui.geometry.Offset
import com.example.screens.Archery.ArcheryFlight
import com.example.screens.Archery.HitZone
import com.example.physlab.core.Materials
import com.example.physlab.core.ShapeKit
import com.example.physlab.core.V3
import com.example.physlab.core.World
import com.example.physics.runner.PelmenRunnerPhysicsEngine
import com.example.physics.runner.RunnerEntityType
import com.example.physics.runner.RunnerUserData
import org.jbox2d.common.Vec2
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class PlayroomMotionTest {

    @Test
    fun archeryHasClearLaunchZone() {
        val screens = listOf(
            320 to 480,
            360 to 600,
            360 to 640,
            360 to 800,
            600 to 600,
            800 to 360
        )

        for ((w, h) in screens) {
            for (d in listOf(1f, 2f, 3f, 3.5f)) {
                val width = w * d
                val height = h * d

                val scale = ArcheryFlight.targetScale(
                    width, height, d
                )

                val bow = Offset(
                    width * 0.5f,
                    height * 0.68f
                )

                val target = Offset(
                    width * 0.5f,
                    height * 0.30f
                )

                val u = scale * d

                assertNull(
                    ArcheryFlight.hitZoneAt(0f, 160f * u, u)
                )

                assertEquals(
                    HitZone.BODY,
                    ArcheryFlight.hitZoneAt(0f, 60f * u, u)
                )

                for (dy in listOf(-120f, 30f, 90f, 150f)) {
                    val shot = requireNotNull(
                        ArcheryFlight.prepare(
                            bow,
                            Offset(0f, dy * d),
                            d,
                            target,
                            0f,
                            scale
                        )
                    )

                    assertTrue(shot.velocity.y < 0f)

                    assertTrue(
                        shot.start.y >
                            target.y + 200f * u + 20f * d
                    )

                    val next = ArcheryFlight.positionAt(
                        shot.start,
                        shot.velocity,
                        shot.gravity,
                        1f / 60f
                    )

                    assertTrue(next.y < shot.start.y)
                }
            }
        }
    }

    @Test
    fun diagonalShotsFollowTheGesture() {
        val bow = Offset(180f, 460f)

        for (side in listOf(-1f, 1f)) {
            val shot = requireNotNull(
                ArcheryFlight.prepare(
                    bow,
                    Offset(side * 60f, 100f),
                    1f,
                    Offset(180f, 200f),
                    0f,
                    1f
                )
            )

            assertTrue(shot.velocity.x * side < 0f)
            assertTrue(shot.velocity.y < 0f)
        }
    }

    @Test
    fun shortTouchDoesNotLaunchArrow() {
        assertNull(
            ArcheryFlight.prepare(
                Offset(180f, 460f),
                Offset(0f, 10f),
                1f,
                Offset(180f, 200f),
                0f,
                1f
            )
        )
    }

    @Test
    fun ballisticSubstepsMatchAnalyticalPosition() {
        val start = Offset(180f, 420f)
        val velocity = Offset(120f, -850f)
        val g = 1120f
        val dt = 1f / 120f

        var p = start
        var v = velocity

        repeat(36) {
            p = ArcheryFlight.positionAt(p, v, g, dt)
            v = Offset(v.x, v.y + g * dt)
        }

        val expected = ArcheryFlight.positionAt(
            start, velocity, g, 36f * dt
        )

        assertEquals(expected.x, p.x, 0.01f)
        assertEquals(expected.y, p.y, 0.01f)
    }

    @Test
    fun sphereIsRepelledByBothSidesOfBox() {
        for (side in listOf(-1f, 1f)) {
            val world = World()
            world.gravity = 0f

            world.add(
                ShapeKit.BOX, 1f, 0, Materials.WOOD,
                0f, 5f, 0f,
                frozen = true
            )

            val ball = world.add(
                ShapeKit.SPHERE, 1f, 0, Materials.WOOD,
                side * 0.96f, 5f, 0f,
                vx = -3f * side
            )

            repeat(4) {
                world.step(1f / 60f)
            }

            assertTrue(ball.vel.x * side > 0f)
            assertTrue(ball.pos.x * side > 0.96f)
            assertTrue(world.links.isEmpty())
        }
    }

    @Test
    fun separatingSphereDoesNotPlayImpact() {
        val world = World()
        world.gravity = 0f

        var impacts = 0

        world.onImpact = { _, _, _, _, _ ->
            impacts++
        }

        world.add(
            ShapeKit.BOX, 1f, 0, Materials.WOOD,
            0f, 5f, 0f,
            frozen = true
        )

        val ball = world.add(
            ShapeKit.SPHERE, 1f, 0, Materials.WOOD,
            0.98f, 5f, 0f,
            vx = 4f
        )

        repeat(4) {
            world.step(1f / 60f)
        }

        assertTrue(ball.vel.x > 0f)
        assertEquals(0, impacts)
    }

    @Test
    fun coincidentSpheresSeparate() {
        val world = World()
        world.gravity = 0f

        val a = world.add(
            ShapeKit.SPHERE, 1f, 0, Materials.WOOD,
            0f, 5f, 0f
        )

        val b = world.add(
            ShapeKit.SPHERE, 1f, 0, Materials.WOOD,
            0f, 5f, 0f
        )

        repeat(20) {
            world.step(1f / 60f)
        }

        assertTrue(abs(a.pos.x - b.pos.x) > 0.1f)
    }

    @Test
    fun hullWindingMatchesItsNormals() {
        for (type in listOf(
            ShapeKit.BOX,
            ShapeKit.CYLINDER,
            ShapeKit.CONE,
            ShapeKit.PLANK,
            ShapeKit.PYRAMID
        )) {
            val hull = requireNotNull(
                ShapeKit.hullFor(type, 1f)
            )

            for (face in hull.faces) {
                val a = hull.v[face.idx[0]]
                val b = hull.v[face.idx[1]]
                val c = hull.v[face.idx[2]]

                val ab = V3().set(b).sub(a)
                val ac = V3().set(c).sub(a)
                val normal = V3()

                ab.cross(ac, normal)

                assertTrue(normal.dot(face.n) > 0f)
            }
        }
    }

    @Test
    fun runnerHasContinuousFloorAcrossBiomes() {
        val engine = PelmenRunnerPhysicsEngine()

        for (x in 3..1200 step 16) {
            engine.heroBody.setTransform(
                Vec2(x.toFloat(), -5f),
                0f
            )

            engine.step(1f / 60f)

            val spans = mutableListOf<Pair<Float, Float>>()

            var current: org.jbox2d.dynamics.Body? =
                engine.world.bodyList

            while (current != null) {
                val body = current
                current = body.next

                val data =
                    body.fixtureList?.userData as? RunnerUserData
                        ?: continue

                if (
                    data.type != RunnerEntityType.GROUND &&
                    data.type != RunnerEntityType.PLATFORM_ICE
                ) continue

                val top = body.position.y - data.height / 2f

                if (abs(top - engine.groundY) > 0.11f)
                    continue

                spans.add(
                    body.position.x - data.width / 2f to
                        body.position.x + data.width / 2f
                )
            }

            var covered = x.toFloat()

            for ((left, right) in spans.sortedBy { it.first }) {
                if (left <= covered + 0.002f) {
                    covered = maxOf(covered, right)
                }
            }

            assertTrue(
                "Разрыв пола перед координатой $x",
                covered >= x + 40f
            )
        }
    }
}
"""
)


# ============================================================
# 7. ФОРМИРОВАНИЕ И ПРОВЕРКА ЕДИНОГО GIT-ПАТЧА
# ============================================================

patch = []

for path, content in changes.items():

    is_new = path not in originals
    before = originals.get(path, "")

    require(
        before != content,
        f"Нет изменений в {path}"
    )

    patch.append(f"diff --git a/{path} b/{path}\n")

    if is_new:
        patch.append("new file mode 100644\n")

    diff = unified_diff(
        before.splitlines(keepends=True),
        content.splitlines(keepends=True),
        fromfile="/dev/null" if is_new else "a/" + path,
        tofile="b/" + path
    )

    for line in diff:
        if line.endswith("\n"):
            patch.append(line)
        else:
            patch.append(
                line + "\n\\ No newline at end of file\n"
            )

data = "".join(patch).encode("utf-8")

for options in (
    ["--check", "--index"],
    ["--index"]
):
    subprocess.run(
        ["git", "apply", *options, "-"],
        input=data,
        check=True
    )

subprocess.run(
    ["git", "diff", "--cached", "--check"],
    check=True
)

subprocess.run(
    ["git", "diff", "--cached", "--stat"],
    check=True
)

print()
print("Изменения успешно применены в рабочей копии.")
print("Проверьте git diff --cached и запустите тесты.")
print("Коммит и отправка в GitHub не выполнялись.")
print("Скрипт залит в проект.")
