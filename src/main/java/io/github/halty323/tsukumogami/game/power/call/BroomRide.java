package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.power.Apparition;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The broom that a player rides. Their own game moves it, like a boat, and the server checks it. */
public final class BroomRide extends Apparition {
    private enum Mode {
        FLYING, LANDING,
        /** Sinks slowly, whatever the player does. */
        GLIDING,
        /** The server moves it, and the player only sits there. */
        CARRYING
    }

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(BroomRide.class, EntityDataSerializers.INT);
    /** Blocks per tick. */
    private static final double SPEED = 0.8;
    private static final double RISE = 0.45;
    private static final double SINK = 0.3;
    private static final double LANDING_SPEED = 0.3;
    private static final double GLIDING_SPEED = 0.7;
    private static final double GLIDES_DOWN = 0.12;
    /** How quickly it follows the player's wish. */
    private static final double TURNS = 0.18;

    public BroomRide(EntityType<? extends BroomRide> type, Level level) {
        super(type, level);
        noPhysics = false;
    }

    BroomRide(ServerLevel level, ServerPlayer player, ItemStack item) {
        this(ModEntities.BROOM_RIDE.get(), level);
        show(item, Pose.RIDDEN);
        setPos(player.position());
        setYRot(player.getYRot());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, Mode.FLYING.ordinal());
    }

    /** One that goes where {@link #moveTo} says. */
    public static BroomRide carrying(ServerLevel level, ServerPlayer player, ItemStack item) {
        var ride = new BroomRide(level, player, item);
        ride.carry();
        return ride;
    }

    private Mode mode() {
        return Mode.values()[entityData.get(MODE)];
    }

    void land() {
        entityData.set(MODE, Mode.LANDING.ordinal());
    }

    public boolean isLanding() {
        return mode() == Mode.LANDING;
    }

    public void glide() {
        entityData.set(MODE, Mode.GLIDING.ordinal());
    }

    public void carry() {
        entityData.set(MODE, Mode.CARRYING.ordinal());
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return mode() != Mode.CARRYING && getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isLocalInstanceAuthoritative() || !(getControllingPassenger() instanceof Player player)) return;
        setYRot(player.getYRot());
        setXRot(player.getXRot());
        setDeltaMovement(getDeltaMovement().lerp(wish(player), TURNS));
        move(MoverType.SELF, getDeltaMovement());
    }

    /** Forward is where the player looks, and jumping rises. */
    private Vec3 wish(Player player) {
        var ahead = Vec3.directionFromRotation(mode() == Mode.FLYING ? player.getXRot() : 0, player.getYRot());
        var left = Vec3.directionFromRotation(0, player.getYRot() - 90);
        var way = ahead.scale(player.zza).add(left.scale(player.xxa));
        if (way.lengthSqr() > 1) way = way.normalize();
        if (isLanding()) return way.scale(LANDING_SPEED).add(0, -SINK, 0);
        if (mode() == Mode.GLIDING) return way.scale(GLIDING_SPEED).add(0, -GLIDES_DOWN, 0);
        return way.scale(SPEED).add(0, player.isJumping() ? RISE : 0, 0);
    }

    /** Right where the player sits, because there is always room for them. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return position();
    }

    /** Minecraft only lets players ride what it could save. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }
}
