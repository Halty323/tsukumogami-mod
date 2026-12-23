package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Who a power may choose by itself, and who it may touch at all. */
public final class Targets {
    /** Too strong to change sides or to stand still. */
    private static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, Tsukumogami.id("bosses"));
    /** Nothing handles more monsters at once. */
    public static final int MOST = 40;

    private Targets() {}

    /**
     * Leaves out endermen and others that do nothing until somebody hits them, a monster with a name, because it's somebody's pet, and
     * those that fight for a player.
     */
    public static boolean isHostile(LivingEntity target, ServerPlayer player) {
        if (!(target instanceof Enemy) || target.hasCustomName() || Charmed.isCharmed(target)
                || target.hasData(ModAttachments.IS_REFLECTION)) return false;
        if (target instanceof NeutralMob neutral) return neutral.isAngryAt(player, player.level());
        return !(target instanceof AbstractPiglin piglin) || piglin.getTarget() != null;
    }

    /** The nearest hostile monsters, never more than 40. */
    public static List<LivingEntity> near(ServerPlayer player, Vec3 middle, double radius, int most) {
        return player.level().getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(radius),
                        target -> target.isAlive() && target.distanceToSqr(middle) <= radius * radius && isHostile(target, player))
                .stream().sorted(Comparator.comparingDouble(target -> target.distanceToSqr(middle))).limit(Math.min(most, MOST)).toList();
    }

    /** Whether a talent may do more than the player's own hit. Pets, villagers and most players only get that. */
    public static boolean isFairGame(ServerPlayer player, LivingEntity target) {
        if (target instanceof Player other) return player.canHarmPlayer(other);
        return !(target instanceof AbstractVillager) && !(target instanceof OwnableEntity pet && pet.getOwnerReference() != null)
                && !Charmed.isCharmed(target) && !target.hasData(ModAttachments.IS_REFLECTION);
    }

    public static boolean isBoss(Entity target) {
        return target.is(BOSSES);
    }
}
