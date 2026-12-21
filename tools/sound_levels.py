#!/usr/bin/env python3
"""Уровни громкости звуков: таблица «mean/peak dB» и поиск выбивающихся записей.

Зачем: звуки приходят из разных источников (записи животных, синтез, sfx-библиотеки),
и без проверки один и тот же жест ребёнка звучит то шёпотом, то в полную силу.
Скрипт меряет CATALOG-файлы через ffmpeg (volumedetect), считает эффективный уровень
`mean + 20*log10(catalog volume)` и печатает outliers относительно медианы группы.

Требуется только ffmpeg (numpy не нужен). Запуск из корня репозитория:

    python3 tools/sound_levels.py             # таблица + outliers
    python3 tools/sound_levels.py --family animals
    python3 tools/sound_levels.py --json      # машинный вывод

Ожидаемая реакция на outlier: либо поправить `volume` в SoundCatalog.kt (безопасно,
файлы не трогаются), либо заменить сам файл, если он записан с другим уровнем.
"""
import argparse
import json
import math
import pathlib
import re
import statistics
import subprocess
import sys

CATALOG = pathlib.Path("app/src/main/java/com/example/audio/SoundCatalog.kt")
RAW = pathlib.Path("app/src/main/res/raw")
FLAG_DB = 5.0


def parse_entries(text: str) -> list[dict]:
    """Разбирает SoundEntry(...) с балансировкой скобок (внутри есть listOf(...))."""
    entries, buf, depth = [], None, 0
    for line in text.splitlines():
        if buf is None:
            if "SoundEntry(" not in line:
                continue
            buf, depth = [], 0
            depth += line.count("(") - line.count(")")
            buf.append(line)
            if depth <= 0:
                entries.append("\n".join(buf))
                buf = None
        else:
            buf.append(line)
            depth += line.count("(") - line.count(")")
            if depth <= 0:
                entries.append("\n".join(buf))
                buf = None

    out = []
    for block in entries:
        name = re.search(r'name\s*=\s*"([^"]+)"', block)
        files = re.search(r'files\s*=\s*listOf\(([^)]*)\)', block)
        if not (name and files):
            continue
        volume = re.search(r'volume\s*=\s*([\d.]+)f', block)
        group = re.search(r'group\s*=\s*"([^"]+)"', block)
        out.append({
            "name": name.group(1),
            "files": [f.strip().strip('"') for f in files.group(1).split(",") if f.strip()],
            "volume": float(volume.group(1)) if volume else 1.0,
            "group": group.group(1) if group else "shared",
        })
    return out


def measure(name: str) -> float | None:
    """Средняя громкость файла в dBFS (ffmpeg volumedetect)."""
    path = RAW / f"{name}.ogg"
    if not path.is_file():
        return None
    proc = subprocess.run(
        ["ffmpeg", "-hide_banner", "-nostats", "-i", str(path), "-af", "volumedetect", "-f", "null", "-"],
        capture_output=True, text=True,
    )
    match = re.search(r"mean_volume:\s*(-?[\d.]+) dB", proc.stderr)
    return float(match.group(1)) if match else None


# Raw-звуки, играющиеся напрямую через SoundManager.play("bw_pop_1")/preloadRaw, включая те,
# что уже внесены в каталог (ROADMAP 132): скрипт показывает их по семействам с учётом volume.
RAW_FAMILIES = {
    "bw_pop": 0.7,      # хлопки плёнки: volume из SoundCatalog (group bubblewrap)
    "bw_rustle": 0.8,   # шорох плёнки
    "kc_whoosh": 0.65,  # кастрюля: whoosh
    "fx_it_inv": 1.0,
    "fx_it_drp": 1.0,
    "fx_it_dst": 1.0,
}


def measure_raw(path: pathlib.Path) -> tuple[float, float] | None:
    """(mean, peak) в dBFS через volumedetect + astats."""
    proc = subprocess.run(
        ["ffmpeg", "-hide_banner", "-nostats", "-i", str(path),
         "-af", "volumedetect,astats=metadata=1:reset=0", "-f", "null", "-"],
        capture_output=True, text=True,
    )
    mean = re.search(r"mean_volume:\s*(-?[\d.]+) dB", proc.stderr)
    peak = re.search(r"Peak level dB:\s*(-?[\d.]+)", proc.stderr)
    if not mean:
        return None
    return float(mean.group(1)), float(peak.group(1)) if peak else float("nan")


def raw_report(family: str | None) -> int:
    families = {family: RAW_FAMILIES[family]} if family in RAW_FAMILIES else RAW_FAMILIES
    found = 0
    for fam, volume in families.items():
        files = sorted(RAW.glob(f"{fam}*.ogg"))
        if not files:
            print(f"{fam}: файлов не найдено")
            continue
        eff_gain = 20 * math.log10(volume) if volume > 0 else -math.inf
        print(f"{fam}*  (volume={volume:g}, каталогом {eff_gain:+.1f} dB)")
        for path in files:
            m = measure_raw(path)
            if m is None:
                print(f"  {path.stem:16s} НЕ ДЕКодируется")
                continue
            mean, peak = m
            print(f"  {path.stem:16s} mean={mean:6.1f}  peak={peak:6.1f}  eff_mean={mean + eff_gain:6.1f}  eff_peak={peak + eff_gain:6.1f}")
            found += 1
        print()
    print(f"измерено raw-файлов: {found}")
    return 0 if found else 1


def main() -> int:
    parser = argparse.ArgumentParser(description="Проверка уровней громкости звуков")
    parser.add_argument("--family", help="только эта группа каталога (например, animals)")
    parser.add_argument("--raw", nargs="?", const="", default=None,
                        help="raw-звуки вне каталога по семействам (bw_pop, kc_whoosh, fx_it_inv, ...); без значения — все")
    parser.add_argument("--json", action="store_true", help="машинный вывод")
    parser.add_argument("--flag-db", type=float, default=FLAG_DB, help=f"порог outliers, dB (по умолчанию {FLAG_DB})")
    args = parser.parse_args()

    if not CATALOG.is_file() or not RAW.is_dir():
        print("Запустите из корня репозитория (нужны app/src/main/...)", file=sys.stderr)
        return 2

    if args.raw is not None:
        return raw_report(args.raw or None)

    rows = []
    for entry in parse_entries(CATALOG.read_text(encoding="utf-8")):
        if args.family and entry["group"] != args.family:
            continue
        means = [m for m in (measure(f) for f in entry["files"]) if m is not None]
        if not means:
            continue
        mean = statistics.mean(means)
        effective = mean + 20 * math.log10(entry["volume"]) if entry["volume"] > 0 else -math.inf
        rows.append({**entry, "mean_db": round(mean, 1), "effective_db": round(effective, 1)})

    if not rows:
        print("Не найдено ни одной измеренной записи", file=sys.stderr)
        return 1

    median = round(statistics.median(r["effective_db"] for r in rows), 1)
    for row in rows:
        row["delta_db"] = round(row["effective_db"] - median, 1)

    if args.json:
        print(json.dumps({"median_db": median, "entries": rows}, ensure_ascii=False, indent=2))
        return 0

    print(f"записей: {len(rows)}   медиана эффективного уровня: {median} dBFS\n")
    print(f"{'entry':26s} {'group':10s} {'mean':>7s} {'vol':>5s} {'eff':>7s} {'delta':>7s}")
    for row in sorted(rows, key=lambda r: -r["effective_db"]):
        flag = ""
        if row["delta_db"] > args.flag_db:
            flag = "  <-- ГРОМЧЕ"
        elif row["delta_db"] < -args.flag_db:
            flag = "  <-- тише"
        print(f"{row['name']:26s} {row['group']:10s} {row['mean_db']:7.1f} {row['volume']:5.2f} "
              f"{row['effective_db']:7.1f} {row['delta_db']:7.1f}{flag}")

    outliers = [r for r in rows if abs(r["delta_db"]) > args.flag_db]
    print(f"\nвыбиваются (> {args.flag_db:g} dB от медианы): {len(outliers)}")
    for row in sorted(outliers, key=lambda r: -abs(r["delta_db"])):
        print(f"  {row['name']}: {row['delta_db']:+.1f} dB  (volume={row['volume']})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
