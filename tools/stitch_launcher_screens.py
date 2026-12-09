#!/usr/bin/env python3
"""Stitch LauncherScreensRenderTest quadrants into 1920x1080 PNGs and make
mockup-vs-build side-by-sides (3840x1080, mockup left, build right).
usage: stitch_launcher_screens.py <snapshots/images> <out dir> <mockup screens dir>"""
import glob, os, sys
from PIL import Image, ImageDraw, ImageFont
src, out, mock = sys.argv[1:4]
os.makedirs(out, exist_ok=True)
try: font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 28)
except Exception: font = ImageFont.load_default()
for f in sorted(glob.glob(src + '/*LauncherScreensRenderTest_*-q0.png')):
    base = f[:-7]; n = base.split('_')[-1]
    full = Image.new('RGB', (1920, 1080))
    for q in range(4): full.paste(Image.open(f'{base}-q{q}.png').convert('RGB'), ((q % 2) * 960, (q // 2) * 540))
    full.save(f'{out}/{n}.png')
    m = f'{mock}/{n}.png' if os.path.exists(f'{mock}/{n}.png') else (f'{mock}/20-quick.png' if n.startswith('20') else None)
    if not m: print('wrote', n, '(no mockup)'); continue
    sb = Image.new('RGB', (3840, 1080)); sb.paste(Image.open(m).convert('RGB').resize((1920, 1080)), (0, 0)); sb.paste(full, (1920, 0))
    d = ImageDraw.Draw(sb)
    for x, t in [(0, 'MOCKUP'), (1920, 'BUILD 0.3.0')]:
        d.rectangle([x + 20, 1030, x + 40 + len(t) * 20, 1070], fill=(0, 0, 0)); d.text((x + 30, 1034), t, fill=(194, 88, 160), font=font)
    sb.save(f'{out}/{n}-vs-mockup.png'); print('wrote', n, '+ side-by-side')
