#!/usr/bin/env python3
"""Stitch Paparazzi control-center quadrants into 1920x1080 renders + side-by-side comparisons.
usage: stitch_cc_renders.py <snapshots/images dir> <mockup screens dir> <out dir>"""
import glob, os, sys
from PIL import Image

src, mock, out = sys.argv[1:4]
os.makedirs(out, exist_ok=True)
for name in ("01-panel-open", "02-edit-mode", "03-fan-curve"):
    full = Image.new("RGB", (1920, 1080))
    for q in range(4):
        f = glob.glob(os.path.join(src, f"*_{name}-q{q}.png"))[0]
        full.paste(Image.open(f).convert("RGB"), ((q % 2) * 960, (q // 2) * 540))
    full.save(os.path.join(out, f"{name}.png"))
    m = Image.open(os.path.join(mock, f"{name}.png")).convert("RGB")
    box = (1920 - 790, 0, 1920, 1080)
    sbs = Image.new("RGB", (1580, 1080))
    sbs.paste(m.crop(box), (0, 0))
    sbs.paste(full.crop(box), (790, 0))
    sbs.save(os.path.join(out, f"{name}-vs-mockup.png"))
    print("wrote", name)
