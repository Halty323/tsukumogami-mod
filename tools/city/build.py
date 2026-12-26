#!/usr/bin/env python3
"""Builds the stand-in city of Kakuriyo and what sticks out of the walls on the way there, all as structure files.

Run it from anywhere: python3 tools/city/build.py [name ...]
It overwrites every file it builds, so don't run it once you have saved your own building under the same name.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "ruins"))

import palace  # noqa: E402
import town  # noqa: E402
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
    b.fill(0, 0, 0, 6, 0, 9, "dark_oak_planks")
    b.fill(1, 0, 1, 5, 0, 8, mats)
    paper_walls(b, 1, 1, 5, 8, 4, ("north", "south"))
    b.fill(0, 4, 0, 6, 4, 9, "dark_oak_planks")
    b.fill(1, 1, 1, 5, 3, 8, "air")
    for z in (0, 9):
        b.fill(1, 4, z, 5, 4, z, f"{DARK_WOOD}[axis=x]")
    b.put(4, 1, 2, f"{LANTERN}[paper=white]")
    b.put(3, 1, 2, HOODED_ONE)
    b.put(3, 1, 7, PLAYER)
    return b


# Where everything is

MAP = ROOT / "src/main/resources/data/tsukumogami/city/square.json"
#: A city with a higher number is built again in worlds that have an older one.
VERSION = 1
#: The top of the ground is one block higher.
GROUND = 63
#: The middle of the square. Players land north of it, at 0 64 0, and look at the gate. core/Streets.java has to know it, too.
MIDDLE = 10
#: The front of the houses around the square, seen from its middle.
FRONT = town.HALF + 1
GATE = MIDDLE - town.HALF - 2
WELL = (14, -23)
ROTATIONS = {0: "none", 90: "clockwise_90", 180: "180", 270: "counterclockwise_90"}


def places():
    """The name of a structure file, where the point 0 0 0 of its building ends up, and how far it's turned around that."""
    # Whoever is taken there waits for it, so it comes first.
    yield "taken_room", 0, GROUND, 400, 0
    for turn in ROTATIONS:
        yield "square", 0, GROUND - 1, MIDDLE, turn
    yield "return_well", WELL[0], GROUND, WELL[1], 0
    yield "tower", 0, GROUND + 1, MIDDLE, 0
    # Behind the gate, one hall is larger than the other.
    for x, y, z in ((0, 78, -72), (-62, 90, -104), (62, 90, -104), (0, 142, -132)):
        yield "roofs", x, y, z, 0
        yield "roofs", x, y, z, 180
    for i in range(3):
        yield "wall", 10 + 16 * i, GROUND, GATE - 2, 0
        yield "wall", -25 - 16 * i, GROUND, GATE - 2, 0
    yield "gate", 0, GROUND + 1, GATE, 0
    # Stalls along the avenues, two of each kind. The one to the gate stays empty, so that nothing hides it.
    for i, (x, z, turn) in enumerate(((-11, 18, 270), (11, 14, 90), (14, -11, 0), (-18, -11, 0), (18, 11, 180), (-14, 11, 180),
                                      (23, -11, 0), (-27, -11, 0), (27, 11, 180), (-23, 11, 180), (-11, 27, 270), (11, 23, 90))):
        yield f"stall_{(i + i // 6) % 6 + 1}", x, GROUND + 1, MIDDLE + z, turn
    # Houses around the square, with a gap for each street
    for along in (-43, -27, 12, 28):
        yield "square_houses", FRONT, GROUND, MIDDLE + along, 90
        yield "square_houses", -FRONT, GROUND, MIDDLE + along + 15, 270
        yield "square_houses", along + 15, GROUND, MIDDLE + FRONT, 180
    # Three streets. Their last part is there twice, so nobody sees where it ends.
    for i, part in enumerate((1, 2, 2)):
        far = FRONT + 16 * i
        yield f"street_houses_{part}", far, GROUND, MIDDLE, 0
        yield f"street_houses_{part}", -far - 15, GROUND, MIDDLE, 0
    for i, part in enumerate((1, 2, 3, 3)):
        yield f"street_houses_{part}", 0, GROUND, MIDDLE + FRONT + 16 * i, 90


def lowest(building, turn):
    """The lowest corner after turning it, seen from its point 0 0 0."""
    turned = {0: lambda x, z: (x, z), 90: lambda x, z: (-z, x), 180: lambda x, z: (-x, -z), 270: lambda x, z: (z, -x)}[turn]
    corners = [turned(x, z) for x, _, z in building.blocks]
    return min(x for x, _ in corners), min(y for _, y, _ in building.blocks), min(z for _, z in corners)


def draw_map():
    buildings = {name: build() for name, build in PIECES.items()}
    parts = []
    for name, *point, turn in places():
        at = [p + low for p, low in zip(point, lowest(buildings[name], turn))]
        parts.append({"part": f"tsukumogami:city/{name}", "at": at, "rotation": ROTATIONS[turn]})
    MAP.parent.mkdir(parents=True, exist_ok=True)
    lines = ",\n".join("    " + json.dumps(part) for part in parts)
    x, z = WELL
    shaft = json.dumps({"from": [x + 1, GROUND - 12, z + 1], "to": [x + 2, GROUND - 4, z + 2]})
    MAP.write_text(f'{{\n  "stand_in": true,\n  "version": {VERSION},\n  "way_home": {shaft},\n  "parts": [\n{lines}\n  ]\n}}\n')


PIECES = {
    **{f"room_{number}": lambda number=number: room(number) for number in range(1, 5)},
    "fall_lantern": fall_lantern,
    "fall_door": fall_door,
    "fall_gate": fall_gate,
    "taken_room": taken_room,
    "gate": palace.gate,
    "wall": palace.wall,
    "roofs": palace.roofs,
    "square": town.square,
    "tower": town.tower,
    **{f"stall_{number}": getattr(town, f"stall_{number}") for number in range(1, 7)},
    "square_houses": town.square_houses,
    "street_houses_1": lambda: town.street(1, 2),
    "street_houses_2": lambda: town.street(2, 1),
    "street_houses_3": lambda: town.street(3, 0),
    "return_well": town.return_well,
}

if __name__ == "__main__":
    for piece in sys.argv[1:] or PIECES:
        PIECES[piece]().save(FOLDER / f"{piece}.nbt")
    draw_map()
