#!/usr/bin/env python3
"""Draws the stand-in pictures for the gear. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_gear.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
Only the eyes on worn armor are always made from the sheets in textures/spirit/face/eyes. After changing those, run
python3 tools/textures/draw_gear.py eyes
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("src/main/resources/assets/tsukumogami/textures")
SIZE = 16
LIGHT, PLAIN, SHADE, EDGE = 255, 215, 165, 105


def shape(*parts):
    """The pixels inside some polygons ("p"), ellipses ("e"), boxes ("b") and lines ("l")."""
    image = Image.new("1", (SIZE, SIZE))
    draw = ImageDraw.Draw(image)
    for kind, points, *width in parts:
        if kind == "p":
            draw.polygon(points, fill=1)
        elif kind == "e":
            draw.ellipse(points, fill=1)
        elif kind == "b":
            draw.rectangle(points, fill=1)
        else:
            draw.line(points, fill=1, width=width[0] if width else 1)
    return {(x, y) for x in range(SIZE) for y in range(SIZE) if image.getpixel((x, y))}


def mirrored(pixels):
    return pixels | {(SIZE - 1 - x, y) for x, y in pixels}


def shaded(pixels):
    """Light comes from the upper left, and the lower right edge is dark."""
    grey = {}
    for x, y in pixels:
        if (x + 1, y) not in pixels or (x, y + 1) not in pixels:
            grey[x, y] = EDGE
        elif (x - 1, y) not in pixels or (x, y - 1) not in pixels:
            grey[x, y] = LIGHT
        elif (x + 2, y) not in pixels or (x, y + 2) not in pixels:
            grey[x, y] = SHADE
        else:
            grey[x, y] = PLAIN
    return grey


WAVES = 6


def waves(pixels, number):
    """Bright and dark bands that wind along the blade, as in steel that was folded many times."""
    grey = shaded(pixels)
    turn, length, height, width = [(0.0, 0.9, 1.6, 4), (1.3, 0.55, 2.4, 5), (2.4, 1.3, 1.1, 3), (3.1, 0.7, 2.0, 4), (4.6, 1.0, 2.2, 5), (5.5, 0.4, 1.8, 3)][number - 1]
    for (x, y), value in grey.items():
        band = (x + y + height * math.sin((x - y) * length + turn)) % width / width
        change = 38 if band < 0.3 else -46 if 0.45 < band < 0.8 else 0
        grey[x, y] = max(70, min(255, value + (change if value > EDGE else change // 3)))
    return grey


def flat(pixels):
    """For thin things such as cords, where shading by the edge would make everything dark."""
    return {(x, y): LIGHT if (x + y) % 3 else SHADE for x, y in pixels}


def save(path, grey):
    """The upper row gets its colour in the game. The lower row, for fixed colours, stays empty."""
    sheet = Image.new("RGBA", (SIZE, 2 * SIZE))
    for (x, y), value in grey.items():
        sheet.putpixel((x, y), (value, value, value, 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)


# --- Tools -----------------------------------------------------------------------------------------------------------

STICK = {
    "straight": lambda end: shape(("l", [(1, 14), end], 2)),
    "knotted": lambda end: shape(("l", [(1, 14), end], 2), ("b", [0, 13, 2, 15]), ("b", [4, 9, 6, 11])),
}
HEADS = {
    "pickaxe": {
        "horned": shape(("p", [(0, 4), (5, 0), (11, 0), (15, 4), (15, 10), (12, 15), (11, 15), (12, 9), (6, 9), (6, 4), (1, 5)])),
        "round": shape(("e", [5, 1, 14, 10]), ("p", [(0, 4), (3, 1), (9, 0), (9, 4), (4, 4)]), ("p", [(15, 6), (14, 12), (11, 15), (11, 8)])),
        "blocky": shape(("b", [5, 1, 14, 9]), ("b", [2, 1, 5, 4]), ("b", [11, 9, 14, 13])),
    },
    "axe": {
        "wide": shape(("p", [(4, 1), (12, 1), (14, 4), (12, 9), (8, 11), (3, 10), (2, 5)])),
        "bearded": shape(("p", [(5, 0), (13, 1), (14, 6), (10, 8), (8, 12), (3, 13), (3, 6)])),
        "double": shape(("p", [(3, 3), (7, 1), (12, 1), (14, 3), (15, 8), (13, 12), (9, 9), (6, 9), (3, 10)])),
    },
    "shovel": {
        "leaf": shape(("p", [(15, 0), (15, 6), (11, 10), (6, 10), (5, 4), (9, 0)])),
        "round": shape(("e", [5, 0, 15, 10])),
        "square": shape(("p", [(9, 0), (15, 1), (15, 6), (11, 10), (5, 9), (5, 4)]), ("b", [6, 2, 13, 9])),
    },
    "sword": {
        "straight": shape(("p", [(15, 0), (15, 3), (8, 10), (5, 7), (12, 0)]), ("e", [2, 5, 11, 13])),
        "curved": shape(("p", [(15, 0), (14, 6), (9, 10), (6, 6), (10, 2)]), ("e", [2, 5, 11, 13])),
        "notched": shape(("p", [(15, 0), (15, 3), (8, 10), (5, 7), (12, 0)]), ("p", [(6, 4), (12, 9), (11, 12), (3, 12), (2, 6)])),
    },
}
STICK_ENDS = {"pickaxe": (9, 6), "axe": (8, 7), "shovel": (8, 7), "sword": (5, 10)}
# Where the head sits on the handle.
JOINTS = {"pickaxe": (5, 10), "axe": (4, 11), "shovel": (4, 11), "sword": (2, 13)}


def draw_tools():
    for tool, heads in HEADS.items():
        folder = ASSETS / "spirit" / tool
        for name, pixels in heads.items():
            save(folder / "pattern" / f"{name}.png", shaded(pixels))
            for number in range(1, WAVES + 1):
                save(folder / "pattern" / f"{name}_waves{number}.png", waves(pixels, number))
        for name, stick in STICK.items():
            save(folder / "body" / f"{name}.png", shaded(stick(STICK_ENDS[tool])))
        x, y = JOINTS[tool]
        band = shape(("l", [(x - 1, y - 1), (x + 1, y + 1)]), ("l", [(x, y - 1), (x + 1, y)]))
        cross = band | shape(("l", [(x - 1, y + 1), (x + 1, y - 1)]), ("l", [(x + 1, y + 1), (x + 2, y + 3)]))
        save(folder / "frame" / "band.png", flat(band))
        save(folder / "frame" / "tied.png", flat(cross))


# --- Armor in the inventory --------------------------------------------------------------------------------------------

PLATES = {
    "helmet": {
        "bowl": shape(("e", [2, 2, 13, 15]), ("b", [1, 9, 14, 12])) - shape(("b", [0, 13, 15, 15])),
        "horned": mirrored(shape(("e", [2, 3, 13, 15]), ("p", [(1, 0), (2, 0), (4, 4), (2, 6)]), ("b", [1, 9, 7, 12])))
                  - shape(("b", [0, 13, 15, 15])),
        "ridged": mirrored(shape(("p", [(7, 1), (7, 13), (0, 12), (2, 7), (3, 4)]))) - shape(("b", [0, 13, 15, 15])),
    },
    "chestplate": {
        "wide": mirrored(shape(("p", [(1, 1), (5, 1), (7, 3), (7, 14), (3, 13), (3, 6), (0, 6)]))),
        "round": mirrored(shape(("e", [2, 3, 13, 15]), ("e", [0, 1, 5, 7]))) - shape(("b", [6, 0, 9, 2])),
        "scaled": mirrored(shape(("b", [3, 2, 7, 13]), ("b", [0, 1, 4, 6]))) - {(4, 13), (11, 13), (7, 2), (8, 2)},
    },
    "leggings": {
        "straight": mirrored(shape(("b", [2, 1, 7, 9]), ("b", [2, 9, 6, 15]))),
        "flared": mirrored(shape(("p", [(3, 1), (7, 1), (7, 10), (6, 15), (1, 15), (2, 8)]))),
        "skirted": mirrored(shape(("p", [(3, 1), (7, 1), (7, 11), (0, 11), (2, 4)]), ("b", [3, 11, 5, 15]))),
    },
    "boots": {
        "tall": mirrored(shape(("b", [2, 1, 6, 13]), ("b", [0, 10, 6, 14]))),
        "round": mirrored(shape(("b", [2, 2, 6, 12]), ("e", [0, 8, 7, 14]))) - shape(("b", [7, 0, 8, 15])),
        "pointed": mirrored(shape(("b", [2, 1, 6, 14]), ("p", [(3, 9), (0, 13), (0, 14), (6, 14)]))),
    },
}
RIMS = {
    "helmet": [("b", [1, 12, 14, 12])],
    "chestplate": [("l", [(4, 2), (7, 4)]), ("l", [(11, 2), (8, 4)]), ("b", [3, 13, 12, 13]), ("b", [0, 6, 2, 6]), ("b", [13, 6, 15, 6])],
    "leggings": [("b", [2, 1, 13, 1]), ("b", [3, 15, 5, 15]), ("b", [10, 15, 12, 15])],
    "boots": [("b", [2, 2, 6, 2]), ("b", [9, 2, 13, 2])],
}
FLUFF = {
    "helmet": [("b", [2, 11, 2, 11]), ("b", [5, 11, 5, 11]), ("b", [10, 11, 10, 11]), ("b", [13, 11, 13, 11])],
    "chestplate": [("b", [5, 12, 5, 12]), ("b", [10, 12, 10, 12])],
    "leggings": [("b", [4, 2, 4, 2]), ("b", [11, 2, 11, 2]), ("b", [4, 14, 4, 14]), ("b", [11, 14, 11, 14])],
    "boots": [("b", [3, 3, 3, 3]), ("b", [5, 3, 5, 3]), ("b", [10, 3, 10, 3]), ("b", [12, 3, 12, 3])],
}
CORDS = {
    "helmet": {"row": [("b", [4, 5, 11, 5])], "knots": [("b", [3, 7, 3, 8]), ("b", [12, 7, 12, 8]), ("b", [7, 4, 8, 4])]},
    "chestplate": {"row": [("b", [4, 11, 11, 11])], "knots": [("b", [2, 3, 3, 4]), ("b", [12, 3, 13, 4]), ("b", [7, 12, 8, 13])]},
    "leggings": {"row": [("b", [3, 3, 12, 3])], "knots": [("b", [4, 12, 5, 12]), ("b", [10, 12, 11, 12]), ("b", [7, 2, 8, 3])]},
    "boots": {"row": [("b", [3, 9, 6, 9]), ("b", [9, 9, 12, 9])], "knots": [("b", [3, 11, 4, 12]), ("b", [11, 11, 12, 12])]},
}


def draw_armor():
    for piece, plates in PLATES.items():
        folder = ASSETS / "spirit" / piece
        for name, pixels in plates.items():
            save(folder / "body" / f"{name}.png", shaded(pixels))
        # Linings and cords go with every kind of plates, so they stay where all of them have metal.
        common = set.intersection(*plates.values())
        save(folder / "pattern" / "smooth.png", flat(shape(*RIMS[piece]) & common))
        save(folder / "pattern" / "fluffy.png", flat(shape(*RIMS[piece], *FLUFF[piece]) & common))
        for name, parts in CORDS[piece].items():
            save(folder / "frame" / f"{name}.png", flat(shape(*parts) & common))


# --- Armor that is worn ------------------------------------------------------------------------------------------------

WORN = ASSETS / "entity" / "equipment"
# Corner in the picture, then width, height and depth, as in Minecraft's own armor.
HEAD, CHEST, ARM, LEG = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)


def sides(box, top, bottom):
    """The rows from top to bottom, all the way around a box."""
    u, v, width, height, depth = box
    return {(x, v + depth + y) for x in range(u, u + 2 * (width + depth)) for y in range(top, bottom + 1)}


def lid(box):
    u, v, width, _, depth = box
    return {(x, y) for x in range(u + depth, u + depth + width) for y in range(v, v + depth)}


def sole(box):
    return {(x + box[2], y) for x, y in lid(box)}


def front(box, *pixels):
    u, v, _, _, depth = box
    return {(u + depth + x, v + depth + y) for x, y in pixels}


def around(box, row, step=1):
    return {(x, y) for x, y in sides(box, row, row) if x % step == 0}


def outer(box, *pixels):
    """On the side that points away from the body. Left arms and legs are mirrored."""
    u, v, _, _, depth = box
    return {(u + x, v + depth + y) for x, y in pixels}


def worn_plates(pixels, light=(), dark=()):
    grey = {}
    for x, y in pixels:
        if (x, y + 1) not in pixels:
            grey[x, y] = EDGE
        elif (x, y - 1) not in pixels:
            grey[x, y] = LIGHT
        else:
            grey[x, y] = PLAIN if (x + y) % 5 else 195
    grey.update({pixel: LIGHT for pixel in light if pixel in pixels})
    grey.update({pixel: EDGE for pixel in dark if pixel in pixels})
    return grey


def save_worn(path, grey, size=(64, 32)):
    image = Image.new("RGBA", size)
    for (x, y), value in grey.items():
        image.putpixel((x, y), (value, value, value, 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def draw_worn_armor():
    helmet = lid(HEAD) | sides(HEAD, 0, 4) - front(HEAD, *[(x, 4) for x in range(1, 7)])
    cheeks = sides(HEAD, 5, 5) - front(HEAD, *[(x, 5) for x in range(8)])
    horns = outer(HEAD, (2, 0), (3, 1), (4, 2), (4, 3), (3, 3)) | {(x + 16, y) for x, y in outer(HEAD, (5, 0), (4, 1), (3, 2), (3, 3), (4, 3))}
    ridge = {(x, y) for x in (11, 12) for y in range(8)} | {(x, y) for x in (27, 28) for y in range(8, 13)}
    chest = lid(CHEST) | sides(CHEST, 0, 10)
    shoulders = lid(ARM) | sides(ARM, 0, 3)
    legs = sides(LEG, 0, 8)
    belt = sides(CHEST, 7, 11)
    boots = sides(LEG, 6, 11) | sole(LEG)
    corners = {(x, 30) for x in (16, 19, 20, 27, 28, 31, 32, 39)}
    scales = {(x, y) for x, y in chest | shoulders if y >= 20 and y % 3 == 2 and (x + y // 3 * 2) % 4 < 3}
    plates = {
        "helmet": {
            "bowl": worn_plates(helmet),
            "horned": worn_plates(helmet | cheeks, light=horns, dark={(x, y + 1) for x, y in horns} - horns),
            "ridged": worn_plates(helmet, light=ridge, dark={(x + side, y) for x, y in ridge for side in (-1, 1)} - ridge),
        },
        "chestplate": {
            "wide": worn_plates(chest | shoulders | sides(ARM, 4, 4), dark=front(CHEST, *[(x, 4) for x in range(1, 7)])),
            "round": worn_plates((chest - corners) | shoulders, light=front(CHEST, (1, 1), (2, 1), (1, 2))),
            "scaled": worn_plates(chest | shoulders, dark=scales),
        },
        "leggings": {
            "straight": worn_plates(legs | belt),
            "flared": worn_plates(legs | sides(LEG, 9, 10) | belt, light=around(LEG, 9), dark=around(LEG, 7)),
            "skirted": worn_plates(legs | belt, dark={(x, y) for x, y in legs if x % 2 and y in (20, 21, 25, 26, 27)}),
        },
        "boots": {
            "tall": worn_plates(boots | sides(LEG, 4, 5)),
            "round": worn_plates(boots, light=front(LEG, (1, 10), (2, 10))),
            "pointed": worn_plates(boots, light=front(LEG, *[(x, 10) for x in range(4)], (1, 9), (2, 9))),
        },
    }
    nape = {(x, y) for x, y in sides(HEAD, 5, 6) if not 8 <= x < 16}
    linings = {
        "helmet": ({(x, y) for x, y in nape if y == 13}, {(x, y) for x, y in nape if y == 14 and x % 2}),
        "chestplate": (around(CHEST, 11) | around(ARM, 5) | front(CHEST, (2, 0), (3, 0), (4, 0), (5, 0), (3, 1), (4, 1)),
                       around(CHEST, 10, 2) | around(ARM, 6, 2) | around(ARM, 4, 2)),
        "leggings": (around(LEG, 8) | around(CHEST, 7), around(LEG, 9, 2)),
        "boots": (around(LEG, 6), around(LEG, 5, 2)),
    }
    cords = {
        "helmet": {"row": {(x, y) for x, y in sides(HEAD, 3, 3) if not 8 <= x < 16},
                   "knots": outer(HEAD, (6, 3), (6, 4), (5, 4)) | {(x + 16, y) for x, y in outer(HEAD, (1, 3), (1, 4), (2, 4))}},
        "chestplate": {"row": around(CHEST, 7) | around(ARM, 2),
                       "knots": front(CHEST, (1, 7), (2, 8), (6, 7), (5, 8), (3, 9), (4, 9)) | outer(ARM, (1, 1), (2, 1), (1, 2), (2, 2))},
        "leggings": {"row": around(LEG, 6) | around(CHEST, 9), "knots": outer(LEG, (1, 4), (2, 5), (1, 6), (2, 7)) | front(CHEST, (3, 9), (4, 9))},
        "boots": {"row": around(LEG, 9), "knots": outer(LEG, (1, 7), (2, 7), (1, 8), (2, 8))},
    }
    for piece in plates:
        folder = WORN / ("humanoid_leggings" if piece == "leggings" else "humanoid") / "spirit" / piece
        for name, grey in plates[piece].items():
            save_worn(folder / "body" / f"{name}.png", grey)
        smooth, fluff = linings[piece]
        save_worn(folder / "pattern" / "smooth.png", flat(smooth))
        save_worn(folder / "pattern" / "fluffy.png", flat(smooth | fluff))
        for name, pixels in cords[piece].items():
            save_worn(folder / "frame" / f"{name}.png", flat(pixels))

    head, body, arms, feet = (0, 0, 9, 8, 8), (0, 17, 6, 5, 3), [(30, 25, 2, 5, 3), (30, 17, 2, 5, 3)], [(0, 25, 3, 1, 3), (0, 29, 3, 1, 3)]
    legs, waist = [(18, 24, 3, 4, 3), (18, 17, 3, 4, 3)], (0, 36, 6, 2, 3)
    baby = lid(head) | sides(head, 0, 3) | lid(body) | sides(body, 0, 4) | sides(waist, 0, 1)
    for arm in arms:
        baby |= lid(arm) | sides(arm, 0, 2)
    for leg in legs:
        baby |= sides(leg, 0, 2)
    for foot in feet:
        baby |= lid(foot) | sole(foot) | sides(foot, 0, 0)
    save_worn(WORN / "humanoid_baby" / "spirit" / "plates.png", worn_plates(baby), (64, 64))


# Legs are 4 pixels wide, so each shows the 4 columns from here on.
ONE_EYE = {"one": 6, "two": 4, "odd": 4, "three": 3}
# Between these two eyes is one pixel more than fits on armor, which is 8 pixels wide.
APART = {"two", "odd"}


def draw_worn_eyes():
    """Copies the eyes from their sheets onto the armor, so nobody has to draw them twice."""
    for path in (ASSETS / "spirit" / "face" / "eyes").glob("*.png"):
        sheet = Image.open(path).convert("RGBA")
        for frame in range(sheet.width // SIZE):
            for row, name in enumerate(("tinted", "fixed")):
                eyes = sheet.crop((frame * SIZE, row * SIZE, (frame + 1) * SIZE, (row + 1) * SIZE))
                both = eyes.crop((4, 3, 12, 10))
                if path.stem in APART:
                    both.paste(eyes.crop((9, 3, 13, 10)), (4, 0))
                left = ONE_EYE.get(path.stem, 4)
                one = eyes.crop((left, 3, left + 4, 10))
                upper, lower = Image.new("RGBA", (64, 32)), Image.new("RGBA", (64, 32))
                upper.paste(both, (8, 6))  # Helmet. Raised brows reach over its edge.
                upper.paste(both, (20, 20))
                upper.paste(one, (4, 25))  # Boots.
                lower.paste(one, (4, 20))
                for folder, image in (("humanoid", upper), ("humanoid_leggings", lower)):
                    target = WORN / folder / "spirit" / "eyes" / path.stem / f"{frame}_{name}.png"
                    target.parent.mkdir(parents=True, exist_ok=True)
                    image.save(target)


# --- The potato --------------------------------------------------------------------------------------------------------

def draw_potato():
    bodies = {
        "round": shape(("e", [2, 2, 13, 14])),
        "long": shape(("e", [3, 1, 12, 10]), ("e", [2, 5, 11, 15])),
        "lumpy": shape(("e", [2, 3, 11, 13]), ("e", [6, 2, 14, 10]), ("e", [5, 7, 13, 15])),
    }
    folder = ASSETS / "spirit" / "potato"
    for name, pixels in bodies.items():
        save(folder / "body" / f"{name}.png", shaded(pixels))
    common = set.intersection(*bodies.values())
    save(folder / "pattern" / "spots.png", flat({(5, 4), (6, 4), (10, 5), (4, 11), (10, 12), (11, 11), (7, 13)} & common))
    save(folder / "pattern" / "sprouts.png", flat(shape(("l", [(7, 2), (6, 0)]), ("l", [(9, 3), (11, 0)]), ("l", [(8, 2), (8, 1)]))))


# --- The craftsman's bench ---------------------------------------------------------------------------------------------

def draw_bench():
    wood, dark, light = (120, 84, 52, 255), (84, 57, 35, 255), (146, 106, 68, 255)
    copper, cloth = (217, 128, 97, 255), (150, 45, 50, 255)
    side = Image.new("RGBA", (SIZE, SIZE), wood)
    draw = ImageDraw.Draw(side)
    for y in (3, 8, 12):
        draw.line([(0, y), (15, y)], fill=dark)
    draw.rectangle([0, 0, 15, 2], fill=light)
    draw.rectangle([0, 3, 1, 15], fill=dark)
    draw.rectangle([14, 3, 15, 15], fill=dark)
    draw.rectangle([4, 0, 11, 5], fill=cloth)  # A cloth hangs over the edge.
    draw.line([(4, 5), (11, 5)], fill=(200, 160, 70, 255))
    draw.rectangle([7, 10, 8, 10], fill=copper)
    top = Image.new("RGBA", (SIZE, SIZE), light)
    draw = ImageDraw.Draw(top)
    for x in (3, 7, 11):
        draw.line([(x, 0), (x, 15)], fill=wood)
    draw.rectangle([0, 0, 15, 15], outline=dark)
    draw.rectangle([4, 1, 11, 14], fill=cloth)
    draw.rectangle([4, 1, 11, 14], outline=(200, 160, 70, 255))
    draw.line([(6, 11), (9, 8)], fill=(90, 60, 35, 255))  # A small hammer.
    draw.rectangle([8, 5, 10, 7], fill=(210, 215, 220, 255))
    folder = ASSETS / "block"
    folder.mkdir(parents=True, exist_ok=True)
    side.save(folder / "craftsmans_bench_side.png")
    top.save(folder / "craftsmans_bench_top.png")


def draw_bench_screen():
    """176 x 166, in the colours of Minecraft's own screens. The slots are where CraftsmansBenchMenu puts them."""
    image = Image.new("RGBA", (256, 256))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([0, 0, 175, 165], 3, fill=(0, 0, 0, 255))
    draw.rounded_rectangle([1, 1, 174, 164], 2, fill=(85, 85, 85, 255))
    draw.rounded_rectangle([1, 1, 172, 162], 2, fill=(255, 255, 255, 255))
    draw.rectangle([3, 3, 172, 162], fill=(198, 198, 198, 255))

    def slot(x, y, size=16):
        draw.rectangle([x - 1, y - 1, x + size, y + size], fill=(255, 255, 255, 255))
        draw.rectangle([x - 1, y - 1, x + size - 1, y + size - 1], fill=(55, 55, 55, 255))
        draw.rectangle([x, y, x + size - 1, y + size - 1], fill=(139, 139, 139, 255))

    for x in (17, 53, 75, 97):
        slot(x, 48)
    slot(143 - 4, 48 - 4, 24)
    arrow = (139, 139, 139, 255)
    draw.rectangle([118, 55, 126, 57], fill=arrow)
    draw.polygon([(127, 51), (132, 56), (127, 61)], fill=arrow)
    draw.line([(38, 56), (46, 56)], fill=arrow, width=2)  # A plus between the gear and the materials.
    draw.line([(42, 52), (42, 60)], fill=arrow, width=2)
    for row in range(3):
        for column in range(9):
            slot(8 + 18 * column, 84 + 18 * row)
    for column in range(9):
        slot(8 + 18 * column, 142)
    path = ASSETS / "gui" / "craftsmans_bench.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


if __name__ == "__main__":
    if sys.argv[1:] != ["eyes"]:
        draw_bench()
        draw_bench_screen()
        draw_tools()
        draw_armor()
        draw_worn_armor()
        draw_potato()
    draw_worn_eyes()
