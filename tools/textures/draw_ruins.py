#!/usr/bin/env python3
"""Draws the stand-in pictures for ruins and found writings. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_ruins.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("src/main/resources/assets/tsukumogami/textures")
PAPER = (232, 219, 184)
INK = (74, 60, 48)


def save(image, path):
    target = ASSETS / path
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def shade(color, by):
    return tuple(max(0, min(255, channel + by)) for channel in color)


def torn_page():
    """A page from a book, torn off at the top, with a few lines on it."""
    image = Image.new("RGBA", (16, 16))
    top = [5, 4, 4, 3, 4, 2, 3, 2, 3, 3]
    for i, y0 in enumerate(top):
        x = 3 + i
        for y in range(y0, 15):
            edge = x in (3, 12) or y == 14
            image.putpixel((x, y), (*(shade(PAPER, -44) if edge else shade(PAPER, -12 if y == y0 else 0)), 255))
    for y, x0, x1 in ((6, 5, 10), (8, 5, 9), (10, 5, 10), (12, 5, 7)):
        for x in range(x0, x1 + 1):
            if (x, y) not in ((8, 6), (7, 10)):
                image.putpixel((x, y), (*shade(INK, 74), 255))
    # A corner is folded over
    for x, y in ((12, 14), (12, 13), (11, 14)):
        image.putpixel((x, y), (0, 0, 0, 0))
    image.putpixel((11, 13), (*shade(PAPER, -60), 255))
    save(image, "item/found_writing.png")


def marker(number):
    """A wooden plate for builders: an arrow to the front, and one or two dots."""
    rng = random.Random(number)
    image = Image.new("RGB", (16, 16))
    base = (196, 160, 104)
    for y in range(16):
        for x in range(16):
            border = x in (0, 1, 14, 15) or y in (0, 1, 14, 15)
            image.putpixel((x, y), shade(base, (-50 if border else 0) + rng.choice((0, 0, -6, 6)) - (10 if y % 4 == 3 else 0)))
    draw = ImageDraw.Draw(image)
    red = (178, 52, 40)
    draw.polygon(((8, 3), (4, 7), (11, 7)), fill=red)
    draw.rectangle((7, 7, 8, 8), fill=red)
    for x in ((7,), (5, 9))[number - 1]:
        draw.rectangle((x, 11, x + 1, 12), fill=red)
    save(image, f"block/relic_marker_{number}.png")


class Crayon:
    """Draws like a child: lines that shake, areas that aren't quite filled, and colours that show the paper."""

    def __init__(self, width, height, seed):
        self.rng = random.Random(seed)
        self.width, self.height = width, height
        self.image = Image.new("RGBA", (width, height))
        self.paper()

    def paper(self):
        edges = [[self.rng.randrange(3) for _ in range(size)] for size in (self.width, self.width, self.height, self.height)]
        for y in range(self.height):
            for x in range(self.width):
                top, bottom, left, right = edges[0][x // 3], edges[1][x // 3], edges[2][y // 3], edges[3][y // 3]
                if y < top or y >= self.height - bottom or x < left or x >= self.width - right:
                    continue
                rim = y == top or y == self.height - bottom - 1 or x == left or x == self.width - right - 1
                stain = 7 * math.sin(x / 17 + 1) * math.sin(y / 13)
                fold = -14 if x == self.width // 2 else 0
                self.image.putpixel((x, y), (*shade(PAPER, int(stain) + fold + self.rng.choice((0, 0, 3, -4)) - (38 if rim else 0)), 255))

    def dot(self, x, y, color, strength=0.85):
        x, y = round(x), round(y)
        if not (2 < x < self.width - 3 and 2 < y < self.height - 3):
            return
        below = self.image.getpixel((x, y))
        wax = strength * self.rng.uniform(0.7, 1)
        self.image.putpixel((x, y), (*(round(b + (c - b) * wax) for b, c in zip(below, color)), 255))

    def line(self, x0, y0, x1, y1, color, thick=1, shake=0.6):
        steps = max(1, round(math.hypot(x1 - x0, y1 - y0) * 1.4))
        phase = self.rng.uniform(0, 6)
        for i in range(steps + 1):
            t = i / steps
            off = shake * math.sin(phase + t * 5)
            x, y = x0 + (x1 - x0) * t + off * 0.6, y0 + (y1 - y0) * t + off
            for dx in range(thick):
                for dy in range(thick):
                    if self.rng.random() < 0.93:
                        self.dot(x + dx, y + dy, color)

    def path(self, points, color, thick=1, shake=0.6):
        for (x0, y0), (x1, y1) in zip(points, points[1:]):
            self.line(x0, y0, x1, y1, color, thick, shake)

    def circle(self, x, y, rx, ry, color, thick=1):
        points = [(x + rx * math.cos(a / 12 * math.tau) + self.rng.uniform(-0.4, 0.4), y + ry * math.sin(a / 12 * math.tau)) for a in range(13)]
        self.path(points, color, thick, 0.2)

    def scribble(self, inside, box, color, gap=2.0, slope=0.35, thick=1):
        """Fills an area with strokes to and fro."""
        x0, y0, x1, y1 = box
        y = y0
        while y <= y1 + (x1 - x0) * slope:
            shake = self.rng.uniform(-0.6, 0.6)
            for step in range(round((x1 - x0) * 1.3)):
                x = x0 + step / 1.3
                at = y - (x - x0) * slope + shake
                if inside(x, at) and self.rng.random() < 0.95:
                    for extra in range(thick):
                        self.dot(x, at + extra, color, 0.75)
            y += gap

    def person(self, x, ground, size, cloth, hair, smile=1):
        """A round head, and clothes like a bell."""
        head = size * 0.2
        neck = ground - size + 2 * head
        self.scribble(lambda px, py: neck < py < ground - size * 0.2 and abs(px - x) < 1.5 + (py - neck) * 0.33,
                      (x - size * 0.4, neck, x + size * 0.4, ground), cloth, 1.3)
        self.path([(x - 1, neck), (x - size * 0.25, ground - size * 0.2), (x + size * 0.25, ground - size * 0.2), (x + 1, neck)], shade(cloth, -50))
        self.line(x - 1.5, neck + 2, x - size * 0.34, neck + size * 0.2, shade(cloth, -50))
        self.line(x + 1.5, neck + 2, x + size * 0.34, neck + size * 0.2, shade(cloth, -50))
        self.line(x - 2, ground - size * 0.2, x - 2, ground, INK)
        self.line(x + 2, ground - size * 0.2, x + 2, ground, INK)
        y = neck - head
        self.circle(x, y, head, head, INK)
        self.line(x - head, y - head * 0.6, x + head, y - head * 0.7, hair, 2, 0.2)
        self.dot(x - head * 0.4, y, INK, 1)
        self.dot(x + head * 0.45, y, INK, 1)
        if smile:
            self.line(x - head * 0.4, y + head * 0.5, x + head * 0.4, y + head * 0.5, (178, 60, 50), 1, 0.3)


def our_house():
    page = Crayon(120, 80, 5)
    ground = 66
    green, straw, wood, red, blue = (94, 140, 74), (196, 150, 62), (124, 84, 52), (188, 62, 50), (70, 104, 158)
    for x in range(5, 116, 3):
        page.line(x, ground + page.rng.uniform(0, 3), x + 1, ground + 5 + page.rng.uniform(0, 5), green)
    page.line(4, ground, 115, ground, green)
    # The sun, in a corner as always
    page.scribble(lambda x, y: math.hypot(x - 108, y - 10) < 8, (99, 1, 117, 19), (240, 176, 48), 1.2)
    for a in range(5):
        angle = math.radians(95 + a * 24)
        page.line(108 + 10 * math.cos(angle), 10 + 10 * math.sin(angle), 108 + 16 * math.cos(angle), 10 + 16 * math.sin(angle), (240, 176, 48))
    # The house: mostly roof
    page.scribble(lambda x, y: 16 < y < 42 and abs(x - 36) < 9 + (y - 16) * 0.85, (4, 14, 68, 44), straw, 1.6, 0.8)
    page.path([(27, 16), (45, 15), (67, 42), (5, 42), (27, 16)], shade(straw, -80), 1)
    page.path([(12, 42), (12, ground), (60, ground), (60, 42)], wood)
    page.path([(28, ground), (28, 48), (40, 48), (40, ground)], wood)
    page.scribble(lambda x, y: 28 < x < 40 and 48 < y < ground, (28, 48, 40, ground), (150, 110, 70), 2.2, 0)
    for x in (16, 47):
        page.path([(x, 49), (x + 8, 49), (x + 8, 57), (x, 57), (x, 49)], wood)
        page.line(x + 4, 49, x + 4, 57, wood)
        page.line(x, 53, x + 8, 53, wood)
    for i, (x, y) in enumerate(((22, 12), (20, 9), (23, 6), (20, 4))):
        page.circle(x, y, 1.4 + i * 0.4, 1.2, (130, 126, 120))
    # The cat that isn't allowed up there
    black = (48, 44, 46)
    page.scribble(lambda x, y: ((x - 54) / 5) ** 2 + ((y - 23.5) / 2.6) ** 2 < 1, (48, 20, 60, 27), black, 0.8, 0)
    page.scribble(lambda x, y: math.hypot(x - 59.5, y - 20) < 2.7, (56, 17, 63, 23), black, 0.8, 0)
    page.path([(58, 18), (58, 15), (60, 17), (62, 15), (61, 18)], black)
    page.path([(49, 23), (46, 20), (47, 16)], black)
    page.dot(59, 20, (240, 200, 60), 1)
    page.dot(61, 20, (240, 200, 60), 1)
    # Everybody
    page.person(76, ground + 3, 33, (110, 106, 116), (212, 208, 200))
    page.path([(73, 51), (76, 56), (79, 51)], (212, 208, 200))
    page.person(92, ground + 3, 27, blue, black)
    page.person(105, ground + 4, 18, red, black)
    save(page.image, "gui/writing/our_house.png")


def the_well():
    page = Crayon(120, 80, 11)
    stone, wood, black = (124, 122, 124), (124, 84, 52), (26, 22, 28)
    ground = 60
    for x in range(5, 116, 4):
        page.line(x, ground + page.rng.uniform(2, 10), x + 1, ground + page.rng.uniform(10, 15), (112, 128, 84))
    # The hole. Whoever drew it pressed hard, and went over it many times.
    hole = lambda x, y: ((x - 56) / 19) ** 2 + ((y - 45) / 7) ** 2 < 1
    for slope, gap in ((0.3, 1.0), (-0.4, 1.1), (0.05, 1.0)):
        page.scribble(lambda x, y: hole(x, y), (36, 30, 76, 56), black, gap, slope)
    page.scribble(lambda x, y: hole(x + page.rng.uniform(-4, 4), y + page.rng.uniform(-2, 2)), (32, 34, 80, 56), black, 1.6, 0.5)
    page.circle(56, 45, 20, 8, stone, 2)
    page.line(36, 46, 38, 66, stone, 2)
    page.line(76, 46, 74, 66, stone, 2)
    page.path([(38, 66), (48, 69), (64, 69), (74, 66)], stone, 2)
    for x0, x1, y in ((42, 52, 57), (54, 66, 58), (68, 74, 56), (40, 46, 62), (48, 60, 64), (62, 72, 63)):
        page.path([(x0, y), (x1, y + 0.5), (x1, y + 5), (x0, y + 4.5), (x0, y)], stone)
    # The roof over it
    page.line(38, 44, 38, 16, wood, 2)
    page.line(74, 44, 74, 16, wood, 2)
    page.path([(30, 18), (56, 6), (82, 18), (30, 18)], wood, 2)
    page.line(39, 22, 74, 22, wood)
    page.line(56, 22, 56, 40, (150, 130, 90))
    # Somebody small, a good way off
    page.person(101, 68, 19, (188, 62, 50), black, smile=0)
    # A lantern without a light
    page.path([(16, 58), (24, 58), (25, 68), (15, 68), (16, 58)], black)
    page.path([(17, 58), (20, 53), (23, 58)], black)
    page.line(15, 63, 25, 63, black)
    save(page.image, "gui/writing/the_well.png")


def two_wells():
    """One in the evening, and one below it, where it's night."""
    page = Crayon(120, 80, 23)
    stone, wood, black, red, sun = (124, 122, 124), (124, 84, 52), (26, 22, 28), (196, 58, 44), (236, 128, 44)
    # The ground is a line through the whole page, and under it, everything is dark.
    under = lambda x, y: y > 42 + 1.5 * math.sin(x / 9)
    for slope, gap in ((0.25, 1.5), (-0.3, 1.8)):
        page.scribble(lambda x, y: under(x, y) and not (((x - 88) / 24) ** 2 + ((y - 66) / 17) ** 2 < 1), (4, 40, 116, 78), (44, 42, 72), gap, slope)
    page.line(4, 42, 115, 42, (94, 120, 74), 2)
    # The sun is half gone.
    page.scribble(lambda x, y: math.hypot(x - 98, y - 41) < 12 and y < 41, (84, 26, 112, 41), sun, 1.2)
    for angle in (200, 225, 250, 275, 300, 325):
        a = math.radians(angle)
        page.line(98 + 14 * math.cos(a), 41 + 14 * math.sin(a), 98 + 20 * math.cos(a), 41 + 20 * math.sin(a), sun)

    def well(x, y, roof):
        page.scribble(lambda px, py: ((px - x) / 10) ** 2 + ((py - y) / 3.4) ** 2 < 1, (x - 11, y - 4, x + 11, y + 4), black, 0.9, 0.2)
        page.circle(x, y, 11, 4, stone, 2)
        page.path([(x - 11, y + 1), (x - 10, y + 10), (x + 10, y + 10), (x + 11, y + 1)], stone, 2)
        page.line(x - 10, y - 1, x - 10, y - 15, roof, 2)
        page.line(x + 10, y - 1, x + 10, y - 15, roof, 2)
        page.line(x - 15, y - 15, x + 15, y - 15, roof, 2)

    well(30, 32, wood)
    well(88, 68, red)
    # The way between them, gone over many times
    page.path([(30, 43), (31, 54), (40, 63), (54, 70), (70, 72), (77, 68)], black, 2, 1.2)
    # Two lights
    for x in (70, 106):
        page.scribble(lambda px, py: math.hypot(px - x, py - 57) < 3.6, (x - 4, 53, x + 4, 61), (246, 200, 84), 0.8)
        page.circle(x, 57, 4, 4, red)
    # Stars, and somebody small
    for x, y in ((12, 52), (24, 70), (48, 52), (58, 60), (10, 66), (112, 50)):
        page.line(x - 1, y, x + 1, y, (236, 226, 180))
        page.line(x, y - 1, x, y + 1, (236, 226, 180))
    page.person(56, 42, 18, red, black)
    save(page.image, "gui/writing/two_wells.png")


if __name__ == "__main__":
    torn_page()
    marker(1)
    marker(2)
    our_house()
    the_well()
    two_wells()
