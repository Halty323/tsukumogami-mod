#!/usr/bin/env python3
"""Draws the stand-in pictures for the living book. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_book.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
from PIL import Image

from draw_gear import ASSETS

# One for each stage of the friendship. The better it's treated, the better it looks.
STAGES = ("stranger", "tolerated", "companion", "friend", "family")
COVERS = {
    # edge, shade, plain, light
    "stranger": ((38, 40, 48), (58, 63, 74), (76, 83, 95), (97, 104, 114)),
    "tolerated": ((32, 38, 54), (48, 60, 84), (62, 78, 108), (84, 102, 134)),
    "companion": ((26, 34, 58), (36, 53, 92), (47, 69, 118), (70, 98, 152)),
    "friend": ((24, 30, 66), (33, 48, 104), (44, 63, 134), (72, 100, 176)),
    "family": ((24, 24, 74), (35, 41, 116), (47, 56, 150), (80, 100, 198)),
}
THREAD = (232, 224, 208)
OLD_THREAD = (168, 160, 144)
PAPER = (214, 200, 160)
OLD_PAPER = (170, 156, 122)
INK = (58, 44, 32)
RIBBON = (184, 44, 48)
GOLD = (226, 178, 72)


def item(stage):
    edge, shade, plain, light = COVERS[stage]
    worn = STAGES.index(stage) < 2
    pixels = {}
    for y in range(1, 14):
        for x in range(2, 13):
            border = x in (2, 12) or y in (1, 13)
            pixels[x, y] = edge if border else light if y == 2 or x == 5 else shade if y == 12 or x == 11 else plain
    # The pages stick out on the right and below.
    for y in range(2, 15):
        pixels[13, y] = OLD_PAPER if y % 3 == 0 or worn and y % 2 else PAPER
    for x in range(3, 14):
        pixels[x, 14] = OLD_PAPER if x % 3 == 0 or worn and x % 2 else PAPER
    # Bound with a thread through four holes.
    thread = OLD_THREAD if worn else THREAD
    for y in range(2, 13):
        pixels[4, y] = thread
    for y in (2, 5, 9, 12):
        for x in (2, 3):
            pixels[x, y] = thread
    # The title, on a strip of paper.
    for y in range(3, 6):
        pixels[11, y] = PAPER if stage != "stranger" else OLD_PAPER
    pixels[11, 4] = INK
    if stage == "stranger":
        # A torn corner, a loose thread, stains.
        for corner in ((12, 13), (11, 13), (12, 12), (13, 14), (13, 13)):
            pixels.pop(corner, None)
        pixels[4, 7] = pixels[4, 8] = shade
        for stain in ((6, 11), (7, 11), (9, 3), (6, 3)):
            pixels[stain] = shade
        for dust in ((8, 12), (10, 2), (5, 4), (3, 7)):
            pixels[dust] = (150, 148, 140)
    elif stage == "tolerated":
        for corner in ((12, 13), (13, 14)):
            pixels.pop(corner, None)
        for stain in ((6, 11), (9, 3)):
            pixels[stain] = shade
    elif stage == "companion":
        # Somebody has mended the corner.
        for x, y in ((10, 12), (11, 12), (11, 11), (11, 13), (12, 11), (12, 12), (12, 13)):
            pixels[x, y] = (150, 104, 62)
        pixels[10, 13] = THREAD
        pixels[12, 10] = THREAD
    else:
        for y in (14, 15):
            pixels[8, y] = RIBBON
        pixels[9, 15] = RIBBON
        if stage == "family":
            for x, y in ((3, 1), (11, 1), (12, 1), (12, 2), (12, 12), (12, 13), (11, 13)):
                pixels[x, y] = GOLD
    # The upper row would get a colour in the game. The book has its own.
    sheet = Image.new("RGBA", (16, 32))
    for (x, y), color in pixels.items():
        sheet.putpixel((x, y + 16), (*color, 255))
    path = ASSETS / "spirit" / "book" / "body" / f"{stage}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)


if __name__ == "__main__":
    for stage in STAGES:
        item(stage)
