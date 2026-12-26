package io.github.halty323.tsukumogami.game.kakuriyo;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Somebody in a black hood, who sits there with their back to the player. They never move, but whenever the player looks away for a moment, they have
 * turned their head a little further.
 */
public final class HoodedOne extends Entity {
    /** A little more than what is on the widest screens. */
    private static final double EDGE_OF_THE_EYE = Math.cos(Math.toRadians(65));
    private static final int LOOKED_AWAY = 4;
    private static final float TURN = 38;
    /** Never so far that somebody sees what's under the hood. */
    private static final float FURTHEST_TURN = 114;

    private int unseenTicks;
    private float headTurn;

    public HoodedOne(EntityType<? extends HoodedOne> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Every player's own game decides, because only that knows what they have seen. */
    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        boolean isUnseen = level().players().stream().anyMatch(player -> player.isLocalPlayer() && !isSeenBy(player));
        unseenTicks = isUnseen ? unseenTicks + 1 : 0;
        if (unseenTicks == LOOKED_AWAY) headTurn = Math.min(headTurn + TURN, FURTHEST_TURN);
    }

    private boolean isSeenBy(Player player) {
        var there = getBoundingBox().getCenter().subtract(player.getEyePosition());
        return there.normalize().dot(player.getLookAngle()) > EDGE_OF_THE_EYE;
    }

    /** In degrees. */
    public float headTurn() {
        return headTurn;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
