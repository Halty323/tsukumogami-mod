"""Draws the glass of the tall mirror, the silver that climbs out of it, and what is wrong with its face. Stand-ins until the release."""
import math
import random

from PIL import Image

FOLDER = "src/main/resources/assets/tsukumogami/textures/entity/"
GUI = "src/main/resources/assets/tsukumogami/textures/gui/"
SIZE = 64
SILVER = [(38, 48, 62), (62, 76, 94), (92, 108, 128), (126, 143, 162), (160, 176, 193), (193, 206, 219), (222, 232, 241), (248, 252, 255)]


def save(picture, name):
    picture.save(FOLDER + name + ".png")


def silver():
    """Bands of light and dark, like in polished metal. It fits together with itself on all sides."""
    picture = Image.new("RGBA", (SIZE, SIZE))
    turn = 2 * math.pi / SIZE
    for y in range(SIZE):
        for x in range(SIZE):
            bend = 5 * math.sin(x * turn) + 2.5 * math.sin(2 * x * turn + 1) + 1.2 * math.sin(5 * x * turn + y * turn)
            light = 0.54 + 0.3 * math.sin(2 * (y + bend) * turn) + 0.13 * math.sin(5 * (y + 0.6 * bend) * turn + 2)
            step = max(0, min(len(SILVER) - 1, int(light * len(SILVER))))
            picture.putpixel((x, y), SILVER[step] + (255,))
    save(picture, "silver")


def cracks():
    """White lines in the layout of a player's skin, finer than its pixels. The later a crack comes, the less visible it is in the picture."""
    rng = random.Random(7)
    size = 4 * SIZE
    picture = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    def crack(x, y, angle, length, late):
        for step in range(length):
            picture.putpixel((int(x) % size, int(y) % size), (240, 250, 255, late))
            angle += rng.uniform(-0.35, 0.35)
            if rng.random() < 0.06: angle += rng.choice((-0.9, 0.9))
            x += math.cos(angle)
            y += math.sin(angle)
            if length > 14 and rng.random() < 0.07: crack(x, y, angle + rng.choice((-1, 1)) * rng.uniform(0.5, 1.2), length // 3, max(73, late - 12))

    for start in range(70):
        crack(rng.randrange(size), rng.randrange(size), rng.random() * 2 * math.pi, rng.randint(24, 60), int(255 - start * 2.6))
    save(picture, "reflection_cracks")


def darkness():
    """Lies over the whole screen when the lights go out."""
    picture = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            far = math.hypot((x + 0.5) / SIZE - 0.5, ((y + 0.5) / SIZE - 0.5) * 0.9) * 2
            part = max(0, min(1, (far - 0.38) / 0.75))
            picture.putpixel((x, y), (3, 5, 10, int(255 * (0.08 + 0.88 * part * part * (3 - 2 * part)))))
    picture.save(GUI + "darkness.png")
    with open(GUI + "darkness.png.mcmeta", "w") as settings:
        settings.write('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')


SMILE = """
kkkkkkkkkkkkkkkk
kwwkwwkwwkwwkwwk
krrkrrkrrkrrkrrk
kkkkkkkkkkkkkkkk"""
FRIGHT = """
.kkkk...
kwwwwk..
kwkkwk..
kwkkwk..
kwwwwk..
.kkkk...
........
........"""


def from_text(text, colors):
    rows = text.strip("\n").split("\n")
    picture = Image.new("RGBA", (len(rows[0]), len(rows)))
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            picture.putpixel((x, y), colors.get(letter, (0, 0, 0, 0)))
    return picture


def main():
    silver()
    cracks()
    darkness()
    colors = {"k": (24, 10, 14, 255), "w": (236, 228, 214, 255), "r": (176, 158, 146, 255)}
    save(from_text(SMILE, colors), "reflection_smile")
    save(from_text(FRIGHT, {"k": (14, 12, 18, 255), "w": (250, 250, 250, 255)}), "reflection_fright")


if __name__ == "__main__":
    main()
