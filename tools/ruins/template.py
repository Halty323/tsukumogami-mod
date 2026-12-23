"""What build.py needs to put blocks into a structure file: a small world of blocks, and Minecraft's file format."""
import gzip
import struct
from pathlib import Path

DATA_VERSION = 5141  # Minecraft 26.4.1
SIDES = {"north": (0, 0, -1), "east": (1, 0, 0), "south": (0, 0, 1), "west": (-1, 0, 0)}
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east"}
CLOCKWISE = {"north": "east", "east": "south", "south": "west", "west": "north"}
COUNTER = {b: a for a, b in CLOCKWISE.items()}
MIRRORED = {"north": "north", "south": "south", "east": "west", "west": "east"}


def parse(text):
    """"oak_stairs[facing=east]" -> its name and its properties. Without a namespace it's one of Minecraft's."""
    name, _, rest = text.partition("[")
    if ":" not in name:
        name = "minecraft:" + name
    properties = dict(pair.split("=") for pair in rest.rstrip("]").split(",")) if rest else {}
    return name, properties


class Blocks:
    """Blocks by their positions. Where nothing was put, the building leaves the world as it is."""

    def __init__(self):
        self.blocks = {}
        self.data = {}

    def put(self, x, y, z, block, data=None):
        self.blocks[x, y, z] = parse(block)
        self.data.pop((x, y, z), None)
        if data:
            self.data[x, y, z] = data

    def fill(self, x0, y0, z0, x1, y1, z1, block):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.put(x, y, z, block(x, y, z) if callable(block) else block)

    def take(self, x, y, z):
        self.blocks.pop((x, y, z), None)
        self.data.pop((x, y, z), None)

    def name(self, x, y, z):
        found = self.blocks.get((x, y, z))
        return found[0].removeprefix("minecraft:") if found else None

    def is_free(self, x, y, z):
        return self.name(x, y, z) in (None, "air")

    # Fences, panes, walls and stairs look at their neighbours. Structures don't do that by themselves.

    def _is_solid(self, x, y, z):
        name = self.name(x, y, z)
        if name is None or name in OPEN or name.startswith(("potted_", "tsukumogami:")):
            return False
        if any(name.endswith(end) for end in ("_slab", "_stairs", "_fence", "_fence_gate", "_door", "_trapdoor", "_pane", "_carpet", "_wall",
                                              "_leaves", "_button", "_sign", "candle", "torch", "lantern", "_pressure_plate", "_banner", "_bars", "_bed", "_shelf")):
            return name.endswith("_slab") and self.blocks[x, y, z][1].get("type") == "double"
        return True

    def connect(self):
        for (x, y, z), (name, properties) in list(self.blocks.items()):
            kind = name.removeprefix("minecraft:")
            if kind.endswith("_fence"):
                for side, (dx, _, dz) in SIDES.items():
                    other = self.name(x + dx, y, z + dz) or ""
                    gate = other.endswith("_fence_gate") and self.blocks[x + dx, y, z + dz][1]["facing"] not in (side, OPPOSITE[side])
                    back = other.endswith("_shelf") and self.blocks[x + dx, y, z + dz][1]["facing"] == side
                    properties[side] = str(other.endswith("_fence") or gate or back or self._is_solid(x + dx, y, z + dz)).lower()
            elif kind.endswith("_pane") or kind.endswith("_bars"):
                for side, (dx, _, dz) in SIDES.items():
                    other = self.name(x + dx, y, z + dz) or ""
                    wall = other.endswith("_wall") and "wall_" not in other
                    properties[side] = str(other.endswith("_pane") or other.endswith("_bars") or wall or self._is_solid(x + dx, y, z + dz)).lower()
            elif kind.endswith("_wall"):
                self._connect_wall(x, y, z, properties)
            elif kind.endswith("_stairs"):
                properties["shape"] = self._stairs_shape(x, y, z, properties)

    def _connect_wall(self, x, y, z, properties):
        above = self.name(x, y + 1, z)
        covered = self._is_solid(x, y + 1, z)
        connected = {}
        for side, (dx, _, dz) in SIDES.items():
            other = self.name(x + dx, y, z + dz) or ""
            connected[side] = other.endswith("_wall") or other.endswith("_pane") or self._is_solid(x + dx, y, z + dz)
            properties[side] = ("tall" if covered else "low") if connected[side] else "none"
        straight = connected in ({"north": True, "south": True, "east": False, "west": False},
                                 {"north": False, "south": False, "east": True, "west": True})
        post = above is not None and (above.endswith("_wall") or above.endswith("lantern") or above.endswith("_fence"))
        properties["up"] = str(not straight or post).lower()

    def _stairs_shape(self, x, y, z, properties):
        facing, half = properties["facing"], properties.get("half", "bottom")

        def stairs_at(side):
            dx, _, dz = SIDES[side]
            other = self.blocks.get((x + dx, y, z + dz))
            if other and other[0].endswith("_stairs") and other[1].get("half", "bottom") == half:
                return other[1]["facing"]
            return None

        def can_take(side):
            dx, _, dz = SIDES[side]
            other = self.blocks.get((x + dx, y, z + dz))
            return not (other and other[0].endswith("_stairs") and other[1]["facing"] == facing and other[1].get("half", "bottom") == half)

        behind = stairs_at(facing)
        if behind and behind not in (facing, OPPOSITE[facing]) and can_take(OPPOSITE[behind]):
            return "outer_left" if behind == COUNTER[facing] else "outer_right"
        front = stairs_at(OPPOSITE[facing])
        if front and front not in (facing, OPPOSITE[facing]) and can_take(front):
            return "inner_left" if front == COUNTER[facing] else "inner_right"
        return "straight"

    def save(self, path):
        self.connect()
        low = [min(p[i] for p in self.blocks) for i in range(3)]
        size = [max(p[i] for p in self.blocks) - low[i] + 1 for i in range(3)]
        if max(size) > 48:
            raise ValueError(f"{path.name} is {size}, and structure blocks can only save 48 blocks per side")
        palette, blocks = {}, []
        for (x, y, z), (name, properties) in sorted(self.blocks.items(), key=lambda item: (item[0][1], item[0][2], item[0][0])):
            state = (name, tuple(sorted(properties.items())))
            block = {"pos": [x - low[0], y - low[1], z - low[2]], "state": palette.setdefault(state, len(palette))}
            if (x, y, z) in self.data:
                block["nbt"] = self.data[x, y, z]
            blocks.append(block)
        states = [{"id": name, **({"properties": dict(properties)} if properties else {})} for name, properties in palette]
        path.parent.mkdir(parents=True, exist_ok=True)
        # Without a time, the same building always gives the same file.
        with open(path, "wb") as file, gzip.GzipFile(filename="", mode="wb", fileobj=file, mtime=0) as packed:
            packed.write(b"\x0a\x00\x00" + _payload({"DataVersion": DATA_VERSION, "size": size, "palette": states, "blocks": blocks, "entities": []}))


OPEN = {"air", "structure_void", "cobweb", "vine", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "ladder", "chain", "iron_chain", "flower_pot", "jigsaw",
        "wheat", "carrots", "potatoes", "beetroots", "water", "campfire", "soul_campfire", "cake", "scaffolding", "bamboo", "sugar_cane", "leaf_litter",
        "decorated_pot", "grindstone", "lectern", "stonecutter", "chest", "bell", "farmland", "dirt_path", "brown_mushroom", "red_mushroom", "poppy", "dandelion",
        "cornflower", "azure_bluet", "oxeye_daisy", "lily_of_the_valley", "wildflowers", "pink_petals", "azalea", "moss_carpet", "tripwire_hook", "anvil",
        "skeleton_skull", "composter", "cauldron", "water_cauldron", "hopper", "snow", "bush", "firefly_bush", "pointed_dripstone", "lily_pad", "small_dripleaf"}


class Byte(int):
    """A number that takes one byte in the file, such as true or false."""


class Long(int):
    pass


def _tag(value):
    if isinstance(value, (bool, Byte)):
        return 1
    if isinstance(value, Long):
        return 4
    if isinstance(value, int):
        return 3
    if isinstance(value, float):
        return 6
    if isinstance(value, str):
        return 8
    return 9 if isinstance(value, list) else 10


def _text(text):
    data = text.encode()
    return struct.pack(">H", len(data)) + data


def _payload(value):
    tag = _tag(value)
    if tag == 1:
        return struct.pack(">b", value)
    if tag == 3:
        return struct.pack(">i", value)
    if tag == 4:
        return struct.pack(">q", value)
    if tag == 6:
        return struct.pack(">d", value)
    if tag == 8:
        return _text(value)
    if tag == 9:
        inner = _tag(value[0]) if value else 0
        return struct.pack(">bi", inner, len(value)) + b"".join(_payload(each) for each in value)
    return b"".join(struct.pack(">b", _tag(each)) + _text(name) + _payload(each) for name, each in value.items()) + b"\x00"


def path_of(piece):
    return Path(__file__).resolve().parents[2] / "src/main/resources/data/tsukumogami/structure/ruin" / f"{piece}.nbt"
