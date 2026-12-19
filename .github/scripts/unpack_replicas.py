#!/usr/bin/env python3
"""Safely unpack the repository's replica ZIP archives, including nested ZIPs."""
from __future__ import annotations

import re
import zipfile
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[2]
DEST = ROOT / "replicas"
SOURCES = [
    "files (4).zip",
    "replica 2.zip",
    "replica саб.zip",
    "Реплики детских приложений.zip",
    "Скриншоты дебаг.zip",
]
MAX_FILE = 95 * 1024 * 1024
MAX_TOTAL = 1_500 * 1024 * 1024
MAX_ENTRIES = 50_000
MAX_DEPTH = 8

total_written = 0
total_entries = 0
extracted = 0
nested_count = 0
skipped: list[str] = []
errors: list[str] = []


def safe_relative(name: str) -> Path | None:
    name = name.replace("\\", "/")
    p = PurePosixPath(name)
    if p.is_absolute() or not p.parts or any(part in ("", ".", "..") for part in p.parts):
        return None
    if re.match(r"^[A-Za-z]:", name) or ".git" in p.parts:
        return None
    return Path(*p.parts)


def unpack_one(archive: Path, target: Path, depth: int) -> None:
    global total_written, total_entries, extracted, nested_count
    if depth > MAX_DEPTH:
        skipped.append(f"{archive}: превышена максимальная глубина вложенности")
        return
    try:
        with zipfile.ZipFile(archive) as zf:
            for info in zf.infolist():
                total_entries += 1
                if total_entries > MAX_ENTRIES:
                    raise RuntimeError(f"превышен лимит записей ZIP ({MAX_ENTRIES})")
                rel = safe_relative(info.filename)
                if rel is None:
                    skipped.append(f"{archive.name}: пропущен небезопасный путь {info.filename!r}")
                    continue
                mode = (info.external_attr >> 16) & 0o170000
                if mode == 0o120000:
                    skipped.append(f"{archive.name}: пропущена символическая ссылка {info.filename}")
                    continue
                out = target / rel
                if info.is_dir():
                    out.mkdir(parents=True, exist_ok=True)
                    continue
                if info.file_size > MAX_FILE:
                    skipped.append(f"{archive.name}: файл больше лимита 95 MiB: {info.filename} ({info.file_size} bytes)")
                    continue
                if total_written + info.file_size > MAX_TOTAL:
                    raise RuntimeError(f"превышен общий лимит распаковки ({MAX_TOTAL} bytes)")
                if out.exists():
                    skipped.append(f"{archive.name}: конфликт имени, оставлен существующий файл: {out.relative_to(DEST)}")
                    continue
                out.parent.mkdir(parents=True, exist_ok=True)
                written = 0
                try:
                    with zf.open(info) as src, out.open("xb") as dst:
                        while True:
                            chunk = src.read(1024 * 1024)
                            if not chunk:
                                break
                            written += len(chunk)
                            if written > MAX_FILE or total_written + written > MAX_TOTAL:
                                raise RuntimeError("превышен лимит распаковки во время чтения")
                            dst.write(chunk)
                    if written != info.file_size:
                        raise RuntimeError(f"размер не совпал: {info.filename}")
                except Exception:
                    out.unlink(missing_ok=True)
                    raise
                total_written += written
                extracted += 1
                if zipfile.is_zipfile(out):
                    nested_count += 1
                    nested_target = out.parent / (out.name[:-4] + ".contents")
                    unpack_one(out, nested_target, depth + 1)
    except (zipfile.BadZipFile, OSError, RuntimeError) as exc:
        errors.append(f"{archive}: {exc}")


def main() -> None:
    DEST.mkdir(parents=True, exist_ok=True)
    for name in SOURCES:
        source = ROOT / name
        if not source.is_file():
            errors.append(f"Не найден исходный архив: {name}")
            continue
        if not zipfile.is_zipfile(source):
            errors.append(f"Файл не является корректным ZIP: {name}")
            continue
        folder = DEST / Path(name).stem
        folder.mkdir(parents=True, exist_ok=True)
        unpack_one(source, folder, 0)

    report = [
        "# Отчёт распаковки архивов",
        "",
        f"- Обработано файлов: **{extracted}**",
        f"- Найдено вложенных ZIP: **{nested_count}**",
        f"- Распаковано данных: **{total_written / (1024 * 1024):.1f} MiB**",
        f"- Проверено ZIP-записей: **{total_entries}**",
        "",
        "## Исходные архивы",
        *[f"- `{name}`" for name in SOURCES],
        "",
        "## Пропуски",
    ]
    report.extend([f"- {item}" for item in skipped] if skipped else ["- Нет."])
    report.extend(["", "## Ошибки"])
    report.extend([f"- {item}" for item in errors] if errors else ["- Нет."])
    report.extend(["", "ZIP-файлы в корне репозитория не изменялись и не удалялись."])
    (DEST / "UNPACK_REPORT.md").write_text("\n".join(report) + "\n", encoding="utf-8")
    print("\n".join(report))
    if errors:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
