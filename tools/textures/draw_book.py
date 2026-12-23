#!/usr/bin/env python3
"""Draws the stand-in pictures for the living book. Human-made ones replace them before the release.

Run it from the root of the repository: python3 tools/textures/draw_book.py
It needs Pillow. It overwrites every picture it draws, so don't run it once you have drawn over them.
"""
import math
import random

from PIL import Image

from draw_gear import ASSETS

# One for each stage of the friendship. The better it's treated, the better it looks.
STAGES = ("stranger", "tolerated", "companion", "friend", "family")
COVERS = {
    # edge, shade, plain, light
    "stranger": ((38, 40, 48), (58, 63, 74), (76, 83, 95), (97, 104, 114)),
    "tolerated": ((32, 38, 54), (48, 60, 84), (62, 78, 108), (84, 102, 134)),
    "companion": ((26, 34, 58), (36, 53, 92), (47, 69, 118), (70, 98, 152)),
    "friend": ((24, 30, 66), (33, 48, 104), (44, 63, 134), (72, 100, 176)),
    "family": ((24, 24, 74), (35, 41, 116), (47, 56, 150), (80, 100, 198)),
}
THREAD = (232, 224, 208)
OLD_THREAD = (168, 160, 144)
PAPER = (214, 200, 160)
OLD_PAPER = (170, 156, 122)
INK = (58, 44, 32)
RIBBON = (184, 44, 48)
GOLD = (226, 178, 72)


def item(stage):
    edge, shade, plain, light = COVERS[stage]
    worn = STAGES.index(stage) < 2
    pixels = {}
    for y in range(1, 14):
        for x in range(2, 13):
            border = x in (2, 12) or y in (1, 13)
            pixels[x, y] = edge if border else light if y == 2 or x == 5 else shade if y == 12 or x == 11 else plain
    # The pages stick out on the right and below.
    for y in range(2, 15):
        pixels[13, y] = OLD_PAPER if y % 3 == 0 or worn and y % 2 else PAPER
    for x in range(3, 14):
        pixels[x, 14] = OLD_PAPER if x % 3 == 0 or worn and x % 2 else PAPER
    # Bound with a thread through four holes.
    thread = OLD_THREAD if worn else THREAD
    for y in range(2, 13):
        pixels[4, y] = thread
    for y in (2, 5, 9, 12):
        for x in (2, 3):
            pixels[x, y] = thread
    # The title, on a strip of paper.
    for y in range(3, 6):
        pixels[11, y] = PAPER if stage != "stranger" else OLD_PAPER
    pixels[11, 4] = INK
    if stage == "stranger":
        # A torn corner, a loose thread, stains.
        for corner in ((12, 13), (11, 13), (12, 12), (13, 14), (13, 13)):
            pixels.pop(corner, None)
        pixels[4, 7] = pixels[4, 8] = shade
        for stain in ((6, 11), (7, 11), (9, 3), (6, 3)):
            pixels[stain] = shade
        for dust in ((8, 12), (10, 2), (5, 4), (3, 7)):
            pixels[dust] = (150, 148, 140)
    elif stage == "tolerated":
        for corner in ((12, 13), (13, 14)):
            pixels.pop(corner, None)
        for stain in ((6, 11), (9, 3)):
            pixels[stain] = shade
    elif stage == "companion":
        # Somebody has mended the corner.
        for x, y in ((10, 12), (11, 12), (11, 11), (11, 13), (12, 11), (12, 12), (12, 13)):
            pixels[x, y] = (150, 104, 62)
        pixels[10, 13] = THREAD
        pixels[12, 10] = THREAD
    else:
        for y in (14, 15):
            pixels[8, y] = RIBBON
        pixels[9, 15] = RIBBON
        if stage == "family":
            for x, y in ((3, 1), (11, 1), (12, 1), (12, 2), (12, 12), (12, 13), (11, 13)):
                pixels[x, y] = GOLD
    # The upper row would get a colour in the game. The book has its own.
    sheet = Image.new("RGBA", (16, 32))
    for (x, y), color in pixels.items():
        sheet.putpixel((x, y + 16), (*color, 255))
    path = ASSETS / "spirit" / "book" / "body" / f"{stage}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)



# The open book. BookScreen knows where everything is in this picture.
WIDTH, HEIGHT = 310, 200
FOLD = WIDTH // 2
SHEET = (512, 256)
PAGE = (238, 226, 196)
PAGE_EDGE = (206, 188, 146)
PAGE_LINE = (188, 168, 126)
PALE_INK = (152, 130, 96)


def mix(a, b, part):
    return tuple(round(x + (y - x) * part) for x, y in zip(a, b))


def noisy(color, rng, by):
    shift = rng.randint(-by, by)
    return tuple(max(0, min(255, c + shift)) for c in color)


def uneven(dx, dy, seed):
    """No stain is a perfect circle."""
    angle = math.atan2(dy, dx)
    return 0.9 * math.sin(2 * angle + seed) + 0.7 * math.sin(3 * angle + 2 * seed) + 0.3 * math.sin(7 * angle)


def open_book():
    rng = random.Random(7)
    sheet = Image.new("RGBA", SHEET)
    put = sheet.putpixel
    # The cover behind the pages. It gets its colour in the game.
    for y in range(HEIGHT):
        for x in range(WIDTH):
            corner = min(x, WIDTH - 1 - x) + min(y, HEIGHT - 1 - y)
            if corner < 3:
                continue
            border = min(x, WIDTH - 1 - x, y, HEIGHT - 1 - y)
            light = 120 if border == 0 or corner == 3 else 225 if border == 1 else 190 + 12 * ((x + y) % 2)
            if abs(x - FOLD) < 5:
                light = 150
            put((x, y), (light, light, light, 255))
    # The pages, from the fold to the edge, with the ones below showing at the side.
    pages = Image.new("RGBA", (WIDTH, HEIGHT))
    for y in range(4, HEIGHT - 4):
        for x in range(5, WIDTH - 5):
            side = min(x - 5, WIDTH - 6 - x)
            top = min(y - 4, HEIGHT - 5 - y)
            fold = abs(x + 0.5 - FOLD)
            if side + top < 2:
                continue
            color = PAGE
            if side < 4:
                color = PAGE_LINE if side % 2 == 0 else PAGE_EDGE
            elif top < 1:
                color = PAGE_EDGE
            elif side < 16 or top < 8:
                color = mix(PAGE, PAGE_EDGE, 0.35 * max((16 - side) / 12 if side < 16 else 0, (8 - top) / 8 if top < 8 else 0))
            if fold < 14:
                color = mix(color, (112, 88, 58), 0.62 * (1 - fold / 14) ** 1.7)
            pages.putpixel((x, y), (*noisy(color, rng, 3), 255))
    # Water got to it, long ago.
    for cx, cy, radius in ((262, 26, 17), (30, 176, 13), (286, 150, 10), (120, 20, 8)):
        for y in range(max(6, cy - radius - 2), min(HEIGHT - 6, cy + radius + 3)):
            for x in range(max(10, cx - radius - 2), min(WIDTH - 10, cx + radius + 3)):
                away = math.hypot(x - cx, (y - cy) * 1.15) + uneven(x - cx, y - cy, cx)
                if away > radius:
                    continue
                strength = 0.30 if away > radius - 1.4 else 0.08
                old = pages.getpixel((x, y))
                pages.putpixel((x, y), (*mix(old[:3], (176, 148, 98), strength), 255))
    pages.save(ASSETS / "gui" / "book_pages.png")

    def tab(left, height, open_one):
        """A strip of cloth sewn to a page. It gets its colour in the game."""
        for y in range(24):
            for x in range(24):
                border = x in (0, 23) or y == 0
                if (x in (0, 23) and y == 0):
                    continue
                light = 120 if border else 255 if y == 1 or x == 1 else 205 if x == 22 else 232 - (6 if (x + y) % 2 else 0)
                if not open_one:
                    light = light * 78 // 100
                put((left + x, y), (light, light, light, 255))
    tab(320, 24, True)
    tab(352, 24, False)
    # Something new.
    for y in range(6):
        for x in range(6):
            away = math.hypot(x - 2.5, y - 2.5)
            if away < 3.2:
                put((384 + x, y), (*((92, 18, 22) if away > 2.4 else (226, 62, 58) if (x, y) != (1, 1) else (255, 190, 180)), 255))
    # A picture frame.
    for y in range(40):
        for x in range(40):
            border = min(x, y, 39 - x, 39 - y)
            if border > 3:
                put((400 + x, y), (*noisy((222, 208, 172), rng, 3), 255))
                continue
            wood = [(66, 42, 26), (140, 94, 56), (112, 72, 42), (78, 50, 30)][border]
            if x in (3, 36) and y in (3, 36):
                wood = GOLD
            put((400 + x, y), (*wood, 255))
    # A compass drawn with a brush.
    for y in range(64):
        for x in range(64):
            dx, dy = x - 31.5, y - 31.5
            away, angle = math.hypot(dx, dy), math.atan2(dx, -dy)
            ring = 27.2 < away < 28.6 + 0.9 * math.sin(angle * 3 + 1) or 23.5 < away < 24.3
            eighth = abs((angle / (math.pi / 4) + 0.5) % 1 - 0.5) * (math.pi / 4) * away
            tick = 24 < away < 28 and eighth < 0.8
            quarter = abs((angle / (math.pi / 2) + 0.5) % 1 - 0.5) * (math.pi / 2)
            star = away < 20 and quarter * away < max(0, (20 - away) * 0.16)
            if ring or tick:
                put((320 + x, 32 + y), (*PALE_INK, 255))
            elif star:
                put((320 + x, 32 + y), (*mix(PAGE, PALE_INK, 0.45), 255))
    # Its needle, which points up.
    for y in range(64):
        for x in range(64):
            dx, dy = x - 31.5, y - 31.5
            wide = 4.2 * (1 - abs(dy) / 23) if abs(dy) < 23 else 0
            if abs(dx) < wide:
                color = (184, 44, 48) if dy < 0 else (92, 78, 62)
                put((392 + x, 32 + y), (*(mix(color, (255, 255, 255), 0.18) if dx < 0 else color), 255))
            if math.hypot(dx, dy) < 2.6:
                put((392 + x, 32 + y), (*GOLD, 255))
    # Between two paragraphs that have nothing to do with each other.
    for x in range(48):
        for y in range(7):
            wave = 3 + 1.6 * math.sin(x / 48 * math.pi * 4)
            if abs(y - wave) < 0.75 * math.sin(math.pi * (x + 0.5) / 48) + 0.1 or math.hypot(x - 23.5, y - 3) < 2.2:
                put((320 + x, 104 + y), (*PALE_INK, 255))
    # Above what the book has to say.
    for x in range(128):
        if rng.random() < 0.9:
            y = 1 + round(math.sin(x / 9) * 0.6)
            put((320 + x, 116 + y), (*mix(PAGE, PALE_INK, 0.8), 255))
    # From one thing to another.
    for x in range(12):
        for y in range(9):
            if y == 4 and x < 9 or 7 <= x < 12 and abs(y - 4) <= 11 - x and (abs(y - 4) >= 10 - x or x < 9):
                put((320 + x, 124 + y), (*PALE_INK, 255))
    # To the next page and back. It gets its colour in the game.
    for left, forward in ((320, True), (344, False)):
        for x in range(20):
            for y in range(11):
                along = x if forward else 19 - x
                shaft = 5 + 3.2 * math.sin(math.pi * along / 13) if along < 14 else 99
                head = 12 <= along < 20 and abs(y - 5) <= (19 - along) * 0.75
                if abs(y - shaft) < 0.4 + along * 0.09 or head:
                    put((left + x, 144 + y), (255, 255, 255, 255))
    # Somebody has improved a portrait.
    moustache = {}
    for x in range(7):
        top = [11, 10, 10, 10, 11, 12, 11][x]
        for y in range(top, top + [2, 3, 3, 3, 2, 1, 1][x]):
            moustache[8 + x, y] = moustache[7 - x, y] = INK
    for (x, y), color in moustache.items():
        put((340 + x, 124 + y), (*color, 255))
    sheet.save(ASSETS / "gui" / "book.png")


EYE = (32, 30)
MOODS = ("furious", "upset", "calm", "happy", "devoted", "closed")


def eye():
    """Its lids and the hole they're in, which get the colour of the cover, its brows, and the eyeball with two irises."""
    width, height = EYE
    sheet = Image.new("RGBA", (256, 128))
    middle_x, middle_y = 15.5, 18
    brows = {"furious": lambda x: 7 + 0.42 * (6 - abs(x)), "upset": lambda x: 5 + abs(x) * 0.12,
             "calm": lambda x: 5 + (x / 11) ** 2, "happy": lambda x: 3 + (x / 8) ** 2, "devoted": lambda x: 2 + (x / 7) ** 2,
             "closed": lambda x: 6 + (x / 11) ** 2}
    for column, mood in enumerate(MOODS):
        for y in range(height):
            for x in range(width):
                dx, dy = x - middle_x, y - middle_y
                rim = (dx / 15.8) ** 2 + (dy / 11.5) ** 2
                if rim < 1:
                    upper = -8.6 * (1 - (dx / 13.6) ** 2)
                    lower = 7.6 * (1 - (dx / 13.6) ** 2)
                    upper = {"furious": max(upper, -3.4 - 0.12 * abs(dx)), "upset": max(upper, -3.2 + 0.16 * abs(dx)),
                             "calm": max(upper, -4.4), "happy": max(upper, -6.4), "devoted": upper, "closed": 1 + 2.2 * (1 - (dx / 13) ** 2)}[mood]
                    lower = {"furious": min(lower, 5), "happy": min(lower, 2.6 + 0.03 * dx * dx), "closed": 0}.get(mood, lower)
                    is_open = upper <= dy <= lower
                    if not is_open:
                        edge = min(abs(dy - upper), abs(dy - lower)) if mood != "closed" else abs(dy - upper)
                        light = 70 if edge < 1.1 and abs(dx) < 13.6 else 105 if rim > 0.86 else 215 if dy < 0 else 180
                        if light > 200 and abs(dy - upper + 3) < 0.6 and abs(dx) < 11:
                            light = 160  # an old wrinkle
                        sheet.putpixel((column * width + x, y), (light, light, light, 255))
                # Bushy, and it hasn't been combed since.
                hair = brows[mood](dx) + (0.8 if x % 3 == 0 else -0.4 if x % 3 == 1 else 0.2)
                if abs(dx) < 12.5 and hair - 1.4 < y < hair + 2.2 - (abs(dx) > 10):
                    gray = 236 if y < hair else 196 if x % 2 else 212
                    sheet.putpixel((column * width + x, height + y), (gray, gray, gray - 6, 255))
    for y in range(height):
        for x in range(width):
            dx, dy = x - middle_x, y - middle_y
            if (dx / 14.6) ** 2 + (dy / 10.4) ** 2 < 1:
                white = mix((246, 240, 222), (196, 178, 150), min(1, (abs(dx) / 14.6) ** 3 + (0.45 if dy < -5 else 0)))
                if abs(dx) > 9 and abs(dy - math.sin(dx)) < 0.7 and x % 2:
                    white = (206, 120, 104)
                sheet.putpixel((x, 2 * height + y), (*white, 255))
            away = math.hypot(dx, dy)
            if away < 6.2:
                angle = math.atan2(dy, dx)
                color = (74, 44, 18) if away > 5.2 else (22, 16, 12) if away < 2.7 else mix((214, 146, 42), (150, 88, 26), 0.5 + 0.5 * math.sin(angle * 9))
                if math.hypot(dx + 2, dy + 2) < 1.3:
                    color = (255, 255, 250)
                sheet.putpixel((width + x, 2 * height + y), (*color, 255))
            if away < 3.6:
                sheet.putpixel((2 * width + x, 2 * height + y), (*((120, 14, 14) if away > 2.7 else (8, 4, 4)), 255))
    sheet.save(ASSETS / "gui" / "book_eye.png")


COVER_WIDTH = 150


def cover(sheet, column, stage):
    rng = random.Random(column)
    edge, shade, plain, light = COVERS[stage]
    worn = column < 2
    left = column * COVER_WIDTH
    thread = OLD_THREAD if worn else THREAD
    pixels = {}
    for y in range(HEIGHT):
        for x in range(COVER_WIDTH):
            corner = min(x, COVER_WIDTH - 1 - x) + min(y, HEIGHT - 1 - y)
            border = min(x, COVER_WIDTH - 1 - x, y, HEIGHT - 1 - y)
            if corner < 2:
                continue
            # Woven cloth.
            color = mix(plain, light, 0.35) if (x + 2 * (y // 2)) % 4 == 0 else mix(plain, shade, 0.4) if (x + 2 * (y // 2)) % 4 == 2 else plain
            color = mix(color, shade, 0.7 * max(0, 1 - border / 14))
            if border < 2:
                color = edge
            pixels[x, y] = noisy(color, rng, 3)
    # Bound with a thread through four holes.
    for y in range(4, HEIGHT - 4):
        for x in (14, 15):
            pixels[x, y] = thread if (y + x) % 5 else mix(thread, INK, 0.3)
        pixels[16, y] = mix(pixels[16, y], (0, 0, 0), 0.35)
    for hole in (8, 66, 132, 190):
        for x in range(1, 16):
            for y in (hole, hole + 1):
                pixels[x, y] = thread if (y + x) % 5 else mix(thread, INK, 0.3)
            pixels[x, hole + 2] = mix(pixels[x, hole + 2], (0, 0, 0), 0.35)
    # The title, brushed on a strip of paper. Nobody can read it any more.
    paper = OLD_PAPER if stage == "stranger" else PAPER
    for y in range(12, 78):
        for x in range(112, 134):
            border = x in (112, 133) or y in (12, 77)
            pixels[x, y] = noisy(mix(paper, INK, 0.35) if border else paper, rng, 4)
    for sign in range(4):
        top = 17 + sign * 15
        strokes = [((117, top + 2), (128, top + 1)), ((123, top), (122, top + 11)), ((118, top + 6), (128, top + 6)),
                   ((122, top + 6), (117, top + 11)), ((123, top + 7), (129, top + 11))]
        for i, ((x0, y0), (x1, y1)) in enumerate(strokes):
            if (sign + i) % 4 == 3:
                continue
            for step in range(24):
                x, y = x0 + (x1 - x0) * step / 23, y0 + (y1 - y0) * step / 23
                pixels[round(x), round(y)] = INK
                if step < 14:
                    pixels[round(x), round(y) + 1] = mix(paper, INK, 0.8)

    def stain(cx, cy, radius, color, strength):
        for y in range(cy - radius, cy + radius + 1):
            for x in range(cx - radius, cx + radius + 1):
                away = math.hypot(x - cx, y - cy) + uneven(x - cx, y - cy, cx)
                if away < radius and (x, y) in pixels:
                    pixels[x, y] = mix(pixels[x, y], color, strength * (1.5 if away > radius - 1.5 else 1))

    if worn:
        stain(46, 164, 17, (30, 26, 22), 0.25)
        stain(120, 124, 11, (170, 160, 140), 0.16)
    if stage == "stranger":
        stain(70, 26, 22, (164, 160, 150), 0.22)
        stain(100, 176, 14, (164, 160, 150), 0.22)
        for _ in range(420):
            x, y = rng.randrange(18, 146), rng.randrange(4, 196)
            pixels[x, y] = mix(pixels[x, y], (178, 174, 164), 0.55)
        # A torn corner shows the pages, and one thread hangs loose.
        for y in range(166, HEIGHT):
            for x in range(116, COVER_WIDTH):
                depth = (x - 116) + (y - 166) - 34 - 2.5 * math.sin(x * 0.9)
                if depth > 0 and (x, y) in pixels:
                    pixels[x, y] = mix(OLD_PAPER, INK, 0.5) if depth < 1.5 else noisy(OLD_PAPER, rng, 5)
        for step in range(26):
            pixels[round(18 + 5 * math.sin(step / 5) + step / 4), 134 + step] = thread
        # Somebody has moved in.
        for i in range(5):
            angle = math.pi / 2 * i / 4
            for away in range(30):
                x, y = round(148 - away * math.sin(angle)), round(1 + away * math.cos(angle))
                if (x, y) in pixels:
                    pixels[x, y] = mix(pixels[x, y], (214, 214, 214), 0.5)
        for away in (9, 17, 25):
            for i in range(60):
                angle = math.pi / 2 * i / 59
                sag = away - 2.4 * abs(math.sin(angle * 4))
                x, y = round(148 - sag * math.sin(angle)), round(1 + sag * math.cos(angle))
                if (x, y) in pixels:
                    pixels[x, y] = mix(pixels[x, y], (214, 214, 214), 0.45)
    if stage in ("tolerated", "companion", "friend"):
        # The corner is patched, more neatly each time.
        patch = {"tolerated": (122, 92, 62), "companion": (150, 104, 62), "friend": (128, 42, 50)}[stage]
        for y in range(160, HEIGHT - 2):
            for x in range(110, COVER_WIDTH - 2):
                depth = (x - 110) + (y - 160) - 40
                if depth > 0:
                    pixels[x, y] = noisy(mix(patch, INK, 0.45) if depth < 2 else patch, rng, 4)
                elif depth > -3 and x % 4 < 2:
                    pixels[x, y] = thread
    if stage in ("friend", "family"):
        # A ribbon marks the page where they stopped.
        for y in range(120, HEIGHT):
            for x in range(34, 41):
                if y > 192 and abs(x - 37) < y - 192:
                    pixels.pop((x, y), None)
                    continue
                pixels[x, y] = mix(RIBBON, (0, 0, 0), 0.3) if x in (34, 40) else mix(RIBBON, (255, 255, 255), 0.12) if x == 36 else RIBBON
        for x in range(34, 41):
            pixels[x, 119] = mix(RIBBON, (0, 0, 0), 0.5)
    if stage == "family":
        for y in range(HEIGHT):
            for x in range(COVER_WIDTH):
                across = COVER_WIDTH - 1 - x
                for down in (y, HEIGHT - 1 - y):
                    if across + down < 26 and across + down >= 2:
                        rim = across + down > 23 or across < 2 or down < 2
                        pixels[x, y] = noisy(mix(GOLD, INK, 0.45) if rim else GOLD, rng, 7)
    for (x, y), color in pixels.items():
        sheet.putpixel((left + x, y), (*color, 255))


def covers():
    sheet = Image.new("RGBA", (768, 256))
    for column, stage in enumerate(STAGES):
        cover(sheet, column, stage)
    sheet.save(ASSETS / "gui" / "book_covers.png")


def hole():
    """Somebody has torn out what stood here. A few letters at the rim are left."""
    width, height = 120, 80
    rng = random.Random("hole")
    picture = Image.new("RGBA", (width, height))
    for row in range(6, height - 6, 9):
        x = 4
        while x < width - 8:
            word = rng.randint(4, 12)
            for i in range(word):
                for y in range(row, row + 5):
                    if rng.random() < 0.45:
                        picture.putpixel((min(x + i, width - 1), y), (*INK, 150))
            x += word + 4
    for y in range(height):
        for x in range(width):
            dx, dy = (x - 60) / 46, (y - 40) / 29
            away = math.hypot(dx, dy) + 0.05 * uneven(dx, dy, 2.1) + 0.05 * math.sin(9 * math.atan2(dy, dx) + 1)
            if away < 0.86:
                picture.putpixel((x, y), (*noisy(mix((22, 16, 14), (52, 38, 30), max(0, away - 0.45) * 2), rng, 3), 255))
            elif away < 0.95:
                picture.putpixel((x, y), (*noisy(mix(PAPER, (255, 250, 235), 0.7), rng, 6), 255))
            elif away < 1.02:
                picture.putpixel((x, y), (*noisy(OLD_PAPER, rng, 8), 255))
    path = ASSETS / "gui" / "book" / "hole.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    picture.save(path)


if __name__ == "__main__":
    for stage in STAGES:
        item(stage)
    open_book()
    eye()
    covers()
    hole()
