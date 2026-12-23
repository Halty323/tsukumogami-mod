#!/usr/bin/env python3
"""Draws the stand-in pictures for the upgrading machine. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_upgrades.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("src/main/resources/assets/tsukumogami/textures")
SIZE = 16
MIDDLE = (SIZE - 1) / 2

DARK_WOOD = (58, 38, 24)
WOOD = (92, 62, 36)
LIGHT_WOOD = (150, 108, 64)
COPPER = (192, 107, 80)
DARK_COPPER = (138, 72, 52)
LIGHT_COPPER = (232, 158, 122)
BRASS = (216, 172, 86)
GLOW = (255, 220, 130)


def save(image, path):
    target = ASSETS / path
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def new():
    return Image.new("RGBA", (SIZE, SIZE))


def shade(color, by):
    return tuple(max(0, min(255, part + by)) for part in color[:3]) + (255,)


def draw_gear(image, center, inner, outer, teeth, hole, color, turn=0.0):
    """Exact to the pixel around its middle, so it doesn't wobble when the game turns it."""
    for y in range(image.height):
        for x in range(image.width):
            dx, dy = x - center[0], y - center[1]
            distance = math.hypot(dx, dy)
            if distance < hole:
                continue
            angle = (math.atan2(dy, dx) / (2 * math.pi) * teeth + turn) % 1
            if distance <= inner or (distance <= outer and abs(angle - 0.5) < 0.33):
                light = 22 if dx + dy < -2 else -22 if dx + dy > 3 else 0
                rim = -26 if distance > inner - 0.9 and distance <= inner and abs(angle - 0.5) >= 0.33 else 0
                image.putpixel((x, y), shade(color, light + rim - (18 if distance < hole + 1 else 0)))


def wooden_gear():
    image = new()
    draw_gear(image, (MIDDLE, MIDDLE), 5.4, 7.9, 8, 1.6, LIGHT_WOOD, turn=0.5)
    save(image, "item/wooden_gear.png")


def coil_spring():
    """Copper wire, wound up between two small plates."""
    image = new()
    draw = ImageDraw.Draw(image)
    draw.line((3, 1, 12, 1), fill=shade(DARK_COPPER, 0))
    draw.line((3, 14, 12, 14), fill=shade(DARK_COPPER, 0))
    for turn in range(4):
        y = 2 + turn * 3
        draw.line((3, y + 2, 12, y), fill=shade(COPPER, 0))
        draw.line((4, y + 2, 11, y + 1), fill=shade(LIGHT_COPPER, 0))
        draw.line((3, y + 3, 5, y + 3), fill=shade(DARK_COPPER, 0))
        draw.line((11, y + 1, 12, y + 1), fill=shade(DARK_COPPER, 0))
    save(image, "item/coil_spring.png")


def planks(rng, base):
    image = new()
    for y in range(SIZE):
        for x in range(SIZE):
            seam = -20 if y % 5 == 4 else 0
            grain = rng.choice((0, 0, 0, -6, 6))
            image.putpixel((x, y), shade(base, seam + grain))
    return image


def framed(image):
    """Copper corners and nails."""
    draw = ImageDraw.Draw(image)
    last = SIZE - 1
    for x, y in ((0, 0), (last, 0), (0, last), (last, last)):
        sx, sy = (1 if x == 0 else -1), (1 if y == 0 else -1)
        for i in range(4):
            image.putpixel((x + sx * i, y), shade(COPPER, 10))
            image.putpixel((x, y + sy * i), shade(COPPER, -8))
        image.putpixel((x + sx, y + sy), shade(LIGHT_COPPER, 0))
    draw.line((4, 0, 11, 0), fill=shade(DARK_WOOD, 8))
    draw.line((4, last, 11, last), fill=shade(DARK_WOOD, -8))
    return image


def core(lit):
    """A clockwork box. The turning gears in front of it are drawn by the game."""
    rng = random.Random(4)
    name = "block/upgrading_core_%s" + ("_on" if lit else "") + ".png"
    side = framed(planks(rng, WOOD))
    draw = ImageDraw.Draw(side)
    draw.rectangle((4, 4, 11, 11), fill=shade(GLOW, -60) if lit else shade(DARK_WOOD, -22), outline=shade(COPPER, -20))
    if lit:
        draw.rectangle((6, 6, 9, 9), fill=shade(GLOW, 0))
    save(side, name % "side")

    top = framed(planks(rng, WOOD))
    for y in range(SIZE):
        for x in range(SIZE):
            distance = math.hypot(x - MIDDLE, y - MIDDLE)
            if distance < 5.6:
                ring = 4.4 <= distance
                inside = shade(GLOW, -40 if distance > 2.5 else 0) if lit else shade(DARK_WOOD, -10)
                top.putpixel((x, y), shade(COPPER, 16 if x + y < SIZE else -20) if ring else inside)
    save(top, name % "top")
    if not lit:
        save(planks(rng, DARK_WOOD), "block/upgrading_core_bottom.png")


if __name__ == "__main__":
    wooden_gear()
    coil_spring()
    core(lit=False)
    core(lit=True)
