"""The gate, the wall and the roofs behind it. Loosely after the Kenreimon and the halls of the old palace in Kyoto."""
from roofs import RIDGE, TILES, WHITE, curve, ridge, roof
from template import Blocks

WOOD = "stripped_dark_oak_log"
PLANKS = "dark_oak_planks"
RAFTERS = "spruce_planks"
LANTERN = "tsukumogami:paper_lantern"
SCREEN = "tsukumogami:paper_screen[lit=true]"
STONE = "polished_andesite"
#: One block of light that nobody can see, so that the eaves are lit from below.
GLOW = "light[level=%d]"


def under_the_eaves(b, x0, z0, x1, z1, y, inner):
    """What can be seen from below: rafters one block below the tiles, with gaps between them."""
    ix0, iz0, ix1, iz1 = inner
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if ix0 <= x <= ix1 and iz0 <= z <= iz1 or not b.is_free(x, y, z):
                continue
            along_z = z < iz0 or z > iz1
            if (x if along_z else z) % 2 == 0:
                b.put(x, y, z, f"{WOOD}[axis={'z' if along_z else 'x'}]")
            else:
                b.put(x, y, z, "spruce_slab[type=top]")


def gate():
    """Closed. Four thick pillars, two doors with golden nails, and a roof that is much larger than it has to be."""
    b = Blocks()
    half = 9  # from the middle to the outer pillars
    for x in range(-half - 5, half + 6):
        for z in range(-5, 6):
            b.put(x, 0, z, STONE if abs(x) > half + 4 or abs(z) > 4 else "stone_bricks")
    for z, facing in ((-6, "south"), (6, "north")):
        b.fill(-half - 4, 0, z, half + 4, 0, z, f"stone_brick_stairs[facing={facing}]")
    top = 11
    for x in (-half, -6, 6, half):
        for z in (-3, 0, 3):
            if abs(x) == 6 and z != 0:
                continue
            b.put(x, 1, z, "chiseled_stone_bricks")
            b.fill(x, 2, z, x, top - 1, z, f"{WOOD}[axis=y]")
    # Beams that go through the pillars and show their ends
    for z in (-3, 0, 3):
        b.fill(-half - 1, top - 1, z, half + 1, top - 1, z, f"{WOOD}[axis=x]")
        b.fill(-half - 1, top - 3, z, half + 1, top - 3, z, f"{WOOD}[axis=x]")
        for x in range(-half + 2, half, 2):
            if abs(x) != 6:
                b.put(x, top - 2, z, "dark_oak_fence" if z else PLANKS)
        for x in (-half - 1, half + 1):
            b.put(x, top - 1, z, "waxed_cut_copper")
    for x in (-half, half):
        for y in (top - 3, top - 1):
            b.fill(x, y, -4, x, y, 4, f"{WOOD}[axis=z]")
            for z in (-4, 4):
                b.put(x, y, z, "waxed_cut_copper")
    # The wall beside the doors, with small side doors
    for x in range(-half + 1, -6):
        for side in (x, -x):
            b.fill(side, 1, 0, side, top - 4, 0, WHITE)
            b.put(side, 1, 0, f"{WOOD}[axis=x]")
            b.put(side, 4, 0, f"{WOOD}[axis=x]")
    # The great doors
    for x in range(-5, 6):
        for y in range(1, top - 3):
            seam = x == 0
            frame = y in (1, top - 4) or abs(x) == 5 or abs(x) == 1
            b.put(x, y, 0, "black_concrete" if seam else f"{WOOD}[axis=y]" if frame else PLANKS)
            if not seam and not frame and y % 2 == 0:
                b.put(x, y, 1, "polished_blackstone_button[face=wall,facing=south]")
    for x, y in ((-1, 4), (1, 4)):
        b.put(x, y, 1, "gold_block" if False else "tripwire_hook[facing=south]")
    for x in (-4, -2, 2, 4):
        b.put(x, top - 4, 1, "waxed_cut_copper_stairs[facing=north,half=top]")
        b.put(x, 1, 1, "waxed_cut_copper_stairs[facing=north]")
    # A round crest over the doors
    b.put(0, top - 2, 1, "gold_block")
    # The roof
    x0, x1, z0, z1 = -half - 7, half + 7, -8, 8
    heights = curve(9, 0.9, 2.6)
    under_the_eaves(b, x0 + 1, z0 + 1, x1 - 1, z1 - 1, top, (-half - 1, -4, half + 1, 4))
    b.fill(-half - 1, top, -4, half + 1, top, 4, PLANKS)
    up = roof(b, x0, z0, x1, z1, top + 1, heights, 4)
    ridge(b, x0 + 4, x1 - 4, top + 1 + up + 1, 0)
    # Lanterns as tall as a man, and light from below
    for x in (-half - 2, half + 2):
        for z in (-3, 3):
            b.put(x, top - 1, z, f"{WOOD}[axis=x]")
            b.put(x, top - 2, z, f"{LANTERN}[hanging=true,paper=white]")
    for x in (-3, 3):
        b.put(x, top - 4, 3, f"{LANTERN}[hanging=true,paper=red]")
        b.put(x, top - 4, -3, f"{LANTERN}[hanging=true,paper=white]")
    for x in range(-half - 4, half + 5, 4):
        for z in (-6, 6):
            b.put(x, top - 1, z, GLOW % 13)
    for x in (-half - 4, half + 4):
        stone_lantern(b, x, 1, 5)
    return b


def stone_lantern(b, x, y, z):
    b.put(x, y, z, "stone_brick_wall")
    b.put(x, y + 1, z, "polished_andesite")
    b.put(x, y + 2, z, f"{LANTERN}[hanging=false,paper=white]")
    b.put(x, y + 3, z, "stone_brick_slab")


def wall():
    """Sixteen blocks of white wall with five lines, as only the palace may have. They fit together at both ends."""
    b = Blocks()
    for x in range(16):
        b.fill(x, 0, 1, x, 0, 3, "stone_bricks" if x % 5 else "cracked_stone_bricks")
        b.fill(x, 1, 1, x, 1, 3, "polished_andesite" if (x // 2) % 2 else "andesite")
        for y in range(2, 9):
            b.put(x, y, 2, "smooth_sandstone" if y % 2 else WHITE)
            b.put(x, y, 1, "air")
            b.put(x, y, 3, "air")
        b.put(x, 9, 2, f"{WOOD}[axis=x]")
        for z, facing in ((0, "south"), (4, "north")):
            b.put(x, 9, z, f"{TILES}_slab[type=top]")
            b.put(x, 9, 2 + (1 if z else -1), "spruce_slab[type=top]" if x % 2 else f"{WOOD}[axis=z]")
        b.put(x, 10, 1, f"{TILES}_stairs[facing=south]")
        b.put(x, 10, 3, f"{TILES}_stairs[facing=north]")
        b.put(x, 10, 2, f"{TILES}s")
        b.put(x, 11, 2, f"{RIDGE}_slab")
    for x in (0, 8):
        b.fill(x, 2, 2, x, 8, 2, f"{WOOD}[axis=y]")
        b.fill(x, 1, 3, x, 1, 3, "stone_bricks")
        b.put(x, 8, 3, f"{WOOD}[axis=z]")
        b.put(x, 7, 3, f"{LANTERN}[hanging=true,paper=white]")
    return b


def roofs():
    """
    Half of a hall that is far too large. Turned around, it's the other half. Of the hall itself, only what is right under the roof is there.
    """
    b = Blocks()
    x1, z0, z1 = 47, -22, 22
    heights = curve(23, 1.0, 3.0)
    y = 7
    only = lambda x: x >= 0  # noqa: E731
    # The hall: pillars and light behind paper
    for x in range(0, x1 - 8):
        for z in (z0 + 8, z1 - 8):
            pillar = x % 5 == 0
            b.fill(x, 0, z, x, y - 2, z, f"{WOOD}[axis=y]" if pillar else SCREEN)
            b.put(x, y - 1, z, f"{WOOD}[axis=x]")
            if pillar:
                side = 1 if z > 0 else -1
                b.put(x, y - 1, z + side, f"{WOOD}[axis=z]")
                b.put(x, y - 2, z + side, f"{LANTERN}[hanging=true,paper=red]")
    for z in range(z0 + 8, z1 - 7):
        pillar = z % 5 == 0
        b.fill(x1 - 8, 0, z, x1 - 8, y - 2, z, f"{WOOD}[axis=y]" if pillar else SCREEN)
        b.put(x1 - 8, y - 1, z, f"{WOOD}[axis=z]")
        if pillar:
            b.put(x1 - 7, y - 1, z, f"{WOOD}[axis=x]")
            b.put(x1 - 7, y - 2, z, f"{LANTERN}[hanging=true,paper=red]")
    under_the_eaves(b, 0, z0 + 1, x1 - 1, z1 - 1, y, (-1, z0 + 8, x1 - 8, z1 - 8))
    up = roof(b, -x1, z0, x1, z1, y + 1, heights, 12, only=only)
    top = y + 1 + up + 1
    ridge_from(b, 0, x1 - 12, top)
    # Light on the slopes, as if there were a festival behind the wall, too
    for x in range(2, x1 - 2, 6):
        for z in (z0 - 1, z1 + 1):
            b.put(x, y, z, GLOW % 15)
        for row in (5, 11, 17):
            for z, side in ((z0 + row, -1), (z1 - row, 1)):
                if x < x1 - row:
                    place = y + 1 + heights[row] // 2 + 3
                    if b.is_free(x, place, z):
                        b.put(x, place, z, GLOW % (11 if row == 5 else 9))
    return b


def ridge_from(b, x0, x1, y):
    b.fill(x0, y, 0, x1, y, 0, RIDGE)
    b.fill(x0, y + 1, 0, x1, y + 1, 0, RIDGE)
    b.fill(x0, y + 2, 0, x1 - 1, y + 2, 0, f"{RIDGE}_slab")
    b.fill(x1, y + 2, 0, x1, y + 3, 0, "gold_block")
    b.put(x1 + 1, y + 1, 0, "gold_block")
    b.put(x1, y + 4, 0, "waxed_cut_copper_stairs[facing=east]")
