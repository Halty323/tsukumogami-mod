# Tsukumogami

A Minecraft mod where old objects have spirits. For Minecraft 26.4.1 with NeoForge 26.4.1.5-beta.

Milestone 1, "Living spirits", has an old lantern and an old broom. Their spirits talk, remember what happens to you, chat with each other and prank you once or twice per real hour. Every item has its own body, and every spirit has its own moving face, which shows its mood.

Milestone 2, "Tools and armor", lets you build tools and armor from parts, learn what a spirit wishes for, and move it into your gear.

## Play it

1. Run the [NeoForge installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.4.1.5-beta/neoforge-26.4.1.5-beta-installer.jar) and choose "Install client".
2. Put `tsukumogami-0.5.2.jar` in the `mods` folder inside your Minecraft folder. On Windows, that folder is `%appdata%\.minecraft\mods`. Create it if it doesn't exist.
3. Start the NeoForge profile in the Minecraft launcher.
4. Create a world with commands allowed, and run `/tsukumogami give lantern` and `/tsukumogami give broom`. They are also in the creative inventory under "Tools & Utilities". You can't find or craft them yet.
5. For a talking suit, run `/tsukumogami give helmet gold wool string lantern`, and the same for `chestplate`, `leggings` and `boots`. Put it on and run `/tsukumogami trigger conversation`.

## Works with

These were checked together with version 0.5.2 on Minecraft 26.4.1. The checks ran without a graphics card, so they say little about speed.

| Mod or shader pack | Version | Result | Checked |
| --- | --- | --- | --- |
| Sodium | 0.9.4 | Works | 2026-12-22 |
| Lithium | 0.27.1 | Works, also on a server | 2026-12-22 |
| Iris | 1.12.5 | Works. Without a shader pack, Iris itself makes the sky too bright under water | 2026-12-22 |
| Complementary Reimagined | r5.10.1 | Works | 2026-12-22 |
| BSL | 10.1.10 | Works | 2026-12-22 |
| Solas | 3.10 | Works | 2026-12-22 |
| Sodium Extra | 0.9.10 | Works | 2026-12-22 |
| FerriteCore | 9.0.0 | Works, also on a server | 2026-12-22 |
| Entity Culling | 1.12.3 | Works from version 0.5.2 on. Before, it hid the monsters that a lantern shows through walls | 2026-12-22 |
| ImmediatelyFast | 1.18.0 | Doesn't start on Minecraft 26.4.1, because it only allows 26.4. Works when that limit is lifted | 2026-12-22 |
| Distant Horizons | 3.4.1 | The same as ImmediatelyFast | 2026-12-22 |

All of these mods together work too. Krypton Reno and ModernFix have no version for Minecraft 26.4 yet. With shader packs, use version 0.5.1 or newer, because older versions don't show the glow around ores.

To lift that limit at your own risk, replace the line `dependencyOverrides = {}` at the end of `config/fml.toml` with this:

```toml
dependencyOverrides = {immediatelyfast = ["-minecraft"], distanthorizons = ["-minecraft"]}
```

## Build gear

Craft a craftsman's bench: copper ingot, string, copper ingot in the first row, and planks, crafting table, planks below. Choose a kind of gear at the top, then put in three materials.

| Gear | Main part | Second part | Binding |
| --- | --- | --- | --- |
| Pickaxe, axe, shovel, sword | head: `copper`, `iron`, `gold`, `diamond` | handle: `wood`, `bamboo`, `bone` | `string`, `leather`, `vine` |
| Helmet, chestplate, leggings, boots | plates: the same metals | lining: `leather`, `wool`, `bamboo` | cords: `string`, `leather`, `vine` |

To swap parts later, put the finished gear in the left slot with the new materials. You get the old ones back, except that any planks return as oak and any wool returns as white.

Gear never breaks. When it's worn out it falls asleep and does nothing until you repair it to a tenth of its durability. Use its main material on an anvil. A vine binding repairs it slowly by itself.

What a spirit does for you grows with its mood:

| Spirit | In a pickaxe, axe or shovel | In a sword | In armor |
| --- | --- | --- | --- |
| Lantern | Nearby ores glow through stone for 3 of every 10 seconds | Monsters you hit glow through walls | Monsters in the dark glow through walls |
| Broom | Drops go straight into your inventory | Drops go straight into your inventory | Some arrows are swept aside |

A furious tool sometimes refuses to work for three seconds. It stops at once when you get hurt.

## Move a spirit into your gear

1. Craft two small shrines: planks, copper ingot, planks in the first row, planks in the middle, and three cobblestones below. Craft a transfer shrine: gold ingot, amethyst shard, gold ingot in the first row, planks in the middle, and three cobblestones below.
2. Place the transfer shrine, with a small shrine two blocks away on each of two opposite sides.
3. Put the spirit on one small shrine and empty gear on the other. Use the small shrine with an empty hand to take an item back.
4. Offer the spirit any food. Each of the first three offerings teaches you one of its wishes: something hot or cold, then water, plants or books, then a block of the metal it loves. It also tells you which metal it hates.
5. Put those things within 3 blocks of the transfer shrine: on the floor level, one below or up to two above. Look at the transfer shrine to see which wishes are fulfilled.
6. Use the transfer shrine with an empty hand. If anything is touched before the flame arrives, nothing happens.

| Fulfilled wishes | Mood | Memories |
| --- | --- | --- |
| 3 | -10 | keeps all |
| 2 | -25 | forgets the oldest third |
| 1 | -50 | forgets the older half |
| 0 | -60 | keeps all, but lands in a potato |

The metal it hates counts as one wish less when it's nearby. A new body of the loved metal gives +10 mood, and one of the hated metal -15. The same goes for swapping the main part on the bench. A spirit in a potato can try again. From the fourth offering on, food gives +5 mood once per Minecraft day.


## Commands

All of them need operator rights, or a world with commands allowed.

| Command | What it does |
| --- | --- |
| `/tsukumogami give <lantern\|broom>` | Gives you the item. Its spirit wakes up when you carry it. |
| `/tsukumogami give <gear> <main part> <second part> <binding> [lantern\|broom]` | Gives you gear made of these materials, with a spirit if you name one. |
| `/tsukumogami inspect` | Shows your spirits' personality, exact mood and memories, and the minutes until the next mischief. |
| `/tsukumogami trigger <prank\|cryptic\|conversation\|chatter\|stare>` | Makes it happen now. A conversation and a stare need two spirits. |

Nothing happens while you are in danger or have a container open, and that includes `trigger`.

## Settings

The settings are in `config/tsukumogami-synced.toml`, inside your Minecraft or server folder. The file appears once you've opened a world. In multiplayer, the server's settings count. You can turn each kind of mischief off and set the minutes between pranks. New prank times apply after the next prank.

`powers` turns off what spirits do for the player, such as glowing ores.

`terror` is for the truly terrifying events. The first one is the stare: all your spirits fall silent, turn uncanny at once and look at you. It strikes by pure chance, about once in 30 hours of carrying at least two spirits. You can change the hours or turn it off.

## Replace the placeholders

Everything marked `PLACEHOLDER` is waiting for human-made art and writing. All paths start in `src/main/resources`.

| What | Where |
| --- | --- |
| Pictures of the items and faces | `assets/tsukumogami/textures/spirit`, see [Draw the spirits](#draw-the-spirits) |
| Spirit lines | `data/tsukumogami/spirit_lines/lantern.json` and `broom.json` |
| Conversations | `data/tsukumogami/spirit_lines/conversations.json` |
| Names a spirit gives itself as a prank | `tsukumogami.prank_name.1` to `.3` in `assets/tsukumogami/lang/en_us.json` |
| Spirit names | `SpiritFactory.java`, in `src/main/java/io/github/halty323/tsukumogami/core` |

A spirit line looks like this:

```json
{ "use": "cryptic", "text": "PLACEHOLDER {place}", "needs": "player_death", "temperament": "vain" }
```

- `use` is when it's said: `chatter`, `cryptic`, `prank` (just after a prank) or `wake` (when the spirit first wakes up), `part` (when a part of its gear was swapped), `woken` (when its worn-out gear is repaired) `grudge` (when it refuses to work), `wish` (after an offering), `moved` (in its new body) or `potato` (when it lands in one).
- `needs` is optional. The line is only said if the spirit remembers a `player_death`, `long_trip`, `first_diamond`, `worn_out`, `neglected`, `part_swapped` (for the metal it hates) or `moved`, and `{place}` becomes the biome where it happened. For `neglected`, use `{days}` instead: the number of days it was left alone.
- `temperament` (`vain`, `patient`, `grumpy`, `playful`) and `quirk` (`afraid_of_the_dark`, `loves_chickens`, `counts_everything`, `hates_rain`) are optional. They keep a line for spirits with that personality.
- `wish` is optional and only for `wish` lines: `hot`, `cold`, `water`, `plants`, `books`, `copper`, `iron` or `gold`.

A conversation has roles and lines. Each line starts with the number of the role that says it, counted from 0:

```json
{
  "roles": [{ "body": "helmet" }, { "body": "boots" }, { "spirit": "broom" }],
  "lines": [[0, "PLACEHOLDER"], [1, "PLACEHOLDER"], [2, "PLACEHOLDER"]]
}
```

A role can ask for a `body` (`lantern`, `broom`, `pickaxe`, `helmet` and so on), a `spirit` (`lantern` or `broom`), both, or nothing. When a player wears three or more pieces with spirits, conversations with three or more roles come first.

You can add as many lines as you like. Keep at least one line per `use` without any conditions, so every spirit always has something to say. The in-game tests check this.

## Draw the spirits

An item is drawn from layers, one on top of the other. For each layer, the game picks one style and one colour at random and saves the choice. The body belongs to the item and the face belongs to the spirit.

| Layer | Belongs to | Frames in its sheet, from left to right |
| --- | --- | --- |
| `body`, `pattern`, `frame` | item | 1 |
| `eyes` | spirit | 9: furious, upset, calm, happy, devoted, blink, uncanny, 2 × scared |
| `mouth` | spirit | 5: 2 that take turns, uncanny, 2 × scared |
| `charm` | spirit | 2 |
| `wisp` | spirit | 7: 4 for the flame, uncanny, 2 × scared |

`frame` is the lantern's wooden caps or the broom's handle. On tools, `body` is the handle, `pattern` the head and `frame` the binding. On armor they are the plates, the lining and the cords. Parts of gear take the colour of their material, from `tsukumogami/gear_materials.json`. Each style is one PNG sheet with two rows of 16×16 frames:

- **Upper row:** draw it in grey. The game colours it.
- **Lower row:** keeps the colours you draw. Use it for teeth or the white of the eyes, or leave it empty.

So an `eyes` sheet is 144×32 pixels, and a `body` sheet is 16×32.

The uncanny frame shows for six seconds when a spirit says a cryptic line or hisses like a creeper. The item goes dark and nothing moves. All other spirits you carry get the scared frames meanwhile.

Item sheets are in `spirit/lantern`, `spirit/broom`, `spirit/pickaxe` and so on. All items share the faces in `spirit/face`. Draw faces where they fit the lantern. `move_face` shifts them for the other items, in pixels to the right and down.

To add a style, put its sheet in the layer's folder and add its name in `assets/tsukumogami/spirit_looks.json`. Colours are in the same file. A layer with `one_picture_per_body` needs one sheet for each body style, such as `bands_round.png` and `bands_tall.png`. The style `none` draws nothing. `./gradlew build` tells you if a sheet is missing or has the wrong size.

### Worn armor

Each armor style also needs a picture for when somebody wears it, 64×32 pixels and laid out like Minecraft's own armor. Draw it in grey. They are in `assets/tsukumogami/textures/entity/equipment`, in `humanoid/spirit/<piece>/<layer>`, or `humanoid_leggings/spirit/leggings/<layer>` for leggings. Baby zombies all share `humanoid_baby/spirit/plates.png`.

Worn eyes are copied from the `eyes` sheets. After changing those, run `python3 tools/textures/draw_gear.py eyes`. It needs Python and Pillow. Without `eyes`, the script draws all stand-in pictures of the gear again and overwrites yours.

Items in existing worlds keep their look when you add styles. If you remove a style, items that had it show the first one in the list.

## Work on the code

Open this folder in IntelliJ IDEA and wait until Gradle finishes. The first time takes a few minutes, because it downloads and prepares Minecraft. Then start the `Client` run configuration.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Runs the quick rule tests and puts the mod in `build/libs` |
| `./gradlew runGameTestServer` | Runs the tests that need a running game |
| `./gradlew runClient` | Starts Minecraft with the mod |

- `core` holds the rules, such as mood, timing and choosing lines. It doesn't use any Minecraft code.
- `game` connects those rules to Minecraft.
- `client` draws the spirit items.
- `src/gametest` holds the tests that run inside the game. They aren't part of the jar.
- `src/compat` and `tools/compat` check the mod together with other mods, see below. They aren't part of the jar either.

### Check it with other mods

This builds a test scene in the real game, takes the same 23 pictures with any set of mods, and lists the errors. It needs Linux, `xvfb`, `xdotool`, Python with Pillow, and Mesa's software Vulkan driver. No graphics card is needed.

1. Set `COMPAT_HOME` to an empty folder, and install the NeoForge client into its `client` folder: `java -jar neoforge-26.4.1.5-beta-installer.jar --installClient $COMPAT_HOME/client`. The installer wants a `launcher_profiles.json` there with `{"profiles":{}}`.
2. Run `python3 tools/compat/fetch.py`, then `curl --parallel --create-dirs -K /tmp/fetch.cfg`. This downloads the rest of the game.
3. Put the other mods in `$COMPAT_HOME/mods` and shader packs in `$COMPAT_HOME/shaders`.
4. Run `./gradlew build compatJar` and `python3 tools/compat/scene.py > pictures.scene`.
5. Take the reference pictures with `python3 tools/compat/run.py reference pictures.scene`, then the others, for example with `python3 tools/compat/run.py sodium pictures.scene --mods sodium.jar`.
6. `python3 tools/compat/compare.py reference sodium` shows how much each picture differs. Dropped items and particles always differ a little.

`scene.py speed` compares the frame times of our gear with Minecraft's iron gear. `scene.py world` builds a world to walk through on a computer with a graphics card.
