"""The square, its festival stalls, the houses around it, and the streets that lead nowhere."""
import math
import random

import palace
from roofs import TILES, WHITE, curve, roof
from template import Blocks, Byte
from minka import Noise

WOOD = "stripped_dark_oak_log"
PLANKS = "dark_oak_planks"
LANTERN = "tsukumogami:paper_lantern"
LIT = "tsukumogami:paper_screen[lit=true]"
DARK = "tsukumogami:paper_screen[lit=false]"
#: Half of the square, from its middle to its edge.
HALF = 43
AVENUE = 4


def lantern(paper, hanging=True):
    return f"{LANTERN}[hanging={str(hanging).lower()},paper={paper}]"


def dish(kind):
    return f"tsukumogami:dish[full_in=0,meal={kind}]"


# The ground

def square():
    """A quarter of the square, from its middle to the north-east. Turned around four times, it's the whole one. Layer 1 is the ground."""
    b = Blocks()
    rough, fine = Noise("gravel", 7), Noise("pebbles", 1.7)
    for x in range(0, HALF + 1):
        for z in range(-HALF, 1):
            far = math.hypot(x, z)
            along = min(x, -z)
            b.put(x, 0, z, "stone")
            if far < 8.6:
                ring = int(far)
                ground = "chiseled_stone_bricks" if ring == 0 else ("polished_andesite", "stone_bricks", "polished_andesite", "smooth_stone")[ring % 4]
                if ring == 8:
                    ground = "polished_deepslate"
            elif along <= AVENUE:
                on = max(x, -z)
                ground = "polished_deepslate" if along == AVENUE else "smooth_stone" if along == 0 else "polished_andesite" if (on // 2 + along) % 2 else "stone_bricks"
            else:
                wild = rough(x, 0, z) * 0.7 + fine(x, 0, z) * 0.3
                ground = "light_gray_concrete_powder" if wild < 0.47 else "gravel" if wild < 0.58 else "white_concrete_powder" if wild > 0.66 else "light_gray_concrete_powder"
            b.put(x, 1, z, ground)
    # Rows of lanterns along both avenues, each on a frame of its own
    for on in (12, 21, 30):
        rack(b, 6, -on, "x", on)
        rack(b, on, -6, "z", on)
    for on in (17, 26):
        b.put(5, 6, -on, "light[level=12]")
    # Pines that somebody has cut into clouds, a place to sit under them, and lanterns of stone
    pine(b, 25, -25, 3)
    pine(b, 36, -35, 5)
    pine(b, 37, -23, 11)
    for x, z, facing in ((20, -21, "north"), (21, -21, "north"), (31, -30, "west"), (31, -31, "west")):
        b.put(x, 2, z, f"dark_oak_stairs[facing={facing}]")
    for x, z in ((14, -14), (28, -17), (17, -40), (29, -38), (41, -28), (41, -41), (37, -12), (24, -31), (22, -24), (7, -35), (35, -7), (32, -27)):
        palace.stone_lantern(b, x, 2, z)
    return b


def rack(b, x, z, across, number):
    """Two posts, and three rows of lanterns between them, white and red."""
    dx, dz = (1, 0) if across == "x" else (0, 1)
    for end in (0, 4):
        b.put(x + end * dx, 2, z - (end * dz), "stone_brick_wall")
        b.fill(x + end * dx, 3, z - end * dz, x + end * dx, 7, z - end * dz, "dark_oak_fence")
    for i in range(-1, 6):
        b.put(x + i * dx, 8, z - i * dz, f"{WOOD}[axis={across}]")
        b.put(x + i * dx, 9, z - i * dz, f"{TILES}_slab")
    for i in range(1, 4):
        for row, y in enumerate((7, 6)):
            b.put(x + i * dx, y, z - i * dz, lantern("red" if (i + row + number) % 2 else "white"))


def pine(b, x, z, seed):
    """Dark needles in flat clouds on a crooked trunk."""
    rng = random.Random(seed)
    b.fill(x, 2, z, x, 4, z, "spruce_log[axis=y]")
    px, pz = x, z
    clouds = []
    for y in range(5, 9):
        px += rng.choice((-1, 0, 1))
        pz += rng.choice((-1, 0, 1))
        b.put(px, y, pz, "spruce_wood")
        clouds.append((px + rng.choice((-2, 2)), y, pz + rng.choice((-2, 2)), rng.choice((2.3, 2.8))))
    clouds.append((px, 9, pz, 2.6))
    for cx, cy, cz, size in clouds:
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                if math.hypot(dx, dz) <= size and b.is_free(cx + dx, cy, cz + dz):
                    b.put(cx + dx, cy, cz + dz, "spruce_leaves[persistent=true]")
                if math.hypot(dx, dz) <= size - 1.5 and b.is_free(cx + dx, cy + 1, cz + dz):
                    b.put(cx + dx, cy + 1, cz + dz, "spruce_leaves[persistent=true]")


def tower():
    """People dance around such a tower in the summer, and somebody drums on it. Strings of lanterns come down from it on all sides."""
    b = Blocks()
    for x in (-2, 2):
        for z in (-2, 2):
            b.put(x, 0, z, "chiseled_stone_bricks")
            b.fill(x, 1, z, x, 10, z, f"{WOOD}[axis=y]")
    for y in (4, 9):
        b.fill(-3, y, -3, 3, y, 3, lambda x, yy, z: PLANKS if max(abs(x), abs(z)) < 3 else "dark_oak_slab[type=top]")
    # Cloth in red and white around the floor of the drummers
    for i in range(-3, 4):
        color = "red_wool" if i % 2 else "white_wool"
        for x, z in ((i, -3), (i, 3), (-3, i), (3, i)):
            b.put(x, 4, z, color)
            b.put(x, 5, z, "dark_oak_fence")
    b.fill(1, 1, 3, 1, 4, 3, "ladder[facing=south]")
    b.put(1, 5, 3, "air")
    b.fill(1, 1, 2, 1, 4, 2, PLANKS)
    # The drum lies on its side
    for z in (-1, 0, 1):
        b.put(0, 5, z, "smooth_sandstone" if z else "stripped_mangrove_wood")
    b.put(0, 6, 0, "stripped_mangrove_log[axis=z]")
    b.put(0, 6, -1, "smooth_sandstone")
    b.put(0, 6, 1, "smooth_sandstone")
    b.put(-1, 5, 0, "dark_oak_fence")
    b.put(1, 5, 0, "dark_oak_fence")
    for x in (-2, 2):
        for z in (-3, 3):
            b.put(x, 8, z, lantern("red"))
        for z in (-1, 1):
            b.put(x, 8, z, lantern("white"))
    b.put(0, 3, 0, lantern("white"))
    heights = curve(5, 1.2, 2.6)
    up = roof(b, -4, -4, 4, 4, 10, heights, 5)
    b.put(0, 10 + up + 1, 0, "gold_block")
    b.put(0, 10 + up + 2, 0, "lightning_rod")
    # Strings of lanterns, and the posts that hold them
    for i in range(8):
        angle = math.pi / 4 * i + math.pi / 8
        for step in range(5, 11, 2):
            x, z = round(math.cos(angle) * step), round(math.sin(angle) * step)
            y = round(9.5 - 0.7 * (step - 4) + 0.07 * (step - 4) ** 2)
            if b.is_free(x, y, z):
                b.put(x, y, z, lantern("red" if (step // 2 + i) % 2 else "white"))
        x, z = round(math.cos(angle) * 11), round(math.sin(angle) * 11)
        b.put(x, 0, z, "stone_brick_wall")
        b.fill(x, 1, z, x, 7, z, "dark_oak_fence")
    return b


# Stalls. Their front faces south, and they are 5 wide.

def stall(cloth):
    """Four posts, a counter, and a roof of striped cloth with lanterns under its edge."""
    b = Blocks()
    for x in (0, 4):
        for z in (0, 3):
            b.fill(x, 0, z, x, 3, z, "dark_oak_fence")
    b.fill(1, 0, 0, 3, 1, 0, PLANKS)
    b.fill(0, 0, 1, 0, 0, 2, PLANKS)
    b.fill(4, 0, 1, 4, 0, 2, PLANKS)
    b.fill(0, 0, 3, 4, 0, 3, lambda x, y, z: f"{WOOD}[axis=x]" if x in (0, 4) else "dark_oak_trapdoor[half=top,facing=south,open=false]")
    for x in range(-1, 6):
        color = cloth if x % 2 else "white"
        b.put(x, 4, 0, f"{color}_wool")
        b.put(x, 4, 1, f"{color}_wool")
        b.put(x, 5, 1, f"{color}_carpet")
        b.put(x, 5, 0, f"{color}_carpet")
        b.put(x, 4, 2, f"{color}_wool")
        b.put(x, 5, 2, f"{color}_carpet")
        b.put(x, 3, 4, f"{color}_wool")
        b.put(x, 4, 3, f"{color}_wool")
        b.put(x, 4, 4, f"{color}_carpet")
    for x in (0, 4):
        b.put(x, 0, 3, f"{WOOD}[axis=y]")
        b.fill(x, 1, 3, x, 3, 3, "dark_oak_fence")
    for x in (-1, 5):
        b.put(x, 2, 4, lantern("red"))
    b.put(2, 3, 2, lantern("white"))
    return b


def stall_1():
    """Noodles and skewers, still hot."""
    b = stall("red")
    for x, kind in ((1, "noodles"), (2, "skewers"), (3, "noodles")):
        b.put(x, 1, 3, dish(kind))
    b.put(1, 0, 1, "smoker[facing=south,lit=true]", {"id": "minecraft:smoker"})
    b.put(3, 0, 1, "barrel[facing=up]", {"id": "minecraft:barrel"})
    b.put(3, 1, 1, "decorated_pot[facing=south]", {"id": "minecraft:decorated_pot"})
    b.put(1, 2, 0, "ladder[facing=south]")
    return b


def stall_2():
    """Paper fish swim in a basin. Whoever catches one may keep it, but the nets are gone."""
    b = stall("light_blue")
    b.fill(1, 0, 3, 3, 0, 3, "dark_oak_slab")
    b.fill(1, 0, 1, 3, 0, 2, "water")
    b.fill(1, 1, 1, 3, 1, 2, "tsukumogami:paper_fish")
    for x in (1, 2, 3):
        b.put(x, 0, 0, PLANKS)
        b.put(x, 1, 0, "birch_shelf[facing=south]", {"id": "minecraft:shelf", "align_items_to_bottom": Byte(1), "Items": [
            {"Slot": Byte(slot), "id": "minecraft:" + item, "count": 1} for slot, item in enumerate(("bowl", "tropical_fish", "bowl"))]})
    return b


def stall_3():
    """Sweets on sticks."""
    b = stall("pink")
    for x, kind in ((1, "sweets"), (2, "dumplings"), (3, "sweets")):
        b.put(x, 1, 3, dish(kind))
    b.fill(1, 2, 0, 3, 2, 0, "birch_trapdoor[half=bottom,facing=south]")
    for x, plant in ((1, "potted_cherry_sapling"), (2, "potted_azure_bluet"), (3, "potted_cherry_sapling")):
        b.put(x, 2, 0, plant)
    b.put(1, 0, 1, "honey_block")
    b.put(3, 0, 1, "barrel[facing=up]", {"id": "minecraft:barrel"})
    return b


def stall_4():
    """Tea. Somebody has just put down a cup."""
    b = stall("green")
    b.put(1, 1, 3, dish("rice_balls"))
    b.put(2, 1, 3, "tsukumogami:rolling_cup")
    b.put(3, 1, 3, dish("dumplings"))
    b.put(1, 0, 1, "campfire[lit=true,facing=south]", {"id": "minecraft:campfire"})
    b.put(3, 0, 1, "barrel[facing=up]", {"id": "minecraft:barrel"})
    b.put(3, 1, 1, "flower_pot")
    for x in (1, 3):
        b.put(x, 0, 5, "dark_oak_slab")
    return b


def stall_5():
    """Throw a ring over a pot. All of the pots are still standing."""
    b = stall("yellow")
    for x in range(1, 4):
        b.fill(x, 0, 1, x, 0, 1, PLANKS)
        b.put(x, 1, 1, "decorated_pot[facing=south]", {"id": "minecraft:decorated_pot"})
        b.put(x, 2, 0, "decorated_pot[facing=south]", {"id": "minecraft:decorated_pot"})
    b.put(2, 1, 3, "iron_chain[axis=x]")
    return b


def stall_6():
    """Lanterns, and grilled fish because it smells better."""
    b = stall("orange")
    b.put(1, 1, 3, dish("fish"))
    b.put(3, 1, 3, dish("fish"))
    for x in (1, 2, 3):
        b.put(x, 2, 0, lantern("red" if x % 2 else "white", False))
    b.put(2, 0, 1, "campfire[lit=true,facing=south]", {"id": "minecraft:campfire"})
    return b


# Houses

FRONTS = ("dark_oak_planks", "spruce_planks", WHITE, "mud_bricks", "dark_oak_planks", "terracotta")


def house(b, x0, seed, light, wide=8, deep=8):
    """
    A town house with a shop below and a low upper floor. Its front is at z 0 and faces south, and its roof reaches out over the street.

    @param light 2 is somebody's evening, 1 is a single lantern, 0 is nobody
    """
    rng = random.Random(seed)
    x1 = x0 + wide - 1
    front, high = rng.choice(FRONTS), rng.choice((0, 0, 1))
    back = -deep + 1
    b.fill(x0, 0, back, x1, 0, 0, "stone_bricks")
    b.fill(x0 + 1, 0, back + 1, x1 - 1, 0, -1, PLANKS)
    top = 7 + high
    for y in range(1, top + 1):
        b.fill(x0, y, back, x1, y, back, front)
        b.fill(x0, y, back, x0, y, 0, front)
        b.fill(x1, y, back, x1, y, 0, front)
    for x in (x0, x1):
        b.fill(x, 1, 0, x, top, 0, f"{WOOD}[axis=y]")
    # Below: a door, and paper behind bars
    door = x0 + rng.choice((1, wide - 3))
    for x in range(x0 + 1, x1):
        is_door = x in (door, door + 1)
        shine = LIT if light == 2 and rng.random() < 0.75 else DARK
        b.put(x, 3, 0, f"{WOOD}[axis=x]")
        if is_door:
            hinge = "left" if x == door else "right"
            for y, part in ((1, "lower"), (2, "upper")):
                b.put(x, y, 0, f"dark_oak_door[facing=north,half={part},hinge={hinge},open=false]")
        else:
            b.put(x, 1, 0, PLANKS if rng.random() < 0.4 else shine)
            b.put(x, 2, 0, shine)
    # A small roof over the shop
    b.fill(x0, 4, 0, x1, 4, 0, f"{WOOD}[axis=x]")
    b.fill(x0 + 1, 4, back + 1, x1 - 1, 4, -1, PLANKS)
    for x in range(x0, x1 + 1):
        b.put(x, 4, 1, f"{TILES}_stairs[facing=north]")
        b.put(x, 5, 0, f"{TILES}_slab")
    # The upper floor: plaster, and a window with slats
    window = {x0 + 2, x0 + 3, x1 - 3, x1 - 2}
    for x in range(x0 + 1, x1):
        for y in range(5, top):
            b.put(x, y, -1, front if front != "spruce_planks" else WHITE)
        if x in window:
            b.put(x, 6, -1, LIT if light == 2 and rng.random() < 0.4 else DARK)
            b.put(x, 6, 0, "dark_oak_trapdoor[facing=south,open=true]" if rng.random() < 0.3 else "iron_bars")
    b.fill(x0, top, 0, x1, top, 0, f"{WOOD}[axis=x]")
    for x in (x0, x1):
        b.fill(x, 5, -1, x, top, -1, f"{WOOD}[axis=y]")
    # The roof: up to the ridge, and down again behind it
    rows = [0, 1, 2, 3, 5, 6]
    for i, up in enumerate(rows):
        z = 2 - i
        for x in range(x0, x1 + 1):
            here = 2 * (top + 1) - 1 + up
            low, odd = divmod(here, 2)
            step = (rows[i + 1] - up) if i + 1 < len(rows) else 0
            if step >= 2 or i in (3,):
                b.put(x, low + odd, z, f"{TILES}_stairs[facing=north]")
                if b.is_free(x, low + odd - 1, z) and i < 3:
                    b.put(x, low + odd - 1, z, f"{TILES}_slab[type=top]")
            else:
                b.put(x, low, z, f"{TILES}_slab[type={'top' if odd else 'bottom'}]")
            if i >= 2:
                for y in range(top, low):
                    if x in (x0, x1) or i == 2:
                        if b.is_free(x, y, z):
                            b.put(x, y, z, front)
    peak = top + 1 + rows[-1] // 2 + 1
    b.fill(x0, peak, -4, x1, peak, -4, "polished_deepslate_slab")
    b.fill(x0, peak - 1, -4, x1, peak - 1, -4, f"{TILES}s")
    for i, z in enumerate(range(-5, back - 1, -1)):
        b.fill(x0, peak - 1 - i, z, x1, peak - 1 - i, z, f"{TILES}_stairs[facing=south]")
        for y in range(top + 1, peak - 1 - i):
            b.put(x0, y, z, front)
            b.put(x1, y, z, front)
    # Somebody has left something in front of it
    beside = [x for x in range(x0 + 1, x1) if x not in (door, door + 1)]
    for x in rng.sample(beside, 2):
        thing = rng.choice(("barrel", "pot", "plant", "bench", "nothing"))
        if thing == "barrel":
            b.put(x, 1, 1, "barrel[facing=up]", {"id": "minecraft:barrel"})
        elif thing == "pot":
            b.put(x, 1, 1, "decorated_pot[facing=south]", {"id": "minecraft:decorated_pot"})
        elif thing == "plant":
            b.put(x, 1, 1, rng.choice(("potted_fern", "potted_bamboo", "potted_azalea_bush")))
        elif thing == "bench":
            b.put(x, 1, 1, "dark_oak_stairs[facing=north]")
    if light:
        b.put(door - 1 if door > x0 + 1 else door + 2, 3, 1, lantern("red" if light == 2 and rng.random() < 0.5 else "white"))
    if light == 2:
        color = rng.choice(("blue", "purple", "black", "red"))
        for x in (door, door + 1):
            b.put(x, 3, 1, f"{color}_wall_banner[facing=south]", {"id": "minecraft:banner"})
        # Inside: mats, a table, and light
        b.put(x0 + 3, 3, -4, lantern("white"))
        b.fill(x0 + 3, 1, -5, x0 + 4, 1, -5, "dark_oak_trapdoor[half=top,facing=north,open=false]")
        b.put(x0 + 3, 2, -5, "flower_pot")
        b.put(x0 + 2, 1, -5, "red_carpet")
        b.put(x0 + 5, 1, -5, "red_carpet")


def square_houses():
    """Two houses side by side, whose doors open to the square."""
    b = Blocks()
    house(b, 0, "tea", 2)
    house(b, 8, "cloth", 2)
    return b


def street(number, light):
    """
    Sixteen blocks of street with houses on both sides. Turned around, it looks the same, so whoever walks into the dark at one end doesn't notice
    where they come out.
    """
    row = Blocks()
    house(row, 0, f"north{number}", light)
    house(row, 8, f"south{number}", min(light, 1) if light < 2 else 1)
    b = Blocks()
    rough = Noise(f"street{number}", 3)
    for x in range(16):
        for z in range(0, 4):
            ground = "stone_bricks" if z == 3 else ("polished_andesite", "andesite", "cobblestone", "gravel")[min(3, int(rough(x, 0, z) * 4.6))]
            for sx, sz in ((x, z), (15 - x, -z)):
                b.put(sx, 0, sz, ground)
                b.put(sx, -1, sz, "stone")
    for (x, y, z), (name, properties) in row.blocks.items():
        data = row.data.get((x, y, z))
        put(b, x, y, z - 4, name, dict(properties), data)
        turned = {k: v for k, v in properties.items()}
        if "facing" in turned:
            turned["facing"] = {"north": "south", "south": "north", "east": "west", "west": "east"}.get(turned["facing"], turned["facing"])
        put(b, 15 - x, y, 4 - z, name, turned, data)
    return b


def put(b, x, y, z, name, properties, data):
    b.blocks[x, y, z] = (name, properties)
    if data:
        b.data[x, y, z] = data


def return_well():
    """Not the one that anybody came down. It's older, and somebody keeps two lanterns burning beside it."""
    b = Blocks()
    for y in range(-13, 0):
        for x in range(4):
            for z in range(4):
                ring = x in (0, 3) or z in (0, 3)
                b.put(x, y, z, ("mossy_stone_bricks" if (x * 7 + y * 3 + z * 5) % 4 == 0 else "stone_bricks") if ring else "black_concrete" if y == -13 else "air")
    for y in range(-12, 2):
        b.put(1, y, 1, "ladder[facing=south]")
    for x in range(4):
        for z in range(4):
            if x in (0, 3) or z in (0, 3):
                b.put(x, 0, z, "stone_bricks")
                b.put(x, 1, z, "mossy_stone_bricks" if (x + z) % 3 == 0 else "chiseled_stone_bricks" if x in (0, 3) and z in (0, 3) else "stone_bricks")
            else:
                b.put(x, 0, z, "ladder[facing=south]" if (x, z) == (1, 1) else "air")
                b.put(x, 1, z, "ladder[facing=south]" if (x, z) == (1, 1) else "air")
    for x in range(-2, 6):
        for z in range(-2, 6):
            if not (0 <= x <= 3 and 0 <= z <= 3):
                b.put(x, 0, z, "polished_deepslate" if x in (-2, 5) or z in (-2, 5) else "polished_andesite")
    # A gate over it, with a rope
    for x in (-1, 4):
        b.fill(x, 1, 1, x, 5, 1, "stripped_mangrove_log[axis=y]")
    b.fill(-2, 5, 1, 5, 5, 1, "stripped_mangrove_log[axis=x]")
    b.fill(-2, 6, 1, 5, 6, 1, "deepslate_tile_slab")
    b.fill(0, 4, 1, 3, 4, 1, "mangrove_fence")
    # Two lanterns on posts, in sight from far away
    for x in (-2, 5):
        b.put(x, 1, 4, "stone_brick_wall")
        b.fill(x, 2, 4, x, 3, 4, "dark_oak_fence")
        b.put(x, 4, 4, f"{WOOD}[axis=x]")
        b.put(x + (1 if x < 0 else -1), 4, 4, f"{WOOD}[axis=x]")
        b.put(x + (1 if x < 0 else -1), 3, 4, lantern("white"))
        b.put(x, 5, 4, "deepslate_tile_slab")
    return b
