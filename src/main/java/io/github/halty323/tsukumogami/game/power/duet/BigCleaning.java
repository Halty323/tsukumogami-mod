package io.github.halty323.tsukumogami.game.power.duet;

import com.mojang.datafixers.util.Pair;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Dance;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Broom and lute: monsters forget to fight, pick up everything that lies around and bring it to the player. Only the players' games
 * believe that they hold a broom. Nothing in their hands really changes, so nobody can lose a weapon.
 */
final class BigCleaning extends RunningDuet {
    static final int BLOCKS = 16;
    private static final int SECONDS = 20;
    private static final int ITEM_BLOCKS = 32;
    private static final int TICKS_BETWEEN_ORDERS = 5;
    private static final double WALKS = 1.5;
    private static final double REACH = 2;
    private static final double GIVES = 2.5;
    /** Behind a fence or in the water. Then the thing comes to them. */
    private static final int PATIENCE_TICKS = 60;
    /** So that nobody puts it on or picks it up on the way. */
    private static final int PICKUP_DELAY = 10;

    private static final class Cleaner {
        private final Mob monster;
        private @Nullable ItemEntity thing;
        private boolean carries;
        private int ticks;

        private Cleaner(Mob monster) {
            this.monster = monster;
        }
    }

    private final Guests guests;
    private final List<Cleaner> cleaners;
    private final ItemStack broom;

    BigCleaning(ServerPlayer player, Partners partners) {
        super(player, partners, longer(partners, SECONDS));
        var monsters = near(player.position(), BLOCKS);
        guests = new Guests(monsters, ticksLeft);
        cleaners = monsters.stream().filter(one -> one instanceof Mob && !Targets.isBoss(one)).map(one -> new Cleaner((Mob) one)).toList();
        broom = Apparition.itemOf(partners.first().spirit());
        for (var cleaner : cleaners) {
            showInHand(cleaner.monster, broom);
            show(ParticleTypes.POOF, cleaner.monster.getEyePosition(), 6, 0.2, 0.02);
        }
    }

    private void showInHand(Mob monster, ItemStack stack) {
        level().getChunkSource().sendToTrackingPlayers(monster,
                new ClientboundSetEquipmentPacket(monster.getId(), List.of(Pair.of(EquipmentSlot.MAINHAND, stack))));
    }

    /** What nobody else has a right to. Things with a negative age are only for show. */
    private List<ItemEntity> litter() {
        return level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(ITEM_BLOCKS), thing -> thing.isAlive() && thing.tickCount > SECOND && thing.getAge() >= 0
                && (thing.getTarget() == null || thing.getTarget().equals(player.getUUID())));
    }

    @Override
    protected boolean act() {
        Dance.play(player, ticksLeft);
        for (var cleaner : cleaners) {
            if (!cleaner.monster.isAlive()) {
                drop(cleaner);
                continue;
            }
            cleaner.monster.setTarget(null);
            if (cleaner.monster instanceof Creeper creeper) creeper.setSwellDir(-1);
            clean(cleaner);
        }
        return true;
    }

    private void clean(Cleaner cleaner) {
        var monster = cleaner.monster;
        if (cleaner.thing != null && !cleaner.thing.isAlive()) {
            cleaner.thing = null;
            cleaner.carries = false;
        }
        if (cleaner.thing == null) {
            var taken = cleaners.stream().map(one -> one.thing).filter(Objects::nonNull).toList();
            cleaner.thing = litter().stream().filter(thing -> !taken.contains(thing) && thing.distanceTo(player) > GIVES)
                    .min(Comparator.comparingDouble(thing -> thing.distanceToSqr(monster))).orElse(null);
            cleaner.ticks = 0;
            if (cleaner.thing == null) {
                if (ticksLeft % TICKS_BETWEEN_ORDERS == 0) monster.getNavigation().stop();
                return;
            }
        }
        if (!cleaner.carries && cleaner.thing.distanceTo(player) <= GIVES) {
            // The player came to get it.
            cleaner.thing.setNoPickUpDelay();
            cleaner.thing = null;
            return;
        }
        cleaner.thing.setPickUpDelay(PICKUP_DELAY);
        cleaner.ticks++;
        var goal = cleaner.carries ? player : cleaner.thing;
        if (cleaner.ticks % TICKS_BETWEEN_ORDERS == 1) monster.getNavigation().moveTo(goal, WALKS);
        monster.getLookControl().setLookAt(goal);
        boolean isThere = monster.distanceTo(goal) <= (cleaner.carries ? GIVES : REACH) + monster.getBbWidth() / 2 || cleaner.ticks > PATIENCE_TICKS;
        if (cleaner.carries) {
            hold(cleaner.thing, isThere ? player.position() : monster.position().add(0, monster.getBbHeight() + 0.2, 0));
            if (isThere) drop(cleaner);
        } else if (isThere) {
            cleaner.carries = true;
            cleaner.ticks = 0;
            play(SoundEvents.BRUSH_GENERIC, monster.position(), 0.8F, 1.1F);
            show(ParticleTypes.CLOUD, cleaner.thing.position(), 4, 0.2, 0.02);
        }
    }

    private static void hold(ItemEntity thing, Vec3 place) {
        thing.setNoGravity(true);
        thing.setDeltaMovement(Vec3.ZERO);
        thing.setPos(place);
        thing.needsSync = true;
    }

    private static void drop(Cleaner cleaner) {
        if (cleaner.thing != null) {
            cleaner.thing.setNoGravity(false);
            cleaner.thing.setNoPickUpDelay();
        }
        cleaner.thing = null;
        cleaner.carries = false;
    }

    /** Whatever is still lying around comes by itself. */
    @Override
    public void end() {
        super.end();
        cleaners.forEach(BigCleaning::drop);
        if (ticksLeft <= 0) {
            for (var thing : litter()) {
                show(ParticleTypes.CLOUD, thing.position(), 2, 0.1, 0.02);
                thing.setPos(player.position());
                thing.setNoPickUpDelay();
            }
        }
        guests.release();
        for (var cleaner : cleaners) if (!cleaner.monster.isRemoved()) showInHand(cleaner.monster, cleaner.monster.getMainHandItem());
    }
}
