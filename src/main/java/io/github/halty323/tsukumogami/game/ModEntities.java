package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.kakuriyo.CitySeat;
import io.github.halty323.tsukumogami.game.kakuriyo.HoodedOne;
import io.github.halty323.tsukumogami.game.machine.copy.CursedReflection;
import io.github.halty323.tsukumogami.game.machine.copy.DuelPicture;
import io.github.halty323.tsukumogami.game.machine.copy.Runaway;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.call.BroomRide;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Entities that spirits bring into the world for a moment. */
@EventBusSubscriber(modid = Tsukumogami.ID)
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

    /** Out of a mirror. It's never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<CursedReflection>> CURSED_REFLECTION = ENTITIES.registerEntityType("cursed_reflection",
            CursedReflection::new, MobCategory.MISC, type -> type.noSave().noSummon().noLootTable().sized(0.6F, 1.8F).eyeHeight(1.62F)
                    .clientTrackingRange(10).updateInterval(2));

    /** It has to be saved, because Minecraft lets nobody ride what isn't. */
    public static final DeferredHolder<EntityType<?>, EntityType<CitySeat>> CITY_SEAT = ENTITIES.registerEntityType("city_seat",
            CitySeat::new, MobCategory.MISC, type -> type.noSummon().noLootTable().fireImmune().sized(0.25F, 0.1F).passengerAttachments(0)
                    .clientTrackingRange(8).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<HoodedOne>> HOODED_ONE = ENTITIES.registerEntityType("hooded_one",
            HoodedOne::new, MobCategory.MISC, type -> type.noSave().noSummon().noLootTable().fireImmune().sized(0.7F, 1.2F)
                    .clientTrackingRange(8).updateInterval(20));

    public static final DeferredRegister<EntityDataSerializer<?>> DATA = DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, Tsukumogami.ID);

    static {
        DATA.register("duel_picture", () -> DuelPicture.SERIALIZER);
    }

    private ModEntities() {}

    @SubscribeEvent
    static void giveHealth(EntityAttributeCreationEvent event) {
        event.put(CURSED_REFLECTION.get(), LivingEntity.createLivingAttributes().build());
    }
}
