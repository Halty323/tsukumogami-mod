package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.Targets;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Looks like the player and fights with their weapon. Nobody can hurt it, and there is nothing to take from it. */
public class Reflection extends Mannequin {
    private static final int SEES_BLOCKS = 14;
    private static final double REACH = 2.5;
    private static final double STAYS_NEAR = 3;
    private static final double LOST = 18;
    private static final float SPEED = 0.17F;
    private static final int TICKS_STUCK = 30;

    private final ServerPlayer player;
    private @Nullable LivingEntity target;
    private int ticksUntilHit;
    private int stuck;

    public Reflection(ServerPlayer player) {
        super(player.level());
        this.player = player;
        applyImplicitComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
        var tag = new CompoundTag();
        // Otherwise it would say "NPC" below its name.
        tag.putBoolean("hide_description", true);
        load(player, tag);
        appearBeside();
        wearTheSame();
    }

    private void load(ServerPlayer player, CompoundTag tag) {
        var profile = getProfile();
        readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), tag));
        applyImplicitComponent(DataComponents.PROFILE, profile);
        setMainArm(player.getMainArm());
    }

    private void appearBeside() {
        var left = Vec3.directionFromRotation(0, player.getYRot() - 90);
        var place = SafePlace.near(player.level(), BlockPos.containing(player.position().add(left.scale(1.5))), 1).map(Vec3::atBottomCenterOf)
                .orElse(player.position());
        snapTo(place, player.getYRot(), 0);
        stuck = 0;
    }

    private void wearTheSame() {
        for (var slot : EquipmentSlot.values()) setItemSlot(slot, player.getItemBySlot(slot).copy());
    }

    /** Once per tick. The player's own hits don't have to wait for it, and it starts no talents. */
    void fight() {
        if (!ItemStack.matches(getMainHandItem(), player.getMainHandItem())) wearTheSame();
        if (ticksUntilHit > 0) ticksUntilHit--;
        if (distanceTo(player) > LOST || stuck > TICKS_STUCK || getY() < level().getMinY()) appearBeside();
        if (target == null || !target.isAlive() || target.distanceTo(player) > SEES_BLOCKS) target = nextTarget();
        if (target != null && distanceTo(target) - target.getBbWidth() / 2 <= REACH && hasLineOfSight(target)) {
            zza = 0;
            lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            if (ticksUntilHit == 0) {
                ticksUntilHit = Mth.ceil(player.getCurrentItemAttackStrengthDelay());
                hit(target, ServerConfig.strength());
            }
        } else if (target != null) {
            walkTo(target.position());
        } else if (distanceTo(player) > STAYS_NEAR) {
            walkTo(player.position());
        } else {
            zza = 0;
            setYRot(player.getYRot());
            setYHeadRot(player.getYRot());
            setXRot(player.getXRot());
        }
    }

    /** Whoever the player fights comes first. */
    private @Nullable LivingEntity nextTarget() {
        var fighting = player.getLastHurtMob();
        if (fighting != null && fighting.isAlive() && fighting.distanceTo(player) <= SEES_BLOCKS && fighting instanceof Enemy
                && Targets.isFairGame(player, fighting)) return fighting;
        return Targets.near(player, player.position(), SEES_BLOCKS, Integer.MAX_VALUE).stream().filter(player::hasLineOfSight).findFirst().orElse(null);
    }

    /** @param times the player's own damage */
    public final void hit(LivingEntity enemy, float times) {
        swing(InteractionHand.MAIN_HAND, getMainHandItem().getAttackAnimation(), false);
        var source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(player.level(), player.getMainHandItem(), enemy, source,
                (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        SpiritDamage.hurt(player, enemy, SpiritDamage.BLOW, damage * times);
        player.level().playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1, 1.3F);
    }

    private void walkTo(Vec3 place) {
        var way = place.subtract(position());
        setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        setYHeadRot(getYRot());
        setXRot(0);
        setSpeed(SPEED);
        zza = 1;
        if (horizontalCollision && onGround()) jumpFromGround();
        stuck = getDeltaMovement().horizontalDistanceSqr() < 0.001 ? stuck + 1 : 0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Neither arrows nor fire. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return true;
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
