package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What spirits do to monsters for a while. Minecraft itself ends it in time. */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Tsukumogami.ID);

    private static final int LUTE_COLOR = 0xD8A0E8;

    /** One percent slower for each level. */
    public static final DeferredHolder<MobEffect, MobEffect> LULLABY = EFFECTS.register("lullaby", () -> new Effect()
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Tsukumogami.id("lullaby"), -0.01, Operation.ADD_MULTIPLIED_TOTAL));

    /** The dancer can't walk or attack, and every hit hurts more. */
    public static final DeferredHolder<MobEffect, MobEffect> DANCING = EFFECTS.register("dancing", () -> new Effect()
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Tsukumogami.id("dancing"), -1, Operation.ADD_MULTIPLIED_TOTAL));

    private ModEffects() {}

    /** Minecraft lets nobody else create one. */
    private static final class Effect extends MobEffect {
        Effect() {
            super(MobEffectCategory.HARMFUL, LUTE_COLOR);
        }
    }
}
