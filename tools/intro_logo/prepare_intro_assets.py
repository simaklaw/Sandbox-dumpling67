#!/usr/bin/env python3
"""Prepare mobile intro assets from an extracted user-provided asset folder.

Usage:
  python3 tools/intro_logo/prepare_intro_assets.py --assets-root /path/to/extracted/archive

Requires Node.js/npm, @gltf-transform/cli and gltfpack. Only processed copies are written
into app/src/main/assets/intro; source GLBs and the VFX source image are never modified.
"""
from __future__ import annotations

import argparse
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image
import numpy as np

ROOT = Path(__file__).resolve().parents[2]
DEST = ROOT / "app/src/main/assets/intro"
MODEL_DEST = DEST / "models"
VFX_DEST = DEST / "vfx"
VFX_NAME = "image_4837d97a-9c19-4d19-9c35-279b826169a0_0.png"
ASSETS = (
    ("puzik", "meshy-model-2026-11-26T02-45-23-267Z.glb", 0.20),
    ("teddy", "meshy-model-2026-11-26T02-44-29-997Z.glb", 0.08),
    ("pelmen", "meshy-model-2026-11-26T02-45-01-447Z.glb", 0.16),
    ("room", "meshy-model-2026-11-26T02-45-35-288Z.glb", 0.10),
    ("logo", "meshy-model-2026-11-26T02-44-07-576Z.glb", 0.12),
    ("backdrop", "meshy-model-2026-11-26T02-46-08-517Z.glb", 0.10),
)


def find_one(root: Path, filename: str) -> Path:
    matches = list(root.rglob(filename))
    if len(matches) != 1:
        raise SystemExit(f"Expected exactly one {filename!r} under {root}; found {len(matches)}")
    return matches[0]


def run_transform(src: Path, resized: Path) -> None:
    cli = shutil.which("gltf-transform")
    if cli:
        command = [cli, "resize", str(src), str(resized), "--width", "1024", "--height", "1024"]
    else:
        npx = shutil.which("npx")
        if not npx:
            raise SystemExit("Install Node.js/npm and @gltf-transform/cli, or put gltf-transform on PATH")
        command = [npx, "--yes", "@gltf-transform/cli", "resize", str(src), str(resized), "--width", "1024", "--height", "1024"]
    subprocess.run(command, check=True)


def run_gltfpack(src: Path, out: Path, ratio: float) -> None:
    cli = shutil.which("gltfpack")
    if cli:
        command = [cli, "-i", str(src), "-o", str(out), "-si", str(ratio), "-kn", "-km"]
    else:
        npx = shutil.which("npx")
        if not npx:
            raise SystemExit("Install gltfpack or make npx available on PATH")
        command = [npx, "--yes", "gltfpack", "-i", str(src), "-o", str(out), "-si", str(ratio), "-kn", "-km"]
    subprocess.run(command, check=True)


def remove_white_matte(src: Path, dest: Path) -> None:
    """Keep original RGB while deriving soft alpha from distance to the white sheet matte."""
    rgb = np.asarray(Image.open(src).convert("RGB"), dtype=np.float32)
    distance = np.clip((255.0 - rgb.min(axis=2)) / 255.0, 0.0, 1.0)
    alpha = np.power(distance, 0.78)
    rgba = np.dstack((rgb.astype(np.uint8), np.round(alpha * 255).astype(np.uint8)))
    Image.fromarray(rgba, "RGBA").save(dest, optimize=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--assets-root", type=Path, required=True, help="Extracted user asset archive")
    args = parser.parse_args()
    source_root = args.assets_root.expanduser().resolve()
    if not source_root.is_dir():
        raise SystemExit(f"Asset directory does not exist: {source_root}")

    MODEL_DEST.mkdir(parents=True, exist_ok=True)
    VFX_DEST.mkdir(parents=True, exist_ok=True)
    for name, filename, ratio in ASSETS:
        src = find_one(source_root, filename)
        resized = MODEL_DEST / f".{name}-resized.glb"
        out = MODEL_DEST / f"{name}.glb"
        run_transform(src, resized)
        try:
            run_gltfpack(resized, out, ratio)
        finally:
            resized.unlink(missing_ok=True)
        print(f"{name}: {src.stat().st_size / 1_000_000:.2f} MB -> {out.stat().st_size / 1_000_000:.2f} MB", flush=True)

    vfx = find_one(source_root, VFX_NAME)
    vfx_out = VFX_DEST / "vfx-sheet.png"
    remove_white_matte(vfx, vfx_out)
    print(f"VFX: {vfx.name} -> {vfx_out} ({vfx_out.stat().st_size / 1_000_000:.2f} MB)")


if __name__ == "__main__":
    main()
