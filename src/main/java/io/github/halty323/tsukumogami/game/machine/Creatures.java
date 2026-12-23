package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.ItemKey;
import io.github.halty323.tsukumogami.core.machine.Target;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;

/** Which creatures a machine deals with, and which ones it never touches. */
final class Creatures {
    /** Bosses, and others that nobody wants in a room. */
    static final TagKey<EntityType<?>> NEVER_LURED = TagKey.create(Registries.ENTITY_TYPE, Tsukumogami.id("never_lured"));
    /** What a lute can feed. */
    static final TagKey<EntityType<?>> RAISED = TagKey.create(Registries.ENTITY_TYPE, Tsukumogami.id("raised"));

    private Creatures() {}

    static String id(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    static boolean matches(Target target, Entity creature) {
        return target.matches(new ItemKey(id(creature.getType()), "", 0, 1));
    }

    static boolean canBeLured(EntityType<?> type) {
        return type.getCategory() == MobCategory.MONSTER && !type.builtInRegistryHolder().is(NEVER_LURED) && type.canSummon();
    }

    /** The monsters that have killed this player or were killed by them. */
    static List<String> metBy(ServerPlayer player) {
        var stats = player.getStats();
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(Creatures::canBeLured)
                .filter(type -> stats.getValue(Stats.ENTITY_KILLED.get(type)) > 0 || stats.getValue(Stats.ENTITY_KILLED_BY.get(type)) > 0)
                .sorted(Comparator.comparing(type -> type.getDescription().getString())).map(Creatures::id).toList();
    }

    static List<String> toChooseFrom(ServerPlayer player) {
        var met = metBy(player);
        return met.isEmpty() ? List.of(Target.Creature.NOBODY) : met;
    }

    static List<String> raised() {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(type -> type.builtInRegistryHolder().is(RAISED)).map(Creatures::id).sorted().toList();
    }

    /** Players, villagers, pets and everybody with a name. */
    static boolean isDear(LivingEntity creature) {
        return creature instanceof Player || creature instanceof AbstractVillager || creature.hasCustomName()
                || creature instanceof OwnableEntity pet && pet.getOwnerReference() != null
                || creature instanceof TamableAnimal animal && animal.isTame() || creature instanceof AbstractHorse horse && horse.isTamed();
    }
}
