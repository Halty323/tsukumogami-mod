package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.net.Glimpse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Somebody stands at the edge of the view, and is gone when you look. It only exists on this screen. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class Glimpses {
    /** No real entity has a number below zero. */
    private static final int NUMBER = -7_301;
    private static final int LONGEST_TICKS = 160;
    /** In degrees, from the middle of the view. */
    private static final float EDGE = 41;
    private static final float SEEN = 31;
    private static final int TRIES = 12;
    private static final int DEEPEST = 6;

    private static @Nullable Entity shown;
    private static int ticks;

    private Glimpses() {}

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(Glimpse.TYPE, (glimpse, context) -> show(glimpse.creature()));
    }

    private static void show(Identifier creature) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || shown != null) return;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(creature).orElse(null);
        var entity = type == null ? null : type.create(level, EntitySpawnReason.LOAD);
        if (entity == null) return;
        var place = place(level, player, entity);
        if (place == null) return;
        entity.setId(NUMBER);
        entity.setSilent(true);
        if (entity instanceof Mob mob) mob.setNoAi(true);
        var toPlayer = player.position().subtract(place);
        float yaw = (float) Math.toDegrees(Mth.atan2(-toPlayer.x, toPlayer.z));
        entity.snapTo(place.x, place.y, place.z, yaw, 0);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
        level.addEntity(entity);
        shown = entity;
        ticks = 0;
    }

    /** On the ground, to the left or right, where nothing is in the way. */
    private static @Nullable Vec3 place(ClientLevel level, LocalPlayer player, Entity entity) {
        var random = RandomSource.create();
        for (int i = 0; i < TRIES; i++) {
            float yaw = player.getYRot() + (random.nextBoolean() ? EDGE : -EDGE) + random.nextFloat() * 4 - 2;
            var way = Vec3.directionFromRotation(0, yaw).scale(6 + random.nextInt(8));
            var pos = BlockPos.containing(player.getEyePosition().add(way));
            for (int down = 0; down < DEEPEST && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); down++) pos = pos.below();
            var place = Vec3.atBottomCenterOf(pos);
            if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) continue;
            if (!level.noCollision(entity.getType().getDimensions().makeBoundingBox(place))) continue;
            var eyes = place.add(0, entity.getEyeHeight(), 0);
            var hit = level.clip(new ClipContext(player.getEyePosition(), eyes, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.MISS) return place;
        }
        return null;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (shown == null) return;
        var player = Minecraft.getInstance().player;
        var level = Minecraft.getInstance().level;
        if (player != null && level == shown.level() && ++ticks < LONGEST_TICKS && !isSeen(player, shown)) return;
        if (level == shown.level()) level.removeEntity(NUMBER, Entity.RemovalReason.DISCARDED);
        shown = null;
    }

    private static boolean isSeen(LocalPlayer player, Entity entity) {
        var way = entity.getBoundingBox().getCenter().subtract(player.getEyePosition()).multiply(1, 0, 1).normalize();
        return way.dot(player.getViewVector(1).multiply(1, 0, 1).normalize()) > Mth.cos(SEEN * Mth.DEG_TO_RAD);
    }
}
