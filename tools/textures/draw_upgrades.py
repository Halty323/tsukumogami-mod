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
IRON = (168, 171, 180)

# The upgrades that are drawn as text: one character for each pixel, and these are the colors.
COLORS = {
    "k": (40, 29, 25), "W": (92, 62, 36), "w": (150, 108, 64), "l": (190, 146, 92),
    "C": DARK_COPPER, "c": COPPER, "L": LIGHT_COPPER, "I": (100, 102, 114), "i": IRON, "h": (228, 231, 236),
    "B": (150, 108, 44), "b": BRASS, "y": (255, 232, 150), "r": (186, 48, 42), "R": (126, 26, 32),
    "g": (134, 200, 224), "G": (62, 120, 160), "v": (152, 98, 204), "V": (92, 52, 146), "p": (216, 186, 246),
    "s": (246, 244, 236), "S": (202, 200, 192), "t": (122, 176, 84), "T": (74, 122, 58), "o": (34, 31, 40),
}
PICTURES = {
    "spring_hammer": """
        ................
        ..kkkkkkkkkkk...
        .khhhhhhhhiiIk..
        .khiiiiiiiiIIk..
        .kiiiiiiiiiIIk..
        .kIIIIIIIIIIIk..
        ..kkkkkkkkkkk...
        ....kLLLck......
        .....kccCk......
        ....kLLLck......
        .....kccCk......
        ....kLLLck......
        .....klwk.......
        .....klwk.......
        .....klWk.......
        ......kk........""",
    "drill": """
        .......kk.......
        ......khik......
        ......kiIk......
        .....khhiIk.....
        .....kIIhhk.....
        ....khhiIIik....
        ....kiIIhhhk....
        ...khhhiiIIik...
        ...kiiIIIhhhk...
        ..khhhhiiiIIik..
        ..kkkkkkkkkkkk..
        ..kyybbbbbbBBk..
        ..kBbkbbkbbkBk..
        ...kkkkkkkkkk...
        .....klwwWk.....
        .....kkkkkk.....""",
    "lightning_coil": """
        ..y.........y...
        ...y..kkk..y....
        ....ykLLck.yy...
        .yy.kLcccCk.....
        ....kccccCk..y..
        ...y.kCCCk.y....
        ..y...kkk...y...
        .....kLcCk......
        ....kLLccCk.....
        .....kLcCk......
        ....kLLccCk.....
        .....kLcCk......
        ....kLLccCk.....
        ..kkkkkkkkkkk...
        ..klwwwwwwWWk...
        ..kkkkkkkkkkk...""",
    "steam_heart": """
        ...s....s..S....
        ..s..S...s..S...
        ...s....S..s....
        ..kkkk...kkkk...
        .kLLcck.kLccCk..
        kLLccccLcccccCk.
        kLccbbbbbbcccCk.
        kLcbkkkkkkbccCk.
        .kcbkyyrykbcCk..
        .kccbkryrkbcCk..
        ..kccbkkkbcCk...
        ...kccbbbcCk....
        ....kcccCCk.....
        .....kcCCk......
        ......kCk.......
        .......k........""",
    "pistons": """
        ................
        .kkkkkk..kkkkkk.
        .kllwwk..kllwwk.
        .klwwWk..klwwWk.
        .kkkkkk..kkkkkk.
        ...khIk....khIk.
        ...khIk....khIk.
        ...khIk....khIk.
        .kkkkkk..kkkkkk.
        .khiiIk..khiiIk.
        .kiLcIk..kiLcIk.
        .kiccIk..kiccIk.
        .kicCIk..kicCIk.
        .kiIIIk..kiIIIk.
        .kkkkkk..kkkkkk.
        ................""",
    "wind_up_dash": """
        ................
        ..kkkk....kkkk..
        .kyybbk..kyybbk.
        kybkkbbkkybkkbBk
        kbk..kbbbbk..kBk
        kbk..kbbbBk..kBk
        kbbkkbBkkbbkkBBk
        .kbbBBkbBkbbBBk.
        ..kkkkkbBkkkkk..
        ......kybk......
        ......kbBk......
        ......kbBk......
        .....kybBBk.....
        .....kbbBBk.....
        ......kkkk......
        ................""",
    "oil_can": """
        ..............k.
        .............khk
        ............kiIk
        ...........kiIk.
        ..........kiIk..
        ..kkkk...kiIk...
        .khiiIkkkiIk....
        .kikkkhiiIkk....
        .kik.kkkkkkik...
        .kik.khhiiiIk...
        ..kkkhhrriiIIk..
        ...kkhirrrrIIk..
        ....khirrRRIIk..
        ....kiiiiIIIIk..
        ....kkkkkkkkkk..
        ................""",
    "extending_arm": """
        ..kk........kk..
        .kLck......kLck.
        .kccCk....kccCk.
        ..kkcck..kcCkk..
        ....kkikkiIkk...
        .....khiiIk.....
        ....klkiIklk....
        ...klkkllkwWk...
        ....kwwkkwWk....
        .....klwwWk.....
        ....kwwkkwwk....
        ...klwk..kwWk...
        ....kwwkkwWk....
        .....kwwwWk.....
        ....kbbbbBBk....
        ....kkkkkkkk....""",
    "tea_server": """
        .....kkkkkk.....
        ....kooooook....
        ...kooooooook...
        ...kossssssok...
        ...ksskssksSk...
        ....ksssssSk....
        .....ksrrSk.....
        ...kkkrssrkkk...
        ..krrrrssrrrRk..
        ..krrrkkkkkrRk..
        .kssrktttTkRssk.
        .kSskksssSkksSk.
        klllllllllllllwk
        kkkkkkkkkkkkkkkk
        ...krrrrrrRRk...
        ...kkkkkkkkkk...""",
}
TEA_CUP = """
    ................
    ................
    ................
    ................
    ..kkkkkkkkkkkk..
    .kSSssssssssSSk.
    .kStttttttttTSk.
    .kSSTTTTTTTTSSk.
    .kssSSSSSSSSSIk.
    .ksssGssssGsSIk.
    ..kssGGssGGSIk..
    ..ksssGGGGsSIk..
    ...kssssssSIk...
    ...kSSSSSSIIk...
    ....kkkkkkkk....
    ................"""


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


def from_text(text, path):
    rows = text.split()
    if len(rows) != SIZE or any(len(row) != SIZE for row in rows):
        raise ValueError(f"{path} isn't {SIZE} by {SIZE}: {[len(row) for row in rows]}")
    image = new()
    for y, row in enumerate(rows):
        for x, char in enumerate(row):
            if char != ".":
                image.putpixel((x, y), shade(COLORS[char], 0))
    save(image, path)


def clockwork_saw():
    image = new()
    draw_gear(image, (MIDDLE, MIDDLE), 6.2, 7.9, 12, 0, IRON, turn=0.5)
    draw_gear(image, (MIDDLE, MIDDLE), 2.9, 3.9, 8, 1.2, BRASS)
    save(image, "item/clockwork_saw.png")


def flywheel():
    """A heavy rim on four spokes."""
    image = new()
    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = x - MIDDLE, y - MIDDLE
            distance = math.hypot(dx, dy)
            light = 26 if dx + dy < -2 else -26 if dx + dy > 3 else 0
            if 5 <= distance <= 7.9:
                edge = -46 if distance > 7.2 or distance < 5.7 else 0
                image.putpixel((x, y), shade(IRON, light + edge))
            elif distance < 5 and (abs(dx) < 1 or abs(dy) < 1):
                image.putpixel((x, y), shade(COPPER, light))
            if distance < 2.3:
                image.putpixel((x, y), shade(BRASS, light - (40 if distance > 1.5 else 0)))
    save(image, "item/flywheel.png")


def gyroscope():
    """Two rings around a small top."""
    image = new()
    draw = ImageDraw.Draw(image)
    draw.ellipse((0, 0, 15, 15), outline=shade(BRASS, -50), width=2)
    draw.ellipse((0, 0, 14, 14), outline=shade(BRASS, 10))
    draw.ellipse((4, 1, 11, 14), outline=shade(COPPER, 0))
    draw.line((7, 2, 7, 13), fill=shade(IRON, 20))
    draw.line((8, 2, 8, 13), fill=shade(IRON, -40))
    draw.ellipse((2, 6, 13, 9), fill=shade(IRON, 0), outline=shade(IRON, -70))
    draw.line((4, 7, 9, 7), fill=shade(IRON, 50))
    save(image, "item/gyroscope.png")


def round_glass(glass, inside):
    """A brass ring with glass in it. `inside` draws on the glass."""
    image = new()
    for y in range(SIZE):
        for x in range(SIZE):
            dx, dy = x - MIDDLE, y - MIDDLE
            distance = math.hypot(dx, dy)
            light = 30 if dx + dy < -2 else -30 if dx + dy > 3 else 0
            if distance <= 7.9:
                image.putpixel((x, y), shade(BRASS, light - (40 if distance > 7.2 else 0)))
            if distance <= 5.7:
                image.putpixel((x, y), shade(glass, light // 2 - (30 if distance > 5 else 0)))
    inside(ImageDraw.Draw(image))
    return image


def clockwork_eye():
    def eye(draw):
        draw.ellipse((4, 4, 11, 11), fill=shade(COPPER, 10), outline=shade(DARK_COPPER, -10))
        draw.ellipse((6, 6, 9, 9), fill=shade(COLORS["o"], 0))
        draw.point(((6, 6), (7, 6), (6, 7)), fill=shade(COLORS["s"], 0))
    save(round_glass(COLORS["s"], eye), "item/clockwork_eye.png")


def spirit_lens():
    """A small spirit looks through it."""
    def spirit(draw):
        draw.polygon(((7, 3), (10, 7), (10, 10), (8, 12), (6, 11), (5, 8)), fill=shade(COLORS["p"], 0))
        draw.polygon(((7, 6), (9, 8), (9, 10), (7, 11), (6, 9)), fill=shade(COLORS["s"], 0))
        draw.point(((6, 9), (9, 9)), fill=shade(COLORS["V"], -20))
    save(round_glass(COLORS["v"], spirit), "item/spirit_lens.png")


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
    for name, picture in PICTURES.items():
        from_text(picture, f"item/{name}.png")
    from_text(TEA_CUP, "gui/tea_cup.png")
    clockwork_saw()
    flywheel()
    gyroscope()
    clockwork_eye()
    spirit_lens()
    core(lit=False)
    core(lit=True)
