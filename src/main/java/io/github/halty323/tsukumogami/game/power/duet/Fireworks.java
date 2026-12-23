package io.github.halty323.tsukumogami.game.power.duet;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.phys.Vec3;

/** Fireworks that hurt nobody. */
final class Fireworks {
    private static final List<Integer> COLORS = List.of(0xB3312C, 0xEB8844, 0xDECF2A, 0x41CD34, 0x6689D3, 0xC354CD, 0xF0F0F0);
    private static final byte BURST = 17;

    private Fireworks() {}

    static void burst(ServerLevel level, Vec3 place) {
        var random = level.getRandom();
        var shape = Util.getRandom(List.of(FireworkExplosion.Shape.SMALL_BALL, FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR), random);
        var explosion = new FireworkExplosion(shape, IntList.of(Util.getRandom(COLORS, random), Util.getRandom(COLORS, random)), IntList.of((int) Util.getRandom(COLORS, random)), true, random.nextBoolean());
        var rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new net.minecraft.world.item.component.Fireworks(1, List.of(explosion)));
        var entity = new FireworkRocketEntity(level, place.x, place.y, place.z, rocket);
        level.addFreshEntity(entity);
        // Only the picture and the sound. A real explosion would also hurt whoever stands near.
        level.broadcastEntityEvent(entity, BURST);
        entity.discard();
    }
}
