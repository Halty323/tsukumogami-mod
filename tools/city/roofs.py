"""Curved roofs of grey tiles, as on Japanese palaces and town houses. Heights are counted in half blocks."""
from template import SIDES

TILES = "deepslate_tile"
WHITE = "white_concrete"
RIDGE = "polished_deepslate"


def curve(length, flat, steep):
    """Heights from the eaves to the ridge. It begins flat and gets steeper, by up to this many half blocks with each row."""
    heights, height = [], 0.0
    for i in range(length):
        heights.append(round(height))
        height += flat + (steep - flat) * (i / max(1, length - 1)) ** 1.3
    return heights


def corner_lift(dx, dz, reach=5, most=2):
    """The corners of the eaves reach up a little."""
    return round(most * max(0, 1 - max(dx, dz) / reach) * max(0, 1 - min(dx, dz) / 3))


def tile(b, x, y, z, half, step, facing, tiles=TILES):
    """
    One piece of the roof whose lowest edge is `half` half blocks above y.

    @param step how many half blocks the next row is higher
    """
    low, odd = divmod(half, 2)
    if step >= 2:
        if odd:
            b.put(x, y + low, z, f"{tiles}_slab[type=top]")
            b.put(x, y + low + 1, z, f"{tiles}_stairs[facing={facing}]")
        else:
            b.put(x, y + low, z, f"{tiles}_stairs[facing={facing}]")
        for i in range(1, step // 2):
            b.put(x, y + low + odd + i - 1, z, f"{tiles}s")
            b.put(x, y + low + odd + i, z, f"{tiles}_stairs[facing={facing}]")
    else:
        b.put(x, y + low, z, f"{tiles}_slab[type={'top' if odd else 'bottom'}]")


def roof(b, x0, z0, x1, z1, y, heights, hip, tiles=TILES, wall=WHITE, lift=True, only=None):
    """
    A hip-and-gable roof whose ridge runs along x: it slopes on all four sides, and further up it has a gable at both ends.

    @param heights from the eaves to the ridge
    @param hip     so many rows slope at the ends, too. 0 is a simple gable roof
    @param only    which columns to build, if it isn't all of them
    @return the height of the ridge in blocks above y
    """
    middle = (z0 + z1) / 2
    last = len(heights) - 1

    def height(x, z):
        dx, dz = min(x - x0, x1 - x), min(z - z0, z1 - z)
        if dx < 0 or dz < 0:
            return None
        row = min(dx, dz) if dx < hip else dz
        return heights[min(row, last)] + (corner_lift(dx, dz) if lift else 0)

    for x in range(x0, x1 + 1):
        if only and not only(x):
            continue
        for z in range(z0, z1 + 1):
            dx, dz = min(x - x0, x1 - x), min(z - z0, z1 - z)
            here = height(x, z)
            on_the_end = dx < hip and dx < dz
            facing = ("east" if x < (x0 + x1) / 2 else "west") if on_the_end else ("south" if z < middle else "north")
            step_x, _, step_z = SIDES[facing]
            inner = height(x + step_x, z + step_z)
            step = max(0, (inner if inner is not None else here) - here)
            if on_the_end and dx == hip - 1:
                step = min(step, heights[min(dx + 1, last)] - heights[min(dx, last)])
            tile(b, x, y, z, here, step, facing, tiles)
            # The white wall under the gable, one block behind the edge of the roof
            if hip and dx == hip + 1 or not hip and dx == 1:
                bottom = y + (heights[min(hip, last)] // 2 if hip else 0)
                for up in range(bottom, y + here // 2):
                    if b.is_free(x, up, z):
                        b.put(x, up, z, wall)
    return heights[last] // 2


def ridge(b, x0, x1, y, z, ends=True, block=RIDGE, gold="gold_block"):
    """A thick line of tiles on the top. Something golden with a tail sits on both ends."""
    b.fill(x0, y, z, x1, y, z, block)
    b.fill(x0, y + 1, z, x1, y + 1, z, f"{block}_slab")
    if ends:
        for x, inwards, outwards in ((x0, "east", "west"), (x1, "west", "east")):
            step = 1 if x == x0 else -1
            b.put(x, y + 1, z, gold)
            b.put(x, y + 2, z, "waxed_cut_copper_stairs[facing=%s]" % outwards)
            b.put(x + step, y + 1, z, f"{block}_stairs[facing={outwards}]")
