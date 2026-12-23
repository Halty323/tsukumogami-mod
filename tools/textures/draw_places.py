#!/usr/bin/env python3
"""Draws the stand-in pictures for ropes, stands, plaques and paper cranes. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_places.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import random

from PIL import Image

from draw_machines import CLEAR, SIZE, boards, from_text, save, shade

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


if __name__ == "__main__":
    main()
