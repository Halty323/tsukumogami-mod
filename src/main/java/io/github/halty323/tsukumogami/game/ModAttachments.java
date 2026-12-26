package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.BookProgress;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.MischiefScheduler;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.PowerTimes;
import io.github.halty323.tsukumogami.core.RuinWay;
import io.github.halty323.tsukumogami.core.Sunrises;
import io.github.halty323.tsukumogami.game.book.Reading;
import io.github.halty323.tsukumogami.game.book.Thoughts;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.WaterfallRitual;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.kakuriyo.TakenAway;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits;
import io.github.halty323.tsukumogami.game.power.Charmed;
import io.github.halty323.tsukumogami.game.power.HeldBack;
import io.github.halty323.tsukumogami.game.power.PlacedOres;
import io.github.halty323.tsukumogami.game.power.PowerState;
import io.github.halty323.tsukumogami.game.power.call.Dance;
import io.github.halty323.tsukumogami.game.power.call.Journey;
import io.github.halty323.tsukumogami.game.power.call.RunningCall;
import io.github.halty323.tsukumogami.game.terror.Followed;
import io.github.halty323.tsukumogami.game.terror.Terror;
import io.github.halty323.tsukumogami.game.upgrade.Clockwork;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.Util;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Extra data stored on players. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Tsukumogami.ID);

    /** The mischief timers, shared by all of the player's spirits. */
    public static final Supplier<AttachmentType<MischiefState>> MISCHIEF = ATTACHMENTS.register("mischief",
            () -> AttachmentType.builder(() -> MischiefScheduler.fresh(ServerConfig.timings(), RandomGenerator.getDefault()))
                    .serialize(Codecs.MISCHIEF)
                    .copyOnDeath()
                    .build());

    /** Where each carried spirit's current trip started. */
    static final Supplier<AttachmentType<Map<UUID, GlobalPos>>> TRIP_STARTS = ATTACHMENTS.register("trip_starts",
            () -> AttachmentType.<Map<UUID, GlobalPos>>builder(() -> Map.of())
                    .serialize(Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC).fieldOf("starts"))
                    .build());

    /** Game time of the last hit. Not saved. */
    public static final Supplier<AttachmentType<Long>> LAST_HURT = ATTACHMENTS.register("last_hurt",
            () -> AttachmentType.builder(() -> -1_000_000L).build());

    /** Game time until which the echoes in cursed copies are quiet. Not saved. */
    public static final Supplier<AttachmentType<Long>> ECHO_QUIET_UNTIL = ATTACHMENTS.register("echo_quiet_until",
            () -> AttachmentType.builder(() -> -1_000_000L).build());

    /** An arrow that a spirit has swept aside can't hit anyone any more. Not saved. */
    public static final Supplier<AttachmentType<Boolean>> SWEPT_ASIDE = ATTACHMENTS.register("swept_aside",
            () -> AttachmentType.builder(() -> false).build());

    /** What makes gear grow. Not saved. */
    public static final Supplier<AttachmentType<GrowthTracker.Activity>> ACTIVITY = ATTACHMENTS.register("activity",
            () -> AttachmentType.builder(() -> new GrowthTracker.Activity()).build());

    /** Which spirits have asked for a night beside the bed. Not saved. */
    public static final Supplier<AttachmentType<Dreams.Nights>> NIGHTS = ATTACHMENTS.register("nights",
            () -> AttachmentType.builder(() -> new Dreams.Nights()).build());

    /** What the player's upgrades are doing. Not saved. */
    public static final Supplier<AttachmentType<Clockwork>> CLOCKWORK = ATTACHMENTS.register("clockwork",
            () -> AttachmentType.builder(() -> new Clockwork()).build());

    /** What the player's spirits are in the middle of. Not saved. */
    public static final Supplier<AttachmentType<PowerState>> POWER_STATE = ATTACHMENTS.register("power_state",
            () -> AttachmentType.builder(() -> new PowerState()).build());

    /** Which of the player's spirits are friends or rivals. Their own game shows it, too. */
    public static final Supplier<AttachmentType<Bonds>> BONDS = ATTACHMENTS.register("bonds",
            () -> AttachmentType.builder(() -> Bonds.NONE)
                    .serialize(Codecs.BONDS)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.BONDS.codec()))
                    .build());

    /** What the player's spirits go through together right now. Not saved. */
    public static final Supplier<AttachmentType<BondKeeper.Company>> COMPANY = ATTACHMENTS.register("company",
            () -> AttachmentType.builder(() -> new BondKeeper.Company()).build());

    /** On a monster that is only the reflection of another one. Saved, so that no leftover ever comes to life. */
    public static final Supplier<AttachmentType<Boolean>> IS_REFLECTION = ATTACHMENTS.register("is_reflection",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("is_reflection")).build());

    /** On a monster that a lantern has called into its place. It breaks no blocks. */
    public static final Supplier<AttachmentType<Boolean>> IS_LURED = ATTACHMENTS.register("is_lured",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("is_lured")).build());

    /** On a projectile that hit a dome of mirrors: how many times its damage it does now. Not saved. */
    public static final Supplier<AttachmentType<Float>> THROWN_BACK = ATTACHMENTS.register("thrown_back",
            () -> AttachmentType.builder(() -> 1F).build());

    /** Which duets the player has seen, for the book. */
    public static final Supplier<AttachmentType<List<Duet>>> DUETS_SEEN = ATTACHMENTS.register("duets_seen",
            () -> AttachmentType.<List<Duet>>builder(() -> List.of())
                    .serialize(Codecs.DUET.listOf().fieldOf("duets"))
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.DUET.listOf()))
                    .build());

    /** When talents in armor and calls are ready again. The player's own game shows it. */
    public static final Supplier<AttachmentType<PowerTimes>> POWER_TIMES = ATTACHMENTS.register("power_times",
            () -> AttachmentType.builder(() -> PowerTimes.ALL_READY)
                    .serialize(Codecs.POWER_TIMES)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.POWER_TIMES.codec()))
                    .build());

    /** What called spirits do right now. Not saved. */
    public static final Supplier<AttachmentType<List<RunningCall>>> RUNNING_CALLS = ATTACHMENTS.register("running_calls",
            () -> AttachmentType.<List<RunningCall>>builder(() -> new ArrayList<>()).build());

    /** Where the player's sandals can go. */
    public static final Supplier<AttachmentType<Journey>> JOURNEY = ATTACHMENTS.register("journey",
            () -> AttachmentType.builder(() -> Journey.NONE).serialize(Journey.CODEC).copyOnDeath().build());

    /** Game time. Until then, the first fall after a flight does nothing. */
    public static final Supplier<AttachmentType<Long>> LANDS_SOFTLY_UNTIL = ATTACHMENTS.register("lands_softly_until",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("until")).build());

    /** On a monster that has to dance. Not saved. */
    public static final Supplier<AttachmentType<Dance.Steps>> DANCES = ATTACHMENTS.register("dances",
            () -> AttachmentType.builder(() -> Dance.Steps.NONE).build());

    /** Blocks and hits since a spirit that counts everything was last pleased. */
    public static final Supplier<AttachmentType<Integer>> COUNTED = ATTACHMENTS.register("counted",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("counted")).copyOnDeath().build());

    /** Whether the player's armor makes lava harmless. Their own game moves them through it. Not saved. */
    public static final Supplier<AttachmentType<Boolean>> SWIMS_IN_LAVA = ATTACHMENTS.register("swims_in_lava",
            () -> AttachmentType.builder(() -> false).sync((holder, player) -> holder == player, ByteBufCodecs.BOOL).build());

    /** On a monster that fights for a player. Not saved. */
    public static final Supplier<AttachmentType<Charmed.Spell>> CHARMED = ATTACHMENTS.register("charmed",
            () -> AttachmentType.builder(() -> new Charmed.Spell(Util.NIL_UUID, 0)).build());

    /** On a chunk: ores that somebody has put there. */
    public static final Supplier<AttachmentType<LongSet>> PLACED_ORES = ATTACHMENTS.register("placed_ores",
            () -> AttachmentType.<LongSet>builder(() -> new LongOpenHashSet())
                    .serialize(PlacedOres.CODEC, positions -> !positions.isEmpty())
                    .build());

    /** On a dimension: where umbrellas hold something back. Not saved. */
    public static final Supplier<AttachmentType<List<HeldBack>>> HELD_BACK = ATTACHMENTS.register("held_back",
            () -> AttachmentType.<List<HeldBack>>builder(() -> new ArrayList<>()).build());

    /** The player's living book, once they have it. Their own game shows its face. */
    public static final Supplier<AttachmentType<OwnBook>> BOOK = ATTACHMENTS.register("book",
            () -> AttachmentType.<OwnBook>builder(() -> { throw new IllegalStateException("This player has no living book yet"); })
                    .serialize(Codecs.OWN_BOOK)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.OWN_BOOK.codec()))
                    .build());

    /** What the player has done and read, for their living book. */
    public static final Supplier<AttachmentType<BookProgress>> BOOK_PROGRESS = ATTACHMENTS.register("book_progress",
            () -> AttachmentType.builder(() -> BookProgress.NONE)
                    .serialize(Codecs.BOOK_PROGRESS)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.BOOK_PROGRESS.codec()))
                    .build());

    /** Every spirit that the player has carried. */
    public static final Supplier<AttachmentType<Album>> ALBUM = ATTACHMENTS.register("album",
            () -> AttachmentType.builder(() -> Album.EMPTY)
                    .serialize(Codecs.ALBUM)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.ALBUM.codec()))
                    .build());

    /** Which found writings are in the player's book, in the order in which they came. */
    public static final Supplier<AttachmentType<List<String>>> WRITINGS = ATTACHMENTS.register("writings",
            () -> AttachmentType.<List<String>>builder(() -> List.of())
                    .serialize(Codec.STRING.listOf().fieldOf("writings"))
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()))
                    .build());

    /** Things that the player has learned, by ids such as {@code jewel_steel}. Some pages and buttons are only there for those who know. */
    public static final Supplier<AttachmentType<Set<String>>> KNOWLEDGE = ATTACHMENTS.register("knowledge",
            () -> AttachmentType.<Set<String>>builder(() -> Set.of())
                    .serialize(Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).fieldOf("knowledge"))
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).map(Set::copyOf, List::copyOf))
                    .build());

    /** Where the player's book sends them. */
    public static final Supplier<AttachmentType<RuinWay>> RUIN_WAY = ATTACHMENTS.register("ruin_way",
            () -> AttachmentType.builder(() -> RuinWay.UNKNOWN)
                    .serialize(Codecs.RUIN_WAY)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.RUIN_WAY.codec()))
                    .build());

    /** Game time. When a lantern has last said why it went out. Not saved. */
    public static final Supplier<AttachmentType<Long>> LAST_EXCUSE = ATTACHMENTS.register("last_excuse",
            () -> AttachmentType.builder(() -> -1_000_000L).build());

    /** How many mornings the player has seen. */
    public static final Supplier<AttachmentType<Sunrises>> SUNRISES = ATTACHMENTS.register("sunrises",
            () -> AttachmentType.builder(() -> Sunrises.BEFORE_THE_FIRST).serialize(Codecs.SUNRISES).copyOnDeath().build());

    /** What the player is reading right now. Not saved. */
    public static final Supplier<AttachmentType<Reading>> READING = ATTACHMENTS.register("reading",
            () -> AttachmentType.builder(() -> Reading.NOTHING).build());

    /** What the player's living book has on its mind. Not saved. */
    public static final Supplier<AttachmentType<Thoughts>> THOUGHTS = ATTACHMENTS.register("thoughts",
            () -> AttachmentType.builder(() -> new Thoughts()).build());

    /** What the player's notebook knows. */
    public static final Supplier<AttachmentType<Notes>> NOTES = ATTACHMENTS.register("notes",
            () -> AttachmentType.builder(() -> Notes.EMPTY)
                    .serialize(Codecs.NOTES)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Codecs.NOTES.codec()))
                    .build());

    /** How long the player's spirits have been under a waterfall. Not saved. */
    public static final Supplier<AttachmentType<WaterfallRitual.Washing>> WASHING = ATTACHMENTS.register("washing",
            () -> AttachmentType.builder(() -> new WaterfallRitual.Washing()).build());

    /** How far each ritual is, in seconds or tales, by the id of the spirit. The player's notebook shows it. Not saved. */
    public static final Supplier<AttachmentType<Map<UUID, Integer>>> RITUAL_PROGRESS = ATTACHMENTS.register("ritual_progress",
            () -> AttachmentType.<Map<UUID, Integer>>builder(() -> Map.of())
                    .sync((holder, player) -> holder == player,
                            ByteBufCodecs.map(HashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.VAR_INT))
                    .build());

    /** Lines that will be said soon. Not saved. */
    public static final Supplier<AttachmentType<List<Speech.Pending>>> SPEECH = ATTACHMENTS.register("speech",
            () -> AttachmentType.<List<Speech.Pending>>builder(() -> new ArrayList<>()).build());

    /** What the player's own spirits have said last. */
    public static final Supplier<AttachmentType<List<String>>> HEARD = ATTACHMENTS.register("heard",
            () -> AttachmentType.<List<String>>builder(() -> new ArrayList<>())
                    .serialize(Codec.STRING.listOf().<List<String>>xmap(ArrayList::new, List::copyOf).fieldOf("lines"), lines -> !lines.isEmpty())
                    .copyOnDeath()
                    .build());

    /** What will terrify the player as soon as there's a good moment. */
    public static final Supplier<AttachmentType<Optional<Terror.Waiting>>> WAITING_TERROR = ATTACHMENTS.register("waiting_terror",
            () -> AttachmentType.<Optional<Terror.Waiting>>builder(() -> Optional.empty()).serialize(Terror.Waiting.CODEC).copyOnDeath().build());

    /** Where the player has just walked, and who walks behind them. Not saved. */
    public static final Supplier<AttachmentType<Followed>> FOLLOWED = ATTACHMENTS.register("followed",
            () -> AttachmentType.builder(() -> new Followed()).build());

    /** Game time. Since then, the living book has something on its mind that it says in the evening. */
    public static final Supplier<AttachmentType<Optional<Long>>> BOOK_KNOWS_SINCE = ATTACHMENTS.register("book_knows_since",
            () -> AttachmentType.<Optional<Long>>builder(() -> Optional.empty()).serialize(Codec.LONG.optionalFieldOf("since")).copyOnDeath().build());

    /** Whether the player has seen how their reflection climbs out of a mirror. */
    public static final Supplier<AttachmentType<Boolean>> KNOWS_REFLECTION = ATTACHMENTS.register("knows_reflection",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("knows")).copyOnDeath().build());

    /** Whether the player is in Kakuriyo, and how often they have been there. Their own game shows it. */
    public static final Supplier<AttachmentType<Visits>> KAKURIYO = ATTACHMENTS.register("kakuriyo",
            () -> AttachmentType.builder(() -> Visits.NONE)
                    .serialize(Visits.CODEC)
                    .copyOnDeath()
                    .sync((holder, player) -> holder == player, ByteBufCodecs.fromCodecTrusted(Visits.CODEC.codec()))
                    .build());

    /** The player's way through the dark. Not saved. */
    public static final Supplier<AttachmentType<Optional<Falling>>> FALLING = ATTACHMENTS.register("falling",
            () -> AttachmentType.<Optional<Falling>>builder(() -> Optional.empty()).build());

    /** The room where the player has woken up. Not saved. */
    public static final Supplier<AttachmentType<Optional<TakenAway>>> TAKEN_AWAY = ATTACHMENTS.register("taken_away",
            () -> AttachmentType.<Optional<TakenAway>>builder(() -> Optional.empty()).build());

    /** When a spirit has last said something that shouldn't come again too soon: the day for words at a well, or else game time. Not saved. */
    public static final Supplier<AttachmentType<Map<LineUse, Long>>> LAST_SAID = ATTACHMENTS.register("last_said",
            () -> AttachmentType.<Map<LineUse, Long>>builder(() -> new HashMap<>()).build());

    /** Game time. The way back from Kakuriyo, until the living book has said something about it in the evening. */
    public static final Supplier<AttachmentType<Optional<Long>>> BOOK_WAS_THERE_SINCE = ATTACHMENTS.register("book_was_there_since",
            () -> AttachmentType.<Optional<Long>>builder(() -> Optional.empty()).serialize(Codec.LONG.optionalFieldOf("since")).copyOnDeath().build());

    private ModAttachments() {}
}
