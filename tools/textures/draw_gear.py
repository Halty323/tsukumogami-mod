#!/usr/bin/env python3
"""Draws the stand-in pictures for the gear. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_gear.py
It needs Pillow. It overwrites every sheet it draws, so don't run it once you have drawn over them.
"""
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
        "round": shape(("e", [5, 0, 15, 10]), ("p", [(2, 3), (8, 0), (8, 4)]), ("p", [(15, 7), (12, 13), (11, 8)])),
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
    draw_bench()
    draw_bench_screen()
    draw_tools()
    draw_armor()
