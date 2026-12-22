# Tsukumogami

A Minecraft mod where old objects have spirits. For Minecraft 26.4.1 with NeoForge 26.4.1.5-beta.

Milestone 1, "Living spirits", has an old lantern and an old broom. Their spirits talk, remember what happens to you, chat with each other and prank you once or twice per real hour.

## Play it

1. Run the [NeoForge installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.4.1.5-beta/neoforge-26.4.1.5-beta-installer.jar) and choose "Install client".
2. Put `tsukumogami-0.1.0.jar` in the `mods` folder inside your Minecraft folder. On Windows, that folder is `%appdata%\.minecraft\mods`. Create it if it doesn't exist.
3. Start the NeoForge profile in the Minecraft launcher.
4. Create a world with commands allowed, and run `/tsukumogami give lantern` and `/tsukumogami give broom`. They are also in the creative inventory under "Tools & Utilities". You can't find or craft them yet.

## Commands

All of them need operator rights, or a world with commands allowed.

| Command | What it does |
| --- | --- |
| `/tsukumogami give <lantern\|broom>` | Gives you the item. Its spirit wakes up when you carry it. |
| `/tsukumogami inspect` | Shows your spirits' personality, exact mood and memories, and the minutes until the next mischief. |
| `/tsukumogami trigger <prank\|cryptic\|conversation\|chatter>` | Makes it happen now. A conversation needs two spirits. |

Nothing happens while you are in danger or have a container open, and that includes `trigger`.

## Settings

The settings are in `config/tsukumogami-synced.toml`, inside your Minecraft or server folder. The file appears once you've opened a world. In multiplayer, the server's settings count. You can turn each kind of mischief off and set the minutes between pranks. New prank times apply after the next prank.

## Replace the placeholders

Everything marked `PLACEHOLDER` is waiting for human-made art and writing. All paths start in `src/main/resources`.

| What | Where |
| --- | --- |
| Item icons, 16×16 PNG | `assets/tsukumogami/textures/item/old_lantern.png` and `old_broom.png` |
| Spirit lines | `data/tsukumogami/spirit_lines/lantern.json` and `broom.json` |
| Conversations | `data/tsukumogami/spirit_lines/conversations.json` |
| Names a spirit gives itself as a prank | `tsukumogami.prank_name.1` to `.3` in `assets/tsukumogami/lang/en_us.json` |
| Spirit names | `SpiritFactory.java`, in `src/main/java/io/github/halty323/tsukumogami/core` |

A spirit line looks like this:

```json
{ "use": "cryptic", "text": "PLACEHOLDER {place}", "needs": "player_death", "temperament": "vain" }
```

- `use` is when it's said: `chatter`, `cryptic`, `prank` (just after a prank) or `wake` (when the spirit first wakes up).
- `needs` is optional. The line is only said if the spirit remembers a `player_death`, `long_trip` or `first_diamond`, and `{place}` becomes the biome where it happened.
- `temperament` (`vain`, `patient`, `grumpy`, `playful`) and `quirk` (`afraid_of_the_dark`, `loves_chickens`, `counts_everything`, `hates_rain`) are optional. They keep a line for spirits with that personality.

You can add as many lines as you like. Keep at least one line per `use` without any conditions, so every spirit always has something to say. The in-game tests check this.

## Work on the code

Open this folder in IntelliJ IDEA and wait until Gradle finishes. The first time takes a few minutes, because it downloads and prepares Minecraft. Then start the `Client` run configuration.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Runs the quick rule tests and puts the mod in `build/libs` |
| `./gradlew runGameTestServer` | Runs the tests that need a running game |
| `./gradlew runClient` | Starts Minecraft with the mod |

- `core` holds the rules, such as mood, timing and choosing lines. It doesn't use any Minecraft code.
- `game` connects those rules to Minecraft.
- `src/gametest` holds the tests that run inside the game. They aren't part of the jar.
