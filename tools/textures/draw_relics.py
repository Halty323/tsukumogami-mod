#!/usr/bin/env python3
"""Draws the stand-in pictures for the umbrella, mirror, lute and sandals. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_relics.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
from draw_gear import ASSETS, EDGE, LIGHT, PLAIN, SHADE, flat, mirrored, save, shape, shaded


def draw(relic, bodies, patterns, frames):
    """Patterns and frames are given for each body, because they have to fit its shape."""
    folder = ASSETS / "spirit" / relic
    for body, pixels in bodies.items():
        save(folder / "body" / f"{body}.png", shaded(pixels))
        for name, draw_pattern in patterns.items():
            save(folder / "pattern" / f"{name}_{body}.png", draw_pattern(body, pixels))
        for name, draw_frame in frames.items():
            save(folder / "frame" / f"{name}_{body}.png", draw_frame(body, pixels))


def lit(pixels, light=(), dark=()):
    """Plain, except for a few pixels."""
    return {pixel: LIGHT if pixel in light else EDGE if pixel in dark else PLAIN for pixel in pixels}


# --- Umbrella ----------------------------------------------------------------------------------------------------------

UMBRELLAS = {
    # Closed, as the one-legged umbrella ghost is always drawn.
    "closed": mirrored(shape(("p", [(7, 1), (7, 12), (2, 12), (3, 8), (5, 4)]))),
    "wide": mirrored(shape(("p", [(7, 1), (7, 11), (0, 11), (2, 6), (5, 3)]))),
    "torn": mirrored(shape(("p", [(7, 1), (7, 11), (1, 11), (3, 6), (5, 3)]))) - {(1, 11), (4, 11), (5, 11), (9, 11), (13, 11), (14, 10), (14, 11)},
}


def rings(body, pixels):
    """The snake's eye, the most common pattern on paper umbrellas."""
    return flat({(x, y) for x, y in pixels if y in (4, 11)})


def ribs(body, pixels):
    spread = {"closed": 0.38, "wide": 0.62, "torn": 0.55}[body]
    return flat({(x, y) for x, y in pixels if y > 2 and any(abs(abs(x - 7.5) - (y - 1) * spread * part) < 0.5 for part in (0.5, 1))})


def leg(sandal):
    def draw_leg(body, pixels):
        tip = {(7, 0), (8, 0)}
        top = max(y for x, y in pixels if x == 7) + 1
        shin = {(x, y) for x in (7, 8) for y in range(top, 15)}
        foot = {(x, 14) for x in range(6, 11)} if sandal else {(9, 14), (6, 14)}
        teeth = {(7, 15), (9, 15)} if sandal else set()
        return lit(tip | shin | foot | teeth, light={(7, 0), *((7, y) for y in range(top, 14))}, dark=teeth)
    return draw_leg


# --- Mirror ------------------------------------------------------------------------------------------------------------

def disc(size):
    return {(x, y) for x in range(16) for y in range(16) if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= size ** 2}


MIRRORS = {
    "round": disc(7.4),
    # Eight petals, like the old bronze mirrors in temples.
    "flower": disc(6.6) | shape(("b", [6, 0, 9, 15]), ("b", [0, 6, 15, 9]), ("b", [2, 2, 4, 4]), ("b", [11, 2, 13, 4]),
                                ("b", [2, 11, 4, 13]), ("b", [11, 11, 13, 13])),
    "handled": {(x, y - 1) for x, y in disc(6.6)} | shape(("b", [6, 13, 9, 15])),
}


def glass(shine):
    def draw_glass(body, pixels):
        up = 1 if body == "handled" else 0
        inside = {(x, y - up) for x, y in disc(5.3)}
        return lit(inside, light={(x, y - up) for x, y in shine}, dark={(x, y - up) for x, y in disc(5.3) - disc(4.6) if x + y > 17})
    return draw_glass


def rim(knobs):
    def draw_rim(body, pixels):
        up = 1 if body == "handled" else 0
        ring = {(x, y - up) for x, y in disc(6.1) - disc(5.3)}
        return flat({(x, y) for x, y in ring if not knobs or (x + 2 * y) % 5 < 2})
    return draw_rim


# --- Lute --------------------------------------------------------------------------------------------------------------

LUTES = {
    "pear": mirrored(shape(("p", [(7, 3), (7, 15), (4, 15), (2, 13), (2, 9), (4, 6)]))),
    "moon": disc(5.6) | {(x, y + 2) for x, y in disc(5.9)},
    "slim": mirrored(shape(("p", [(7, 2), (7, 15), (5, 15), (3, 13), (3, 10), (5, 7), (5, 5)]))),
}


def sound_holes(body, pixels):
    """Two crescents, as on a real biwa."""
    return flat(mirrored({(3, 12), (4, 13), (3, 11)}) & pixels)


def guard(body, pixels):
    """The band of leather that the plectrum hits."""
    return flat({(x, y) for x, y in pixels if y in (13, 14)})


def neck(bent):
    def draw_neck(body, pixels):
        top = min(y for x, y in pixels if x == 7)
        wood = {(x, y) for x in (7, 8) for y in range(0, top + 1)}
        head = {(9, 0), (10, 0), (11, 1), (12, 1)} if bent else {(6, 0), (9, 0), (5, 1), (10, 1), (6, 2), (9, 2)}
        bridge = {(x, 14) for x in range(6, 10)}
        return lit(wood | head | bridge, light={(7, y) for y in range(16)}, dark=bridge)
    return draw_neck


# --- Sandals -----------------------------------------------------------------------------------------------------------

def pair(sandal):
    return mirrored(sandal)


SANDALS = {
    "round": pair(shape(("e", [1, 1, 6, 8]), ("e", [1, 7, 6, 15]), ("b", [1, 4, 6, 11]))),
    "square": pair(shape(("b", [1, 1, 6, 14])) - {(1, 1), (6, 14), (1, 14)}),
    "pointed": pair(shape(("p", [(5, 0), (6, 2), (6, 13), (5, 15), (2, 15), (1, 12), (1, 4), (3, 1)]))),
}


def weave(body, pixels):
    return {(x, y): SHADE if x < 8 and (x + y) % 2 or x > 7 and (x + y + 1) % 2 else PLAIN for x, y in pixels if y % 3 == 0}


def edging(body, pixels):
    return flat({(x, y) for x, y in pixels if (x - 1, y) not in pixels or (x + 1, y) not in pixels} - {(x, y) for x, y in pixels if y % 2})


def thongs(crossed):
    def draw_thongs(body, pixels):
        half = {(4, 2), (3, 3), (5, 3), (2, 4), (6, 4), (2, 5), (6, 5)}
        if crossed:
            half |= {(3, 12), (4, 13), (5, 12), (4, 12)}
        return flat(mirrored(half) & pixels)
    return draw_thongs


if __name__ == "__main__":
    draw("umbrella", UMBRELLAS, {"rings": rings, "ribs": ribs}, {"sandal": leg(True), "bare": leg(False)})
    draw("mirror", MIRRORS, {"clear": glass({(5, 4), (4, 5), (4, 6)}), "misty": glass({(6, 3), (5, 4), (4, 5), (9, 11), (10, 10), (11, 9)})},
         {"ring": rim(False), "knobs": rim(True)})
    draw("lute", LUTES, {"moons": sound_holes, "band": guard}, {"bent": neck(True), "pegs": neck(False)})
    draw("sandals", SANDALS, {"weave": weave, "edging": edging}, {"thongs": thongs(False), "tied": thongs(True)})
