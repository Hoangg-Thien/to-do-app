"""Vẽ biểu tượng app (tờ lịch có dấu tick) ra public/icons. Chạy lại: python scripts/make-icons.py"""
from pathlib import Path

from PIL import Image, ImageDraw

BLUE = (37, 99, 235)
WHITE = (255, 255, 255)
OUT = Path(__file__).resolve().parent.parent / 'public' / 'icons'
SCALE = 4  # vẽ to rồi thu nhỏ cho mịn cạnh


def draw(size: int) -> Image.Image:
    s = size * SCALE
    img = Image.new('RGB', (s, s), BLUE)  # iOS tự bo góc, nên nền phủ kín
    d = ImageDraw.Draw(img)
    u = s / 100
    d.rounded_rectangle((22 * u, 26 * u, 78 * u, 80 * u), radius=9 * u, fill=WHITE)
    d.rectangle((22 * u, 38 * u, 78 * u, 41 * u), fill=BLUE)
    for x in (36, 64):
        d.rounded_rectangle(((x - 3) * u, 18 * u, (x + 3) * u, 32 * u), radius=3 * u, fill=WHITE)
    d.line([(37 * u, 60 * u), (47 * u, 70 * u), (65 * u, 51 * u)], fill=BLUE, width=int(7 * u), joint='curve')
    return img.resize((size, size), Image.LANCZOS)


OUT.mkdir(parents=True, exist_ok=True)
for size in (180, 192, 512):
    draw(size).save(OUT / f'icon-{size}.png', optimize=True)
draw(64).save(OUT / 'favicon.png', optimize=True)
