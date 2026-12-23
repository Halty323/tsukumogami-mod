package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.power.Apparition;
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

    private ModEntities() {}
}
