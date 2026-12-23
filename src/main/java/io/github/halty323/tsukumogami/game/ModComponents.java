package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.game.book.BookCopy;
import io.github.halty323.tsukumogami.game.machine.RopeMarks;
import io.github.halty323.tsukumogami.game.machine.Sentences;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import io.github.halty323.tsukumogami.game.machine.copy.CopyMark;
import io.github.halty323.tsukumogami.game.prank.PrankName;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Extra data that item stacks can carry. */
public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Tsukumogami.ID);

    // Without ignoreSwapAnimation, the held item would bob each time the spirit's mood changes.
    public static final Supplier<DataComponentType<Spirit>> SPIRIT = COMPONENTS.registerComponentType(
            "spirit", builder -> builder.persistent(Codecs.SPIRIT).ignoreSwapAnimation());

    /** The look of the item itself. The spirit's face is part of the spirit. */
    public static final Supplier<DataComponentType<Look>> BODY_LOOK = COMPONENTS.registerComponentType(
            "body_look", builder -> builder.persistent(Codecs.LOOK));

    /** What a piece of gear is made of. */
    public static final Supplier<DataComponentType<GearParts>> GEAR_PARTS = COMPONENTS.registerComponentType(
            "gear_parts", builder -> builder.persistent(Codecs.GEAR_PARTS));

    /** Missing on gear that was never used. */
    public static final Supplier<DataComponentType<Growth>> GROWTH = COMPONENTS.registerComponentType(
            "growth", builder -> builder.persistent(Codecs.GROWTH).ignoreSwapAnimation());

    /** Missing on gear without any upgrades. */
    public static final Supplier<DataComponentType<Installed>> UPGRADES = COMPONENTS.registerComponentType(
            "upgrades", builder -> builder.persistent(Codecs.INSTALLED));

    /** Present while gear is worn out. */
    public static final Supplier<DataComponentType<Unit>> ASLEEP = COMPONENTS.registerComponentType(
            "asleep", builder -> builder.persistent(Unit.CODEC));

    /** On an old object whose spirit moved out, so no new one wakes up in it. */
    public static final Supplier<DataComponentType<Unit>> EMPTIED = COMPONENTS.registerComponentType(
            "emptied", builder -> builder.persistent(Unit.CODEC));

    /** On a lantern whose flame has gone out. */
    public static final Supplier<DataComponentType<Unit>> WENT_OUT = COMPONENTS.registerComponentType(
            "went_out", builder -> builder.persistent(Unit.CODEC).ignoreSwapAnimation());

    public static final Supplier<DataComponentType<Expression>> EXPRESSION = COMPONENTS.registerComponentType(
            "expression", builder -> builder.persistent(Codecs.EXPRESSION).ignoreSwapAnimation());

    /** The game time until which a tool neither hits nor mines. The client knows it too. */
    public static final Supplier<DataComponentType<Long>> REFUSES_UNTIL = COMPONENTS.registerComponentType(
            "refuses_until", builder -> builder.persistent(Codec.LONG).ignoreSwapAnimation());

    public static final Supplier<DataComponentType<PrankName>> PRANK_NAME = COMPONENTS.registerComponentType(
            "prank_name", builder -> builder.persistent(PrankName.CODEC));

    /** Only on a notebook with a living book in it. */
    public static final Supplier<DataComponentType<BookCopy>> BOOK_COPY = COMPONENTS.registerComponentType(
            "book_copy", builder -> builder.persistent(BookCopy.CODEC));

    /** On a rope that a player is just putting around a room. */
    public static final Supplier<DataComponentType<RopeMarks>> ROPE_MARKS = COMPONENTS.registerComponentType(
            "rope_marks", builder -> builder.persistent(RopeMarks.CODEC).ignoreSwapAnimation());

    /** On a plaque that somebody has written on. */
    public static final Supplier<DataComponentType<Sentence>> SENTENCE = COMPONENTS.registerComponentType(
            "sentence", builder -> builder.persistent(Sentences.CODEC));

    /** On single things that came out of a mirror. */
    public static final Supplier<DataComponentType<CopyMark>> COPY = COMPONENTS.registerComponentType(
            "copy", builder -> builder.persistent(CopyMark.CODEC));

    /** On a mirror in which copies wait until somebody wins them back. */
    public static final Supplier<DataComponentType<BehindGlass>> BEHIND_GLASS = COMPONENTS.registerComponentType(
            "behind_glass", builder -> builder.persistent(BehindGlass.CODEC).ignoreSwapAnimation());

    static {
        // The name in version 0.3.0. Minecraft can't load an item that has a component it doesn't know.
        COMPONENTS.addAlias(Tsukumogami.id("creepy_since"), Tsukumogami.id("expression"));
    }

    private ModComponents() {}
}
