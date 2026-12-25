#!/usr/bin/env python3
"""Draws the stand-in pictures for the big machines. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_machines.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path("src/main/resources/assets/tsukumogami/textures")
SIZE = 16

CLAY = [(121, 91, 70), (135, 103, 79), (146, 113, 87)]
CLAY_GAP = (98, 72, 56)
SOOT = (34, 25, 22)
WOOD = [(104, 74, 44), (122, 88, 53), (140, 103, 64)]
WOOD_GAP = (70, 48, 29)
BARE_WOOD = [(168, 128, 80), (182, 141, 90), (194, 153, 101)]
LEATHER = [(120, 62, 40), (143, 77, 49), (163, 93, 60)]
STONE = [(104, 104, 106), (120, 120, 122), (134, 134, 136)]
DARK_STONE = (74, 74, 78)
CLEAR = (0, 0, 0, 0)

# Pictures of items as text: one character for each pixel, and these are the colors.
COLORS = {
    "k": (44, 34, 32), "o": (28, 27, 32),
    "d": (128, 126, 126), "D": (92, 90, 92), "e": (174, 172, 170), "E": (220, 218, 214),
    "g": (222, 172, 56), "G": (168, 116, 34), "h": (250, 214, 104), "H": (255, 242, 178),
    "c": (196, 108, 76), "C": (142, 70, 50), "p": (228, 148, 112), "P": (250, 192, 160),
    "w": (232, 222, 200), "W": (196, 180, 150), "x": (250, 246, 234), "X": (255, 255, 252),
    "m": (246, 240, 236), "M": (214, 200, 200), "r": (240, 178, 186), "R": (210, 132, 146),
    "b": (66, 72, 92), "B": (42, 45, 62), "n": (104, 116, 146), "N": (160, 178, 208), "q": (218, 232, 248),
}
DUST = """
    ................
    ................
    ................
    ................
    ................
    ................
    .......4........
    .....4322.......
    ....333221.4....
    ...43322211.....
    ..3343232221....
    ..322232221211..
    .43323222212111.
    .322221221211111
    ..11111111111...
    ................"""
PICTURES = {
    "mochi": """
        ................
        ................
        ................
        ................
        .....XXXX.......
        ...XXmmmmmM.....
        ..XmmmrrmmmMM...
        ..mmmrrrrmmmM...
        .XmmmmrrmmmmMM..
        .XmmmmmmmmmmmM..
        .mmmmmmmmmmmMM..
        .MmmmmmmmmmMMM..
        ..MMmmmmmMMMM...
        ...MMMMMMMMM....
        .....MMMMM......
        ................""",
    "jewel_steel_lump": """
        ................
        ................
        ......kkkk......
        ....kknNqnkk....
        ...knqNnbnNnk...
        ..knNnbBbbnNbk..
        ..kNnbbnNbbbnk..
        .knbbBnNqnbBbbk.
        .kbnbbbnnbbnNbk.
        .kbNnbBbbbnqNbk.
        ..kbnbbnbBnNnk..
        ..kBbbnNnbbbBk..
        ...kBbbnbbBBk...
        ....kkBBBBkk....
        ......kkkk......
        ................""",
    "jewel_steel_ingot": """
        ................
        ................
        ................
        ................
        ..........kkkk..
        .......kkkqqNbk.
        ....kkkqqNNnnBk.
        ..kkqqNNnnqqNBk.
        .kqNNnnqqNNnbBk.
        .knnqqNNnnbbbBk.
        .kNNNnnbbbbbBk..
        .kbbbbbbbBBkk...
        .kBbbBBBkkk.....
        ..kkkkkk........
        ................
        ................""",
}


def rng(name):
    return random.Random("machines " + name)


def shade(color, amount):
    return tuple(max(0, min(255, round(c + amount))) for c in color[:3])


def save(picture, folder, name):
    path = ASSETS / folder / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    picture.save(path)


def from_text(text, colors):
    rows = [row.strip() for row in text.strip().splitlines()]
    size = len(rows)
    assert size % SIZE == 0 and all(len(row) == size for row in rows), text
    picture = Image.new("RGBA", (size, size), CLEAR)
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                picture.putpixel((x, y), colors[letter] + (255,))
    return picture


# --- Blocks


def bricks(name, height=4, width=8):
    """Rows of clay bricks, each one a little different."""
    random_ = rng(name)
    picture = Image.new("RGBA", (SIZE, SIZE), CLAY_GAP + (255,))
    for row in range(SIZE // height):
        offset = width // 2 * (row % 2)
        for column in range(-1, SIZE // width + 1):
            base = random_.choice(CLAY)
            for y in range(height - 1):
                for x in range(width - 1):
                    px = column * width + offset + x
                    if 0 <= px < SIZE:
                        light = 7 if y == 0 else -7 if y == height - 2 else 0
                        picture.putpixel((px, row * height + y), shade(base, light + random_.randint(-4, 4)) + (255,))
    return picture


def boards(name, colors=WOOD, gap=WOOD_GAP, height=4, lying=True):
    random_ = rng(name)
    picture = Image.new("RGBA", (SIZE, SIZE))
    for row in range(SIZE // height):
        base = random_.choice(colors)
        for y in range(height):
            grain = random_.randint(-6, 6)
            for x in range(SIZE):
                if random_.random() < 0.25:
                    grain = random_.randint(-8, 8)
                color = gap if y == height - 1 else shade(base, grain + (5 if y == 0 else 0))
                at = (x, row * height + y) if lying else (row * height + y, x)
                picture.putpixel(at, color + (255,))
    return picture


def stone(name, dark=0):
    random_ = rng(name)
    picture = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            picture.putpixel((x, y), shade(random_.choice(STONE), random_.randint(-5, 5) - dark) + (255,))
    for _ in range(9):
        x, y = random_.randrange(SIZE - 2), random_.randrange(SIZE)
        for step in range(random_.randint(1, 3)):
            picture.putpixel((min(15, x + step), y), shade(DARK_STONE, random_.randint(0, 12) - dark) + (255,))
    return picture


def fire_color(heat):
    """From dark red to white-hot."""
    stops = [(0, (60, 14, 10)), (0.3, (176, 40, 14)), (0.6, (240, 120, 26)), (0.85, (255, 206, 84)), (1, (255, 246, 206))]
    for (low, a), (high, b) in zip(stops, stops[1:]):
        if heat <= high:
            share = (heat - low) / (high - low)
            return tuple(round(a[i] + (b[i] - a[i]) * share) for i in range(3))
    return stops[-1][1]


def draw_tatara():
    side = bricks("tatara side")
    save(side, "block", "tatara_side")
    top = bricks("tatara top", height=4, width=8)
    ImageDraw.Draw(top).rectangle((0, 0, 15, 15), outline=shade(CLAY[0], -10) + (255,))
    save(top, "block", "tatara_top")
    for name, lit in (("tatara_front", False), ("tatara_front_on", True)):
        front = bricks("tatara front")
        draw = ImageDraw.Draw(front)
        # An arch of standing bricks around the mouth.
        for angle in range(0, 181, 15):
            x = 7.5 + 6 * math.cos(math.radians(angle))
            y = 8.5 - 6 * math.sin(math.radians(angle))
            draw.rectangle((round(x - 1), round(y - 1), round(x), round(y)), fill=shade(CLAY[2], 12 if angle % 30 else -6) + (255,))
        draw.rectangle((1, 9, 2, 13), fill=shade(CLAY[2], 6) + (255,))
        draw.rectangle((13, 9, 14, 13), fill=shade(CLAY[2], 0) + (255,))
        random_ = rng("mouth")
        for y in range(3, 14):
            for x in range(3, 13):
                if y < 8 and math.hypot(x - 7.5, y - 8) > 5:
                    continue
                if lit:
                    heat = 0.35 + 0.6 * (y - 3) / 11 - abs(x - 7.5) * 0.06 + random_.uniform(-0.12, 0.12)
                    color = fire_color(max(0, min(1, heat)))
                else:
                    color = shade(SOOT, random_.randint(-6, 8) + (10 if y > 11 else 0))
                front.putpixel((x, y), color + (255,))
        # Iron bars, and a lip where the slag runs out.
        for x in (5, 10):
            for y in range(4, 14):
                front.putpixel((x, y), (shade((62, 58, 62), 30 if lit and y > 9 else 0)) + (255,))
        draw.rectangle((2, 14, 13, 15), fill=shade(CLAY[0], -14) + (255,))
        draw.line((3, 14, 12, 14), fill=(fire_color(0.75) if lit else shade(CLAY[0], -30)) + (255,))
        save(front, "block", name)

    # Cracks in the clay that glow when it's hot. They are drawn over the walls.
    random_ = rng("glow")
    glow = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for row in range(4):
        for x in range(SIZE):
            if random_.random() < 0.62:
                glow.putpixel((x, row * 4 + 3), fire_color(random_.uniform(0.45, 0.8)) + (random_.randint(120, 235),))
        for column in (7, 15):
            x = (column + 4 * (row % 2)) % SIZE
            for y in range(3):
                if random_.random() < 0.7:
                    glow.putpixel((x, row * 4 + y), fire_color(random_.uniform(0.4, 0.75)) + (random_.randint(110, 220),))
    save(glow, "entity", "tatara_glow")
    # The coals inside: cold and hot.
    for name, hot in (("tatara_coals", False), ("tatara_coals_on", True)):
        random_ = rng("coals")
        coals = Image.new("RGBA", (SIZE, SIZE))
        lumps = [(random_.uniform(0, 16), random_.uniform(0, 16), random_.uniform(0.2, 1)) for _ in range(26)]
        for y in range(SIZE):
            for x in range(SIZE):
                near = sorted((min(abs(x - lx), 16 - abs(x - lx)) ** 2 + min(abs(y - ly), 16 - abs(y - ly)) ** 2, tone) for lx, ly, tone in lumps)
                edge = math.sqrt(near[1][0]) - math.sqrt(near[0][0])
                if hot:
                    color = fire_color(max(0.05, min(1, 0.95 - edge * 0.33 * (0.4 + near[0][1]))))
                else:
                    color = shade((44, 42, 46), 26 * near[0][1] - (16 if edge < 0.7 else 0))
                coals.putpixel((x, y), color + (255,))
        save(coals, "entity", name)


def draw_bellows():
    save(boards("bellows top", height=4), "block", "bellows_board")
    # Folded leather: light where it bulges out, dark in the folds, with nails along the boards.
    leather = Image.new("RGBA", (SIZE, SIZE))
    random_ = rng("leather")
    folds = [-34, -8, 10, 18, 10, -8]
    for y in range(SIZE):
        for x in range(SIZE):
            leather.putpixel((x, y), shade(LEATHER[1], folds[y % 6] + random_.randint(-5, 5)) + (255,))
    save(leather, "block", "bellows_leather")
    nozzle = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            away = math.hypot(x - 7.5, y - 7.5)
            color = SOOT if away < 2.6 else shade((96, 94, 98), 24 - 5 * away + random_.randint(-4, 4))
            nozzle.putpixel((x, y), color + (255,))
    save(nozzle, "block", "bellows_nozzle")


def draw_pounder():
    # The mortar: rough stone outside, smooth and dark inside.
    side = stone("mortar side")
    draw = ImageDraw.Draw(side)
    draw.line((0, 0, 15, 0), fill=shade(STONE[2], 22) + (255,))
    draw.line((0, 1, 15, 1), fill=shade(STONE[2], 8) + (255,))
    draw.line((0, 5, 15, 5), fill=shade(STONE[0], -14) + (255,))
    save(side, "block", "mortar_side")
    top = stone("mortar top")
    for y in range(SIZE):
        for x in range(SIZE):
            away = math.hypot(x - 7.5, y - 7.5)
            if away > 7.2:
                continue
            if away > 5.6:
                top.putpixel((x, y), shade(STONE[2], 12) + (255,))
    save(top, "block", "mortar_top")
    inside = stone("mortar inside", dark=34)
    save(inside, "block", "mortar_inside")
    # The beam: a trunk without its bark.
    beam = boards("beam", BARE_WOOD, shade(BARE_WOOD[0], -14), height=8)
    draw = ImageDraw.Draw(beam)
    random_ = rng("beam")
    for _ in range(12):
        x, y = random_.randrange(12), random_.randrange(SIZE)
        draw.line((x, y, x + random_.randint(1, 4), y), fill=shade(BARE_WOOD[0], -random_.randint(12, 30)) + (255,))
    save(beam, "block", "pounder_beam")
    end = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            away = max(abs(x - 7.5), abs(y - 7.5)) * 0.6 + math.hypot(x - 7.5, y - 7.5) * 0.4
            ring = 14 if int(away * 1.1) % 2 else -12
            end.putpixel((x, y), shade(BARE_WOOD[1], ring + random_.randint(-4, 4)) + (255,))
    save(end, "block", "pounder_beam_end")
    trough = boards("trough", WOOD, WOOD_GAP, height=5)
    draw = ImageDraw.Draw(trough)
    for x in (2, 13):
        draw.line((x, 0, x, 15), fill=(82, 80, 86, 255))
        draw.line((x + 1, 0, x + 1, 15), fill=(118, 116, 122, 255))
    save(trough, "block", "pounder_trough")
    wet = boards("trough inside", [shade(c, -34) for c in WOOD], shade(WOOD_GAP, -20), height=4)
    save(wet, "block", "pounder_trough_inside")
    head = stone("hammer")
    draw = ImageDraw.Draw(head)
    draw.rectangle((0, 0, 15, 2), fill=(96, 74, 60, 255))
    draw.line((0, 2, 15, 2), fill=(64, 48, 40, 255))
    save(head, "block", "pounder_hammer")


def draw_items():
    for name, letters in (("iron_dust", "DdeE"), ("gold_dust", "GghH"), ("copper_dust", "CcpP"), ("wheat_flour", "WwxX")):
        colors = {str(i + 1): COLORS[letter] for i, letter in enumerate(letters)}
        save(from_text(DUST, colors), "item", name)
    for name, text in PICTURES.items():
        save(from_text(text, COLORS), "item", name)


# --- Menus, in the colors of Minecraft's own screens

PANEL = (198, 198, 198, 255)
SLOT = (139, 139, 139, 255)
SHADOW = (55, 55, 55, 255)
EMPTY_BAR = (112, 108, 108, 255)


def panel(height, width=176):
    picture = Image.new("RGBA", (256, 256), CLEAR)
    draw = ImageDraw.Draw(picture)
    draw.rounded_rectangle((0, 0, width - 1, height - 1), 3, fill=(0, 0, 0, 255))
    draw.rounded_rectangle((1, 1, width - 2, height - 2), 2, fill=(85, 85, 85, 255))
    draw.rounded_rectangle((1, 1, width - 4, height - 4), 2, fill=(255, 255, 255, 255))
    draw.rectangle((3, 3, width - 4, height - 4), fill=PANEL)
    return picture, draw


def slot(draw, x, y, width=16, height=16, fill=SLOT):
    draw.rectangle((x - 1, y - 1, x + width, y + height), fill=(255, 255, 255, 255))
    draw.rectangle((x - 1, y - 1, x + width - 1, y + height - 1), fill=SHADOW)
    draw.rectangle((x, y, x + width - 1, y + height - 1), fill=fill)
    draw.point((x - 1, y + height), fill=SLOT)
    draw.point((x + width, y - 1), fill=SLOT)


def slots(draw, x, y, columns, rows):
    for row in range(rows):
        for column in range(columns):
            slot(draw, x + 18 * column, y + 18 * row)


def inventory(draw, y, x=8):
    slots(draw, x, y, 9, 3)
    slots(draw, x, y + 58, 9, 1)


def arrow(draw, x, y, color):
    draw.rectangle((x, y + 6, x + 14, y + 9), fill=color)
    for i in range(8):
        draw.line((x + 15 + i, y + i, x + 15 + i, y + 15 - i), fill=color)


def flame(draw, x, y, colors):
    rows = ["......a.......", ".....aa..a....", ".....aba......", "..a..abaa.....", "..aa.abba..a..", "..abaabbaa.a..", ".aabbabbbaaa..",
            ".abbbbbcbbba..", ".abbccbccbbaa.", ".abbcccccbbba.", ".aabccdcccbba.", "..abccddccba..", "..aabcddcbaa..", "...aabccbaa..."]
    for dy, row in enumerate(rows):
        for dx, letter in enumerate(row):
            if letter != ".":
                draw.point((x + dx, y + dy), fill=colors["abcd".index(letter)])


def draw_menus():
    # The tatara. The places of the slots are in TataraMenu, those of the bars in TataraScreen.
    picture, draw = panel(196)
    slots(draw, 17, 20, 3, 3)
    slots(draw, 17, 82, 3, 1)
    slots(draw, 107, 20, 3, 3)
    inventory(draw, 114)
    arrow(draw, 78, 22, SLOT)
    slot(draw, 80, 43, 6, 30, EMPTY_BAR)
    slot(draw, 94, 43, 6, 30, EMPTY_BAR)
    flame(draw, 75, 83, [(150, 150, 150, 255)] * 4)
    # What is drawn over it: the full arrow, the flame, the hot bar and the air.
    arrow(draw, 178, 0, (255, 255, 255, 255))
    flame(draw, 178, 18, [(196, 60, 20, 255), (236, 120, 30, 255), (252, 190, 60, 255), (255, 242, 180, 255)])
    for y in range(30):
        draw.line((178, 34 + y, 183, 34 + y), fill=fire_color(0.95 - 0.75 * y / 29) + (255,))
        draw.line((186, 34 + y, 191, 34 + y), fill=shade((150, 214, 236), 20 - 2 * y + (14 if y % 5 == 0 else 0)) + (255,))
    save(picture, "gui", "tatara")

    # The pounder. The hammer comes down on the bowl.
    picture, draw = panel(174)
    slots(draw, 17, 20, 3, 3)
    slots(draw, 107, 20, 3, 3)
    inventory(draw, 92)
    draw.rectangle((78, 60, 99, 70), fill=shade(STONE[1], 0) + (255,))
    draw.rectangle((78, 60, 99, 60), fill=shade(STONE[2], 30) + (255,))
    draw.rectangle((81, 60, 96, 65), fill=shade(DARK_STONE, -20) + (255,))
    draw.rectangle((82, 71, 95, 72), fill=shade(STONE[0], -20) + (255,))
    draw.point([(78, 70), (99, 70)], fill=PANEL)
    # The hammer: a pole and a head of stone.
    draw.rectangle((182, 0, 187, 21), fill=BARE_WOOD[1] + (255,))
    draw.line((182, 0, 182, 21), fill=BARE_WOOD[2] + (255,))
    draw.line((187, 0, 187, 21), fill=shade(BARE_WOOD[0], -30) + (255,))
    draw.rectangle((179, 22, 190, 31), fill=STONE[1] + (255,))
    draw.line((179, 22, 190, 22), fill=(96, 74, 60, 255))
    draw.line((179, 23, 179, 31), fill=STONE[2] + (255,))
    draw.line((190, 23, 190, 31), fill=DARK_STONE + (255,))
    draw.line((179, 31, 190, 31), fill=DARK_STONE + (255,))
    save(picture, "gui", "pounder")


def main():
    draw_tatara()
    draw_bellows()
    draw_pounder()
    draw_items()
    draw_menus()


if __name__ == "__main__":
    main()
