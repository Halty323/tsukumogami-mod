#!/usr/bin/env python3
"""Draws the stand-in pictures for rituals and upgrades. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_growth.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import random
from pathlib import Path

from PIL import Image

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


if __name__ == "__main__":
    tofu()
