package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Bond;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.BookProgress;
import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.core.Conversation;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Line;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MachinePart;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Notes;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.Place;
import io.github.halty323.tsukumogami.core.PowerTimes;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.Role;
import io.github.halty323.tsukumogami.core.RuinWay;
import io.github.halty323.tsukumogami.core.Said;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.core.Sunrises;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.core.Writing;
import io.github.halty323.tsukumogami.game.kakuriyo.Visits;
import io.github.halty323.tsukumogami.game.terror.Terror;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.UUIDUtil;

/** How the plain records from {@code core} are written to save files and read from data packs. */
public final class Codecs {
    public static final Codec<SpiritKind> KIND = enumCodec(SpiritKind.class);

    public static final Codec<BodyType> BODY_TYPE = enumCodec(BodyType.class);
    public static final Codec<Friendship> FRIENDSHIP = enumCodec(Friendship.class);
    public static final Codec<MoodLevel> MOOD = enumCodec(MoodLevel.class);
    public static final Codec<BookPage.Subject> SUBJECT = enumCodec(BookPage.Subject.class);
    public static final Codec<Step> STEP = enumCodec(Step.class);
    public static final Codec<Terror.Kind> TERROR = enumCodec(Terror.Kind.class);
    public static final Codec<Visits.State> VISIT_STATE = enumCodec(Visits.State.class);
    public static final Codec<Writing.Kind> WRITING_KIND = enumCodec(Writing.Kind.class);

    public static final Codec<Place> PLACE = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(Place::dimension),
            Codec.INT.fieldOf("x").forGetter(Place::x),
            Codec.INT.fieldOf("y").forGetter(Place::y),
            Codec.INT.fieldOf("z").forGetter(Place::z)
    ).apply(i, Place::new));

    static final Codec<Memory> MEMORY = RecordCodecBuilder.create(i -> i.group(
            enumCodec(MemoryType.class).fieldOf("type").forGetter(Memory::type),
            Codec.STRING.fieldOf("detail").forGetter(Memory::detail),
            Codec.LONG.fieldOf("game_time").forGetter(Memory::gameTime),
            PLACE.optionalFieldOf("place").forGetter(Memory::place)
    ).apply(i, Memory::new));

    static final MapCodec<RuinWay> RUIN_WAY = RecordCodecBuilder.mapCodec(i -> i.group(
            PLACE.optionalFieldOf("ruin").forGetter(RuinWay::ruin),
            PLACE.optionalFieldOf("searched_at").forGetter(RuinWay::searchedAt)
    ).apply(i, RuinWay::new));

    public static final Codec<MachinePart> MACHINE_PART = enumCodec(MachinePart.class);
    static final Codec<LookLayer> LOOK_LAYER = enumCodec(LookLayer.class);

    static final Codec<Look> LOOK = Codec.unboundedMap(LOOK_LAYER, RecordCodecBuilder.<Look.Part>create(i -> i.group(
            Codec.STRING.fieldOf("style").forGetter(Look.Part::style),
            Codec.INT.fieldOf("color").forGetter(Look.Part::color)
    ).apply(i, Look.Part::new))).xmap(Look::new, Look::parts);

    static final Codec<GearParts> GEAR_PARTS = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("main").forGetter(GearParts::main),
            Codec.STRING.fieldOf("second").forGetter(GearParts::second),
            Codec.STRING.fieldOf("binding").forGetter(GearParts::binding)
    ).apply(i, GearParts::new));

    private static final Map<String, MapCodec<? extends Ritual>> RITUALS = Map.of(
            "thanks", enumCodec(PartSlot.class).listOf(3, 3).fieldOf("order").xmap(Ritual.Thanks::new, Ritual.Thanks::order),
            "waterfall", RecordCodecBuilder.<Ritual.Waterfall>mapCodec(i -> i.group(
                    enumCodec(Ritual.TimeOfDay.class).fieldOf("time").forGetter(Ritual.Waterfall::time),
                    Codec.INT.fieldOf("height").forGetter(Ritual.Waterfall::height)
            ).apply(i, Ritual.Waterfall::new)),
            "remembered", RecordCodecBuilder.<Ritual.Remembered>mapCodec(i -> i.group(
                    PLACE.fieldOf("place").forGetter(Ritual.Remembered::place),
                    MEMORY.optionalFieldOf("memory").forGetter(Ritual.Remembered::memory)
            ).apply(i, Ritual.Remembered::new)),
            "tales", Codec.INT.fieldOf("candles").xmap(Ritual.Tales::new, Ritual.Tales::candles));

    public static final Codec<Ritual> RITUAL = Codec.STRING.validate(kind -> RITUALS.containsKey(kind)
            ? DataResult.success(kind) : DataResult.error(() -> "Unknown ritual: " + kind)).dispatch("kind", Codecs::name, RITUALS::get);

    static final Codec<Growth> GROWTH = RecordCodecBuilder.create(i -> i.group(
            enumCodec(Rarity.class).fieldOf("rarity").forGetter(Growth::rarity),
            Codec.INT.optionalFieldOf("used_ticks", 0).forGetter(Growth::usedTicks),
            RITUAL.optionalFieldOf("ritual").forGetter(Growth::ritual)
    ).apply(i, Growth::new));

    public static final MapCodec<Bonds> BONDS = RecordCodecBuilder.<Bond>create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("first").forGetter(Bond::first),
            UUIDUtil.STRING_CODEC.fieldOf("second").forGetter(Bond::second),
            Codec.INT.fieldOf("minutes").forGetter(Bond::minutes),
            Codec.BOOL.optionalFieldOf("rivals", false).forGetter(Bond::rivals)
    ).apply(i, Bond::new)).listOf().fieldOf("bonds").xmap(Bonds::new, Bonds::all);

    static final MapCodec<PowerTimes> POWER_TIMES = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(enumCodec(Talent.class), Codec.LONG).optionalFieldOf("talents", Map.of()).forGetter(PowerTimes::talents),
            Codec.unboundedMap(enumCodec(Call.class), Codec.LONG).optionalFieldOf("calls", Map.of()).forGetter(PowerTimes::calls),
            Codec.LONG.optionalFieldOf("duet", 0L).forGetter(PowerTimes::duet)
    ).apply(i, PowerTimes::new));

    static final Codec<Installed> INSTALLED = enumCodec(Upgrade.class).listOf().xmap(Installed::new, Installed::sockets);

    static final Codec<Expression> EXPRESSION = Codec.withAlternative(RecordCodecBuilder.create(i -> i.group(
            enumCodec(Expression.Type.class).fieldOf("type").forGetter(Expression::type),
            Codec.LONG.fieldOf("since").forGetter(Expression::since),
            Codec.INT.fieldOf("ticks").forGetter(Expression::ticks)
    ).apply(i, Expression::new)),
            // Version 0.3.0 saved only the start.
            Codec.LONG, since -> new Expression(Expression.Type.UNCANNY, since, Expressions.CREEPY_TICKS));

    static final Codec<Spirit> SPIRIT = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Spirit::id),
            KIND.fieldOf("kind").forGetter(Spirit::kind),
            Codec.STRING.fieldOf("name").forGetter(Spirit::name),
            enumCodec(Temperament.class).fieldOf("temperament").forGetter(Spirit::temperament),
            enumCodec(Quirk.class).fieldOf("quirk").forGetter(Spirit::quirk),
            Codec.INT.fieldOf("mood").forGetter(Spirit::mood),
            Codec.LONG.fieldOf("last_carried").forGetter(Spirit::lastCarried),
            MEMORY.listOf().fieldOf("memories").forGetter(Spirit::memories),
            LOOK.optionalFieldOf("face", Look.EMPTY).forGetter(Spirit::face),
            Codec.INT.optionalFieldOf("wishes_known", 0).forGetter(Spirit::wishesKnown),
            Codec.LONG.optionalFieldOf("last_offering", Spirit.NEVER).forGetter(Spirit::lastOffering)
    ).apply(i, Spirit::new));

    static final MapCodec<OwnBook> OWN_BOOK = RecordCodecBuilder.mapCodec(i -> i.group(
            SPIRIT.fieldOf("spirit").forGetter(OwnBook::spirit),
            Codec.INT.fieldOf("copy").forGetter(OwnBook::copy),
            FRIENDSHIP.optionalFieldOf("shown").forGetter(OwnBook::shown)
    ).apply(i, OwnBook::new));

    private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);

    static final MapCodec<BookProgress> BOOK_PROGRESS = RecordCodecBuilder.mapCodec(i -> i.group(
            NAMES.optionalFieldOf("done", Set.of()).forGetter(BookProgress::done),
            NAMES.optionalFieldOf("read", Set.of()).forGetter(BookProgress::read)
    ).apply(i, BookProgress::new));

    static final MapCodec<Album> ALBUM = RecordCodecBuilder.mapCodec(i -> i.group(
            RecordCodecBuilder.<Album.Portrait>create(portrait -> portrait.group(
                    SPIRIT.fieldOf("spirit").forGetter(Album.Portrait::spirit),
                    BODY_TYPE.fieldOf("body").forGetter(Album.Portrait::body)
            ).apply(portrait, Album.Portrait::new)).listOf().fieldOf("portraits").forGetter(Album::portraits),
            UUIDUtil.STRING_CODEC.optionalFieldOf("moustache").forGetter(Album::moustache)
    ).apply(i, Album::new));

    static final MapCodec<Sunrises> SUNRISES = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(Sunrises::day),
            Codec.INT.fieldOf("seen").forGetter(Sunrises::seen)
    ).apply(i, Sunrises::new));

    static final MapCodec<MischiefState> MISCHIEF = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.LONG.fieldOf("prank_in").forGetter(MischiefState::prankIn),
            Codec.LONG.fieldOf("cryptic_in").forGetter(MischiefState::crypticIn),
            Codec.LONG.fieldOf("conversation_in").forGetter(MischiefState::conversationIn),
            Codec.LONG.fieldOf("chatter_in").forGetter(MischiefState::chatterIn)
    ).apply(i, MischiefState::new));

    private static final Codec<Page> PAGE = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("spirit").forGetter(Page::spirit),
            Codec.STRING.fieldOf("name").forGetter(Page::spiritName),
            BODY_TYPE.fieldOf("body").forGetter(Page::body),
            RITUAL.optionalFieldOf("ritual").forGetter(Page::ritual),
            Codec.BOOL.optionalFieldOf("machine", false).forGetter(Page::machineKnown)
    ).apply(i, Page::new));

    static final MapCodec<Notes> NOTES = PAGE.listOf().fieldOf("pages").xmap(Notes::new, Notes::pages);

    private static final Codec<Wishes.Wish> WISH = Codec.STRING.comapFlatMap(name ->
            Stream.<Wishes.Wish[]>of(Wishes.Warmth.values(), Wishes.Company.values(), Wishes.Metal.values())
                    .flatMap(Arrays::stream).filter(wish -> name(wish).equals(name)).findFirst()
                    .map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown wish: " + name)), Codecs::name);

    public static final Codec<Duet> DUET = enumCodec(Duet.class);

    static final Codec<Line> LINE = RecordCodecBuilder.create(i -> i.group(
            enumCodec(LineUse.class).fieldOf("use").forGetter(Line::use),
            Codec.STRING.fieldOf("text").forGetter(Line::text),
            enumCodec(Temperament.class).optionalFieldOf("temperament").forGetter(Line::temperament),
            enumCodec(Quirk.class).optionalFieldOf("quirk").forGetter(Line::quirk),
            enumCodec(MemoryType.class).optionalFieldOf("needs").forGetter(Line::needs),
            WISH.optionalFieldOf("wish").forGetter(Line::wish),
            FRIENDSHIP.listOf().optionalFieldOf("friendship", List.of()).forGetter(Line::friendship)
    ).apply(i, Line::new));

    private static final Codec<Role> ROLE = RecordCodecBuilder.create(i -> i.group(
            KIND.optionalFieldOf("spirit").forGetter(Role::kind),
            BODY_TYPE.optionalFieldOf("body").forGetter(Role::body)
    ).apply(i, Role::new));

    /** Written as {@code [0, "text"]}. */
    private static final Codec<Said> SAID = Codec.PASSTHROUGH.listOf(2, 2).comapFlatMap(
            pair -> pair.get(0).asNumber().flatMap(role -> pair.get(1).asString().map(text -> new Said(role.intValue(), text))),
            said -> { throw new UnsupportedOperationException("Conversations are only read"); });

    static final Codec<Conversation> CONVERSATION = RecordCodecBuilder.<RawConversation>create(i -> i.group(
            ROLE.listOf(2, 10).fieldOf("roles").forGetter(RawConversation::roles),
            SAID.listOf(1, 20).fieldOf("lines").forGetter(RawConversation::lines),
            FRIENDSHIP.listOf().optionalFieldOf("friendship", List.of()).forGetter(RawConversation::friendship),
            enumCodec(BondStage.class).optionalFieldOf("bond").forGetter(RawConversation::bond),
            Codec.BOOL.optionalFieldOf("begins", false).forGetter(RawConversation::begins),
            DUET.optionalFieldOf("duet").forGetter(RawConversation::duet)
    ).apply(i, RawConversation::new)).comapFlatMap(RawConversation::check,
            c -> new RawConversation(c.roles(), c.lines(), c.friendship(), c.bond(), c.begins(), c.duet()));

    private record RawConversation(List<Role> roles, List<Said> lines, List<Friendship> friendship, Optional<BondStage> bond, boolean begins,
                                   Optional<Duet> duet) {
        DataResult<Conversation> check() {
            try {
                return DataResult.success(new Conversation(roles, lines, friendship, bond, begins, duet));
            } catch (IllegalArgumentException e) {
                return DataResult.error(e::getMessage);
            }
        }
    }

    private Codecs() {}

    private static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.comapFlatMap(name -> {
            for (E value : type.getEnumConstants()) {
                if (lowerCase(value).equals(name)) return DataResult.success(value);
            }
            return DataResult.error(() -> "Unknown " + type.getSimpleName() + ": " + name);
        }, Codecs::lowerCase);
    }

    public static String name(Wishes.Wish wish) {
        return lowerCase((Enum<?>) wish);
    }

    /** The kind of a ritual in one word. */
    public static String name(Ritual ritual) {
        return switch (ritual) {
            case Ritual.Thanks r -> "thanks";
            case Ritual.Waterfall r -> "waterfall";
            case Ritual.Remembered r -> "remembered";
            case Ritual.Tales r -> "tales";
        };
    }

    public static String lowerCase(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
