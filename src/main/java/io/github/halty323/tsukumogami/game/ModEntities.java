package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.machine.copy.Runaway;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.call.BroomRide;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entities that spirits bring into the world for a moment. */
public final class ModEntities {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(Tsukumogami.ID);

    public static final DeferredHolder<EntityType<?>, EntityType<Apparition>> APPARITION = ENTITIES.registerEntityType("apparition",
            Apparition::new, MobCategory.MISC, type -> type.noSave().noSummon().noLootTable().fireImmune().sized(0.5F, 0.5F)
                    .clientTrackingRange(8).updateInterval(1));

    /** As tall as a player, so whoever rides it never gets stuck in a ceiling. */
    public static final DeferredHolder<EntityType<?>, EntityType<BroomRide>> BROOM_RIDE = ENTITIES.registerEntityType("broom_ride",
            BroomRide::new, MobCategory.MISC, type -> type.noSummon().noLootTable().fireImmune().sized(0.6F, 1.8F).passengerAttachments(0.6F)
                    .clientTrackingRange(8).updateInterval(1));

    /** A copy with legs. It's saved, so that nobody loses it. */
    public static final DeferredHolder<EntityType<?>, EntityType<Runaway>> RUNAWAY = ENTITIES.registerEntityType("runaway",
            Runaway::new, MobCategory.MISC, type -> type.noSummon().noLootTable().fireImmune().sized(0.5F, 0.7F)
                    .clientTrackingRange(6).updateInterval(1));

    private ModEntities() {}
}
