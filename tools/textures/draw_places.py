#!/usr/bin/env python3
"""Draws the stand-in pictures for ropes, stands, plaques and paper cranes. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_places.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import random

from PIL import Image, ImageDraw

from draw_machines import CLEAR, SIZE, boards, from_text, inventory, panel, save, shade

CEDAR = [(196, 150, 98), (206, 161, 108), (214, 171, 118)]
CEDAR_GAP = (160, 116, 72)
STRAW = [(176, 142, 74), (206, 172, 98), (228, 198, 124), (240, 216, 150)]
PAPER = (246, 244, 236)
PAPER_SHADE = (214, 212, 206)
CLOTH = (244, 240, 232)
GOLD = (214, 172, 72)

COLORS = {"a": STRAW[0], "b": STRAW[1], "c": STRAW[2], "d": STRAW[3], "k": (112, 86, 44), "p": PAPER, "P": PAPER_SHADE, "r": (186, 52, 44)}

ROPE_ITEM = """
    ................
    ....kkkkkkk.....
    ..kkdcbdcbdkk...
    .kdcbakkkadcbk..
    .kcbk.....kcbak.
    kdbk.......kdbk.
    kcak.......kcak.
    kbdk.......kbdk.
    kacbk.....kacbk.
    .kdcbkkkkkbdck..
    ..kkbdcbdcbkk...
    ...pkkkkkkkp....
    ...ppP...ppP....
    ..Ppp...Ppp.....
    ...ppP...ppP....
    ..Ppp...Ppp....."""

BOARD = (226, 188, 130)
BOARD_EDGE = (186, 144, 90)
ROOF = (128, 76, 48)
CORD = (190, 48, 40)
INK = (62, 46, 40)
COLORS.update({"w": BOARD, "e": BOARD_EDGE, "R": ROOF, "o": CORD, "i": INK, "g": (120, 160, 84), "y": GOLD, "s": (112, 116, 124),
               "S": (170, 176, 184), "u": (92, 132, 190), "h": (150, 104, 62), "H": (188, 138, 88), "D": (92, 60, 36), "x": (206, 60, 50)})

EMA_ITEM = """
    .......oo.......
    ......o..o......
    ......o..o......
    .....RRooRR.....
    ...RRRRRRRRRR...
    .RRRRRRRRRRRRRR.
    RReeeeeeeeeeeeRR
    .ewwwwwwwwwwwwe.
    .ewiiwwwwwiiiwe.
    .ewwwwoowwwwwwe.
    .ewiioooowiiwwe.
    .ewwwoooowwwwwe.
    .ewiiwoowwiiiwe.
    .ewwwwwwwwwwwwe.
    .eeeeeeeeeeeeee.
    ................"""

# What the spirit does, for the plaque itself and for the list on its screen.
ACTIONS = {
    "sort": """
    DDDDDDDDDDDDDDDD
    DHHHHHDHHHHHDHHD
    DxxHxxDuuHuuDggD
    DxxHxxDuuHuuDggD
    DxxHxxDuuHuuDggD
    DDDDDDDDDDDDDDDD
    DHHHHHDHHHHHDHHD
    DyyHyyDSSHSSDooD
    DyyHyyDSSHSSDooD
    DyyHyyDSSHSSDooD
    DDDDDDDDDDDDDDDD
    DHHHHHDHHHHHDHHD
    DggHggDxxHxxDuuD
    DggHggDxxHxxDuuD
    DggHggDxxHxxDuuD
    DDDDDDDDDDDDDDDD""",
    "sweep": """
    .............DD.
    ............DhD.
    ...........DhD..
    ..........DhD...
    .........DhD....
    ........DhD.....
    .......DhD......
    ......DhD.......
    ....xxxD........
    ...cxxxx........
    ..cbcbxx........
    .cbcbcbc....SS..
    .bcbcbcb..y.SS..
    cbcbcbc..yy.....
    bcb.b.b....g....
    c.b..b....ggg...""",
    "bring": """
    ......gggg......
    ......gggg......
    ......gggg......
    ......gggg......
    ...gggggggggg...
    ....gggggggg....
    .....gggggg.....
    ......gggg......
    .DDDD..gg..DDDD.
    .DhhhD....DhhhD.
    .DhhhhDDDDhhhhD.
    .DhhhhhyyhhhhhD.
    .DDDDDDyyDDDDDD.
    .DhhhhhyyhhhhhD.
    .DhhhhhhhhhhhhD.
    .DDDDDDDDDDDDDD.""",
    "take": """
    .......xx.......
    ......xxxx......
    .....xxxxxx.....
    ....xxxxxxxx....
    ...xxxxxxxxxx...
    ......xxxx......
    ......xxxx......
    ......xxxx......
    .DDDD.xxxx.DDDD.
    .DhhhD....DhhhD.
    .DhhhhDDDDhhhhD.
    .DhhhhhyyhhhhhD.
    .DDDDDDyyDDDDDD.
    .DhhhhhyyhhhhhD.
    .DhhhhhhhhhhhhD.
    .DDDDDDDDDDDDDD.""",
    "leave": """
    .....xxxxxx.....
    ...xxxxxxxxxx...
    ..xxxx....xxxx..
    .xxxxx......xxx.
    .xxxxxx......xx.
    xxx.DxxxDDDD.xxx
    xx.DhhxxxhhhD.xx
    xx.DhhhxxxhhD.xx
    xx.DDDDyxxxDD.xx
    xx.DhhhyyxxxD.xx
    xxx.hhhhhhxxxxxx
    .xx.DDDDDDDxxxx.
    .xxx......xxxxx.
    ..xxxx....xxxx..
    ...xxxxxxxxxx...
    .....xxxxxx.....""",
}


def draw_plaque():
    """The north side of the model: a roof in the first two rows, then the board."""
    front = Image.new("RGBA", (SIZE, SIZE))
    grain = random.Random("ema")
    for y in range(SIZE):
        for x in range(SIZE):
            if y < 2:
                color = shade(ROOF, grain.randint(-8, 8) - 14 * y)
            else:
                edge = x in (1, 14) or y in (2, 13)
                color = shade(BOARD_EDGE if edge else BOARD, grain.randint(-6, 4) - (6 if y % 4 == 1 else 0))
            front.putpixel((x, y), color + (255,))
    save(front, "block", "ema")
    save(from_text(EMA_ITEM, COLORS), "item", "ema")
    for name, picture in ACTIONS.items():
        save(from_text(picture, COLORS), "gui/sprites/plaque", name)


def draw_crane():
    """Folded paper. The first half is the paper itself, the second one a page of a newspaper for a hat."""
    paper = Image.new("RGBA", (2 * SIZE, SIZE))
    fibers = random.Random("crane")
    for y in range(SIZE):
        for x in range(SIZE):
            fold = abs(x - y) < 1 or x + y == 15
            paper.putpixel((x, y), shade(PAPER_SHADE if fold else PAPER, fibers.randint(-4, 3)) + (255,))
            line = y % 3 == 1 and x % 7 != 6 and fibers.random() < 0.85
            paper.putpixel((SIZE + x, y), shade((112, 110, 106) if line else (226, 222, 206), fibers.randint(-5, 5)) + (255,))
    save(paper, "entity", "paper_crane")
    glow = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for y in range(SIZE):
        for x in range(SIZE):
            far = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if far < 7.6:
                glow.putpixel((x, y), ((255, 244, 200) if far < 3 else (255, 206, 110) if far < 5.5 else (240, 160, 70)) + (255,))
    save(glow, "entity", "crane_light")


def hollow(draw, x, y, width, height, fill):
    draw.rectangle((x - 1, y - 1, x + width, y + height), fill=(255, 255, 255, 255))
    draw.rectangle((x - 1, y - 1, x + width - 1, y + height - 1), fill=(55, 55, 55, 255))
    draw.rectangle((x, y, x + width - 1, y + height - 1), fill=fill)


def draw_menus():
    picture, draw = panel(234, 222)
    hollow(draw, 8, 112, 206, 35, BOARD + (255,))
    inventory(draw, 152, x=30)
    save(picture, "gui", "ema")
    picture, draw = panel(214, 248)
    hollow(draw, 8, 41, 226, 142, (198, 170, 126, 255))
    hollow(draw, 236, 41, 4, 142, (139, 139, 139, 255))
    save(picture, "gui", "yorishiro")


def draw_stand():
    save(boards("yorishiro side", CEDAR, CEDAR_GAP, 8), "block", "yorishiro_side")
    save(boards("yorishiro top", CEDAR, CEDAR_GAP, 8, lying=False), "block", "yorishiro_top")
    cloth = Image.new("RGBA", (SIZE, SIZE))
    weave = random.Random("cloth")
    for y in range(SIZE):
        for x in range(SIZE):
            edge = min(x - 4, 11 - x, y - 4, 11 - y)
            color = GOLD if edge == 0 or y in (5, 10) and x % 2 == 0 else CLOTH
            cloth.putpixel((x, y), shade(color, weave.randint(-5, 3)) + (255,))
    save(cloth, "block", "yorishiro_cloth")


def draw_rope():
    """Two strands, twisted. It repeats after 16 pixels in both directions."""
    rope = Image.new("RGBA", (SIZE, SIZE))
    straw = random.Random("rope")
    for y in range(SIZE):
        for x in range(SIZE):
            across = (x + y) % 8
            color = STRAW[[0, 1, 2, 3, 3, 2, 1, 0][across]] if across else (128, 98, 48)
            rope.putpixel((x, y), shade(color, straw.randint(-9, 9)) + (255,))
    save(rope, "entity", "shimenawa")
    # A paper zigzag: four squares, each one a little further to the side.
    paper = Image.new("RGBA", (SIZE, 2 * SIZE), CLEAR)
    for i, left in enumerate((4, 1, 6, 3)):
        for y in range(8):
            for x in range(8):
                fold = y == 0 and i > 0 or x == 7
                paper.putpixel((min(SIZE - 1, left + x + (1 if i % 2 else 0)), i * 8 + y), (PAPER_SHADE if fold else PAPER) + (255,))
    save(paper, "entity", "shide")
    save(from_text(ROPE_ITEM, COLORS), "item", "shimenawa")


def main():
    draw_stand()
    draw_rope()
    draw_plaque()
    draw_crane()
    draw_menus()


if __name__ == "__main__":
    main()
