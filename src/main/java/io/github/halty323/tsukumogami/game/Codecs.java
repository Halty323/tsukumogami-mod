package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Conversation;
import io.github.halty323.tsukumogami.core.Line;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.MischiefState;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Temperament;
import java.util.Locale;
import net.minecraft.core.UUIDUtil;

/** How the plain records from {@code core} are written to save files and read from data packs. */
public final class Codecs {
    public static final Codec<SpiritKind> KIND = enumCodec(SpiritKind.class);

    public static final Codec<BodyType> BODY_TYPE = enumCodec(BodyType.class);

    private static final Codec<Memory> MEMORY = RecordCodecBuilder.create(i -> i.group(
            enumCodec(MemoryType.class).fieldOf("type").forGetter(Memory::type),
            Codec.STRING.fieldOf("detail").forGetter(Memory::detail),
            Codec.LONG.fieldOf("game_time").forGetter(Memory::gameTime)
    ).apply(i, Memory::new));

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
            LOOK.optionalFieldOf("face", Look.EMPTY).forGetter(Spirit::face)
    ).apply(i, Spirit::new));

    static final MapCodec<MischiefState> MISCHIEF = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.LONG.fieldOf("prank_in").forGetter(MischiefState::prankIn),
            Codec.LONG.fieldOf("cryptic_in").forGetter(MischiefState::crypticIn),
            Codec.LONG.fieldOf("conversation_in").forGetter(MischiefState::conversationIn),
            Codec.LONG.fieldOf("chatter_in").forGetter(MischiefState::chatterIn)
    ).apply(i, MischiefState::new));

    static final Codec<Line> LINE = RecordCodecBuilder.create(i -> i.group(
            enumCodec(LineUse.class).fieldOf("use").forGetter(Line::use),
            Codec.STRING.fieldOf("text").forGetter(Line::text),
            enumCodec(Temperament.class).optionalFieldOf("temperament").forGetter(Line::temperament),
            enumCodec(Quirk.class).optionalFieldOf("quirk").forGetter(Line::quirk),
            enumCodec(MemoryType.class).optionalFieldOf("needs").forGetter(Line::needs)
    ).apply(i, Line::new));

    static final Codec<Conversation> CONVERSATION = RecordCodecBuilder.create(i -> i.group(
            KIND.fieldOf("first").forGetter(Conversation::first),
            KIND.fieldOf("second").forGetter(Conversation::second),
            Codec.STRING.listOf(1, 20).fieldOf("lines").forGetter(Conversation::lines)
    ).apply(i, Conversation::new));

    private Codecs() {}

    private static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.comapFlatMap(name -> {
            for (E value : type.getEnumConstants()) {
                if (lowerCase(value).equals(name)) return DataResult.success(value);
            }
            return DataResult.error(() -> "Unknown " + type.getSimpleName() + ": " + name);
        }, Codecs::lowerCase);
    }

    public static String lowerCase(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
