#!/usr/bin/env python3
"""Stitch any Paparazzi "<name>-q0..3" quadrant set into 1920x1080 PNGs.
usage: stitch_renders.py <snapshots/images dir> <out dir> [name-filter]"""
import glob, os, re, sys
from PIL import Image
src, out = sys.argv[1:3]
flt = sys.argv[3] if len(sys.argv) > 3 else ""
os.makedirs(out, exist_ok=True)
names = sorted({re.sub(r"-q[0-3]\.png$", "", os.path.basename(f)).split("_")[-1] for f in glob.glob(os.path.join(src, "*-q0.png"))})
for n in names:
    if flt not in n: continue
    full = Image.new("RGB", (1920, 1080))
    for q in range(4):
        full.paste(Image.open(glob.glob(os.path.join(src, f"*_{n}-q{q}.png"))[0]).convert("RGB"), ((q % 2) * 960, (q // 2) * 540))
    full.save(os.path.join(out, f"{n}.png")); print("wrote", n)
