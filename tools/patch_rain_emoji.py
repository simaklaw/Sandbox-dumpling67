#!/usr/bin/env python3
"""Убирает рендер эмодзи из комнаты «Дождик».

Заменяет `Text(text = a.emoji, fontSize = 46.sp, ...)` на рисованных зверушек
`ToyMeadowAnimal(kind = a.soundKey, ...)`.

Запуск из корня репозитория:

    git switch polish/no-emoji-rooms
    python3 tools/patch_rain_emoji.py

Также работает на ветке fix/cubes-physics, где патч применяется
автоматически вместе с физикой Кубиков.

Скрипт ничего не коммитит и не отправляет в GitHub: он только правит файл
и показывает diff.
"""
from difflib import unified_diff
from pathlib import Path
import subprocess

ALLOWED_BRANCHES = {"polish/no-emoji-rooms", "fix/cubes-physics"}
FILE = "app/src/main/java/com/example/ui/screens/RainScreen.kt"
BLOB = "7a8481a71438daf78b16a3983a26a24f5cf96018"

# Три импорта, без которых новый блок не скомпилируется.
IMPORTS = [
    ("import com.example.shared.withFrameNanosEco\n",
     "import com.example.shared.ToyMeadowAnimal\n"),
    ("import androidx.compose.foundation.layout.fillMaxSize\n",
     "import androidx.compose.foundation.layout.size\n"),
    ("import androidx.compose.ui.unit.IntOffset\n",
     "import androidx.compose.ui.unit.dp\n"),
]

OLD = """            Text(
                text = a.emoji,
                fontSize = 46.sp,
                modifier = Modifier
                    .offset { IntOffset(((a.xDp - 26f) * dens).toInt(), ((a.yDp - 52f - jump) * dens).toInt()) }
                    .graphicsLayer { rotationZ = tilt }
            )
"""

NEW = """            ToyMeadowAnimal(
                kind = a.soundKey,
                modifier = Modifier
                    .offset { IntOffset(((a.xDp - 26f) * dens).toInt(), ((a.yDp - 52f - jump) * dens).toInt()) }
                    .size(52.dp)
                    .graphicsLayer { rotationZ = tilt }
            )
"""


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], text=True).strip()


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit("[!] " + message)


require(git("rev-parse", "--show-prefix") == "", "Запустите скрипт из корня репозитория.")
current = git("branch", "--show-current")
require(
    current in ALLOWED_BRANCHES,
    f"Нужна одна из веток: {', '.join(sorted(ALLOWED_BRANCHES))}, текущая: {current}.",
)
require(not git("status", "--porcelain"), "В рабочей копии есть незакоммиченные изменения.")
require(git("rev-parse", "HEAD:" + FILE) == BLOB, "Изменилась исходная версия RainScreen.kt.")

path = Path(FILE)
before = path.read_text(encoding="utf-8")
text = before

require(text.count(OLD) == 1, "Не найден блок отрисовки зверушек (Text(a.emoji)).")
text = text.replace(OLD, NEW)

for anchor, addition in IMPORTS:
    if addition in text:
        continue
    require(text.count(anchor) == 1, f"Не найден якорь для импорта: {anchor!r}")
    text = text.replace(anchor, anchor + addition)

require(text != before, "Изменений нет.")

path.write_text(text, encoding="utf-8")

diff = "".join(unified_diff(
    before.splitlines(keepends=True),
    text.splitlines(keepends=True),
    fromfile="a/" + FILE,
    tofile="b/" + FILE,
))
print(diff)
print("Готово. Проверьте: git diff --stat")
print("Дальше: gradle :app:compileDebugKotlin && git commit -am \"Дождик: зверушки без эмодзи\"")

