package io.github.halty323.tsukumogami.game.power;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** Looks like a player and walks like one. It's never saved, and there is nothing to take from it. */
public abstract class PlayerFigure extends Mannequin {
    private int stuck;

    /** Drawn by Minecraft itself. */
    protected PlayerFigure(Level level) {
        super(level);
    }

    @SuppressWarnings("unchecked")
    protected PlayerFigure(EntityType<? extends PlayerFigure> type, Level level) {
        super((EntityType<Mannequin>) (EntityType<?>) type, level);
    }

    /** Otherwise it would say "NPC" below its name. */
    protected final void hideDescription() {
        var tag = new CompoundTag();
        tag.putBoolean("hide_description", true);
        readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, registryAccess(), tag));
    }

    protected final void lookLike(ServerPlayer player, HumanoidArm arm) {
        applyImplicitComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
        setMainArm(arm);
    }

    protected final void wearTheSame(ServerPlayer player) {
        for (var slot : EquipmentSlot.values()) setItemSlot(slot, player.getItemBySlot(slot).copy());
    }

    protected final void appearAt(Vec3 place, float yaw) {
        snapTo(place, yaw, 0);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        stuck = 0;
    }

    protected final void walkTo(Vec3 place, float speed) {
        var way = place.subtract(position());
        setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        setYHeadRot(getYRot());
        setXRot(0);
        setSpeed(speed);
        zza = 1;
        if (horizontalCollision && onGround()) jumpFromGround();
        stuck = getDeltaMovement().horizontalDistanceSqr() < 0.001 ? stuck + 1 : 0;
    }

    protected final void stand() {
        xxa = 0;
        zza = 0;
    }

    /** For how many ticks it has tried to walk and got nowhere. */
    protected final int ticksStuck() {
        return stuck;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
