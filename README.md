# Tsukumogami

A Minecraft mod where old objects have spirits. For Minecraft 26.4.1 with NeoForge 26.4.1.5-beta.

Milestone 1, "Living spirits", has an old lantern and an old broom. Their spirits talk, remember what happens to you, chat with each other and prank you once or twice per real hour. Every item has its own body, and every spirit has its own moving face, which shows its mood.

Milestone 2, "Tools and armor", lets you build tools and armor from parts, learn what a spirit wishes for, and move it into your gear.

Milestone 3, "Rarities, rituals and upgrades", lets your gear grow from Common to Legendary through four rituals. A machine that its spirit shows you in a dream builds clockwork upgrades into it.

Milestone 4, "Spirit powers, ruins and duets", has six kinds of spirits with strong powers that come when you call them. You find them in abandoned farmhouses. The notebook became a living book, and spirits become friends or rivals.

Milestone 5, "Spirit machines", has a big furnace and a pounder for everybody. Spirits take a seat in your base: they sort your chests, run farms and copy your diamonds. What the mirror copies is cursed, until you beat your own reflection.

Milestone 6, "Don't turn around", adds one more very rare scare. It works best if you don't know more about it.

Version 0.12.0 hides something new. The game never tells you what it is or how to find it. There are hints in the abandoned farmhouses, and your spirits know more than they say. If you give up, read the [spoiler](#spoiler-what-is-hidden).

## Play it

1. Run the [NeoForge installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.4.1.5-beta/neoforge-26.4.1.5-beta-installer.jar) and choose "Install client".
2. Put `tsukumogami-0.12.1.jar` in the `mods` folder inside your Minecraft folder. On Windows, that folder is `%appdata%\.minecraft\mods`. Create it if it doesn't exist.
3. Start the NeoForge profile in the Minecraft launcher.
4. Create a world and look for an abandoned farmhouse. After your first night, the old notebook lies in your things. Its first page shows the way.
5. To try things without searching, allow commands and run `/tsukumogami give lantern`. The six old things are also in the creative inventory under "Tools & Utilities". For a talking suit, run `/tsukumogami give helmet gold wool string lantern`, and the same for `chestplate`, `leggings` and `boots`. Put it on and run `/tsukumogami trigger conversation`.

## Works with

These were checked together with version 0.6.0 on Minecraft 26.4.1. Versions since 0.9.0 have not been checked with them yet. The checks ran without a graphics card, so they say little about speed.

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

The machines were tried together with these tech and magic mods, all for Minecraft 26.4:

| Mod | Version | What was tried | Checked |
| --- | --- | --- | --- |
| Applied Energistics 2 | 26.4.1-alpha | Its buses fill and empty the tatara and the pounder. The pounder makes its certus quartz dust | 2026-12-23 |
| Occultism | 1.272.1 | The pounder makes its silver dust, the dust smelts into its ingot, and its chalk takes our gold dust. Its library magicparticleslib 1.11.2 has a shader that doesn't compile on Minecraft 26.4.1, so the game only starts with a repaired copy | 2026-12-23 |
| JEI | 32.5.0.18 | Shows what the pounder does | 2026-12-23 |

Dusts, raw metals and ores have the names that all mods share, such as `c:dusts/iron`. So the metals of other mods work in the pounder without any setup.

## Build gear

Craft a craftsman's bench: copper ingot, string, copper ingot in the first row, and planks, crafting table, planks below. Choose a kind of gear at the top, then put in three materials.

| Gear | Main part | Second part | Binding |
| --- | --- | --- | --- |
| Pickaxe, axe, shovel, sword | head: `copper`, `iron`, `gold`, `diamond` | handle: `wood`, `bamboo`, `bone` | `string`, `leather`, `vine` |
| Helmet, chestplate, leggings, boots | plates: the same metals | lining: `leather`, `wool`, `bamboo` | cords: `string`, `leather`, `vine` |

To swap parts later, put the finished gear in the left slot with the new materials. You get the old ones back, except that any planks return as oak and any wool returns as white.

Gear never breaks. When it's worn out it falls asleep and does nothing until you repair it to a tenth of its durability. Use its main material on an anvil. A vine binding repairs it slowly by itself.

A furious tool sometimes refuses to work for three seconds. It stops at once when you get hurt.

## What spirits do for you

Every spirit has a talent, which depends on the gear it's in. It has five levels: a furious or upset spirit has level 1, a calm one level 2 and a happy or devoted one level 3. A Spirit Lens adds one or two. The numbers here are for level 1 / 3 / 5, and for armor they count for each piece.

| Spirit | In a pickaxe, axe or shovel | In a sword | In armor |
| --- | --- | --- | --- |
| Lantern | Smelts ores. 50 / 100 / 100% give a second ingot and 0 / 25 / 75% a third | Soul fire: 7 / 13 / 20 damage a second. It jumps to 2 / 4 / 6 others | 35 / 75 / 100% less damage from fire, and attackers burn |
| Broom | An ore brings up to 16 / 64 / 128 blocks of its vein | Every third hit sweeps all away with 120 / 210 / 300% of its damage | 6 / 12 / 18% faster, and 4 / 9 / 15% of all hits miss |
| Umbrella | Lava, water and gravel stay put, 2 / 4 / 6 blocks around | Hold "use" to block. Then the next hit does 150 / 300 / 450% more | Swallows a hit every 20 / 10 / 6 seconds. Two pieces glide |
| Mirror | 40 / 80 / 100% of all ores drop everything twice | Every hit happens again with 80 / 120 / 150% of its damage | Throws 20 / 40 / 60% of all damage back |
| Lute | 3 / 7 / 11 times the experience from ores | 12 / 25 / 40% chance that a monster fights for you for 15 seconds. 3 / 7 / 11 times the experience from monsters | Monsters near you are 8 / 15 / 20% slower |
| Sandals | Sneak and use: it flies ahead and breaks 10 / 24 / 40 blocks | Strike from 6 / 8 / 10 blocks away, from behind, for four times the damage | Saves you from a deadly hit, every 8 / 4 / 2 minutes |

Lanterns in tools still make ores glow through stone, and in swords and armor they show monsters through walls. Brooms in tools and swords still put drops into your inventory.

The temperament changes how strong a talent is:

| Temperament | What it does |
| --- | --- |
| Grumpy | Up to twice as strong when you're hurt |
| Vain | Stronger with each kill or ore, until you get hurt |
| Patient | Four times as strong after 10 seconds of rest |
| Playful | One time in eight, four times as strong |

Talents that work all the time are 30% stronger with a patient or playful spirit. Each spirit also has a quirk with a small extra, such as creepers that flee from one that thinks it's a cat. The tooltip shows all of it.

### Call a spirit

Press R. The spirit in your hand comes out and does something big. If your hand has none, your armor answers: first the chestplate, then the helmet, the leggings and the boots. Afterwards that kind of spirit rests for 90 seconds. The ring beside the hotbar shows how long.

| Spirit | What it does, at level 1 / 3 / 5 |
| --- | --- |
| Lantern | 8 / 14 / 20 soul flames hunt monsters |
| Broom | You fly for 10 / 16 / 25 seconds |
| Umbrella | Lightning strikes 8 / 14 / 20 times |
| Mirror | Your reflection fights for 15 / 22 / 30 seconds |
| Lute | Monsters dance for 5 / 7 / 10 seconds |
| Sandals | They carry you to a marked place, up to 500 / 2,500 / any number of blocks away. The first call marks it, and sneaking marks a new one. Call again within 30 seconds to go back |

### Friends, rivals and duets

Two spirits get closer while they're awake, you hold or wear both, and you're busy. After 30 minutes they're acquainted, after 90 friends, and after 300 inseparable. Some pairs become rivals instead: they insult each other and keep score, and both are 15% stronger.

Hold R for a second, and two friends do a duet. The spirit in your hand picks its best friend. If it has none, the two best friends in your armor do it. Then all duets rest for 4 minutes. Every pair of two kinds has its own, 15 in all:

| Duet | Spirits | What happens |
| --- | --- | --- |
| Firestorm | Lantern and broom | A burning whirlwind goes where you look. It pulls monsters in, for 10 seconds. |
| The Fox's Wedding | Lantern and umbrella | Rain out of a clear sky. For 20 seconds, a procession of lanterns heals you and burns every monster it meets. |
| Hall of Flames | Lantern and mirror | A beam of light jumps from monster to monster, 12 times. |
| Summer Festival | Lantern and lute | Monsters dance around you for 8 seconds. Then they go up as fireworks. |
| Will-o'-the-Wisp | Lantern and sandals | For 12 seconds you run three times as fast and leave soul fire behind. Nothing can hurt you. |
| Typhoon | Broom and umbrella | Every monster within 16 blocks goes up 20 blocks. Then the wind lets go. |
| Flying Squad | Broom and mirror | You fly for 20 seconds, and two reflections on brooms attack from the air. |
| Big Cleaning | Broom and lute | For 20 seconds, monsters bring you everything that lies around within 32 blocks. What is left comes at the end. |
| Express Delivery | Broom and sandals | One jump to where you look, up to 200 blocks, with a crash that hurts everyone but you. |
| House of Mirrors | Umbrella and mirror | For 10 seconds, a dome throws every hit and every arrow back, three times as hard. |
| Thunder Drums | Umbrella and lute | For 12 seconds, each of your hits calls lightning on up to 6 monsters. |
| Falling Star | Umbrella and sandals | 40 blocks up, 3 seconds to aim, and down you go. You need room above you. |
| Choir | Mirror and lute | For 12 seconds, every monster within 12 blocks has to fight its own reflection. |
| Everywhere at Once | Mirror and sandals | Within 2 seconds, you strike every monster within 16 blocks from behind. |
| Marching Band | Lute and sandals | For 15 seconds, monsters march behind you in a line. Also off a cliff, or into lava. |

Two friends of the same kind can't do a duet. Instead, calls of one are two levels higher while you carry the other.

## Find old things

Abandoned farms are in plains, forests, taigas and other lands where rice and wood grow. On average, there's one about every 400 blocks. Each has a farmhouse with a yard, and two old things that wait for somebody. They sit still while you look at them. Pick one up, and its spirit wakes up.

In about one of eight farmhouses, light burns and the table is set. You may take one thing from there.

In the chests you find letters, diaries and drawings. The book collects them.

## The living book

After your first night, an old notebook lies in your things. Open it with N, or hold it and use it. It explains everything in plain words, chapter by chapter, and new chapters open when you get there. It never keeps help from you, but it has opinions, and it gets friendlier the more you do and find. If you lose it, it comes back the next morning.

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

1. When the gear is ready, its spirit tells you. Put it on a small shrine and use paper on it. You draw a fortune, and the ritual flies into your old notebook. 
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

## Two big machines

The chapter "Machines" in the living book shows how to build them. Put the core down, and you see where each block goes. Hold "use" on it with an empty hand to build with the blocks you carry. For hoppers and pipes, the core is the whole machine.

| Machine | What it does | How fast |
| --- | --- | --- |
| Tatara, a clay furnace with bellows | Everything a furnace can smelt, 8 things at once. Charcoal lasts twice as long | As fast as 16 furnaces. After three minutes it's hot and twice as fast. Jump on the bellows for another twice as fast |
| Pounder, a hammer that water lifts | Two dusts from each raw metal, and twice as much from ores that you dug with Silk Touch. Also gravel, sand, bone meal, flour and more | 8 things every two seconds |

While a tatara is as hot as it gets, 1 iron dust in 64 becomes a lump of jewel steel. Four lumps make an ingot, a metal for gear that's better than diamond. There's also a sure way to make it, but nobody alive knows it. Until there is somebody who does, only `/tsukumogami knowledge jewel_steel` teaches it.

## Spirits at work

On a **yorishiro**, a spirit works while you do something else. Work makes it as happy as being carried. A **shimenawa**, the rope, says how far its place goes: up to 48 blocks in each direction and 24 up. An **ema** is a plaque with a sentence on it. You choose the words: what to do, with which things, and when. Every combination that the screen offers works.

| Spirit | What it can do |
| --- | --- |
| Every spirit | Its paper cranes bring things to a chest or a machine and take them away. Its paper people break, place and use blocks |
| Broom | Gives each item its own chest, and sweeps up what lies around |
| Lantern | Lures monsters that you've met, and its paper fox hunts them |
| Umbrella | Lets it rain, so that plants grow 3 to 6 times as fast, and harvests what's ripe |
| Lute | Makes furnaces, brewing stands, the tatara and the pounder run 1.5 to 3 times as fast, and raises animals |
| Sandals | Send things to the second sandal, on a yorishiro anywhere else, also in another dimension. Hold the pair, sneak and use it on a yorishiro to leave the second one there |
| Mirror | Copies things, for a price |

Up to 3 spirits share a place, each on its own yorishiro inside the same rope. They still play pranks there, but only funny ones, and they never touch your things.

Everything in a place happens in the name of the player who seated the first spirit. On land that a mod or the spawn protection keeps this player from using, spirits don't open chests, and paper people don't touch blocks.

### Copies and the reflection

A copy costs twice what the thing is worth, paid with other things, and at most half of it with one kind of thing. Dear things also want creatures that die inside the rope.

| Worth as much as | Different kinds of creatures | What comes out |
| --- | --- | --- |
| Stone, wood, coal, iron | none | An ordinary thing |
| Gold, emerald | 1 | The same, but 1 in 4 grows legs and runs away |
| Diamond | 3 | Cursed |
| Netherite ingot | 5 | Cursed |
| Elytra, nether star | 7, from at least 2 dimensions | Cursed |

A cursed sword works, but something in it repeats what your spirits say. Cursed things that stack wait behind the glass. To lift a curse for good, use the thing on the mirror and beat your own reflection. The dearer the thing, the harder the fight. If you lose, nobody dies, nothing is lost, and you can try again.

## Keys

You can change them under Controls, in the group "Tsukumogami".

| Key | What it does |
| --- | --- |
| N | Opens the old notebook |
| V | Zooms with the clockwork eye |
| B | Dashes with the wind-up dash |
| R | Calls a spirit. Hold it for a second for a duet |

## Commands

All of them need operator rights, or a world with commands allowed.

| Command | What it does |
| --- | --- |
| `/tsukumogami give <spirit> [temperament] [quirk]` | Gives you an old thing: `lantern`, `broom`, `umbrella`, `mirror`, `lute` or `sandals`. Its spirit wakes up when you carry it. |
| `/tsukumogami give <gear> <main part> <second part> <binding> [spirit] [temperament] [quirk]` | Gives you gear made of these materials, with a spirit if you name one. |
| `/tsukumogami inspect` | Shows your spirits' personality, exact mood and memories, and the minutes until the next mischief. |
| `/tsukumogami grow <minutes>` | Adds minutes of use to the gear in your hand. |
| `/tsukumogami mood <-100 to 100>` | Sets the mood of its spirit. |
| `/tsukumogami rarity <common\|uncommon\|rare\|epic\|legendary>` | Sets its rarity. |
| `/tsukumogami call` | Calls the spirit, even if it still rests. |
| `/tsukumogami befriend` | Makes the spirits that you hold and wear friends. |
| `/tsukumogami rival` | Makes them rivals. |
| `/tsukumogami duet` | Starts a duet, even if they still rest. |
| `/tsukumogami friendship <stranger\|tolerated\|companion\|friend\|family>` | Sets how much the living book likes you. |
| `/tsukumogami dream` | Shows you the dream of its upgrading machine now. |
| `/tsukumogami knowledge <lucky_jewel_steel\|jewel_steel>` | Teaches you what you usually find out by luck, or not at all yet. |
| `/tsukumogami trigger <prank\|cryptic\|conversation\|chatter\|stare>` | Makes it happen now. A conversation and a stare need two spirits. |
| `/tsukumogami trigger follower` | Starts the other terrifying event now. If it can't happen where you are, it says what is missing. |
| `/tsukumogami trigger <round\|head\|procession\|rhythm\|nose\|reading>` | A prank of a spirit on a yorishiro. It has to sit within 24 blocks, with a rope around it. |

Nothing happens while you are in danger or have a container open, and that includes `trigger`.

## Settings

The settings are in `config/tsukumogami-synced.toml`, inside your Minecraft or server folder. The file appears once you've opened a world. In multiplayer, the server's settings count. You can turn each kind of mischief off and set the minutes between pranks. New prank times apply after the next prank.

`powers` turns off what spirits do for the player, one switch for each kind of spirit, one for calls, one for duets, and some for smaller things such as glowing ores. `strength` makes all talents and calls weaker or stronger, from a quarter to twice as strong. `upgrades` turns off single upgrades. They stay in the gear, but do nothing.

`machines` is for everything from milestone 5:

- `tatara` and `pounder` can be switched off or made faster. What is inside them stays.
- `preferred_mods` says whose dust comes out of the pounder when more than one mod has it.
- `places` has the size of a rope, the number of cranes, the pranks and the price of copies. Under `work`, every action on an ema has its own switch, and under `duel`, you can skip the cutscene, make the reflection weaker, or do without the fight. Then a curse goes away after one day.

`terror` is for the truly terrifying events. They strike by pure chance, about once in 30 hours of play. You can change the hours with `average_hours`, or turn all of them off with `enabled`. There are two so far:

- The stare: all your spirits fall silent, turn uncanny at once and look at you. It needs at least two spirits.
- The follower. This one is better if you don't read about it first. It needs only one spirit, and waits up to an hour for the right place. It never hurts you, takes nothing, and changes no block. `follower` turns it off, then only the stare is left.

The switch `enabled` is also for the creatures that you sometimes see at the edge of your view while you carry a cursed copy.

`kakuriyo` belongs to something that you should find out by yourself. The [spoiler](#spoiler-what-is-hidden) explains it.

## Spoiler: what is hidden

<details>
<summary>This spoils the biggest secret of the mod. Click only if you've given up, or if you build it.</summary>

Kakuriyo, the hidden world, lies at the bottom of some dry wells.

**The way in.** Find an abandoned farmhouse with a dry well. Come back at dusk, when the sun is almost gone, and carry a spirit that is devoted to you. Its mood has to be as good as it gets. Then jump. During the day, with another mood, or without a spirit, the well is only a hole with hay in it. Spirits whisper beside the well when something is missing. Once you have been there, the well also lets you in for the rest of the night.

**The way down.** The first time takes 90 seconds. Nothing can hurt you, nothing gets lost, and nobody can skip it. After that, it takes about 12 seconds, and you can hold the use key to skip it. Everybody falls alone. Friends meet on the square.

**The way home.** There's a well on the square, to the right of the great gate, with a light above it. Climb in, and you come out of the well that you jumped into. If you die down there, you wake up in your bed with all your things.

**The square.** For now, the city is a square with a festival and nobody in it. All streets lead back. Nobody can break or build anything there, except in creative mode. The palace gate stays closed until a later version.

**In the night.** Once you have been to a farm, one in 25 nights ends in another room, but only once, and only until you have found the way by yourself. It takes about ten seconds and leaves a coin behind.

Settings in `kakuriyo`:

- `enabled`: when it's off, wells are only holes. Whoever is down there already still finds the way home.
- `first_fall_seconds`: how long the first time takes, from 10 to 120 seconds.
- `taken_away`: one in so many nights ends somewhere else. 0 is never.

Minecraft's accessibility settings "Darkness Pulsing" and "Distortion Effects" count here, too.

| Command | What it does |
| --- | --- |
| `/tsukumogami kakuriyo enter` | Starts the way down now, wherever you are. |
| `/tsukumogami kakuriyo leave` | Brings you home. |
| `/tsukumogami kakuriyo first` | Makes your next way down the long one again. |
| `/tsukumogami kakuriyo taken` | Ends this night somewhere else. |
| `/tsukumogami kakuriyo rebuild` | Builds the city again, after you have changed its files. |

</details>

## Replace the stand-ins

Every picture and every line in this list was generated and only fills the gap until the human-made art and writing for the release. Files with stand-in lines say `"stand_in": true` at the top. The mod ignores that entry, so take it out when a file is finished, and search for it to see what is left. All paths start in `src/main/resources`.

| What | Where |
| --- | --- |
| Pictures of the items and faces | `assets/tsukumogami/textures/spirit`, see [Draw the spirits](#draw-the-spirits) |
| Spirit lines | `data/tsukumogami/spirit_lines`, one file for each kind of spirit |
| Conversations | `data/tsukumogami/spirit_lines/conversations.json`, and `bonds.json` beside it for friends, rivals and duets |
| Lines of the living book | `data/tsukumogami/spirit_lines/book.json` and `book_conversations.json` |
| Chapters of the living book | `data/tsukumogami/book`, see [Write for the book](#write-for-the-book) |
| Letters, diaries and drawings | `data/tsukumogami/writings`, their pictures in `assets/tsukumogami/textures/gui/writing` |
| Buildings | `data/tsukumogami/structure/ruin` and `structure/city`, see [Replace a building](#replace-a-building) |
| Fortunes, three for each ritual | `data/tsukumogami/fortunes` |
| Pictures of upgrades, gears and springs | `assets/tsukumogami/textures/item` |
| Pictures of the upgrading core and tofu | `assets/tsukumogami/textures/block` |
| Pages, covers and eye of the living book, tea cup, flying light | `assets/tsukumogami/textures/gui` |
| Pictures of the machines, the yorishiro and the ema | `assets/tsukumogami/textures/block` |
| Paper cranes, people and fox, rope, and everything about the reflection | `assets/tsukumogami/textures/entity` |
| Somebody in a hood, somebody very large, and their hand | `hooded.png`, `giant.png` and `giant_hand.png` in `assets/tsukumogami/textures/entity`. The hooded one has no face, only two holes in the cloth, and it must stay like that. Its layout is in `client/HoodedModel` |
| Paper lanterns, paper walls, dishes and paper fish | `assets/tsukumogami/textures/block` |
| Whispers of nobody | `tsukumogami.kakuriyo.whisper.1` and so on in `assets/tsukumogami/lang/en_us.json` |
| Lights that have gone out | `burnt_out_torch.png` and `burnt_out_lantern.png` in `assets/tsukumogami/textures/block` |
| Small pictures on the ema | `assets/tsukumogami/textures/gui/sprites/plaque` |
| Mirror writing | `assets/tsukumogami/textures/font/mirrored.png` |
| Names a spirit gives itself as a prank | `tsukumogami.prank_name.1` to `.10` in `assets/tsukumogami/lang/en_us.json`. This file can't hold a `stand_in` entry |
| Spirit names | `tsukumogami/spirit_names.json`, a list for each kind of spirit |

The scripts in `tools/textures` drew the pictures of milestones 3 to 6. Paint over the pictures, and don't run the scripts again.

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
  - `found`: the first words after somebody has taken it out of a ruin.
  - `score`: ahead of a rival. `{score}` becomes something like "12 to 9", and `{name}` is the rival.
  - `went_out`: only for lanterns, near an old well.

  These came with milestone 5. All but the first two are for a spirit that sits on a yorishiro, or for the fight with the reflection:
  - `tatara` and `pounder`: next to such a machine.
  - `at_work`: now and then while it works.
  - `with_friend`: about a friend in the same place, `{name}`.
  - `with_rival`: ahead of a rival in the same place, with `{score}` and `{name}`, and `rematch`: what the rival says to that. There, `{name}` is the one ahead.
  - `room_done`, `room_messy`: after its cranes have tidied a messy room, and after somebody has thrown everything into a tidy chest.
  - `room_full`: when nothing fits into the chests anymore. `{item}` takes up the most room.
  - `replaced`: after `{name}` took its seat.
  - `counted`: from a spirit that counts everything. Its cranes have carried `{count}` things.
  - `reads_aloud`: a prank. You have `{count}` of `{item}`, and it's embarrassing.
  - `trick`: after another prank there.
  - `two_of_you`, `duel_won`, `duel_lost`: from a spirit that you carry, during and after the fight.

  These are only for the living book:
  - `book_arrives`: on the first morning, when it lies in the player's things.
  - `book_returns`: after it was lost.
  - `book_warns`: when it knows about the prank of somebody else. `{name}` is who plans it.
  - `book_scene`: when it's opened for the first time, and when they have become better friends.
  - `book_draws`: after it has painted a moustache on a portrait in the album.
  - `book_warm_house`: after something was taken from a house where light still burned.
- `needs` is optional. The line is only said if the spirit remembers a `player_death`, `long_trip`, `first_diamond`, `worn_out`, `neglected`, `part_swapped` (for the metal it hates), `moved`, `grew` (after a ritual) or `abandoned` (for spirits from a ruin), and `{place}` becomes the biome where it happened. For `neglected`, use `{days}` instead: the number of days it was left alone.
- `temperament` (`vain`, `patient`, `grumpy`, `playful`) and `quirk` (`afraid_of_the_dark`, `loves_chickens`, `counts_everything`, `hates_rain`, `thinks_its_a_cat`, `hoards_shiny_things`, `eats_everything`, `sleepwalks`) are optional. They keep a line for spirits with that personality.
- `wish` is optional and only for `wish` lines: `hot`, `cold`, `water`, `plants`, `books`, `copper`, `iron` or `gold`.
- `friendship` is optional and only for the living book: a list out of `stranger`, `tolerated`, `companion`, `friend` and `family`.

A conversation has roles and lines. Each line starts with the number of the role that says it, counted from 0:

```json
{
  "roles": [{ "body": "helmet" }, { "body": "boots" }, { "spirit": "broom" }],
  "lines": [[0, "I see everything from up here."], [1, "I step in everything from down here."], [2, "And who cleans it up?"]]
}
```

A role can ask for a `body` (`lantern`, `broom`, `pickaxe`, `helmet` and so on), a `spirit` (`lantern`, `broom`, `umbrella`, `mirror`, `lute` or `sandals`), both, or nothing. When a player wears three or more pieces with spirits, conversations with three or more roles come first.

Conversations in `bonds.json` can have three more entries:

- `"bond"`: the two are `acquainted`, `friends`, `inseparable` or `rivals`. Others never say it.
- `"begins": true`: they say it once, at the moment when that begins.
- `"duet"`: they say it when they start this duet, for example `"firestorm"`.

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

To add a style, put its sheet in the layer's folder and add its name in `assets/tsukumogami/spirit_looks.json`. Colours are in the same file. A layer with `grains` has more sheets for metals that are `grained` in `tsukumogami/gear_materials.json`, such as jewel steel: `<style>_waves1.png` and so on, one of them at random for each blade. A layer with `one_picture_per_body` needs one sheet for each body style, such as `bands_round.png` and `bands_tall.png`. The style `none` draws nothing. `./gradlew build` tells you if a sheet is missing or has the wrong size.

### Worn armor

Each armor style also needs a picture for when somebody wears it, 64×32 pixels and laid out like Minecraft's own armor. Draw it in grey. They are in `assets/tsukumogami/textures/entity/equipment`, in `humanoid/spirit/<piece>/<layer>`, or `humanoid_leggings/spirit/leggings/<layer>` for leggings. Baby zombies all share `humanoid_baby/spirit/plates.png`.

Worn eyes are copied from the `eyes` sheets. After changing those, run `python3 tools/textures/draw_gear.py eyes`. It needs Python and Pillow. Without `eyes`, the script draws all stand-in pictures of the gear again and overwrites yours.

Items in existing worlds keep their look when you add styles. If you remove a style, items that had it show the first one in the list.

## Write for the book

Each file in `data/tsukumogami/book` is one chapter:

```json
{
  "order": 3,
  "title": "Friends and rivals",
  "icon": "minecraft:cake",
  "unlocked_by": "tsukumogami:company",
  "hint": "How to open this chapter, in plain words.",
  "pages": [
    { "type": "text", "title": "Friends", "text": "One paragraph.\nThe next one.",
      "remarks": [{ "text": "I was friends with an inkwell once.", "friendship": ["companion", "friend"] }] },
    { "type": "recipes", "recipes": ["tsukumogami:tofu"], "text": "What to say beside it." },
    { "type": "live", "about": "pairs" }
  ]
}
```

- `order` is its place in the book, and `icon` the item on its bookmark. `unlocked_by` is an advancement. Without it, the chapter is always open.
- `{key.tsukumogami.call}` in a text becomes the key that the player has set for it. A text that is too long goes on to the next page by itself.
- `recipes` shows up to three recipes by their ids.
- `live` pages are different for each player. `about` is `compass`, `spirits`, `pairs`, `duets`, `rituals`, `machines`, `writings` or `blank`.
- `machine` shows a machine from `tsukumogami/book_machines.json` that turns when you drag it, with `machine` as its name.
- `needs` is something that the player has to know first, such as `jewel_steel`. Without it, the page isn't there. `picture` on a `text` page draws something beside it. So far there's only `hole`, for a page that somebody has torn out.
- `remarks` are what the book thinks about the page. `mood` and `friendship` are lists that say when. Help belongs into `text`, never into remarks, so that nobody misses it.

A file in `data/tsukumogami/writings` is one thing that players can find: `kind` is `letter`, `diary` or `drawing`, and players find those with a low `order` first. A drawing names its `picture`, 120×80 pixels.

## Replace a building

A ruin starts with a farmhouse. Ways lead from it to up to four other buildings. Each one is a structure file in `data/tsukumogami/structure/ruin`.

1. In a creative world, use a structure block in "Load" mode with a name such as `tsukumogami:ruin/shed`.
2. Rebuild it, and save it under the same name. The file is then in the folder of your world, in `generated/tsukumogami/structure`.
3. Copy it over the old one, and run `./gradlew runGameTestServer -Pgametests='.*ruin.*'`.

Some blocks have a meaning:

- **Relic marker** (`/give @s tsukumogami:relic_marker`): a waiting old thing sits here and looks where the marker's front points. Use it with an empty hand to change its number, 1 or 2. The two are never the same kind of spirit. Every farmhouse needs both.
- **Jigsaw blocks** connect the buildings. Leave them where they are, or copy all their settings.
- **Chests** hold what their loot table says: `tsukumogami:chests/farmhouse` for one chest in each farmhouse, because a found writing lies there, and `tsukumogami:chests/ruin` for all others.
- **Structure void** keeps what the world has there. Air clears it.

The game itself makes some blocks old, with moss, cracks and cobwebs. `data/tsukumogami/worldgen/processor_list/weathering.json` says how. The warm house isn't weathered.

`tools/ruins/build.py` built the stand-ins. It overwrites your files, so don't run it for a building that you have replaced. To make ruins rarer, raise `spacing` in `data/tsukumogami/worldgen/structure_set/ruins.json`: the size of the area with one ruin, in chunks.

### Replace a part of the city

This part contains spoilers, too. `data/tsukumogami/city/square.json` says where each part of the city stands and how it's turned. The parts are structure files in `data/tsukumogami/structure/city`.

1. Rebuild a part the same way as a ruin, or add new ones to `square.json`. `at` is the lowest corner of the part after turning it.
2. Copy the files into the mod, or into a data pack, and run `/reload` and `/tsukumogami kakuriyo rebuild`. Whatever somebody has built in the city goes away.
3. Before a release, raise `version` in `square.json`. Then worlds with an older city build the new one by themselves.

- `way_home` in `square.json` is the box in the well where players climb home. Move it when you move the well.
- Players land at 0 64 0 and look north. Leave that place free.
- In `taken_room`, a light block of level 1 is where the player stands, and one of level 0 is where somebody sits.
- `room_1` to `room_4`, `fall_lantern`, `fall_door` and `fall_gate` stick out of the walls on the way down.

`tools/city/build.py` built the stand-ins and `square.json`. It overwrites your files.

## Change the machines

What the upgrading machines look like is in `src/main/resources/tsukumogami/machine_looks.json`. Every spirit picks one theme and one shape, and then one block for each part.

- A theme lists the blocks to choose from for each part. Write them like in a command, for example `minecraft:lantern[hanging=true]`. `minecraft:air` leaves the place empty.
- A shape shows each layer from above, starting with the one on the ground. The first row is the back of the machine. `C` is the core, `.` is empty, and the letters are the parts: `P` pillar, `W` wall, `B` beam, `R` roof, `L` light, `H` hanging light, `O` ornament, `T` topping. Left and right have to be the same.

When you add a theme, a shape or a block, only the spirits that now prefer it get another machine. All others keep theirs. When you remove one, the spirits that had it take another. Then their finished machines have to be rebuilt, but no gear or upgrade is lost. `./gradlew build` tells you if something is wrong with the file.

The two machines from the book are in `book_machines.json` in the same folder, written the same way. `core` is the block with the menu, and `blocks` says what each letter is. The code needs the bellows, the beam and the trough, but you can move them and change everything around them.

## Change what spirits do with things

These are data files in `data/tsukumogami`, so a data pack can change them, too. After changing them, `/reload` is enough.

| What | Where |
| --- | --- |
| What the pounder makes | `recipe/pounding`. Metals don't need a file: whatever is in `c:raw_materials/<metal>`, `c:ores/<metal>` or `c:ingots/<metal>` becomes `c:dusts/<metal>`, if a mod has that dust |
| Groups on the ema, such as "all ores" | `item_group`, one file for each. `values` are items and tags, `order` is its place in the list, and its name is `tsukumogami.group.<name>` in the language file |
| What things are worth to the mirror | `item_values`. Write down only what has no recipe. Everything else costs what its cheapest recipe needs |
| What the mirror never copies | tag `item/never_copied` |
| Where creatures come from | tags `entity_type/from_nether` and `from_end`. All others count as the Overworld |
| Who never comes to a lantern, and which animals a lute raises | tags `entity_type/never_lured` and `raised` |
| What likes rain, what an umbrella harvests, and which machines keep the beat | tags `block/likes_rain`, `harvested` and `keeps_the_beat` |
| Which blocks a broom sorts into | tag `block/sorted` |
| What is embarrassing | tag `item/embarrassing` |

`minecraft/recipe/repair_item.json` replaces Minecraft's recipe that makes one tool out of two worn ones. Ours does the same, but refuses cursed copies.

To add an action for the ema, add it to `SpiritWork` in `core/machine` with the kind of spirit it needs, where its plaque may hang and which targets fit. The screen, the switch in the settings and the tests pick it up by themselves. Then write its two texts `tsukumogami.plaque.action.<name>` and let it do something in a class such as `game/machine/LuteWork.java`.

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

This builds a test scene in the real game, takes the same 60 pictures with any set of mods, and lists the errors. It needs Linux, `xvfb`, `xdotool`, Python with Pillow, and Mesa's software Vulkan driver. No graphics card is needed.

1. Set `COMPAT_HOME` to an empty folder, and install the NeoForge client into its `client` folder: `java -jar neoforge-26.4.1.5-beta-installer.jar --installClient $COMPAT_HOME/client`. The installer wants a `launcher_profiles.json` there with `{"profiles":{}}`.
2. Run `python3 tools/compat/fetch.py`, then `curl --parallel --create-dirs -K /tmp/fetch.cfg`. This downloads the rest of the game.
3. Put the other mods in `$COMPAT_HOME/mods` and shader packs in `$COMPAT_HOME/shaders`.
4. Run `./gradlew build compatJar` and `python3 tools/compat/scene.py > pictures.scene`.
5. Take the reference pictures with `python3 tools/compat/run.py reference pictures.scene`, then the others, for example with `python3 tools/compat/run.py sodium pictures.scene --mods sodium.jar`.
6. `python3 tools/compat/compare.py reference sodium` shows how much each picture differs. Dropped items and particles always differ a little.

Add `--chat` to show the chat in the pictures, `--subtitles` to read what could be heard, and `--gui 3` for a bigger interface. You can also write your own scenes. The commands are explained in `src/compat/java/io/github/halty323/tsukumogami/compat/Scene.java`. For example, `film dream 60` takes a picture of each of the next 60 ticks, `press n` presses a key, `hold v` keeps it down until `release v`, `gui 3` changes the size of the interface, `turn 180 14` turns the player around in 14 ticks, `later 20 release w` does something in the middle of a film, `mouse 480 300` moves the mouse, `click` and `click right` click, and `join localhost:25565` goes to a server. To join with two clients, start `run.py` twice and give the second one another name with `--player Guest`. With `follow` at the end, the game goes on with the lines that you add to the file while it runs. `--world <folder>` opens a copy of an existing world.

`scene.py speed` compares the frame times of our gear with Minecraft's iron gear. `scene.py world` builds a world to walk through on a computer with a graphics card.
