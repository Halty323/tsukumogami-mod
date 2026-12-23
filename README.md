# Tsukumogami

A Minecraft mod where old objects have spirits. For Minecraft 26.4.1 with NeoForge 26.4.1.5-beta.

Milestone 1, "Living spirits", has an old lantern and an old broom. Their spirits talk, remember what happens to you, chat with each other and prank you once or twice per real hour. Every item has its own body, and every spirit has its own moving face, which shows its mood.

Milestone 2, "Tools and armor", lets you build tools and armor from parts, learn what a spirit wishes for, and move it into your gear.

Milestone 3, "Rarities, rituals and upgrades", lets your gear grow from Common to Legendary through four rituals. A machine that its spirit shows you in a dream builds clockwork upgrades into it.

## Play it

1. Run the [NeoForge installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.4.1.5-beta/neoforge-26.4.1.5-beta-installer.jar) and choose "Install client".
2. Put `tsukumogami-0.6.0.jar` in the `mods` folder inside your Minecraft folder. On Windows, that folder is `%appdata%\.minecraft\mods`. Create it if it doesn't exist.
3. Start the NeoForge profile in the Minecraft launcher.
4. Create a world with commands allowed, and run `/tsukumogami give lantern` and `/tsukumogami give broom`. They are also in the creative inventory under "Tools & Utilities". You can't find or craft them yet.
5. For a talking suit, run `/tsukumogami give helmet gold wool string lantern`, and the same for `chestplate`, `leggings` and `boots`. Put it on and run `/tsukumogami trigger conversation`.

## Works with

These were checked together with version 0.6.0 on Minecraft 26.4.1. The checks ran without a graphics card, so they say little about speed.

| Mod or shader pack | Version | Result | Checked |
| --- | --- | --- | --- |
| Sodium | 0.9.4 | Works | 2026-12-23 |
| Lithium | 0.27.1 | Works, also on a server | 2026-12-23 |
| Iris | 1.12.5 | Works. Without a shader pack, Iris itself makes the sky too bright under water | 2026-12-23 |
| Complementary Reimagined | r5.10.1 | Works | 2026-12-23 |
| BSL | 10.1.10 | Works | 2026-12-23 |
| Solas | 3.10 | Works | 2026-12-23 |
| Sodium Extra | 0.9.10 | Works | 2026-12-23 |
| FerriteCore | 9.0.0 | Works, also on a server | 2026-12-23 |
| Entity Culling | 1.12.3 | Works. Before version 0.5.2, it hid the monsters that a lantern shows through walls | 2026-12-23 |
| ImmediatelyFast | 1.18.0 | Doesn't start on Minecraft 26.4.1, because it only allows 26.4. Works when that limit is lifted | 2026-12-23 |
| Distant Horizons | 3.4.1 | The same as ImmediatelyFast | 2026-12-23 |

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

## Grow your gear

Handmade gear with a spirit grows while you use it. The rarity belongs to the item, so it stays when the spirit moves out.

| Rarity | Room for upgrades | Until its next ritual | Its spirit has to be | Next ritual |
| --- | --- | --- | --- | --- |
| Common | 1 | 15 minutes of use | calm | Thanks |
| Uncommon | 2 | 30 minutes | calm | Waterfall |
| Rare | 3 | 60 minutes | happy | The place it remembers |
| Epic | 4 | 90 minutes | happy | The hundred tales |
| Legendary | 5 | | | |

Tools count the time while they break blocks or hit something, and armor while you walk around in it. The tooltip shows how far it is.

1. When the gear is ready, its spirit tells you. Put it on a small shrine and use paper on it. You draw a fortune, and the ritual flies into your old notebook. The notebook comes with your first fortune or dream. Three sheets of paper and a string make a new one.
2. Open the notebook with N. It says exactly what to do, with the numbers for your gear.
3. Hold the ritual. If it fails, you lose nothing and can try again.

| Ritual | What to do |
| --- | --- |
| Thanks | Put tofu right beside the small shrine with the gear, and lay the three materials it's made of on the tofu, in the right order. The materials are used up. Four seeds and a bucket of water make four tofu. |
| Waterfall | Hold or wear the gear under falling water for 20 seconds, at the right time of day. The water has to fall 4 to 8 blocks. A bucket on a cliff is enough. |
| The place it remembers | Put the gear on a small shrine where something happened to you both, such as the place where you died. Stay beside it for 15 seconds. The notebook shows the way. Friends can come along. |
| The hundred tales | At night, light 7 to 13 candles around the small shrine and put them out one by one with an empty hand. Each one gets a tale. The last one is up to you. Friends can put out candles too. |

## Upgrade your gear

1. Put the gear on a small shrine within 4 blocks of your bed and sleep. You dream of the machine that can upgrade it. Every spirit has its own.
2. Craft an upgrading core: planks, wooden gear, planks in the first and third row, and coil spring, iron ingot, coil spring in the middle. A plank between four sticks makes two wooden gears, and three copper ingots make two coil springs.
3. Lay the gear on the core. You see where each block goes. Hold "use" on the core with an empty hand to build with the blocks you carry.
4. When the clockwork turns, use an upgrade on the core. It takes four seconds.
5. To take the last upgrade out again, sneak and use the core with an empty hand. You get it back.

The same upgrade again makes it stronger. Upgrades rest while no spirit is awake in the gear.

| Upgrade | For | Level 1 / 2 / 3 |
| --- | --- | --- |
| Spring Hammer | pickaxe | Breaks 3×3 blocks, 4×4 in Rare and Epic gear, 5×5 in Legendary gear, and 1 / 2 / 3 deep. One blow never wears the pickaxe out by more than 9 blocks |
| Clockwork Saw | axe | Fells trees of up to 16 / 48 / 128 logs |
| Drill | shovel | Digs 2 / 4 / 7 blocks further |
| Lightning Coil | sword | Hits jump to 1 / 2 / 3 more monsters with 30 / 40 / 50% of the damage |
| Clockwork Eye | helmet | Zoom, 3 / 3 / 8 times nearer. Level 2 sees in the dark, level 3 shows health |
| Steam Heart | chestplate | Blasts attackers away, ready again after 10 / 7 / 4 seconds |
| Pistons | leggings | Sneak and jump 3 / 5 / 7 blocks high |
| Wind-up Dash | boots | Dash 4 / 6 / 8 blocks, ready again after 3 seconds |
| Spirit Lens | all | Makes the spirit's power 1 / 2 levels stronger |
| Oil Can | all | 25 / 45 / 60% less wear |
| Extending Arm | tools | Reaches 1 / 2 / 3 blocks further |
| Flywheel | tools | Up to 15 / 30 / 45% faster while you work without a pause |
| Gyroscope | armor | Takes away 10 / 20 / 30% of every knockback |
| Tea Server | armor | Brings tea after a fight, which heals 2 hearts, every 120 / 90 / 60 seconds |

Sneak to break only one block with a spring hammer, saw or drill. The recipes appear in the recipe book.

## Keys

You can change them under Controls, in the group "Tsukumogami".

| Key | What it does |
| --- | --- |
| N | Opens the old notebook |
| V | Zooms with the clockwork eye |
| B | Dashes with the wind-up dash |

## Commands

All of them need operator rights, or a world with commands allowed.

| Command | What it does |
| --- | --- |
| `/tsukumogami give <lantern\|broom>` | Gives you the item. Its spirit wakes up when you carry it. |
| `/tsukumogami give <gear> <main part> <second part> <binding> [lantern\|broom]` | Gives you gear made of these materials, with a spirit if you name one. |
| `/tsukumogami inspect` | Shows your spirits' personality, exact mood and memories, and the minutes until the next mischief. |
| `/tsukumogami grow <minutes>` | Adds minutes of use to the gear in your hand. |
| `/tsukumogami mood <-100 to 100>` | Sets the mood of its spirit. |
| `/tsukumogami rarity <common\|uncommon\|rare\|epic\|legendary>` | Sets its rarity. |
| `/tsukumogami dream` | Shows you the dream of its upgrading machine now. |
| `/tsukumogami trigger <prank\|cryptic\|conversation\|chatter\|stare>` | Makes it happen now. A conversation and a stare need two spirits. |

Nothing happens while you are in danger or have a container open, and that includes `trigger`.

## Settings

The settings are in `config/tsukumogami-synced.toml`, inside your Minecraft or server folder. The file appears once you've opened a world. In multiplayer, the server's settings count. You can turn each kind of mischief off and set the minutes between pranks. New prank times apply after the next prank.

`powers` turns off what spirits do for the player, such as glowing ores. `upgrades` turns off single upgrades. They stay in the gear, but do nothing.

`terror` is for the truly terrifying events. The first one is the stare: all your spirits fall silent, turn uncanny at once and look at you. It strikes by pure chance, about once in 30 hours of carrying at least two spirits. You can change the hours or turn it off.

## Replace the stand-ins

Every picture and every line in this list was generated and only fills the gap until the human-made art and writing for the release. Files with stand-in lines say `"stand_in": true` at the top. The mod ignores that entry, so take it out when a file is finished, and search for it to see what is left. All paths start in `src/main/resources`.

| What | Where |
| --- | --- |
| Pictures of the items and faces | `assets/tsukumogami/textures/spirit`, see [Draw the spirits](#draw-the-spirits) |
| Spirit lines | `data/tsukumogami/spirit_lines`, one file for each kind of spirit |
| Conversations | `data/tsukumogami/spirit_lines/conversations.json` |
| Fortunes, three for each ritual | `data/tsukumogami/fortunes` |
| Pictures of upgrades, gears and springs, the notebook | `assets/tsukumogami/textures/item` |
| Pictures of the upgrading core and tofu | `assets/tsukumogami/textures/block` |
| Notebook page, tea cup, flying light | `assets/tsukumogami/textures/gui` |
| Names a spirit gives itself as a prank | `tsukumogami.prank_name.1` to `.10` in `assets/tsukumogami/lang/en_us.json`. This file can't hold a `stand_in` entry |
| Spirit names | `tsukumogami/spirit_names.json`, a list for each kind of spirit |

The scripts in `tools/textures` drew the pictures of milestones 3 and 4. Paint over the pictures, and don't run the scripts again.

A spirit line looks like this:

```json
{ "use": "cryptic", "text": "You still smell of {place}.", "needs": "player_death", "temperament": "vain" }
```

- `use` is when it's said: `chatter`, `cryptic`, `prank` (just after a prank) or `wake` (when the spirit first wakes up), `part` (when a part of its gear was swapped), `woken` (when its worn-out gear is repaired) `grudge` (when it refuses to work), `wish` (after an offering), `moved` (in its new body) or `potato` (when it lands in one). These came with milestone 3:
  - `ready`: when its gear can grow. The game then says plainly what to do, so the line doesn't have to.
  - `grew`: after a ritual.
  - `remember`: three times at the place it remembers. Only lines whose `needs` fits what happened there are said, or lines without `needs`.
  - `tale`: one for each candle of the hundred tales. The longest evening has 13, so keep at least 13 for each spirit without any conditions.
  - `dream`: during the dream of its machine.
  - `upgraded`: after the first, second and third upgrade in its gear.
  - `too_many_gears`: after the fourth and fifth.
  - `tea`: when it brings tea.

  These came with milestone 4:
  - `meal`: after you ate something, from a spirit that eats everything.
  - `call`: when you call it.
  - `silly`: when a playful spirit does something four times as well as usual.
- `needs` is optional. The line is only said if the spirit remembers a `player_death`, `long_trip`, `first_diamond`, `worn_out`, `neglected`, `part_swapped` (for the metal it hates) or `moved`, and `{place}` becomes the biome where it happened. For `neglected`, use `{days}` instead: the number of days it was left alone.
- `temperament` (`vain`, `patient`, `grumpy`, `playful`) and `quirk` (`afraid_of_the_dark`, `loves_chickens`, `counts_everything`, `hates_rain`, `thinks_its_a_cat`, `hoards_shiny_things`, `eats_everything`, `sleepwalks`) are optional. They keep a line for spirits with that personality.
- `wish` is optional and only for `wish` lines: `hot`, `cold`, `water`, `plants`, `books`, `copper`, `iron` or `gold`.

A conversation has roles and lines. Each line starts with the number of the role that says it, counted from 0:

```json
{
  "roles": [{ "body": "helmet" }, { "body": "boots" }, { "spirit": "broom" }],
  "lines": [[0, "I see everything from up here."], [1, "I step in everything from down here."], [2, "And who cleans it up?"]]
}
```

A role can ask for a `body` (`lantern`, `broom`, `pickaxe`, `helmet` and so on), a `spirit` (`lantern`, `broom`, `umbrella`, `mirror`, `lute` or `sandals`), both, or nothing. When a player wears three or more pieces with spirits, conversations with three or more roles come first.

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

## Change the machines

What the upgrading machines look like is in `src/main/resources/tsukumogami/machine_looks.json`. Every spirit picks one theme and one shape, and then one block for each part.

- A theme lists the blocks to choose from for each part. Write them like in a command, for example `minecraft:lantern[hanging=true]`. `minecraft:air` leaves the place empty.
- A shape shows each layer from above, starting with the one on the ground. The first row is the back of the machine. `C` is the core, `.` is empty, and the letters are the parts: `P` pillar, `W` wall, `B` beam, `R` roof, `L` light, `H` hanging light, `O` ornament, `T` topping. Left and right have to be the same.

When you add a theme, a shape or a block, only the spirits that now prefer it get another machine. All others keep theirs. When you remove one, the spirits that had it take another. Then their finished machines have to be rebuilt, but no gear or upgrade is lost. `./gradlew build` tells you if something is wrong with the file.

## Add an upgrade

1. Add it to `core/Upgrade.java`, with the gear it fits and its number for each level. The game then makes the item, its place in the creative inventory and its switch in the settings by itself.
2. Draw `textures/item/<name>.png`, and copy the two small files of another upgrade: `items/<name>.json` and `models/item/<name>.json`. All three are in `assets/tsukumogami`.
3. Write its name `item.tsukumogami.<name>` and its two lines `tsukumogami.upgrade.<name>.1` and `.2` in `lang/en_us.json`. `%1$s`, `%2$s` and `%3$s` become the numbers of its levels.
4. Copy the recipe of another upgrade in `data/tsukumogami/recipe`, and the file with the same name in `data/tsukumogami/advancement/recipes`. That one shows the recipe in the recipe book.
5. Let it do something in `game/upgrade/ToolUpgrades.java` or `ArmorUpgrades.java`. `UpgradeItems.activeAmount(stack, Upgrade.YOURS)` gives its number, or 0 while it rests or is switched off.

`./gradlew build` and `./gradlew runGameTestServer` tell you if a file is missing.

## Work on the code

Open this folder in IntelliJ IDEA and wait until Gradle finishes. The first time takes a few minutes, because it downloads and prepares Minecraft. Then start the `Client` run configuration.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Runs the quick rule tests and puts the mod in `build/libs` |
| `./gradlew runGameTestServer` | Runs the tests that need a running game. Add `-Pgametests='hammer.*'` to run only those with such names |
| `./gradlew runClient` | Starts Minecraft with the mod |

- `core` holds the rules, such as mood, timing and choosing lines. It doesn't use any Minecraft code.
- `game` connects those rules to Minecraft.
- `client` draws the spirit items.
- `src/gametest` holds the tests that run inside the game. They aren't part of the jar.
- `src/compat` and `tools/compat` check the mod together with other mods, see below. They aren't part of the jar either.

### Check it with other mods

This builds a test scene in the real game, takes the same 31 pictures with any set of mods, and lists the errors. It needs Linux, `xvfb`, `xdotool`, Python with Pillow, and Mesa's software Vulkan driver. No graphics card is needed.

1. Set `COMPAT_HOME` to an empty folder, and install the NeoForge client into its `client` folder: `java -jar neoforge-26.4.1.5-beta-installer.jar --installClient $COMPAT_HOME/client`. The installer wants a `launcher_profiles.json` there with `{"profiles":{}}`.
2. Run `python3 tools/compat/fetch.py`, then `curl --parallel --create-dirs -K /tmp/fetch.cfg`. This downloads the rest of the game.
3. Put the other mods in `$COMPAT_HOME/mods` and shader packs in `$COMPAT_HOME/shaders`.
4. Run `./gradlew build compatJar` and `python3 tools/compat/scene.py > pictures.scene`.
5. Take the reference pictures with `python3 tools/compat/run.py reference pictures.scene`, then the others, for example with `python3 tools/compat/run.py sodium pictures.scene --mods sodium.jar`.
6. `python3 tools/compat/compare.py reference sodium` shows how much each picture differs. Dropped items and particles always differ a little.

Add `--chat` to show the chat in the pictures, and `--gui 3` for a bigger interface. You can also write your own scenes. The commands are explained in `src/compat/java/io/github/halty323/tsukumogami/compat/Scene.java`. For example, `film dream 60` takes a picture of each of the next 60 ticks, `press n` presses a key, and `hold v` keeps it down until `release v`. With `follow` at the end, the game goes on with the lines that you add to the file while it runs. `--world <folder>` opens a copy of an existing world.

`scene.py speed` compares the frame times of our gear with Minecraft's iron gear. `scene.py world` builds a world to walk through on a computer with a graphics card.
