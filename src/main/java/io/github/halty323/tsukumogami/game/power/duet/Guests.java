package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Dance;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import org.jspecify.annotations.Nullable;

/** Monsters that do something else for a while. Afterwards they remember whom they were after. */
final class Guests {
    private record Guest(LivingEntity monster, @Nullable LivingEntity target) {}

    private final List<Guest> guests;

    Guests(List<LivingEntity> monsters, int ticks) {
        guests = monsters.stream().map(one -> new Guest(one, one instanceof Mob mob ? mob.getTarget() : null)).toList();
        monsters.forEach(one -> Dance.distract(one, ticks));
    }

    /** Those who are still alive. */
    List<LivingEntity> present() {
        return guests.stream().map(Guest::monster).filter(one -> one.isAlive() && !one.isRemoved()).toList();
    }

    /** In every tick, because they have a will of their own. */
    void calm() {
        for (var guest : guests) {
            if (!(guest.monster instanceof Mob mob) || !mob.isAlive()) continue;
            if (Targets.isBoss(mob)) continue;
            mob.getNavigation().stop();
            mob.setTarget(null);
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
        }
    }

    void release() {
        for (var guest : guests) {
            Dance.letGo(guest.monster);
            if (guest.monster instanceof Mob mob && mob.isAlive() && guest.target != null && guest.target.isAlive()) mob.setTarget(guest.target);
        }
    }
}
