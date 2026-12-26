#!/usr/bin/env python3
"""Draws the stand-in pictures for Kakuriyo. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_kakuriyo.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ASSETS = Path("src/main/resources/assets/tsukumogami/textures")
CLEAR = (0, 0, 0, 0)


def save(image, path):
    target = ASSETS / path
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def shade(color, by):
    return tuple(max(0, min(255, round(channel + by))) for channel in color)


def mix(a, b, part):
    return tuple(round(x + (y - x) * part) for x, y in zip(a, b))


def paper_lantern(name, paper, crest):
    """Columns 0 to 9 are the side: paper over rings of bamboo, lit from inside. Next to it are the lid and the cord."""
    image = Image.new("RGBA", (16, 16), CLEAR)
    dark = (44, 30, 26)
    for y in range(12):
        for x in range(10):
            middle = 1 - math.hypot((x - 4.5) / 6.5, (y - 6) / 8)
            color = mix(shade(paper, -58), paper, max(0, min(1, 0.25 + middle * 1.15)))
            if y % 3 == 2:
                color = shade(color, -20)
            image.putpixel((x, y), (*color, 255))
    for x, y in ((3, 4), (4, 3), (5, 3), (6, 4), (6, 5), (6, 6), (5, 7), (4, 7), (3, 6), (3, 5), (4, 5), (5, 5)):
        image.putpixel((x, y), (*crest, 255))
    for x in range(10):
        for y in range(12, 16):
            image.putpixel((x, y), (*shade(dark, 10 if y == 12 else -4 * (x % 2)), 255))
    for y in range(16):
        for x in range(10, 16):
            image.putpixel((x, y), (*shade(dark, 6 if (x + y) % 3 == 0 else 0), 255))
    save(image, f"block/paper_lantern_{name}.png")


def paper_screen(name, paper, wood, light):
    """Paper in a grid of thin wood. Walls, doors and windows are made of it, and they fit together."""
    rng = random.Random(5)
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if x in (0, 8) or y % 5 == 0:
                color = shade(wood, rng.uniform(-6, 6) + (8 if x == 0 or y == 0 else 0))
            else:
                glow = 1 - math.hypot(x - 7.5, y - 7.5) / 12
                color = shade(mix(paper, light, max(0, glow)), rng.uniform(-3, 3))
            image.putpixel((x, y), (*color, 255))
    save(image, f"block/paper_screen_{name}.png")


# Somebody in a hood

HOOD = (15, 15, 20)
ROBE = (30, 32, 50)
#: Nobody throws away good silk.
PATCHES = [(34, 30, 52), (46, 28, 40), (27, 40, 52), (40, 38, 46), (25, 28, 44)]
SASH = (96, 74, 48)


def hooded():
    """Dark robes made of patches, and a black hood with nothing in it. Its layout is in client/HoodedModel."""
    rng = random.Random(11)
    image = Image.new("RGBA", (64, 64), CLEAR)

    def cloth(x0, y0, x1, y1, base, wild=5):
        for y in range(y0, y1):
            for x in range(x0, x1):
                fold = 5 * math.sin(x * 1.7 + 0.5 * math.sin(y * 0.5))
                image.putpixel((x, y), (*shade(base, fold * 0.6 + rng.uniform(-wild, wild) * 0.5), 255))

    def patches(x0, y0, x1, y1):
        cloth(x0, y0, x1, y1, ROBE)
        for _ in range(max(2, (x1 - x0) * (y1 - y0) // 34)):
            color = rng.choice(PATCHES)
            w, h = rng.randint(2, 4), rng.randint(2, 5)
            x, y = rng.randint(x0, max(x0, x1 - w)), rng.randint(y0, max(y0, y1 - h))
            cloth(x, y, min(x + w, x1), min(y + h, y1), color, 3)
            for i in range(x, min(x + w, x1), 2):
                image.putpixel((i, y), (*shade(color, 16), 255))

    # Nothing
    for y in range(16):
        for x in range(32):
            image.putpixel((x, y), (2, 2, 3, 255))
    # The hood
    cloth(32, 0, 64, 16, HOOD, 3)
    for y in range(9, 16):
        for x in range(41, 47):
            if y == 9 and x in (41, 46):
                continue
            image.putpixel((x, y), CLEAR)
    for y in range(9, 16):
        for x in (40, 47):
            image.putpixel((x, y), (*shade(HOOD, 22), 255))
    for x in range(41, 47):
        image.putpixel((x, 8), (*shade(HOOD, 22), 255))
    # Body and arms
    patches(16, 16, 40, 32)
    patches(40, 16, 56, 32)
    for x in range(16, 40):
        for y in (27, 28):
            image.putpixel((x, y), (*shade(SASH, rng.uniform(-10, 6) - 14 * (y == 28)), 255))
    # What hangs from the hood over the shoulders ends in a point
    cloth(0, 32, 32, 43, HOOD, 3)
    for x in range(0, 32):
        face = [(0, 6), (6, 16), (16, 22), (22, 32)]
        start, end = next(pair for pair in face if pair[0] <= x < pair[1])
        middle = (start + end - 1) / 2
        length = 5 - abs(x - middle) * (0.5 if end - start == 10 else 0.2) - (0 if end - start == 10 else 2)
        for y in range(38, 43):
            if y - 38 >= length:
                image.putpixel((x, y), CLEAR)
    # Wide sleeves
    patches(32, 32, 54, 46)
    for x in range(32, 54):
        image.putpixel((x, 45), (*shade(HOOD, 6), 255))
    # From the hips to the ground
    patches(0, 46, 30, 64)
    for x in range(0, 30):
        image.putpixel((x, 63), (*shade(HOOD, 4), 255))
    save(image, "entity/hooded.png")


# Somebody large

def outline(size, shapes, folds, name, rim, flesh=()):
    """Only its edge is a little lighter than what is around it."""
    mask = Image.new("L", size, 0)
    draw = ImageDraw.Draw(mask)
    for shape in shapes:
        draw.polygon(shape, fill=255)
    skin = Image.new("L", size, 0)
    for shape in flesh:
        ImageDraw.Draw(mask).polygon(shape, fill=255)
        ImageDraw.Draw(skin).polygon(shape, fill=255)
    inside = mask.filter(ImageFilter.GaussianBlur(7))
    rng = random.Random(name)
    image = Image.new("RGBA", size, CLEAR)
    for y in range(size[1]):
        for x in range(size[0]):
            if mask.getpixel((x, y)) == 0:
                continue
            edge = 1 - max(0, min(1, (inside.getpixel((x, y)) / 255 - 0.45) / 0.5))
            fold = max(0, folds(x, y))
            light = 0.2 + 0.55 * edge ** 1.6 * rim(x, y) + 0.16 * fold + (0.16 if skin.getpixel((x, y)) else 0)
            level = 70 * light + rng.uniform(-2, 2)
            image.putpixel((x, y), (*(max(0, min(255, round(level * part))) for part in (0.82, 0.88, 1.1)), 255))
    save(image, f"entity/{name}.png")


def giant():
    """It leans over a little, as if it had noticed something small next to it."""
    hood = [(92, 6), (108, 2), (122, 8), (132, 24), (136, 46), (130, 66), (112, 78), (92, 74), (78, 58), (76, 34), (82, 16)]
    shoulders = [(78, 52), (56, 62), (32, 78), (18, 104), (12, 140), (6, 190), (2, 239), (150, 239), (156, 190), (158, 140), (152, 100), (142, 74), (130, 58)]
    outline((160, 240), [hood, shoulders], lambda x, y: math.sin(x * 0.22 + 0.9 * math.sin(y * 0.02)) ** 3 * (y / 240), "giant",
            lambda x, y: 0.55 + 0.45 * (1 - x / 160))


def giant_hand():
    """Fingers that are too long. The sleeve above them ends in the dark."""
    sleeve = [(26, 0), (84, 0), (94, 60), (98, 104), (70, 112), (44, 110), (8, 100), (14, 50)]
    palm = [(44, 100), (72, 102), (74, 126), (66, 138), (48, 138), (40, 122)]
    fingers = [[(42, 118), (34, 134), (30, 156), (33, 158), (40, 142), (48, 130)],
               [(46, 134), (42, 160), (41, 184), (45, 187), (49, 164), (54, 136)],
               [(53, 136), (52, 166), (54, 191), (58, 191), (59, 166), (61, 136)],
               [(60, 136), (63, 162), (67, 183), (71, 181), (70, 158), (68, 134)],
               [(67, 130), (74, 148), (80, 166), (83, 163), (79, 144), (74, 124)]]
    outline((104, 192), [sleeve], lambda x, y: math.sin(x * 0.35 + y * 0.03) ** 3 if y < 108 else 0, "giant_hand", lambda x, y: 1, [palm, *fingers])


if __name__ == "__main__":
    paper_lantern("white", (255, 236, 196), (150, 38, 30))
    paper_lantern("red", (236, 74, 48), (54, 14, 12))
    paper_screen("dark", (86, 88, 98), (40, 32, 32), (98, 100, 110))
    paper_screen("lit", (236, 204, 146), (92, 58, 36), (255, 236, 190))
    hooded()
    giant()
    giant_hand()
