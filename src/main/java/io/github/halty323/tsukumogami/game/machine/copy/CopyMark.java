package io.github.halty323.tsukumogami.game.machine.copy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.game.ModComponents;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/**
 * Only on single things that came out of a mirror, never on things that stack.
 *
 * @param maker     whose mirror it was
 * @param creatures who died for it
 * @param since     game time at which it was made
 */
public record CopyMark(State state, Optional<UUID> maker, List<String> creatures, long since) {
    private static final int TICKS_UNTIL_IT_FADES = 24_000;

    public enum State implements StringRepresentable {
        /** Nothing is wrong with it. */
        PLAIN,
        CURSED,
        WON_BACK;

        static final Codec<State> CODEC = StringRepresentable.fromEnum(State::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<CopyMark> CODEC = RecordCodecBuilder.create(it -> it.group(
            State.CODEC.fieldOf("state").forGetter(CopyMark::state),
            UUIDUtil.CODEC.optionalFieldOf("maker").forGetter(CopyMark::maker),
            Codec.STRING.listOf().optionalFieldOf("creatures", List.of()).forGetter(CopyMark::creatures),
            Codec.LONG.optionalFieldOf("since", 0L).forGetter(CopyMark::since)
    ).apply(it, CopyMark::new));

    public static Optional<CopyMark> of(ItemStack stack) {
        return Optional.ofNullable(stack.get(ModComponents.COPY.get()));
    }

    public static boolean isCursed(ItemStack stack) {
        return of(stack).filter(mark -> mark.state() == State.CURSED).isPresent();
    }

    /** The curse is gone for good. */
    public static void winBack(ItemStack stack) {
        lift(stack, State.WON_BACK);
    }

    /** Where nobody has to fight, it goes away by itself. */
    static void fade(ItemStack stack, long now) {
        if (isCursed(stack) && isOver(of(stack).orElseThrow().since(), now)) lift(stack, State.PLAIN);
    }

    static boolean isOver(long since, long now) {
        return now - since >= TICKS_UNTIL_IT_FADES || now < since;
    }

    private static void lift(ItemStack stack, State state) {
        of(stack).ifPresent(mark -> stack.set(ModComponents.COPY.get(), new CopyMark(state, mark.maker(), List.of(), mark.since())));
    }
}
