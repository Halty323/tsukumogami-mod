package io.github.halty323.tsukumogami.game.machine.copy;

import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.machine.Place;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A copy that has grown legs. It runs around inside the rope until somebody catches it or it gets tired, and then it goes into its chest. Nothing
 * can hurt it, and it can't get lost.
 */
public final class Runaway extends Entity {
    public static final int TICKS = 400;
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Runaway.class, EntityDataSerializers.ITEM_STACK);
    private static final double GRAVITY = 0.06;
    private static final double SPEED = 0.27;
    private static final double JUMP = 0.27;
    private static final double SCARED_OF = 7;
    /** So that it doesn't stick in the rope. */
    private static final double INSIDE = 0.4;
    private static final int STEPS = 2;
    /** In radians. It never runs quite straight. */
    private static final float SWERVE = 1.1F;

    private BoundingBox box = new BoundingBox(0, 0, 0, 0, 0, 0);
    private int ticksLeft = TICKS;

    public Runaway(EntityType<? extends Runaway> type, Level level) {
        super(type, level);
    }

    /** @param box it never leaves this */
    public static Runaway jumpOut(ServerLevel level, Vec3 from, ItemStack item, BoundingBox box) {
        var runaway = new Runaway(ModEntities.RUNAWAY.get(), level);
        runaway.entityData.set(ITEM, item.copy());
        runaway.box = box;
        runaway.setPos(from);
        float to = level.getRandom().nextFloat() * Mth.TWO_PI;
        runaway.setDeltaMovement(Mth.cos(to) * SPEED, JUMP, Mth.sin(to) * SPEED);
        level.addFreshEntity(runaway);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 1.6F);
        return runaway;
    }

    public ItemStack item() {
        return entityData.get(ITEM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, STEPS);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (item().isEmpty()) {
            discard();
        } else if (--ticksLeft <= 0) {
            giveUp(level);
        } else {
            run(level);
        }
    }

    private void run(ServerLevel level) {
        if (onGround() || isInWater()) hop(level);
        setDeltaMovement(getDeltaMovement().add(0, -GRAVITY, 0));
        move(MoverType.SELF, getDeltaMovement());
        var way = getDeltaMovement();
        if (way.horizontalDistanceSqr() > 1e-4) setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        double x = Math.clamp(getX(), box.minX() + INSIDE, box.maxX() + 1 - INSIDE);
        double y = Math.clamp(getY(), box.minY(), box.maxY() + 1 - getBbHeight());
        double z = Math.clamp(getZ(), box.minZ() + INSIDE, box.maxZ() + 1 - INSIDE);
        // Without a floor, it runs along the lower end of the rope.
        if (y > getY()) setOnGround(true);
        if (x != getX() || y != getY() || z != getZ()) setPos(x, y, z);
    }

    /** Away from whoever is close, but not into a corner. */
    private void hop(ServerLevel level) {
        var middle = Vec3.atBottomCenterOf(box.getCenter());
        var hunter = level.getNearestPlayer(this, SCARED_OF);
        var away = hunter == null ? getDeltaMovement() : position().subtract(hunter.position());
        away = new Vec3(away.x, 0, away.z).normalize();
        var inside = new Vec3(middle.x - getX(), 0, middle.z - getZ());
        double edge = Math.max(Math.abs(inside.x) / Math.max(1, box.getXSpan() / 2.0), Math.abs(inside.z) / Math.max(1, box.getZSpan() / 2.0));
        var way = away.add(inside.normalize().scale(horizontalCollision ? 1.5 : edge * edge * 1.3));
        if (way.lengthSqr() < 1e-3) way = new Vec3(1, 0, 0);
        way = way.normalize().yRot((level.getRandom().nextFloat() - 0.5F) * 2 * SWERVE).scale(SPEED);
        setDeltaMovement(way.x, horizontalCollision ? JUMP * 1.5 : JUMP, way.z);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RABBIT_JUMP, SoundSource.BLOCKS, 0.5F, 1.6F);
    }

    // The end

    /** It walks into the chest where it belongs, or lies down if there's no room. */
    private void giveUp(ServerLevel level) {
        var rest = Place.bring(level, blockPosition(), item());
        entityData.set(ITEM, ItemStack.EMPTY);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 0.4F, 0.7F);
        if (!rest.isEmpty()) {
            var lying = new ItemEntity(level, getX(), getY(), getZ(), rest, 0, 0.1, 0);
            lying.setUnlimitedLifetime();
            level.addFreshEntity(lying);
        }
        discard();
    }

    private void isCaughtBy(ServerPlayer player) {
        if (isRemoved() || item().isEmpty()) return;
        var item = item().copy();
        entityData.set(ITEM, ItemStack.EMPTY);
        player.level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
        player.getInventory().placeItemBackInInventory(item, Prediction.SERVER_ONLY);
        discard();
    }

    @Override
    public void playerTouch(Player player) {
        // Not in the very moment when it jumps out.
        if (player instanceof ServerPlayer hunter && !player.isSpectator() && ticksLeft < TICKS - 15) isCaughtBy(hunter);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (player instanceof ServerPlayer hunter) isCaughtBy(hunter);
        return InteractionResult.SUCCESS;
    }

    /** To hit it means to catch it. Nothing else touches it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getDirectEntity() instanceof ServerPlayer hunter) isCaughtBy(hunter);
        return false;
    }

    @Override
    public void kill(ServerLevel level) {
        giveUp(level);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canUsePortal(boolean isPassenger) {
        return false;
    }

    // Saving

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        entityData.set(ITEM, input.read("item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        box = input.read("box", BoundingBox.CODEC).orElseGet(() -> new BoundingBox(blockPosition()).inflatedBy(3));
        ticksLeft = input.getIntOr("ticks_left", TICKS);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("item", ItemStack.OPTIONAL_CODEC, item());
        output.store("box", BoundingBox.CODEC, box);
        output.putInt("ticks_left", ticksLeft);
    }
}
