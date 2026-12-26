#!/usr/bin/env python3
"""Builds the stand-in city of Kakuriyo and what sticks out of the walls on the way there, all as structure files.

Run it from anywhere: python3 tools/city/build.py [name ...]
It overwrites every file it builds, so don't run it once you have saved your own building under the same name.
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "ruins"))

from template import Blocks  # noqa: E402

FOLDER = ROOT / "src/main/resources/data/tsukumogami/structure/city"
DARK_WOOD = "stripped_dark_oak_log"
LANTERN = "tsukumogami:paper_lantern"
SCREEN = "tsukumogami:paper_screen[lit=true]"
DARK_SCREEN = "tsukumogami:paper_screen[lit=false]"
#: Doesn't shine and can't be seen. In a room, somebody in a black hood stands there and looks north.
HOODED_ONE = "light[level=0]"
#: Where the player stands who has been taken away.
PLAYER = "light[level=1]"


# What passes by on the way down

def mats(x, y, z):
    return "stripped_bamboo_block[axis=%s]" % ("x" if (x // 2 + z) % 2 else "z")


def paper_walls(b, x0, z0, x1, z1, top, sides):
    """Paper all around this space, and dark wood in the corners."""
    for y in range(1, top):
        if "north" in sides:
            b.fill(x0, y, z0 - 1, x1, y, z0 - 1, SCREEN)
        if "south" in sides:
            b.fill(x0, y, z1 + 1, x1, y, z1 + 1, SCREEN)
        for x in (x0 - 1, x1 + 1):
            b.fill(x, y, z0, x, y, z1, SCREEN)
    for x in (x0 - 1, x1 + 1):
        for z in (z0 - 1, z1 + 1):
            b.fill(x, 0, z, x, top, z, f"{DARK_WOOD}[axis=y]")


def table(b, x0, x1, y, z):
    b.fill(x0, y, z, x1, y, z, "dark_oak_trapdoor[half=top,facing=north]")


def room(number):
    """
    A room with paper walls, open to the south, where the player falls past. It's the same one every time. Only the things in it get fewer, and
    somebody gets closer.
    """
    b = Blocks()
    b.fill(1, 0, 1, 5, 0, 4, mats)
    paper_walls(b, 1, 1, 5, 4, 4, ("north",))
    b.fill(1, 4, 1, 5, 4, 4, "dark_oak_planks")
    b.fill(1, 4, 3, 5, 4, 3, f"{DARK_WOOD}[axis=x]")
    for y in (0, 4):
        b.fill(1, y, 5, 5, y, 5, f"{DARK_WOOD}[axis=x]")
        b.fill(1, y, 0, 5, y, 0, f"{DARK_WOOD}[axis=x]")
        for x in (0, 6):
            b.fill(x, y, 1, x, y, 4, f"{DARK_WOOD}[axis=z]")
    b.put(3, 3, 3, f"{LANTERN}[hanging=true,paper={'red' if number == 3 else 'white'}]")
    if number == 1:
        table(b, 3, 4, 1, 3)
        b.put(3, 2, 3, "flower_pot")
        b.put(2, 1, 4, "red_carpet")
        b.put(4, 1, 4, "red_carpet")
        b.put(5, 1, 2, "decorated_pot[facing=west]", {"id": "minecraft:decorated_pot"})
    elif number == 2:
        table(b, 1, 2, 1, 1)
        b.put(4, 1, 4, "red_carpet")
        b.put(5, 1, 1, "decorated_pot[facing=west]", {"id": "minecraft:decorated_pot"})
    elif number == 3:
        b.put(5, 1, 1, "decorated_pot[facing=west]", {"id": "minecraft:decorated_pot"})
    b.put(3, 1, {1: 2, 2: 3, 3: 4, 4: 5}[number], HOODED_ONE)
    return b


def fall_lantern():
    """A paper lantern on a pole. Like everything that sticks out of a wall, it begins at the north side of its file."""
    b = Blocks()
    b.put(0, 1, 0, "dark_oak_fence[north=true,south=true]")
    b.put(0, 1, 1, "dark_oak_fence")
    b.put(0, 0, 1, f"{LANTERN}[hanging=true,paper=red]")
    return b


def fall_door():
    """Two sliding doors. One is open, and there is nothing behind it."""
    b = Blocks()
    b.fill(0, 0, 0, 3, 4, 0, f"{DARK_WOOD}[axis=x]")
    for x in (0, 3):
        b.fill(x, 0, 0, x, 4, 0, f"{DARK_WOOD}[axis=y]")
        b.fill(x, 0, 1, x, 4, 1, f"{DARK_WOOD}[axis=y]")
    for y in (0, 4):
        b.fill(1, y, 1, 2, y, 1, f"{DARK_WOOD}[axis=x]")
    b.fill(1, 1, 0, 1, 3, 0, SCREEN)
    b.fill(2, 1, 0, 2, 3, 0, "black_concrete")
    return b


def fall_gate():
    """The gate of a shrine, with nothing behind it."""
    b = Blocks()
    b.fill(2, 0, 0, 4, 3, 0, "black_concrete")
    for x in (1, 5):
        b.fill(x, 0, 1, x, 4, 1, "stripped_mangrove_log[axis=y]")
    b.fill(1, 3, 1, 5, 3, 1, "mangrove_planks")
    b.put(3, 4, 1, "mangrove_planks")
    for x in range(0, 7):
        end = x in (0, 6)
        inwards = "east" if x < 3 else "west"
        outwards = "west" if x < 3 else "east"
        b.put(x, 5, 1, f"mangrove_stairs[facing={inwards},half=top]" if end else "mangrove_planks")
        b.put(x, 6, 1, f"dark_oak_stairs[facing={outwards}]" if end else "dark_oak_slab")
    return b


# Where some wake up in the middle of the night

def taken_room():
    """The room from the way down, closed on all sides, with a lantern on the floor."""
    b = Blocks()
    b.fill(0, 0, 0, 6, 0, 7, "dark_oak_planks")
    b.fill(1, 0, 1, 5, 0, 6, mats)
    paper_walls(b, 1, 1, 5, 6, 4, ("north", "south"))
    b.fill(0, 4, 0, 6, 4, 7, "dark_oak_planks")
    b.fill(1, 1, 1, 5, 3, 6, "air")
    for z in (0, 7):
        b.fill(1, 4, z, 5, 4, z, f"{DARK_WOOD}[axis=x]")
    b.put(4, 1, 2, f"{LANTERN}[paper=white]")
    b.put(3, 1, 2, HOODED_ONE)
    b.put(3, 1, 5, PLAYER)
    return b


PIECES = {
    **{f"room_{number}": lambda number=number: room(number) for number in range(1, 5)},
    "fall_lantern": fall_lantern,
    "fall_door": fall_door,
    "fall_gate": fall_gate,
    "taken_room": taken_room,
}

if __name__ == "__main__":
    for piece in sys.argv[1:] or PIECES:
        PIECES[piece]().save(FOLDER / f"{piece}.nbt")
