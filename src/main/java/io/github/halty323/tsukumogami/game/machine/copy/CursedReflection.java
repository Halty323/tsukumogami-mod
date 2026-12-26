package io.github.halty323.tsukumogami.game.machine.copy;

import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModEntities;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.power.PlayerFigure;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The player from the other side of the mirror, but not quite. It holds everything in the wrong hand. What it wears is only a picture. */
public final class CursedReflection extends PlayerFigure implements Enemy {
    private static final EntityDataAccessor<DuelPicture> PICTURE = SynchedEntityData.defineId(CursedReflection.class, DuelPicture.SERIALIZER);
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(CursedReflection.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FAKE = SynchedEntityData.defineId(CursedReflection.class, EntityDataSerializers.BOOLEAN);

    /** What it does right now. Players can see it coming. */
    public enum Move { NOTHING, RAISES_ITS_ARM, BLOCKS }

    static final SoundEvent CRASH = SoundEvents.GLASS.breakSound().orElseThrow().value();
    static final SoundEvent KNOCK = SoundEvents.GLASS.hitSound().map(Holder::value).orElse(CRASH);
    private static final double REACH = 3;
    private static final double COMES_AS_CLOSE_AS = 2.4;
    /** Faster than walking, slower than running. */
    private static final float SPEED = 0.115F;
    private static final float TURNS = 25;
    /** While it raises its arm, somebody who steps aside can get out of the way. */
    private static final float TURNS_WHILE_HITTING = 7;
    private static final float HITS_WITHIN = 45;
    private static final int TICKS_TO_RAISE_ARM = 11;
    private static final int TICKS_STUCK = 40;
    private static final int TICKS_OUT_OF_REACH = 70;
    private static final int BLOCK_TICKS = 24;
    private static final int TICKS_BETWEEN_BLOCKS = 110;
    private static final int TICKS_BETWEEN_DODGES = 70;
    private static final float DODGES = 0.5F;
    private static final double KNOCKBACK_RESISTANCE = 0.4;

    private @Nullable ReflectionDuel duel;
    private int ticksUntilBlow = 30;
    private int ticksOfMove;
    private int ticksUntilBlock = 60;
    private int ticksUntilDodge = 50;
    private int ticksOutOfReach;
    private int circling = 1;
    private int experience;
    private boolean hasBurst;
    /** Only for players who look at it: since when it does what it does. */
    private int movesSince;

    public CursedReflection(EntityType<? extends CursedReflection> type, Level level) {
        super(type, level);
    }

    static CursedReflection appear(ReflectionDuel duel, ServerPlayer player, Vec3 place, float yaw, DuelPicture picture, float health, boolean isFake) {
        var level = player.level();
        var reflection = new CursedReflection(ModEntities.CURSED_REFLECTION.get(), level);
        reflection.duel = duel;
        reflection.hideDescription();
        reflection.entityData.set(PICTURE, picture);
        reflection.entityData.set(FAKE, isFake);
        reflection.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.1);
        reflection.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(KNOCKBACK_RESISTANCE);
        reflection.beHealthy(health);
        reflection.setHealth(reflection.getMaxHealth());
        reflection.become(player);
        reflection.appearAt(place, yaw);
        level.addFreshEntity(reflection);
        return reflection;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PICTURE, DuelPicture.NONE);
        builder.define(MOVE, 0);
        builder.define(FAKE, false);
    }

    public DuelPicture picture() {
        return entityData.get(PICTURE);
    }

    void show(DuelPicture.Phase phase) {
        entityData.set(PICTURE, picture().with(phase, level().getGameTime()));
    }

    public Move move() {
        return Move.values()[entityData.get(MOVE)];
    }

    private void start(Move move, int ticks) {
        entityData.set(MOVE, move.ordinal());
        ticksOfMove = ticks;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (MOVE.equals(accessor)) movesSince = tickCount;
    }

    /** From 0 to 1, how far it has got with raising its arm or its guard. */
    public float progressOfMove(float partialTicks) {
        return Math.clamp((tickCount - movesSince + partialTicks) / TICKS_TO_RAISE_ARM, 0, 1);
    }

    public boolean isFake() {
        return entityData.get(FAKE);
    }

    void beHealthy(float health) {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
    }

    /** A mirror can't write in the right direction. */
    @Override
    protected Component getTypeName() {
        return CopyVoice.mirrored(getProfile().name().orElse("?"));
    }

    // What it looks like

    /** Whoever hits it sees themselves in it. */
    void become(ServerPlayer player) {
        // The fakes make the mistake that a mirror never makes.
        lookLike(player, isFake() ? player.getMainArm() : player.getMainArm().getOpposite());
        for (var slot : EquipmentSlot.values()) setItemSlot(slot, pictureOf(slot == EquipmentSlot.MAINHAND ? weaponOf(player) : player.getItemBySlot(slot)));
    }

    /** Those who come with empty hands meet somebody who has looked through their pockets. */
    private static ItemStack weaponOf(ServerPlayer player) {
        var held = player.getMainHandItem();
        if (!held.isEmpty()) return held;
        var inventory = player.getInventory();
        return IntStream.range(0, Inventory.getSelectionSize()).mapToObj(inventory::getItem).filter(stack -> damageOf(stack) > 1)
                .max(Comparator.comparingDouble(CursedReflection::damageOf)).orElse(held);
    }

    private static double damageOf(ItemStack stack) {
        return stack.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND);
    }

    private ItemStack pictureOf(ItemStack stack) {
        var picture = stack.copy();
        if (picture.isEmpty()) return picture;
        boolean shines = picture.hasFoil();
        picture.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        picture.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (shines) picture.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (SpiritItems.spiritOf(picture).isPresent()) {
            picture.set(ModComponents.EXPRESSION.get(), new Expression(Expression.Type.UNCANNY, level().getGameTime(), Integer.MAX_VALUE));
        }
        return picture;
    }

    // The fight

    /** Once per tick. */
    void fight(ServerPlayer enemy, BoundingBox room, int ticksBetweenBlows) {
        if (ticksUntilBlow > 0) ticksUntilBlow--;
        if (ticksUntilBlock > 0) ticksUntilBlock--;
        if (ticksUntilDodge > 0) ticksUntilDodge--;
        if (!room.isInside(blockPosition()) || ticksStuck() > TICKS_STUCK) appearNear(enemy, room);
        // Jumping up to somebody for a moment doesn't count as being there.
        ticksOutOfReach = reaches(enemy) && onGround() ? 0 : ticksOutOfReach + 1;
        if (ticksOutOfReach > TICKS_OUT_OF_REACH) {
            ticksOutOfReach = 0;
            if (!appearNear(enemy, room) || !reaches(enemy)) strikeThroughTheGlass(enemy);
        }
        switch (move()) {
            case RAISES_ITS_ARM -> {
                stand();
                turnTo(enemy, TURNS_WHILE_HITTING);
                if (--ticksOfMove <= 0) strike(enemy, ticksBetweenBlows);
            }
            case BLOCKS -> {
                turnTo(enemy, TURNS_WHILE_HITTING);
                circle(0.3F);
                if (--ticksOfMove <= 0) start(Move.NOTHING, 0);
            }
            case NOTHING -> {
                if (ticksUntilBlow == 0 && reaches(enemy)) {
                    turnTo(enemy, TURNS);
                    start(Move.RAISES_ITS_ARM, TICKS_TO_RAISE_ARM);
                    playSound(SoundEvents.SHEEP_SHEAR, 0.7F, 0.6F);
                    playSound(SoundEvents.ENDERMAN_SCREAM, 0.6F, 0.55F + 0.2F * random.nextFloat());
                } else if (distanceTo(enemy) > COMES_AS_CLOSE_AS) {
                    xxa = 0;
                    walkTo(enemy.position(), SPEED);
                    if (reaches(enemy)) turnTo(enemy, 180);
                } else {
                    turnTo(enemy, TURNS);
                    circle(0.6F);
                    dodge(enemy);
                }
            }
        }
    }

    /** From its eyes to the nearest point of the other. */
    private boolean reaches(LivingEntity enemy) {
        return enemy.getBoundingBox().distanceToSqr(getEyePosition()) <= REACH * REACH && hasLineOfSight(enemy);
    }

    private void turnTo(LivingEntity enemy, float most) {
        var way = enemy.getEyePosition().subtract(getEyePosition());
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, most));
        setYHeadRot(getYRot());
        setXRot((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    private void circle(float speed) {
        if (random.nextInt(50) == 0 || horizontalCollision) circling = -circling;
        setSpeed(SPEED);
        xxa = circling * speed;
        zza = 0;
    }

    /** A quick step to the side, when somebody is about to hit. */
    private void dodge(ServerPlayer enemy) {
        if (ticksUntilDodge > 0 || !onGround() || enemy.getAttackStrengthScale(0) < 0.9F) return;
        ticksUntilDodge = TICKS_BETWEEN_DODGES;
        if (random.nextFloat() > DODGES) return;
        var aside = Vec3.directionFromRotation(0, getYRot() + 90 * circling).add(Vec3.directionFromRotation(0, getYRot()).scale(-0.7));
        setDeltaMovement(aside.x * 0.5, 0.18, aside.z * 0.5);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.4F, 1.8F);
    }

    private void strike(ServerPlayer enemy, int ticksBetweenBlows) {
        start(Move.NOTHING, 0);
        ticksUntilBlow = ticksBetweenBlows + random.nextInt(12);
        swing(InteractionHand.MAIN_HAND, getMainHandItem().getAttackAnimation(), false);
        playSound(SoundEvents.PLAYER_ATTACK_WEAK, 1, 0.7F);
        var way = enemy.position().subtract(position());
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        if (reaches(enemy) && Math.abs(Mth.wrapDegrees(yaw - getYRot())) <= HITS_WITHIN) hit(enemy);
    }

    private void hit(ServerPlayer enemy) {
        if (duel == null || !(level() instanceof ServerLevel level)) return;
        if (isFake()) {
            // It goes right through.
            playSound(KNOCK, 1, 1.4F);
            level.sendParticles(ParticleTypes.END_ROD, enemy.getX(), enemy.getY(0.6), enemy.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
            return;
        }
        enemy.hurtServer(level, level.damageSources().source(ReflectionDuel.DAMAGE, this), duel.blow(enemy));
    }

    /** Nobody is safe on a high pillar or behind a wall. A mirror sees them anyway. */
    private void strikeThroughTheGlass(ServerPlayer enemy) {
        if (!(level() instanceof ServerLevel level)) return;
        lookAt(EntityAnchorArgument.Anchor.EYES, enemy.getEyePosition());
        swing(InteractionHand.MAIN_HAND, getMainHandItem().getAttackAnimation(), false);
        var from = getEyePosition();
        var way = enemy.getBoundingBox().getCenter().subtract(from);
        for (double at = 0; at < way.length(); at += 0.4) {
            var point = from.add(way.normalize().scale(at));
            level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.5F);
        hit(enemy);
    }

    /** @return false when there's no room for it */
    boolean appearNear(ServerPlayer enemy, BoundingBox room) {
        var behind = Vec3.directionFromRotation(0, enemy.getYRot()).scale(-1.8);
        return appearNear(enemy, room, enemy.position().add(behind));
    }

    private boolean appearNear(ServerPlayer enemy, BoundingBox room, Vec3 wanted) {
        var place = freePlace(enemy.level(), BlockPos.containing(wanted), room, enemy.blockPosition());
        if (place.isEmpty()) return false;
        shimmer();
        var at = Vec3.atBottomCenterOf(place.get());
        var way = enemy.position().subtract(at);
        appearAt(at, (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        shimmer();
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5F, 0.6F);
        return true;
    }

    /** @param notHere somebody stands there already */
    static Optional<BlockPos> freePlace(ServerLevel level, BlockPos middle, BoundingBox room, BlockPos notHere) {
        return BlockPos.betweenClosedStream(middle.offset(-2, -2, -2), middle.offset(2, 2, 2)).map(BlockPos::immutable)
                .filter(pos -> !pos.equals(notHere) && room.isInside(pos) && SafePlace.isSafe(level, pos)).min(Comparator.comparingDouble(pos -> pos.distSqr(middle)));
    }

    void appearAround(ServerPlayer enemy, BoundingBox room, float yaw) {
        appearNear(enemy, room, enemy.position().add(Vec3.directionFromRotation(0, yaw).scale(3)));
    }

    /** For this long nothing in front of it gets through. */
    void block(int ticks) {
        start(Move.BLOCKS, ticks);
        ticksUntilBlock = TICKS_BETWEEN_BLOCKS;
    }

    void strikeSoon() {
        ticksUntilBlow = 0;
    }

    void shimmer() {
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 10, 0.25, 0.5, 0.25, 0.04);
    }

    // Being hit

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        var hitter = duel == null ? null : duel.fighterBehind(source);
        if (hitter == null || !duel.isFighting()) return false;
        if (isFake()) {
            duel.fakeIsHit(this);
            return false;
        }
        if (move() == Move.BLOCKS && isInFront(source)) {
            playSound(SoundEvents.SHIELD_BLOCK.value(), 1, 1.3F);
            if (hitter.getMainHandItem().is(ItemTags.AXES)) start(Move.NOTHING, 0);
            return false;
        }
        if (!super.hurtServer(level, source, damage)) return false;
        duel.isHitBy(hitter);
        // It learns.
        if (move() == Move.NOTHING && ticksUntilBlock == 0 && random.nextInt(3) == 0) block(BLOCK_TICKS);
        return true;
    }

    private boolean isInFront(DamageSource source) {
        var from = source.getSourcePosition();
        if (from == null) return false;
        var way = from.subtract(position()).horizontal().normalize();
        return way.dot(Vec3.directionFromRotation(0, getYRot())) > 0;
    }

    /** Its armor is only a picture. */
    @Override
    protected float getDamageAfterArmorAbsorb(DamageSource source, float damage) {
        return damage;
    }

    @Override
    protected float getDamageAfterMagicAbsorb(DamageSource source, float damage) {
        return damage;
    }

    /** No potion and no lullaby gets into a picture. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    /** Only a command can do this. */
    @Override
    public void die(DamageSource source) {
        setHealth(1);
        if (duel == null || isFake()) discard();
        else duel.isBeaten();
    }

    // The end

    void shatter(int pointsOfExperience) {
        duel = null;
        stand();
        experience = pointsOfExperience;
        start(Move.NOTHING, 0);
        show(DuelPicture.Phase.SHATTERS);
        playSound(KNOCK, 1.5F, 0.5F);
    }

    void leave() {
        duel = null;
        stand();
        start(Move.NOTHING, 0);
        show(DuelPicture.Phase.LEAVES);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        var picture = picture();
        long ticks = level.getGameTime() - picture.since();
        switch (picture.phase()) {
            case SHATTERS -> {
                if (!hasBurst && ticks >= DuelPicture.SHATTER_TICKS) burst(level);
                if (ticks >= DuelPicture.SHATTER_TICKS + DuelPicture.SHARD_TICKS || ticks < 0) discard();
            }
            case LEAVES -> {
                if (ticks >= DuelPicture.LEAVE_TICKS || ticks < 0) discard();
            }
            // Nobody leads it anymore.
            default -> {
                if (duel == null || duel.isOver()) discard();
            }
        }
    }

    private void burst(ServerLevel level) {
        hasBurst = true;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), getX(), getY(0.5), getZ(), 80, 0.3, 0.6, 0.3, 0.15);
        level.playSound(null, blockPosition(), CRASH, SoundSource.HOSTILE, 2, 0.6F);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER.breakSound().orElseThrow().value(), SoundSource.HOSTILE, 2, 0.8F);
        if (experience > 0) ExperienceOrb.award(level, position(), experience);
    }

    @Override
    public boolean isPickable() {
        var phase = picture().phase();
        return phase == DuelPicture.Phase.FIGHT || phase == DuelPicture.Phase.DARK;
    }

    @Override
    public boolean canUsePortal(boolean isPassenger) {
        return false;
    }
}
