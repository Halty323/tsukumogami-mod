"""Farmhouses and their yards: walls from short patterns, straw roofs over one or more wings, and decay that comes in patches."""
import math
import random

from template import OPPOSITE, SIDES, Blocks, Byte

STRAW = ("oak", "spruce", "mud_brick", "poplar")
BOARDS = "spruce_planks"
LOG = "stripped_dark_oak_log"
FLOORS = {"spruce_planks", "packed_mud", "coarse_dirt", "stripped_bamboo_block", "moss_block", "oak_planks", "mud_bricks", "mud", "grass_block",
          "dark_oak_planks", "gravel"}


class Noise:
    """Smooth random patches, so that decay comes in spots and not like salt."""

    def __init__(self, seed, size):
        self.seed, self.size, self.grid = seed, size, {}

    def _at(self, *cell):
        if cell not in self.grid:
            self.grid[cell] = random.Random(f"{self.seed}{cell}").random()
        return self.grid[cell]

    def __call__(self, x, y, z):
        lows, parts = [], []
        for value in (x, y, z):
            low = math.floor(value / self.size)
            part = value / self.size - low
            lows.append(low)
            parts.append(part * part * (3 - 2 * part))
        total = 0
        for corner in range(8):
            steps = [corner >> i & 1 for i in range(3)]
            weight = math.prod(parts[i] if steps[i] else 1 - parts[i] for i in range(3))
            total += weight * self._at(*(lows[i] + steps[i] for i in range(3)))
        return total


class Wing:
    """
    A roof over a rectangle of walls.

    @param ridge  "x" or "z", the way in which the ridge runs
    @param eaves  the height of the lowest straw
    @param out    how far the roof reaches over the walls
    @param pitch  how many blocks the roof rises with every row
    @param hip    how many rows slope at the ends too, before the gable begins
    @param ends   the sides on which the roof ends openly, and gets a gable
    """

    def __init__(self, x0, z0, x1, z1, ridge="x", eaves=5, out=2, pitch=1, hip=0, ends=None):
        self.x0, self.z0, self.x1, self.z1 = x0, z0, x1, z1
        self.ridge, self.eaves, self.out, self.pitch, self.hip = ridge, eaves, out, pitch, hip
        self.ends = ends if ends is not None else (("west", "east") if ridge == "x" else ("north", "south"))

    def _low_end(self):
        return "west" if self.ridge == "x" else "north"

    def _high_end(self):
        return "east" if self.ridge == "x" else "south"

    def _over(self, end):
        return (self.out if self.hip else 1) if end in self.ends else 0

    def height(self, x, z):
        """The height of the straw's upper side, or None outside."""
        along, across = (x, z) if self.ridge == "x" else (z, x)
        a0, a1, c0, c1 = (self.x0, self.x1, self.z0, self.z1) if self.ridge == "x" else (self.z0, self.z1, self.x0, self.x1)
        up = min(across - c0, c1 - across) + self.out
        first, last = along - a0 + self._over(self._low_end()), a1 - along + self._over(self._high_end())
        if up < 0 or first < 0 or last < 0:
            return None
        if self._low_end() in self.ends and first < self.hip:
            up = min(up, first)
        if self._high_end() in self.ends and last < self.hip:
            up = min(up, last)
        return self.eaves + self.pitch * up

    def ridge_line(self):
        """The blocks below the ridge."""
        a0, a1 = (self.x0, self.x1) if self.ridge == "x" else (self.z0, self.z1)
        middle = (self.z0 + self.z1) // 2 if self.ridge == "x" else (self.x0 + self.x1) // 2
        low = a0 - self._over(self._low_end()) + (self.hip if self._low_end() in self.ends else 0)
        high = a1 + self._over(self._high_end()) - (self.hip if self._high_end() in self.ends else 0)
        return [(a, middle) if self.ridge == "x" else (middle, a) for a in range(low, high + 1)]

    def gable_lines(self):
        """The rows of blocks that close the roof at its open ends."""
        for end in self.ends:
            low = end == self._low_end()
            wall = (self.x0 if low else self.x1) if self.ridge == "x" else (self.z0 if low else self.z1)
            if self.hip:
                wall += (self.hip - self.out + 1) * (1 if low else -1)
            if self.ridge == "x":
                yield end, [(wall, z) for z in range(self.z0, self.z1 + 1)]
            else:
                yield end, [(x, wall) for x in range(self.x0, self.x1 + 1)]


class House(Blocks):
    """
    A farmhouse in the style of a minka. In every piece, y = 0 is the ground and south (positive z) is the front.

    @param holes  where the straw has fallen in: x, z, radius
    """

    def __init__(self, seed, wings=(), top=5, warm=False, holes=()):
        super().__init__()
        self.rng = random.Random(seed)
        self.patch, self.fine = Noise(seed, 3.2), Noise(seed + 1, 1.7)
        self.wings, self.top, self.warm, self.holes = wings, top, warm, () if warm else holes

    def chance(self, chance):
        return self.rng.random() < chance

    def is_inside(self, x, z, margin=0):
        return any(wing.x0 + margin <= x <= wing.x1 - margin and wing.z0 + margin <= z <= wing.z1 - margin for wing in self.wings)

    # The roof

    def roof_height(self, x, z):
        return max((height for height in (wing.height(x, z) for wing in self.wings) if height is not None), default=None)

    def _climbs(self, x, z):
        """Where the slope goes up from here, or None on the ridge."""
        here = self.roof_height(x, z)

        def height(dx, dz):
            found = self.roof_height(x + dx, z + dz)
            return -1 if found is None else found
        sides = [side for side, (dx, _, dz) in SIDES.items() if height(dx, dz) > here >= height(-dx, -dz)]
        if sides:
            return sides[0]
        for dx, dz in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
            if height(dx, dz) > here and height(-dx, -dz) < here:
                return "south" if dz > 0 else "north"
        return None

    def _straw_kind(self, x, y, z):
        shade = 0.8 * self.patch(x, y, z) + 0.2 * self.fine(x, y, z) + 0.16 * self.rng.random() - 0.08
        if self.warm:
            return "poplar" if shade > 0.62 else "oak"
        return "mud_brick" if shade > 0.66 else "spruce" if shade > 0.47 else "oak" if shade > 0.3 else "poplar"

    def _is_hole(self, x, z):
        if not any(math.hypot(x - hole_x, z - hole_z) < radius + 1.3 * (self.fine(x, 0, z) - 0.5) for hole_x, hole_z, radius in self.holes):
            return False
        # The ridge is the strongest part and stays.
        return all((wing.height(x, z) or 0) < wing.height(*wing.ridge_line()[-1]) - wing.pitch for wing in self.wings)

    def roof(self):
        cells = {(x, z) for wing in self.wings for x in range(wing.x0 - 3, wing.x1 + 4) for z in range(wing.z0 - 3, wing.z1 + 4)
                 if self.roof_height(x, z) is not None}
        self._gables()
        for x, z in sorted(cells):
            top, climbs = self.roof_height(x, z), self._climbs(x, z)
            wing = max(self.wings, key=lambda each: each.height(x, z) or -1)
            rafter = (x if wing.ridge == "x" else z) % 3 == 1
            if self._is_hole(x, z):
                # The straw is gone, some rafters are still there.
                if rafter and climbs:
                    self.put(x, top - 1, z, f"spruce_stairs[facing={climbs}]")
                continue
            self.put(x, top, z, f"{self._straw_kind(x, top, z)}_stairs[facing={climbs}]" if climbs else "hay_block[axis=x]")
            if not self.warm and climbs and top > wing.eaves and self.patch(x + 40, top, z) > 0.71:
                self.put(x, top, z, "moss_block")
            for down in range(1, wing.pitch + 1):
                if top - down >= wing.eaves:
                    self.put(x, top - down, z, "hay_block[axis=x]" if down == wing.pitch else self._straw_block(x, top - down, z))
            if self.is_inside(x, z, 1) and rafter and top - wing.pitch - 1 > self.top:
                self.put(x, top - wing.pitch - 1, z, f"spruce_log[axis={'z' if wing.ridge == 'x' else 'x'}]")
        self._ridges()

    def _straw_block(self, x, y, z):
        kind = self._straw_kind(x, y, z)
        return "mud_bricks" if kind == "mud_brick" else f"{kind}_planks"

    def _ridges(self):
        """Logs lie across the ridge and hold the straw down."""
        for wing in self.wings:
            other = "z" if wing.ridge == "x" else "x"
            for i, (x, z) in enumerate(wing.ridge_line()):
                top = wing.height(x, z)
                if self._is_hole(x, z) or top != self.roof_height(x, z) or self._climbs(x, z):
                    continue
                across = i % 3 == 0
                self.put(x, top, z, "spruce_planks")
                self.put(x, top + 1, z, f"dark_oak_log[axis={other}]" if across else f"stripped_spruce_log[axis={wing.ridge}]")
                if across:
                    for dx, dz, facing in ((0, -1, "south"), (0, 1, "north")) if wing.ridge == "x" else ((-1, 0, "east"), (1, 0, "west")):
                        self.put(x + dx, top - wing.pitch + 1, z + dz, f"dark_oak_stairs[facing={facing}]")

    def _gables(self):
        """The ends of the roof are boarded up, with a window for the smoke."""
        for wing in self.wings:
            for end, line in wing.gable_lines():
                axis = "z" if wing.ridge == "x" else "x"
                middle = len(line) // 2
                for i, (x, z) in enumerate(line):
                    if self._is_hole(x, z):
                        continue
                    for y in range(self.top + 1, wing.height(x, z) - wing.pitch + 1):
                        floor = y - self.top
                        level = floor % 5 == 0
                        if level:
                            block = f"{LOG}[axis={axis}]"
                        elif abs(i - middle) == 2 or abs(i - middle) == 5:
                            block = f"{LOG}[axis=y]"
                        elif abs(i - middle) <= 1 and floor % 5 in (2, 3):
                            block = "dark_oak_fence"
                        else:
                            block = self.plaster(x, y, z)
                        self.put(x, y, z, block)

    # Walls

    def plaster(self, x, y, z):
        """White clay on mud. Where it has fallen off, the mud shows."""
        if self.warm:
            return "mushroom_stem"
        gone = self.fine(x, y, z) * 0.55 + self.patch(x, y, z) * 0.45 + 0.09 * (3 - min(y, 3))
        return "mud_bricks" if gone > 0.68 else "packed_mud" if gone > 0.57 else "mushroom_stem"

    def stone(self):
        return "cobblestone" if self.warm or self.chance(0.5) else "mossy_cobblestone"

    def wall(self, x, z, axis, pattern, floor=0):
        """
        A wall as a pattern with a letter for every block, from west to east or from north to south:

        P post, W plaster over boards, B boards, w window, S paper door, T torn paper door, D open door, G low fence, _ open below the beam, - nothing at all

        @param floor  1 if there is a raised floor behind it
        """
        for i, kind in enumerate(pattern):
            px, pz = (x + i, z) if axis == "x" else (x, z + i)
            if kind == "-":
                continue
            self.put(px, 0, pz, self.stone())
            self.put(px, self.top, pz, f"{LOG}[axis={axis}]")
            for y in range(1, self.top):
                self.put(px, y, pz, self._wall_block(kind, px, y, pz, axis, floor))

    def _wall_block(self, kind, x, y, z, axis, floor):
        last = self.top - 1
        if kind == "P":
            return f"{LOG}[axis=y]"
        if kind == "B":
            return BOARDS
        if kind == "w" and y == last - 1:
            return f"oak_trapdoor[facing={OPPOSITE[self._outside(x, z, axis)]},open=true]"
        if kind in "Ww":
            return BOARDS if y == 1 else self.plaster(x, y, z)
        if y == last and kind != "G":
            return "spruce_trapdoor[facing=%s,half=top,open=true]" % ("south" if axis == "x" else "east") if kind == "D" and not floor else BOARDS if kind == "D" else "dark_oak_fence"
        if y <= floor:
            return BOARDS
        if kind == "S":
            return self.paper_door(self._outside(x, z, axis))
        if kind == "T":
            return "cobweb" if y == last - 1 and self.chance(0.6) and not self.warm else "air"
        if kind == "G":
            return "spruce_fence" if y == 1 else "air"
        return "air"

    def _outside(self, x, z, axis):
        for side in ("south", "north") if axis == "x" else ("west", "east"):
            dx, _, dz = SIDES[side]
            if not self.is_inside(x + dx, z + dz):
                return side
        return "south" if axis == "x" else "west"

    def paper_door(self, facing):
        """A sliding door of paper in a wooden frame, a little behind the front of the wall."""
        return f"birch_trapdoor[facing={facing},open=true]"

    def clear(self):
        """Nothing of the forest is left inside."""
        for wing in self.wings:
            for x in range(wing.x0, wing.x1 + 1):
                for z in range(wing.z0, wing.z1 + 1):
                    for y in range(1, self.roof_height(x, z)):
                        self.put(x, y, z, "air")

    def floor(self, x0, z0, x1, z1, block, y=0):
        self.fill(x0, y, z0, x1, y, z1, block)

    def earth(self, x, y, z):
        """A trodden floor. It isn't dirt, so nothing grows on it by itself."""
        return "packed_mud" if self.fine(x, y, z) < 0.6 else "mud_bricks"

    def mats(self, x, y, z):
        return "stripped_bamboo_block[axis=%s]" % ("x" if (x // 2 + z) % 2 else "z")

    def beam(self, x0, z0, x1, z1):
        """A round beam under the roof."""
        self.fill(x0, self.top, z0, x1, self.top, z1, f"spruce_log[axis={'x' if z0 == z1 else 'z'}]")

    def brackets(self, x, z, facing):
        """Wood that carries the eaves in front of a post."""
        dx, _, dz = SIDES[facing]
        self.put(x + dx, self.top - 1, z + dz, f"dark_oak_stairs[facing={OPPOSITE[facing]},half=top]")

    # Things

    def shelf(self, x, y, z, facing, *items):
        """The shelf hangs on the wall behind it and faces this way."""
        self.put(x, y, z, f"spruce_shelf[facing={facing}]", {
            "id": "minecraft:shelf", "align_items_to_bottom": Byte(1),
            "Items": [{"Slot": Byte(slot), "id": "minecraft:" + item, "count": 1} for slot, item in enumerate(items) if item]})

    def chest(self, x, y, z, facing, loot="ruin"):
        """One chest of every farmhouse has the loot "farmhouse", because that's where a found writing lies."""
        self.put(x, y, z, f"chest[facing={facing}]", {"id": "minecraft:chest", "LootTable": f"tsukumogami:chests/{loot}"})

    def barrel(self, x, y, z, facing="up"):
        self.put(x, y, z, f"barrel[facing={facing}]", {"id": "minecraft:barrel"})

    def pot(self, x, y, z, facing="north"):
        self.put(x, y, z, f"decorated_pot[facing={facing}]", {"id": "minecraft:decorated_pot"})

    def candle(self, x, y, z, count=1, color=""):
        self.put(x, y, z, f"{color}candle[candles={count},lit={str(self.warm).lower()}]")

    def lantern(self, x, y, z, hanging=True):
        """Only a house with somebody in it has light."""
        if self.warm:
            self.put(x, y, z, f"lantern[hanging={str(hanging).lower()}]")

    def relic(self, x, y, z, facing, number):
        """The game swaps the marker for a relic. Number 1 and number 2 are never the same spirit."""
        self.put(x, y, z, f"tsukumogami:relic_marker[facing={facing},number={number}]")

    def bed(self, x, y, z, facing, kind="straw_bed"):
        dx, _, dz = SIDES[facing]
        for part, (px, pz) in (("foot", (x, z)), ("head", (x + dx, z + dz))):
            self.put(px, y, pz, f"{kind}[facing={facing},part={part}]")

    def cobwebs(self, *places):
        if not self.warm:
            for place in places:
                self.put(*place, "cobweb")

    def hearth(self, x, y, z):
        """A square hole in the wooden floor with a fire in it, and a pot on a chain above it."""
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                self.put(x + dx, y, z + dz, f"{LOG}[axis={'x' if dz else 'z'}]")
        self.put(x, y - 1, z, "cobblestone")
        self.put(x, y, z, f"campfire[lit={str(self.warm).lower()}]", {"id": "minecraft:campfire"})
        self.put(x, y + 2, z, "water_cauldron[level=3]" if self.warm else "cauldron")
        for up in range(y + 3, self.top):
            self.put(x, up, z, "iron_chain[axis=y]")

    def rubble(self):
        """Under every hole lies what has fallen down, and things grow where light and rain come in."""
        for hole_x, hole_z, radius in self.holes:
            for x in range(math.floor(hole_x - radius - 1), math.ceil(hole_x + radius + 2)):
                for z in range(math.floor(hole_z - radius - 1), math.ceil(hole_z + radius + 2)):
                    if self.is_inside(x, z, 1) and math.hypot(x - hole_x, z - hole_z) <= radius + 0.6:
                        self._fall(x, z)

    def _fall(self, x, z):
        y = next((y for y in range(1, self.top) if self.is_free(x, y, z)), None)
        if y is None or self.name(x, y - 1, z) not in FLOORS:
            return
        kind = self.rng.random()
        # Nothing hides a relic.
        if self._is_beside_relic(x, z) and not 0.32 <= kind < 0.58:
            return
        if kind < 0.15:
            self.put(x, y, z, f"hay_block[axis={self.rng.choice('xz')}]")
            if self.chance(0.6):
                self.put(x, y + 1, z, "moss_carpet")
        elif kind < 0.32:
            self.put(x, y, z, self.rng.choice(("spruce_slab", "mud_brick_slab", "oak_slab")))
        elif kind < 0.58:
            self.put(x, y, z, "moss_carpet")
        elif kind < 0.74:
            self.put(x, y - 1, z, "moss_block")
            self.put(x, y, z, self.rng.choice(("short_grass", "fern", "short_grass", "bush")))
        elif kind < 0.88:
            self.put(x, y, z, f"leaf_litter[facing=north,segment_amount={self.rng.randint(2, 4)}]")

    def _is_beside_relic(self, x, z):
        return any(name.endswith("relic_marker") and max(abs(x - at[0]), abs(z - at[2])) <= 1 for at, (name, _) in self.blocks.items())

    def vines(self, chance=0.5):
        """They hang from the eaves and climb the walls."""
        if self.warm:
            return
        climbable = ("_stairs", "hay_block", "mushroom_stem", "packed_mud", "mud_bricks")
        for (x, y, z), (name, _) in sorted(self.blocks.items()):
            if not name.endswith(climbable) or y < 2:
                continue
            for side, (dx, _, dz) in SIDES.items():
                px, pz = x + dx, z + dz
                if self.is_inside(px, pz) or (px, y, pz) in self.blocks or self.patch(x * 1.3, y, z * 1.3) < 0.62 or not self.chance(chance):
                    continue
                for down in range(self.rng.randint(1, 4)):
                    if y - down < 1 or (px, y - down, pz) in self.blocks:
                        break
                    self.put(px, y - down, pz, f"vine[{OPPOSITE[side]}=true]")

    # The yard

    def yard(self, x0, z0, x1, z1, path=lambda x, z: -9, dense=0.55):
        """
        Trodden earth where people used to walk, and grass that takes it back.

        @param path  above 0 where the path is, and how far from it below
        """
        if self.warm:
            dense *= 0.35
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x, 0, z) in self.blocks:
                    continue
                way = path(x, z)
                wild = self.patch(x, 9, z) + 0.3 * self.fine(x, 9, z)
                if way > 0:
                    kind = "dirt_path" if self.warm or wild < 0.7 else "coarse_dirt" if wild < 0.92 else "grass_block"
                    if kind == "dirt_path" and self.name(x, 1, z) not in (None, "air"):
                        kind = "coarse_dirt"
                    self.put(x, 0, z, kind)
                    if kind == "dirt_path":
                        self.put(x, 1, z, "air")
                    continue
                if way > -1.3 and wild < 0.6:
                    self.put(x, 0, z, "coarse_dirt")
                if (x, 1, z) not in self.blocks:
                    self._grow(x, z, dense)

    def _grow(self, x, z, dense):
        kind = self.rng.random() / dense if dense else 1
        if kind < 0.05 and (x, 2, z) not in self.blocks:
            self.put(x, 0, z, "grass_block")
            plant = self.rng.choice(("tall_grass", "large_fern"))
            self.put(x, 1, z, f"{plant}[half=lower]")
            self.put(x, 2, z, f"{plant}[half=upper]")
        elif kind < 0.38:
            self.put(x, 0, z, "grass_block" if kind > 0.1 else "podzol")
            self.put(x, 1, z, self.rng.choice(("short_grass", "short_grass", "fern", "bush")))
        elif kind < 0.6:
            self.put(x, 0, z, "grass_block")
            self.put(x, 1, z, f"leaf_litter[facing={self.rng.choice(list(SIDES))},segment_amount={self.rng.randint(1, 4)}]")

    def fence(self, x0, z0, x1, z1, gaps=0.28, block="bamboo_fence", but=()):
        """A fence that nobody mends."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x, z) not in but and self.name(x, 1, z) in (None, "short_grass", "fern", "bush", "leaf_litter") and (self.warm or not self.chance(gaps)):
                    self.put(x, 1, z, block)
                    if self.name(x, 2, z) in ("tall_grass", "large_fern"):
                        self.take(x, 2, z)

    def stone_lantern(self, x, z):
        self.put(x, 0, z, self.stone())
        self.put(x, 1, z, "stone_brick_wall" if self.warm else "mossy_stone_brick_wall")
        self.put(x, 2, z, "chiseled_stone_bricks")
        self.put(x, 3, z, "stone_brick_slab" if self.warm else "mossy_stone_brick_slab")

    def wood_pile(self, x, y, z, length, axis="x", rows=2):
        turned = "z" if axis == "x" else "x"
        for row in range(rows):
            for i in range(length):
                if row and (i in (0, length - 1) or self.chance(0.15)) and not self.warm:
                    continue
                dx, dz = (i, 0) if axis == "x" else (0, i)
                if row and self.name(x + dx, y + row - 1, z + dz) == "air":
                    continue
                self.put(x + dx, y + row, z + dz, f"{self.rng.choice(('spruce_log', 'oak_log', 'stripped_spruce_log'))}[axis={turned}]")

    def tree(self, x, y, z, log, leaves, height=5, radius=2.6, lean=(0, 0)):
        """A tree with a bent trunk and a wide crown. Its leaves stay without a sapling's rules."""
        px, pz = x, z
        for up in range(height):
            px, pz = x + round(lean[0] * up / height), z + round(lean[1] * up / height)
            self.put(px, y + up, pz, f"{log}[axis=y]")
        for dx in range(-4, 5):
            for dz in range(-4, 5):
                for dy in range(-1, 3):
                    far = math.sqrt(dx * dx + dz * dz + (dy * 1.7) ** 2) / radius
                    place = px + dx, y + height + dy - 1, pz + dz
                    if far < 0.82 + 0.45 * self.fine(*place) and self.is_free(*place):
                        self.put(*place, f"{leaves}[distance=1,persistent=true]")

    def cedar(self, x, y, z, height):
        """A tall old tree with a bare trunk and branches that hang in layers."""
        for up in range(height):
            self.put(x, y + up, z, "spruce_log[axis=y]")
        for up in range(height // 3, height + 2):
            left = height + 1 - up
            radius = min(3.3, 0.4 + left * 0.42) - (0.9 if left % 2 else 0)
            for dx in range(-4, 5):
                for dz in range(-4, 5):
                    far = math.hypot(dx, dz)
                    if far <= radius + 0.5 * self.fine(x + dx, y + up, z + dz) and self.is_free(x + dx, y + up, z + dz):
                        self.put(x + dx, y + up, z + dz, "spruce_leaves[distance=1,persistent=true]")

    # Connecting the pieces

    def way_on(self, x, z, facing, pool, y=1, final="minecraft:air", target="tsukumogami:way"):
        """From here, the ruin goes on with a piece from this pool."""
        self.put(x, y, z, f"jigsaw[orientation={facing if '_' in facing else facing + '_up'}]", {
            "id": "minecraft:jigsaw", "name": "minecraft:empty", "target": target, "pool": f"tsukumogami:ruin/{pool}", "final_state": final, "joint": "aligned"})

    def way_in(self, x, z, facing, y=1, final="minecraft:air", name="tsukumogami:way"):
        """Here, this piece meets the one before it."""
        self.put(x, y, z, f"jigsaw[orientation={facing if '_' in facing else facing + '_up'}]", {
            "id": "minecraft:jigsaw", "name": name, "target": "minecraft:empty", "pool": "minecraft:empty", "final_state": final, "joint": "aligned"})
