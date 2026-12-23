#!/usr/bin/env python3
"""
Builds the stand-in ruins and saves them as structure files. Human-made ones replace them before the release.

    python3 tools/ruins/build.py [piece...]

It overwrites the files of the pieces it builds, so don't run it for a piece that you have rebuilt by hand.
"""
import math
import sys

from minka import BOARDS, House, Wing
from template import OPPOSITE, path_of


def farmhouse_1(warm=False):
    """The one where the table is still set."""
    h = House(11, [Wing(0, 0, 16, 8, hip=4)], warm=warm, holes=((12.5, 1.5, 2.3), (3.5, 6.5, 1.6)))
    h.clear()
    h.floor(1, 1, 5, 7, h.earth)
    h.floor(6, 1, 15, 7, BOARDS, 1)
    h.floor(6, 1, 6, 7, "stripped_spruce_log[axis=z]", 1)
    h.floor(12, 1, 15, 3, h.mats, 1)
    for x in (4, 8, 12):
        h.beam(x, 1, x, 7)
    h.beam(1, 4, 15, 4)
    h.wall(0, 0, "x", "PWwWPWWWPWWWPWwWP", 0)
    h.wall(0, 0, "z", "PWwWPWWWP")
    h.wall(16, 0, "z", "PWWWPWwWP")
    h.wall(0, 8, "x", "PWDDPWwWPSSTPDSTP", 1)
    for x, z in ((2, 8), (3, 8)):
        h.put(x, 1, z, "air")
        h.put(x, 4, z, "spruce_trapdoor[facing=south,half=top,open=true]")
    for x, z in ((8, 4), (12, 4)):
        h.fill(x, 2, z, x, 4, z, "stripped_dark_oak_log[axis=y]")
    for x in (9, 10, 14, 15):
        for y in (2, 3):
            h.put(x, y, 4, h.paper_door("south") if warm or x != 14 else "air")
        h.put(x, 4, 4, "dark_oak_fence")
    # The veranda
    for x in range(8, 17):
        if warm or x != 15:
            h.put(x, 1, 9, "spruce_slab[type=top]" if warm or h.chance(0.7) else "oak_slab[type=top]")
    for x in (8, 12, 16):
        h.put(x, 0, 10, h.stone())
        h.fill(x, 1, 10, x, 4, 10, "stripped_spruce_log[axis=y]")
    h.put(13, 1, 10, "stone_slab")
    h.roof()
    # The kitchen on the earth floor
    h.put(1, 1, 1, "mud_bricks")
    h.put(2, 1, 1, "furnace[facing=south]", {"id": "minecraft:furnace"})
    h.put(3, 1, 1, "mud_bricks")
    h.put(1, 2, 1, "mud_brick_slab")
    h.put(2, 2, 1, "cauldron")
    h.pot(3, 2, 1)
    h.put(1, 1, 3, "water_cauldron[level=3]" if warm else "cauldron")
    h.barrel(1, 1, 4)
    h.barrel(1, 1, 5, "east")
    h.pot(1, 2, 4)
    h.shelf(1, 3, 3, "east", "wooden_shovel", "bowl")
    h.shelf(1, 3, 5, "east", "bowl", None, "bowl")
    h.wood_pile(1, 1, 7, 1, "z", 1)
    h.put(5, 1, 6, "stone_slab")
    h.chest(5, 1, 1, "south")
    # Everything around the hearth is ready for a meal
    h.hearth(10, 1, 6)
    for x, food in ((13, "bowl"), (14, "cake" if warm else "candle")):
        h.put(x, 2, 6, "dark_oak_slab[type=top]")
    h.put(13, 3, 6, "flower_pot")
    if warm:
        h.put(14, 3, 6, "cake")
    else:
        h.candle(14, 3, 6, 2)
    for x, z, color in ((13, 5, "red"), (14, 5, "red"), (13, 7, "blue"), (14, 7, "blue")):
        h.put(x, 2, z, f"{color}_carpet")
    h.shelf(15, 3, 5, "west", "bowl", "bowl", "bowl")
    # Behind the sliding doors: where they slept
    h.bed(15, 2, 2, "north")
    h.bed(14, 2, 2, "north")
    h.candle(13, 2, 1)
    h.chest(9, 2, 1, "south", "farmhouse")
    h.barrel(10, 2, 1)
    h.shelf(10, 4, 1, "south", "paper", "book", "feather")
    if warm:
        h.relic(7, 2, 4, "west", 1)
        h.relic(7, 2, 5, "west", 2)
    else:
        h.relic(7, 2, 3, "south", 1)
        h.relic(4, 1, 6, "south", 2)
    h.lantern(8, 4, 6)
    h.lantern(2, 4, 4)
    h.lantern(10, 4, 9)
    h.lantern(14, 4, 2)
    h.cobwebs((1, 4, 1), (15, 4, 1), (9, 4, 1), (7, 4, 7), (5, 4, 1), (1, 6, 4))
    h.rubble()
    # Outside
    h.wood_pile(5, 1, 9, 3)
    h.put(-1, 1, 6, "composter[level=4]")
    h.put(-1, 1, 5, "hay_block[axis=y]")
    h.barrel(-1, 1, 3)
    h.stone_lantern(6, 14)
    for x in (4, 8, 12):
        h.brackets(x, 0, "north")
    h.brackets(4, 8, "south")
    h.vines()

    def path(x, z):
        door = 1.6 - abs(x - 2.5 - 1.2 * math.sin(z / 3)) if z > 8 else -9
        cross = 1.3 - abs(z - 13 - math.sin(x / 4)) if -5 < x < 22 else -9
        step = 1.2 - abs(z - 11.5) if 11 < x < 16 else -9
        back = 1.1 - abs(x - 18 - math.sin(z / 3)) if z < 13 else -9
        return max(door, cross, step, back)
    h.yard(-4, -4, 21, 17, path)
    h.fence(-4, 17, 21, 17, but={(1, 17), (2, 17), (3, 17), (4, 17)})
    h.way_on(-4, 13, "west", "ways_1")
    h.way_on(2, 17, "south", "ways_2")
    h.way_on(21, 13, "east", "ways_3")
    h.way_on(18, -4, "north", "ways_4")
    return h


def farmhouse_2():
    """The one with the stable, where somebody was packing."""
    h = House(23, [Wing(0, 0, 15, 8, hip=4, ends=("east", "west")), Wing(0, 8, 6, 16, ridge="z", ends=("south",))], holes=((11.5, 5.5, 2.2), (2, 13, 1.7)))
    h.clear()
    h.floor(1, 1, 7, 7, h.earth)
    h.floor(1, 8, 5, 15, lambda x, y, z: "coarse_dirt" if h.fine(x, y, z) < 0.5 else "packed_mud")
    h.floor(8, 1, 14, 7, BOARDS, 1)
    h.floor(8, 1, 8, 7, "stripped_spruce_log[axis=z]", 1)
    h.floor(12, 1, 14, 4, h.mats, 1)
    for x in (4, 8, 12):
        h.beam(x, 1, x, 7)
    h.beam(1, 12, 5, 12)
    h.wall(0, 0, "x", "PWWWPWwWPWWWPWWP")
    h.wall(0, 0, "z", "PWwWPWWWPWWWPWWWP")
    h.wall(15, 0, "z", "PWwWPWwWP")
    h.wall(6, 8, "x", "PDDPWwWPST")
    h.wall(6, 8, "z", "PWWWPWwWP")
    h.wall(0, 16, "x", "PWGDGWP")
    h.wall(0, 8, "x", "P-----P")
    for x in (7, 8):
        h.put(x, 4, 8, "spruce_trapdoor[facing=south,half=top,open=true]")
    h.wall(9, 8, "x", "PSTPSSP", 1)
    h.fill(11, 2, 1, 11, 4, 1, "stripped_dark_oak_log[axis=y]")
    h.fill(11, 2, 4, 11, 4, 4, "stripped_dark_oak_log[axis=y]")
    for z in (2, 3):
        h.put(11, 4, z, "dark_oak_fence")
    for y in (2, 3):
        h.put(11, y, 3, h.paper_door("west"))
        h.put(13, y, 5, h.paper_door("south"))
        h.put(14, y, 5, h.paper_door("south"))
    h.fill(12, 4, 5, 14, 4, 5, "dark_oak_fence")
    # The veranda
    for x in range(9, 16):
        if x != 11:
            h.put(x, 1, 9, "spruce_slab[type=top]")
    for x in (9, 12, 15):
        h.put(x, 0, 10, h.stone())
        h.fill(x, 1, 10, x, 4, 10, "stripped_spruce_log[axis=y]")
    h.put(13, 1, 10, "stone_slab")
    h.roof()
    # The stable
    for x in (1, 2, 4, 5):
        h.put(x, 1, 12, "spruce_fence")
    h.put(3, 1, 12, "spruce_fence_gate[facing=north,open=true]")
    h.put(1, 1, 9, "hay_block[axis=y]")
    h.put(1, 2, 9, "hay_block[axis=x]")
    h.put(2, 1, 9, "hay_block[axis=x]")
    h.put(5, 1, 14, "cauldron")
    h.put(1, 1, 15, "hay_block[axis=z]")
    h.shelf(5, 3, 13, "west", "lead", None, "leather")
    h.put(1, 1, 13, "leaf_litter[facing=north,segment_amount=3]")
    # The kitchen: the shelves are empty, the pots stand in a row by the door
    h.put(1, 1, 1, "mud_bricks")
    h.put(2, 1, 1, "furnace[facing=south]", {"id": "minecraft:furnace"})
    h.put(3, 1, 1, "mud_brick_slab")
    h.put(2, 2, 1, "cauldron")
    h.shelf(5, 3, 1, "south")
    h.shelf(6, 3, 1, "south", None, "bowl")
    h.put(1, 1, 4, "cauldron")
    h.pot(5, 1, 7)
    h.pot(4, 1, 7)
    h.barrel(1, 1, 6)
    h.barrel(1, 1, 7, "east")
    h.barrel(1, 2, 7)
    h.put(7, 1, 5, "stone_slab")
    # The room: a chest that is half full, bundles, and a bed that was already rolled up
    h.hearth(10, 1, 6)
    h.chest(9, 2, 2, "south")
    h.put(10, 2, 2, "white_wool")
    h.put(10, 3, 2, "gray_carpet")
    h.put(9, 2, 1, "brown_wool")
    h.put(10, 2, 1, "blue_wool")
    h.shelf(9, 4, 1, "south", None, "string")
    h.put(12, 2, 1, "hay_block[axis=x]")
    h.put(13, 2, 1, "hay_block[axis=x]")
    h.put(12, 3, 1, "red_carpet")
    h.bed(14, 2, 2, "north")
    h.chest(12, 2, 3, "west", "farmhouse")
    h.candle(14, 2, 4, 1)
    h.relic(9, 2, 4, "east", 1)
    h.relic(3, 1, 10, "south", 2)
    h.cobwebs((1, 4, 1), (14, 4, 1), (7, 4, 1), (5, 4, 9), (1, 4, 15), (12, 6, 4), (14, 4, 7))
    h.rubble()
    # Outside: a cart, loaded for a journey
    x, z = 9, 14
    for dx in range(4):
        h.put(x + dx, 1, z, "spruce_slab[type=top]")
        h.put(x + dx, 1, z + 1, "spruce_slab[type=top]")
    for dx, block in ((0, "hay_block[axis=x]"), (1, "hay_block[axis=z]"), (3, "brown_wool")):
        h.put(x + dx, 2, z, block)
    h.barrel(x, 2, z + 1, "south")
    h.barrel(x + 2, 2, z + 1)
    h.pot(x + 3, 2, z + 1)
    for dz, facing in ((-1, "north"), (2, "south")):
        for dx in (1, 2):
            h.put(x + dx, 1, z + dz, f"spruce_trapdoor[facing={facing},open=true]")
    h.put(x + 4, 1, z, "spruce_fence")
    h.put(x + 5, 1, z, "spruce_fence")
    h.put(x + 4, 1, z + 1, "spruce_fence")
    h.wood_pile(0, 1, -1, 5)
    h.stone_lantern(16, 13)
    h.put(-1, 1, 5, "composter[level=2]")
    for x in (4, 8, 12):
        h.brackets(x, 0, "north")
    h.vines()

    def path(x, z):
        yard = 3.4 - math.hypot((x - 9) * 0.55, z - 12.2) if x > 6 and z > 8 else -9
        cross = 1.3 - abs(z - 18 - math.sin(x / 4)) if -5 < x < 21 else -9
        way = 1.5 - abs(x - 8.5 - math.sin(z / 3)) if z > 10 else -9
        back = 1.1 - abs(x - 18 - math.sin(z / 3)) if z < 19 else -9
        return max(yard, cross, way, back)
    h.yard(-4, -4, 20, 21, path)
    h.fence(-4, 21, 20, 21, but={(x, 21) for x in range(7, 11)}, block="spruce_fence")
    h.fence(20, 2, 20, 15, 0.4, block="spruce_fence")
    h.way_on(-4, 18, "west", "ways_1")
    h.way_on(9, 21, "south", "ways_2")
    h.way_on(20, 18, "east", "ways_3")
    h.way_on(17, -4, "north", "ways_4")
    return h


def farmhouse_3():
    """The tall one with steep straw and an attic, where a child slept."""
    h = House(37, [Wing(0, 0, 10, 12, ridge="z", eaves=4, out=1, pitch=2)], holes=((8.5, 4.5, 2.0),))
    h.clear()
    h.floor(1, 7, 4, 11, h.earth)
    h.floor(1, 1, 9, 6, BOARDS, 1)
    h.floor(5, 7, 9, 11, BOARDS, 1)
    h.floor(1, 1, 4, 3, h.mats, 1)
    h.wall(0, 0, "z", "PWWWPWwWPWWWP")
    h.wall(10, 0, "z", "PWWWPWwWPWWWP")
    h.wall(0, 0, "x", "PWwWPWwWPWP")
    h.wall(0, 12, "x", "PWDDPSSTPSP", 1)
    for x in (2, 3):
        h.put(x, 1, 12, "air")
        h.put(x, 4, 12, "spruce_trapdoor[facing=south,half=top,open=true]")
    # The attic's floor, with a gap where the ladder goes up
    h.fill(1, 5, 1, 9, 5, 11, lambda x, y, z: "air" if h._is_hole(x, z) and x < 9 else "spruce_planks" if h.chance(0.8) else "oak_planks")
    for z in (4, 8):
        h.beam(1, z, 9, z)
    h.fill(1, 1, 7, 1, 4, 7, "ladder[facing=south]")
    h.fill(1, 1, 6, 1, 4, 6, BOARDS)
    h.put(1, 5, 7, "ladder[facing=south]")
    h.fill(1, 5, 8, 1, 5, 9, "air")
    h.fill(5, 2, 4, 5, 4, 4, "stripped_dark_oak_log[axis=y]")
    h.roof()
    # Downstairs: the hearth, a loom, and the big bed
    h.hearth(7, 1, 7)
    h.put(9, 2, 10, "loom[facing=west]")
    h.put(9, 2, 11, "white_wool")
    h.put(8, 2, 11, "brown_wool")
    h.shelf(9, 4, 9, "west", "string", None, "string")
    h.put(4, 1, 8, "stone_slab")
    h.put(1, 1, 11, "mud_bricks")
    h.barrel(1, 1, 10)
    h.pot(1, 2, 11)
    h.chest(4, 1, 11, "north")
    h.put(4, 1, 10, "cauldron")
    h.bed(1, 2, 2, "north")
    h.bed(2, 2, 2, "north")
    h.candle(3, 2, 1)
    for y in (2, 3, 4):
        for z in (1, 2):
            h.put(4, y, z, h.paper_door("east"))
    h.put(8, 2, 1, "crafting_table")
    h.shelf(7, 4, 1, "south", "bowl", "bowl", "bowl")
    h.shelf(8, 4, 1, "south", None, "stick")
    h.barrel(9, 2, 1)
    # Upstairs: trays for silkworms, and in the corner under the window a small bed with everything a child collects
    for z in (2, 3):
        for y in (6, 7, 8):
            h.put(3, y, z, "bamboo_trapdoor[facing=east]" if y != 6 else "bamboo_mosaic")
    h.put(3, 7, 2, "white_carpet")
    h.bed(5, 6, 10, "south")
    h.put(4, 6, 11, "note_block[instrument=bass]")
    h.put(4, 7, 11, "potted_dandelion")
    h.put(6, 6, 10, "yellow_carpet")
    h.put(6, 6, 11, "spruce_slab")
    h.shelf(5, 8, 1, "south", "oak_boat", "feather", "poppy")
    h.put(5, 6, 1, "spruce_slab")
    h.chest(7, 6, 2, "west", "farmhouse")
    h.relic(4, 6, 8, "south", 1)
    h.relic(6, 2, 3, "south", 2)
    h.cobwebs((1, 4, 1), (9, 4, 11), (3, 9, 1), (7, 9, 11), (5, 13, 3), (5, 12, 9), (9, 4, 1))
    h.rubble()
    # Outside: poles for drying rice, a wood pile, a swing that hangs still
    for x in (13, 17):
        h.fill(x, 1, 8, x, 3, 8, "spruce_fence")
    for x in range(13, 18):
        h.put(x, 4, 8, "stripped_spruce_log[axis=x]")
    for x in (14, 15):
        h.put(x, 3, 8, "hay_block[axis=y]")
    h.put(14, 2, 8, "hay_block[axis=y]")
    h.wood_pile(-2, 1, 3, 5, "z")
    h.put(5, 1, 13, "stone_slab")
    h.stone_lantern(6, 16)
    h.brackets(4, 12, "south")
    h.brackets(8, 12, "south")
    h.vines()

    def path(x, z):
        door = 1.5 - abs(x - 2.5 - 1.2 * math.sin((z - 12) / 3)) if z > 12 else -9
        cross = 1.3 - abs(z - 16 - math.sin(x / 4)) if -6 < x < 20 else -9
        back = 1.1 - abs(x - 12 - math.sin(z / 3)) if z < 17 else -9
        return max(door, cross, back)
    h.yard(-5, -4, 19, 20, path)
    h.fence(-5, 20, 19, 20, but={(x, 20) for x in range(1, 6)})
    h.way_on(-5, 15, "west", "ways_1")
    h.way_on(3, 20, "south", "ways_2")
    h.way_on(19, 15, "east", "ways_3")
    h.way_on(12, -4, "north", "ways_4")
    return h


def storehouse():
    """A kura: thick white walls that don't burn, tiles up to the hip, and a heavy door that stands open."""
    h = House(41, [Wing(0, 0, 6, 8, ridge="z", eaves=7, out=1)], top=6, holes=())
    h.clear()
    tiles, white = "deepslate_tiles", "calcite"

    def shell(x, y, z):
        if y <= 2:
            return "cracked_deepslate_tiles" if h.fine(x, y, z) > 0.62 else tiles
        crack = math.hypot(x - 6, y - 5, z - 6.5) if x == 6 else 9
        return "air" if crack < 1.2 else "mud_bricks" if crack < 2 else "packed_mud" if crack < 2.6 or h.patch(x, y, z) > 0.74 else white
    for x in range(7):
        for z in range(9):
            if x in (0, 6) or z in (0, 8):
                h.put(x, 0, z, "stone_bricks" if h.chance(0.6) else "mossy_stone_bricks")
                for y in range(1, 7):
                    h.put(x, y, z, shell(x, y, z))
    h.floor(1, 1, 5, 7, "dark_oak_planks")
    # A frame of tiles around the door, and a small window under the roof
    h.fill(2, 1, 8, 4, 4, 8, tiles)
    h.fill(3, 1, 8, 3, 2, 8, "air")
    h.put(3, 1, 8, "dark_oak_door[facing=north,half=lower,hinge=left,open=true]")
    h.put(3, 2, 8, "dark_oak_door[facing=north,half=upper,hinge=left,open=true]")
    h.put(3, 0, 9, "stone_bricks")
    h.put(3, 1, 9, "stone_brick_slab")
    h.put(3, 4, 9, "deepslate_tile_slab")
    for x in (2, 4):
        h.put(x, 4, 9, "deepslate_tile_slab")
    h.put(3, 6, 8, "iron_bars")
    h.put(3, 6, 0, "iron_bars")
    for x, facing in ((2, "east"), (4, "west")):
        h.put(x, 6, 9, "dark_oak_trapdoor[facing=south,open=true]")
    # A roof of tiles instead of straw
    wing = h.wings[0]
    for x in range(-1, 8):
        for z in range(-1, 10):
            top = wing.height(x, z)
            facing = "east" if x < 3 else "west"
            if x == 3:
                h.put(x, top, z, "deepslate_tiles")
                h.put(x, top + 1, z, "deepslate_tile_slab")
            else:
                h.put(x, top, z, f"deepslate_tile_stairs[facing={facing}]")
            if 0 <= x <= 6:
                if z in (0, 8):
                    h.fill(x, 7, z, x, top - 1, z, white)
                else:
                    h.put(x, top - 1, z, "dark_oak_planks")
            else:
                h.put(x, top - 1, z, f"calcite_stairs[facing={facing},half=top]")
    h.put(3, 9, 8, "chiseled_deepslate")
    h.put(3, 9, 0, "chiseled_deepslate")
    # Inside: rice bags on the ground, a loft, and somebody's best things on the shelves
    h.fill(1, 4, 1, 5, 4, 4, "spruce_planks")
    h.fill(1, 4, 5, 5, 4, 5, "spruce_slab[type=top]")
    h.fill(1, 1, 5, 1, 4, 5, "ladder[facing=east]")
    for x, y, z in ((5, 1, 1), (5, 1, 2), (4, 1, 1), (5, 2, 1), (5, 1, 4)):
        h.put(x, y, z, "hay_block[axis=x]")
    for x, y, z in ((1, 1, 1), (1, 1, 2), (1, 2, 1), (2, 1, 1)):
        h.barrel(x, y, z)
    h.pot(5, 1, 6)
    h.pot(5, 1, 7)
    h.shelf(1, 3, 2, "east", "bowl", "clay_ball", "bowl")
    h.shelf(5, 3, 3, "west", "book", None, "paper")
    h.chest(3, 1, 1, "south")
    h.put(4, 5, 1, "white_wool")
    h.put(4, 5, 2, "white_wool")
    h.put(5, 5, 1, "brown_wool")
    h.put(1, 5, 1, "loom[facing=south]")
    h.barrel(2, 5, 1, "south")
    h.cobwebs((1, 3, 1), (5, 6, 3), (1, 6, 3), (4, 3, 7))
    h.vines(0.4)

    def path(x, z):
        return 1.5 - abs(x - 3 - 0.7 * math.sin(z / 2)) if z > 8 else -9
    h.yard(-3, -2, 9, 13, path)
    h.stone_lantern(6, 12)
    h.way_in(3, 13, "south")
    return h


def field():
    """Half of it was a rice paddy, the other half vegetables. A scarecrow still watches over them."""
    h = House(43)
    for x in range(0, 15):
        for z in range(0, 13):
            rim = x in (0, 7, 14) or z in (0, 12)
            if x < 7 and not rim:
                deep = h.patch(x, 3, z)
                if deep > 0.72:
                    h.put(x, 0, z, "mud")
                    h.put(x, 1, z, h.rng.choice(("short_grass", "air", "fern", "firefly_bush")))
                else:
                    h.put(x, -1, z, "mud")
                    h.put(x, 0, z, "water")
                    h.put(x, 1, z, "lily_pad" if h.chance(0.08) else "air")
            elif rim:
                h.put(x, -1, z, "dirt")
                h.put(x, 0, z, "packed_mud" if h.fine(x, 0, z) < 0.45 else "coarse_dirt" if h.chance(0.5) else "grass_block")
                if h.name(x, 0, z) == "grass_block" and h.chance(0.5):
                    h.put(x, 1, z, h.rng.choice(("short_grass", "bush", "fern")))
            elif x % 3 == 2:
                h.put(x, 0, z, "coarse_dirt" if h.fine(x, 0, z) < 0.6 else "dirt_path")
            else:
                wild = h.patch(x, 7, z)
                if wild > 0.66:
                    h.put(x, 0, z, "grass_block")
                    h.put(x, 1, z, h.rng.choice(("short_grass", "fern", "bush", "short_grass")))
                else:
                    h.put(x, 0, z, "farmland[moisture=7]")
                    crop = ("carrots", "potatoes", "wheat", "beetroots")[z // 3 % 4]
                    age = h.rng.randint(1, 3) if crop == "beetroots" else h.rng.randint(3, 7)
                    h.put(x, 1, z, f"{crop}[age={age}]")
    # Rows of rice stand in the water
    for x in (2, 4, 6):
        for z in range(2, 11):
            if h.name(x, 0, z) == "water" and h.chance(0.5):
                h.put(x, 0, z, "mud")
                h.put(x, 1, z, h.rng.choice(("short_grass", "tall_dry_grass", "short_grass")) if h.chance(0.6) else "short_dry_grass")
                if h.name(x, 1, z).endswith("dry_grass"):
                    h.put(x, 0, z, "packed_mud")
    # Boards lead over the water, and a ditch brings it here
    for x in range(1, 7):
        h.put(x, 1, 6, "spruce_slab" if h.chance(0.8) else "air")
    # The scarecrow
    h.put(10, 0, 6, "coarse_dirt")
    h.fill(10, 1, 6, 10, 2, 6, "spruce_fence")
    h.put(10, 2, 6, "hay_block[axis=y]")
    h.put(9, 2, 6, "spruce_trapdoor[facing=east,half=top]")
    h.put(11, 2, 6, "spruce_trapdoor[facing=west,half=top]")
    h.put(10, 3, 6, "carved_pumpkin[facing=south]")
    h.put(10, 4, 6, "brown_carpet")
    # What was left at the edge when the work stopped
    h.barrel(13, 1, 12)
    h.put(12, 1, 12, "hay_block[axis=x]")
    h.put(11, 1, 12, "composter[level=6]")
    h.fence(0, 0, 14, 0, 0.35, "spruce_fence")
    h.fence(0, 1, 0, 11, 0.35, "spruce_fence")
    h.fence(14, 1, 14, 11, 0.5, "spruce_fence")

    def path(x, z):
        return 1.5 - math.hypot((x - 7) * (0.35 if z < 14 else 1), z - 14.6) if z > 12 else -9
    h.yard(-1, 13, 15, 15, path)
    h.way_in(7, 15, "south")
    return h


def garden():
    """A pond, a crooked maple, stepping stones and a bench: somebody liked to sit here in the evening."""
    h = House(47)

    def pond(x, z):
        return 1 - math.hypot((x - 5) / 3.6, (z - 5) / 2.8) + 0.3 * (h.fine(x, 0, z) - 0.5)
    for x in range(0, 13):
        for z in range(0, 13):
            depth = pond(x, z)
            if depth > 0:
                h.put(x, -2, z, "mud" if h.chance(0.6) else "gravel")
                h.put(x, -1, z, "water" if depth > 0.4 else "mud")
                h.put(x, 0, z, "water")
                h.put(x, 1, z, "lily_pad" if h.chance(0.16) else "air")
            elif depth > -0.28:
                h.put(x, -1, z, "dirt")
                h.put(x, 0, z, h.rng.choice(("mossy_cobblestone", "stone", "moss_block", "gravel", "moss_block")))
                if h.chance(0.3):
                    h.put(x, 1, z, h.rng.choice(("mossy_cobblestone_slab", "stone_slab", "moss_carpet", "fern", "azalea")) if h.name(x, 0, z) == "moss_block" or h.chance(0.5) else "moss_carpet")
                    if h.name(x, 1, z) in ("fern", "azalea"):
                        h.put(x, 0, z, "moss_block")
    # Raked gravel around three stones
    for x in range(8, 13):
        for z in range(8, 12):
            if math.hypot((x - 10) / 2.7, (z - 9.6) / 2) < 1:
                h.put(x, 0, z, "gravel" if (x + z) % 2 or h.chance(0.6) else "light_gray_concrete_powder")
    h.put(9, 1, 9, "mossy_cobblestone")
    h.put(10, 1, 9, "stone")
    h.put(10, 2, 9, "stone_slab")
    h.put(11, 1, 10, "cobblestone_slab")
    # A bridge
    for z, block in ((2, "spruce_stairs[facing=south]"), (3, "spruce_slab[type=top]"), (4, "spruce_planks"), (5, "spruce_planks"), (6, "spruce_planks"),
                     (7, "spruce_slab[type=top]"), (8, "spruce_stairs[facing=north]")):
        h.put(5, 1, z, block)
        if 3 <= z <= 7 and z != 5:
            h.put(4, 1, z, "spruce_fence" if z != 7 else "spruce_planks")
    for z in (4, 6):
        h.put(4, 2, z, "spruce_fence")
    h.put(4, 1, 5, "air")
    # The maple leans over the water
    h.put(10, 0, 3, "rooted_dirt")
    h.tree(10, 1, 3, "dark_oak_log", "red_poplar_leaves", 5, 3.4, (-2, 1))
    h.put(11, 1, 3, "dark_oak_wood[axis=x]")
    h.put(10, 1, 4, "leaf_litter[facing=north,segment_amount=4]")
    # The bench under it, with a cup that nobody took back in
    h.put(8, 1, 4, "spruce_stairs[facing=east]")
    h.put(8, 1, 5, "spruce_stairs[facing=east]")
    h.put(8, 1, 6, "spruce_slab[type=top]")
    h.put(8, 2, 6, "flower_pot")
    h.put(1, 1, 9, "azalea")
    h.put(1, 0, 9, "moss_block")
    h.put(2, 0, 10, "moss_block")
    h.put(2, 1, 10, "flowering_azalea")
    h.stone_lantern(2, 2)
    h.stone_lantern(8, 11)

    def path(x, z):
        return 0.9 - abs(x - 6 - 0.9 * math.sin(z)) if z > 8 else -9
    for x, z in ((6, 12), (6, 10), (5, 9)):
        h.put(x, 0, z, "stone")
    h.yard(-1, -1, 13, 13, path, 0.8)
    for (x, y, z), (name, _) in sorted(h.blocks.items()):
        if y == 1 and name.endswith(":leaf_litter") and h.chance(0.35):
            h.put(x, y, z, "wildflowers[facing=north,flower_amount=%d]" % h.rng.randint(1, 4))
    h.fence(-1, -1, 13, -1, 0.3)
    h.fence(-1, 0, -1, 13, 0.3)
    h.fence(13, 0, 13, 13, 0.3)
    h.way_in(6, 13, "south")
    return h


def roadside_shrine():
    """A red gate under old trees, and a tiny house for whoever lives here."""
    h = House(53)
    middle = 5
    for z in range(3, 12):
        for x in (middle - 1, middle, middle + 1):
            wild = h.fine(x, 0, z)
            h.put(x, 0, z, "stone_bricks" if wild < 0.4 else "mossy_stone_bricks" if wild < 0.6 else "cracked_stone_bricks" if wild < 0.7 else "moss_block")
    # The gate
    for x in (middle - 2, middle + 2):
        h.put(x, 0, 10, "stone_bricks")
        h.fill(x, 1, 10, x, 5, 10, "stripped_mangrove_log[axis=y]")
    h.fill(middle - 2, 4, 10, middle + 2, 4, 10, "mangrove_planks")
    h.put(middle, 5, 10, "mangrove_planks")
    for x in range(middle - 3, middle + 4):
        inwards = "east" if x < middle else "west"
        end = abs(x - middle) == 3
        h.put(x, 6, 10, f"mangrove_stairs[facing={inwards},half=top]" if end else "mangrove_planks")
        h.put(x, 7, 10, f"dark_oak_stairs[facing={OPPOSITE[inwards]}]" if end else "dark_oak_slab")
    for x in (middle - 3, middle + 3):
        h.put(x, 4, 10, "mangrove_fence")
    h.put(middle - 1, 5, 10, "cobweb")
    # Steps up to the small house
    h.fill(middle - 2, 1, 1, middle + 2, 1, 4, lambda x, y, z: h.stone())
    h.fill(middle - 1, 1, 5, middle + 1, 1, 5, "stone_brick_stairs[facing=north]")
    h.fill(middle - 1, 2, 1, middle + 1, 2, 2, "stripped_dark_oak_log[axis=x]")
    for x in (middle - 1, middle + 1):
        h.put(x, 3, 1, "dark_oak_planks")
        h.put(x, 3, 2, "dark_oak_fence")
    h.put(middle, 3, 1, "dark_oak_planks")
    h.put(middle, 3, 2, "tsukumogami:small_shrine")
    for x in range(middle - 2, middle + 3):
        near = abs(x - middle)
        for z in range(0, 4):
            if near == 2:
                h.put(x, 4, z, "dark_oak_stairs[facing=%s]" % ("east" if x < middle else "west"))
            elif near == 1:
                h.put(x, 4, z, "dark_oak_planks")
                h.put(x, 5, z, "dark_oak_stairs[facing=%s]" % ("east" if x < middle else "west"))
            else:
                h.put(x, 5, z, "dark_oak_planks")
                h.put(x, 6, z, "dark_oak_slab")
    h.put(middle, 4, 3, "bell[attachment=ceiling,facing=south]", {"id": "minecraft:bell"})
    h.put(middle, 4, 2, "dark_oak_planks")
    h.put(middle, 4, 1, "dark_oak_planks")
    # What people brought
    h.candle(middle - 1, 2, 3, 3)
    h.candle(middle + 1, 2, 4, 1)
    h.put(middle + 1, 2, 3, "flower_pot")
    h.put(middle - 2, 2, 4, "candle[candles=2]")
    h.barrel(middle + 2, 2, 3)
    # Stone figures with red bibs
    for z in (7, 9):
        h.put(middle + 3, 0, z, h.stone())
        h.put(middle + 3, 1, z, "polished_andesite" if z == 7 else "andesite")
        h.put(middle + 3, 2, z, "stone_brick_wall")
        h.put(middle + 2, 1, z, "air")
    h.put(middle + 3, 1, 8, "poppy")
    h.put(middle + 3, 0, 8, "grass_block")
    h.stone_lantern(middle - 3, 8)
    # Old trees stand over it
    for x, z, height in ((0, 3, 13), (11, 5, 10)):
        h.put(x, 0, z, "rooted_dirt")
        h.cedar(x, 1, z, height)

    def path(x, z):
        return 1.4 - abs(x - middle) if z > 11 else -9
    h.yard(-2, -1, 12, 13, path, 0.8)
    h.way_in(middle, 13, "south")
    return h


def well():
    """A dry well under a small roof. The shaft is a piece of its own, so the ground around the well stays flat."""
    h = House(59)
    for x in range(1, 5):
        for z in range(1, 5):
            ring = x in (1, 4) or z in (1, 4)
            h.put(x, 0, z, h.stone() if ring else "air")
            h.put(x, 1, z, h.stone() if ring else "air")
    h.put(4, 1, 3, "mossy_cobblestone_slab")
    for x, z in ((1, 1), (4, 1), (1, 4), (4, 4)):
        h.fill(x, 2, z, x, 4, z, "spruce_fence")
    for x in range(0, 6):
        for z in range(0, 6):
            up = min(x, 5 - x)
            facing = "east" if x < 3 else "west"
            if (x, z) in ((5, 0), (4, 0), (5, 1)):
                continue
            h.put(x, 5 + up, z, ("mossy_cobblestone" if h.fine(x, 5, z) > 0.62 else "spruce") + f"_stairs[facing={facing}]")
    h.fill(2, 5, 1, 3, 5, 1, "dark_oak_planks")
    h.fill(2, 5, 4, 3, 5, 4, "dark_oak_planks")
    h.fill(1, 4, 2, 1, 4, 3, "air")
    h.put(2, 6, 2, "spruce_log[axis=z]")
    h.put(2, 6, 3, "spruce_log[axis=z]")
    h.fill(2, 4, 2, 2, 5, 2, "iron_chain[axis=y]")
    h.put(5, 1, 2, "cauldron")
    h.put(0, 1, 4, "short_grass")
    # The way down, and up again: the ladder goes on in the shaft
    h.fill(2, 0, 2, 2, 1, 2, "ladder[facing=south]")
    h.way_on(3, 3, "down_south", "well_shaft", y=0, final="minecraft:air", target="tsukumogami:shaft")

    def path(x, z):
        return max(1.6 - abs(x - 2.5 - 0.5 * math.sin(z)) if z > 4 else -9, 1.2 - max(abs(x - 2.5) - 2, abs(z - 2.5) - 2))
    h.yard(-2, -2, 7, 8, path)
    h.way_in(2, 8, "south")
    return h


def well_shaft():
    """Twelve blocks down, with hay at the bottom and a ladder back up. There is nothing else here. Yet."""
    h = House(61)
    for y in range(-13, 0):
        for x in range(0, 4):
            for z in range(0, 4):
                ring = x in (0, 3) or z in (0, 3)
                if ring or y == -13:
                    deep = h.patch(x, y, z) + 0.05 * y / 3
                    h.put(x, y, z, "mossy_cobblestone" if deep > 0.45 else "cobblestone" if deep > 0.1 or y > -8 else "cobbled_deepslate")
                else:
                    h.put(x, y, z, "air")
    for y in range(-12, 0):
        h.put(1, y, 1, "ladder[facing=south]")
    h.put(2, -12, 1, "hay_block[axis=x]")
    h.put(2, -12, 2, "hay_block[axis=y]")
    h.put(1, -12, 2, "hay_block[axis=z]")
    h.put(2, -11, 1, "moss_carpet")
    h.way_in(2, 2, "up_south", y=-1, name="tsukumogami:shaft")
    return h


def shed():
    """An open shed for tools, with a bench that somebody left in the middle of repairing something."""
    h = House(67, [Wing(0, 0, 8, 6, eaves=4, out=1)], top=4, holes=((1.5, 3.5, 1.3),))
    h.clear()
    h.floor(1, 1, 7, 5, h.earth)
    h.wall(0, 0, "x", "PWWWPWwWP")
    h.wall(0, 0, "z", "PBBPBBP")
    h.wall(8, 0, "z", "PBBPBBP")
    h.wall(0, 6, "x", "P___P___P")
    h.roof()
    h.put(1, 1, 1, "grindstone[face=floor,facing=south]")
    h.put(2, 1, 1, "crafting_table")
    h.put(3, 1, 1, "spruce_slab[type=top]")
    h.shelf(3, 2, 1, "south", "stick", "string", "iron_nugget")
    h.shelf(2, 3, 1, "south", "wooden_hoe", None, "wooden_shovel")
    h.shelf(5, 3, 1, "south", "flint", "stick")
    h.barrel(5, 1, 1)
    h.barrel(6, 1, 1)
    h.barrel(6, 2, 1, "south")
    h.chest(7, 1, 1, "south")
    h.put(7, 1, 3, "hay_block[axis=y]")
    h.put(7, 1, 4, "hay_block[axis=x]")
    h.put(7, 2, 4, "hay_block[axis=z]")
    # A wheel leans on the wall, the other half of the cart stands outside
    h.put(1, 1, 4, "spruce_trapdoor[facing=east,open=true]")
    for x in range(10, 13):
        for z in (2, 3):
            h.put(x, 1, z, "spruce_slab[type=top]")
    for z, facing in ((1, "north"), (4, "south")):
        h.put(11, 1, z, f"spruce_trapdoor[facing={facing},open=true]")
    h.put(10, 2, 2, "hay_block[axis=x]")
    h.put(12, 2, 3, "moss_carpet")
    h.wood_pile(1, 1, -1, 6)
    h.put(9, 1, 1, "stripped_oak_log[axis=y]")
    h.cobwebs((1, 3, 1), (7, 3, 2))
    h.rubble()
    h.vines(0.4)

    def path(x, z):
        return max(1.5 - abs(x - 4 - 0.6 * math.sin(z)) if z > 6 else -9, 1.6 - math.hypot((x - 5) * 0.4, z - 8))
    h.yard(-2, -3, 13, 11, path)
    h.way_in(4, 11, "south")
    return h


def way(seed, pool, lantern=False):
    """A short path between two pieces. It follows the ground, so every column stands for itself."""
    h = House(seed)
    if lantern:
        h.stone_lantern(1, 3)

    def path(x, z):
        return 1.4 - abs(x - 3 - 0.8 * math.sin(math.pi * z / 5))
    h.yard(0, 0, 6, 5, path, 0.45)
    h.put(3, 0, 0, "dirt_path")
    h.put(3, 0, 5, "dirt_path")
    h.way_in(3, 0, "north")
    h.way_on(3, 5, "south", pool)
    return h


PIECES = {
    "farmhouse_1": farmhouse_1,
    "farmhouse_2": farmhouse_2,
    "farmhouse_3": farmhouse_3,
    "warm_house": lambda: farmhouse_1(warm=True),
    "storehouse": storehouse,
    "field": field,
    "garden": garden,
    "roadside_shrine": roadside_shrine,
    "well": well,
    "well_shaft": well_shaft,
    "shed": shed,
    "way_1": lambda: way(71, "yard_1"),
    "way_2": lambda: way(73, "yard_2", lantern=True),
    "way_3": lambda: way(79, "yard_3"),
    "way_4": lambda: way(83, "yard_4", lantern=True),
}

if __name__ == "__main__":
    for piece in sys.argv[1:] or PIECES:
        PIECES[piece]().save(path_of(piece))
