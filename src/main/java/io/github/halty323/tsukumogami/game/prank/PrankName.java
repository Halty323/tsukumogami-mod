package io.github.halty323.tsukumogami.game.prank;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/** A name the spirit gave itself, and the anvil name to put back at game time {@code until}. */
public record PrankName(Component shown, Optional<Component> original, long until) {
    public static final Codec<PrankName> CODEC = RecordCodecBuilder.create(i -> i.group(
            ComponentSerialization.CODEC.fieldOf("shown").forGetter(PrankName::shown),
            ComponentSerialization.CODEC.optionalFieldOf("original").forGetter(PrankName::original),
            Codec.LONG.fieldOf("until").forGetter(PrankName::until)
    ).apply(i, PrankName::new));
}
