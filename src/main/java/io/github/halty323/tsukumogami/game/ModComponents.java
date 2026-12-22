package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.prank.PrankName;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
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

    /** The game time when the spirit last did something creepy. Its face shows it for a moment. */
    public static final Supplier<DataComponentType<Long>> CREEPY_SINCE = COMPONENTS.registerComponentType(
            "creepy_since", builder -> builder.persistent(Codec.LONG).ignoreSwapAnimation());

    public static final Supplier<DataComponentType<PrankName>> PRANK_NAME = COMPONENTS.registerComponentType(
            "prank_name", builder -> builder.persistent(PrankName.CODEC));

    private ModComponents() {}
}
