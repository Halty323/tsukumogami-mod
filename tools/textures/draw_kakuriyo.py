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


# Food. One picture for all of it, in cells of 16 pixels.

LACQUER, INSIDE, NOODLES, TRAY = (0, 0), (1, 0), (2, 0), (3, 0)
CHINA, MEAT, LEEK, APPLE = (0, 1), (1, 1), (2, 1), (3, 1)
BAMBOO, BUN, RICE, NORI = (0, 2), (1, 2), (2, 2), (3, 2)
CAKE, CRUMBS, EGG, CUP = (0, 3), (1, 3), (2, 3), (3, 3)


def dishes():
    image = Image.new("RGBA", (64, 64), CLEAR)
    rng = random.Random(9)

    def cell(place, color):
        for y in range(16):
            for x in range(16):
                image.putpixel((place[0] * 16 + x, place[1] * 16 + y), (*color(x, y), 255))

    def rough(color, by):
        return lambda x, y: shade(color, rng.uniform(-by, by))

    gold = (214, 168, 74)
    cell(LACQUER, lambda x, y: gold if y == 1 or (x * 5 + y * 3) % 23 == 0 else shade((150, 26, 22), 10 - 5 * y))
    cell(INSIDE, lambda x, y: shade((52, 18, 16), 8 - y))
    broth = (150, 92, 40)
    cell(NOODLES, lambda x, y: broth if math.sin(x * 0.9 + 2.2 * math.sin(y * 0.55)) < -0.55 else shade((238, 208, 134), 18 * math.sin(x * 1.8 + 4.4 * math.sin(y * 0.55))))
    cell(TRAY, lambda x, y: shade((92, 58, 34), 9 * math.sin(y * 1.9 + 0.7 * math.sin(x * 0.3)) + rng.uniform(-4, 4)))
    cell(CHINA, lambda x, y: (62, 88, 150) if y == 0 or (y == 3 and x % 4 < 2) else shade((226, 226, 218), rng.uniform(-5, 3) - y))
    cell(MEAT, lambda x, y: shade((132, 66, 28), 26 if (x + 2 * y) % 7 == 0 else -22 if (x * y) % 5 == 4 else rng.uniform(-9, 9)))
    cell(LEEK, lambda x, y: shade((156, 188, 92), 30 if x % 3 == 0 else rng.uniform(-10, 10)))
    cell(APPLE, lambda x, y: (255, 190, 176) if (x % 4, y % 4) == (1, 1) else shade((192, 20, 24), 22 - 14 * (y % 4)))
    cell(BAMBOO, lambda x, y: shade((206, 168, 104), -34 if y % 4 == 3 else 10 * ((x // 2 + y // 4) % 2) - 4 * (x % 2)))
    cell(BUN, lambda x, y: shade((244, 236, 222), -16 if (x % 4 in (0, 3)) and y % 3 == 0 else rng.uniform(-3, 3)))
    cell(RICE, lambda x, y: shade((246, 246, 238), -20 if (x * 7 + y * 11) % 6 == 0 else rng.uniform(-4, 4)))
    cell(NORI, rough((26, 38, 30), 6))
    cell(CAKE, lambda x, y: shade((206, 132, 56), 26 if (x + y) % 4 == 0 else -18 if (x - y) % 4 == 0 else rng.uniform(-5, 5)))
    cell(CRUMBS, lambda x, y: (196, 134, 66) if rng.random() < 0.05 else shade((232, 226, 208), rng.uniform(-5, 3)))

    def egg(x, y):
        if x < 8:  # half an egg
            away = math.hypot(x % 4 - 1.5, y % 4 - 1.5)
            return (242, 150, 36) if away < 1.2 else (250, 246, 236)
        return (232, 110, 140) if (x + y) % 4 == 1 and 0 < x % 4 < 3 else (250, 244, 240)  # fish cake with a swirl

    cell(EGG, egg)
    cell(CUP, lambda x, y: (52, 74, 132) if y in (0, 1) or (x + (y // 2) * 2) % 5 == 0 and y > 4 else shade((214, 220, 214), rng.uniform(-5, 3)))
    save(image, "block/dishes.png")


def paper_fish():
    """Three fish made of folded paper swim in circles, seen from above. Sixteen pictures below each other."""
    frames, size = 16, 32
    image = Image.new("RGBA", (size, size * frames), CLEAR)
    red, white, gold = (222, 58, 40), (246, 240, 232), (240, 150, 40)
    for frame in range(frames):
        turn = math.tau * frame / frames
        for middle_x, middle_y, radius, start, way, color, spots in ((11, 12, 7, 0.4, 1, red, red), (21, 20, 7.5, 2.6, -1, white, red), (13, 24, 4, 4.4, 1, gold, gold)):
            angle = start + way * turn
            x, y = middle_x + radius * math.cos(angle), middle_y + radius * math.sin(angle)
            ahead = angle + way * math.pi / 2
            wag = 0.35 * math.sin(turn * 4 + start)
            for step in range(-14, 15):
                along = step / 4
                bend = ahead + (wag * max(0, -along) / 3)
                px, py = x + along * math.cos(bend), y + along * math.sin(bend)
                wide = 1.35 * math.sqrt(max(0, 1 - (max(along, -1.6) / 3.4) ** 2)) if along > -1.8 else 0.4 + 0.75 * (-1.8 - along)
                for side in range(-6, 7):
                    off = side / 4
                    if abs(off) > wide:
                        continue
                    qx, qy = round(px - off * math.sin(bend)), round(py + off * math.cos(bend))
                    if 0 <= qx < size and 0 <= qy < size:
                        fold = 24 if off > 0.1 else -14
                        inside = spots if along > 0.6 and abs(off) < 0.9 else color
                        image.putpixel((qx, frame * size + qy), (*shade(inside, fold), 255))
    save(image, "block/paper_fish.png")
    (ASSETS / "block/paper_fish.png.mcmeta").write_text('{"animation": {"frametime": 5}}\n')


def gate_on_the_page():
    """Ink that has soaked into the page without a name. Nobody drew it."""
    width, height = 120, 80
    rng = random.Random(41)
    ink = Image.new("L", (width * 4, height * 4), 0)
    draw = ImageDraw.Draw(ink)

    def curve(x0, x1, y, rise, thick, dark):
        """A line of a roof: its ends turn up."""
        middle, half = (x0 + x1) / 2, (x1 - x0) / 2
        points = [(4 * (middle + half * t), 4 * (y - rise * abs(t) ** 3)) for t in [i / 20 - 1 for i in range(41)]]
        draw.line(points, fill=dark, width=thick, joint="curve")

    def roof(x, y, wide, high, dark, lines=True):
        body = [(4 * (x + wide * t), 4 * (y - 2.5 * abs(t) ** 3)) for t in [i / 20 - 1 for i in range(41)]]
        top = [(4 * (x + wide * 0.55 * t), 4 * (y - high)) for t in (1, -1)]
        draw.polygon(body + top, fill=dark)
        if lines:
            for t in range(-9, 10):
                draw.line([4 * (x + wide * 0.09 * t), 4 * (y - 1), 4 * (x + wide * 0.055 * t), 4 * (y - high + 1)], fill=max(0, dark - 60), width=2)
        curve(x - wide * 0.6, x + wide * 0.6, y - high, 1.5, 7, min(255, dark + 50))

    # Halls behind each other get paler.
    for x, y, wide, high, dark in ((60, 20, 26, 9, 60), (24, 32, 27, 10, 84), (96, 32, 27, 10, 84), (60, 34, 42, 14, 120)):
        roof(x, y, wide, high, dark)
    # The wall
    draw.rectangle((0, 4 * 50, 4 * width, 4 * 51), fill=150)
    curve(-6, 126, 49, 0, 10, 190)
    draw.line((0, 4 * 65, 4 * width, 4 * 65), fill=170, width=5)
    # The gate, blackest of all
    draw.rectangle((4 * 36, 4 * 44, 4 * 84, 4 * 66), fill=0)
    for x in (37, 46, 74, 83):
        draw.line((4 * x, 4 * 44, 4 * x, 4 * 66), fill=235, width=9)
    draw.rectangle((4 * 48, 4 * 48, 4 * 59.4, 4 * 65), fill=185)
    draw.rectangle((4 * 60.6, 4 * 48, 4 * 72, 4 * 65), fill=185)
    draw.line((4 * 34, 4 * 46.5, 4 * 86, 4 * 46.5), fill=235, width=7)
    roof(60, 44, 34, 13, 225)
    # Steps, and the empty square in front
    for y, x0, x1 in ((67.5, 34, 86), (69.5, 30, 90)):
        draw.line((4 * x0, 4 * y, 4 * x1, 4 * y), fill=130, width=4)
    for _ in range(46):
        x, y = rng.uniform(4, 116), rng.uniform(71, 78)
        draw.line((4 * x, 4 * y, 4 * (x + rng.uniform(1, 4)), 4 * y), fill=rng.randrange(30, 90), width=3)
    ink = ink.filter(ImageFilter.GaussianBlur(1.6)).resize((width, height), Image.LANCZOS)
    image = Image.new("RGBA", (width, height), CLEAR)
    for y in range(height):
        for x in range(width):
            rim = min(1, min(x, width - 1 - x) / 14, min(y + 4, height - 1 - y) / 8)
            strength = ink.getpixel((x, y)) * rim * rng.uniform(0.82, 1)
            image.putpixel((x, y), (36, 28, 34, round(min(255, strength))))
    # Two lanterns are the only thing with a colour.
    for middle in (41.5, 78.5):
        for y in range(50, 55):
            for x in range(int(middle - 1.5), int(middle + 2.5)):
                image.putpixel((x, y), (186, 44, 34, 235))
    save(image, "gui/book/the_gate.png")


# Money

def mon():
    """An old coin that has been in the ground, or in somebody's sleeve, for a very long time."""
    rng = random.Random(6)
    bronze, green, ink = (150, 112, 62), (92, 122, 98), (74, 52, 34)
    image = Image.new("RGBA", (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            away = math.hypot(x - 7.5, y - 7.5)
            across = max(abs(x - 7.5), abs(y - 7.5))
            if away > 7.1 or across < 2:
                continue
            # Light comes from the top left. The rim and the edge around the hole stand out.
            light = (15 - x - y) / 15
            color = mix(bronze, green, min(1, max(0, 0.25 + 0.3 * math.sin(x * 0.9 + 2) * math.sin(y * 0.7) + rng.uniform(-0.12, 0.12))))
            if away > 5.9:
                color = shade(color, 26 + 34 * light)
            elif across < 3:
                color = shade(color, 14 - 30 * light)
            else:
                color = shade(color, -16 + 10 * light)
            image.putpixel((x, y), (*color, 255))
    # Four signs that nobody can read anymore
    for x, y in ((7, 2), (8, 2), (7, 3), (7, 12), (8, 13), (8, 12), (2, 7), (3, 8), (2, 8), (12, 7), (13, 7), (13, 8)):
        image.putpixel((x, y), (*ink, 255))
    save(image, "item/mon.png")


if __name__ == "__main__":
    paper_lantern("white", (255, 236, 196), (150, 38, 30))
    paper_lantern("red", (236, 74, 48), (54, 14, 12))
    paper_screen("dark", (86, 88, 98), (40, 32, 32), (98, 100, 110))
    paper_screen("lit", (236, 204, 146), (92, 58, 36), (255, 236, 190))
    hooded()
    giant()
    giant_hand()
    dishes()
    paper_fish()
    gate_on_the_page()
    mon()
