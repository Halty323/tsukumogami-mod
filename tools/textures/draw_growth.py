#!/usr/bin/env python3
"""Draws the stand-in pictures for rituals and upgrades. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_growth.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("src/main/resources/assets/tsukumogami/textures")
SIZE = 16


def save(image, path):
    target = ASSETS / path
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def tofu():
    """Soft and pale, with a few pores."""
    rng = random.Random(1)
    image = Image.new("RGB", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            tone = rng.choice((0, 0, 0, -4, -8))
            image.putpixel((x, y), (246 + tone, 241 + tone, 224 + tone))
    for _ in range(9):
        image.putpixel((rng.randrange(SIZE), rng.randrange(SIZE)), (222, 213, 188))
    save(image, "block/tofu.png")


def notebook():
    """Worn blue cover, bound with white string like old Japanese books, and an empty label."""
    image = Image.new("RGBA", (SIZE, SIZE))
    draw = ImageDraw.Draw(image)
    draw.rectangle((3, 2, 13, 14), fill=(224, 214, 186), outline=(150, 138, 108))
    draw.rectangle((2, 1, 12, 13), fill=(46, 66, 104), outline=(28, 40, 66))
    draw.line((3, 2, 11, 2), fill=(70, 94, 140))
    for y in (3, 6, 9, 12):
        draw.line((2, y, 4, y), fill=(232, 226, 208))
    draw.line((4, 2, 4, 12), fill=(232, 226, 208))
    draw.rectangle((7, 3, 9, 8), fill=(236, 226, 196))
    for x, y in ((11, 11), (6, 11), (10, 4)):
        image.putpixel((x, y), (36, 52, 84, 255))
    save(image, "item/notebook.png")


def light():
    """A soft white dot. The game gives it the colour of the spirit's flame."""
    image = Image.new("RGBA", (SIZE, SIZE))
    middle = (SIZE - 1) / 2
    for y in range(SIZE):
        for x in range(SIZE):
            distance = math.hypot(x - middle, y - middle) / (SIZE / 2)
            image.putpixel((x, y), (255, 255, 255, round(255 * max(0, 1 - distance) ** 1.6)))
    save(image, "gui/light.png")


def paper(width, height, path, seed):
    """Old paper with a darker edge."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (256, 256))
    for y in range(height):
        for x in range(width):
            edge = min(x, y, width - 1 - x, height - 1 - y)
            if edge == 0 and rng.random() < 0.15:
                continue
            tone = rng.choice((0, 0, -3, -6)) - (34 if edge == 0 else 16 if edge == 1 else 6 if edge < 4 else 0)
            image.putpixel((x, y), (240 + tone, 228 + tone, 198 + tone, 255))
    save(image, path)


if __name__ == "__main__":
    tofu()
    notebook()
    light()
    paper(248, 200, "gui/notebook.png", 2)
