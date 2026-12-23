package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Mood;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.Transfer;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritPotato;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import java.util.UUID;
import java.util.random.RandomGenerator;
import io.github.halty323.tsukumogami.game.notes.Notebook;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.Unit;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Runs the transfer. It is never saved: until the very end the spirit is in its old body, so if anything interrupts
 * the show, nothing has happened.
 */
public final class TransferShrineBlockEntity extends BlockEntity {
    private static final int DURATION_TICKS = 100;
    private static final int DEFAULT_FLAME = 0xFFC850;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    /** @param spiritItem and {@code body}: exactly these stacks must still be there at the end */
    private record Running(UUID starter, TransferSeats seats, ItemStack spiritItem, ItemStack body) {
        boolean isUndisturbed() {
            return isStillThere(seats.from(), spiritItem) && isStillThere(seats.to(), body);
        }

        private static boolean isStillThere(SmallShrineBlockEntity seat, ItemStack stack) {
            return !seat.isRemoved() && seat.item() == stack;
        }
    }

    private @Nullable Running running;
    private int ticks;

    TransferShrineBlockEntity(BlockPos pos, BlockState state) {
        super(Shrines.TRANSFER_SHRINE_ENTITY.get(), pos, state);
    }

    public boolean isRunning() {
        return running != null;
    }

    void start(ServerPlayer player) {
        if (running != null) return;
        var seats = TransferSeats.around(player.level(), worldPosition);
        if (seats.state() != TransferSeats.State.READY) {
            player.sendSystemMessage(Component.translatable("tsukumogami.transfer." + Codecs.lowerCase(seats.state()))
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        running = new Running(player.getUUID(), seats, seats.from().item(), seats.to().item());
        ticks = 0;
        setLit(true);
        play(SoundEvents.BEACON_ACTIVATE);
    }

    /** Runs 20 times per second on the server. */
    public void tick() {
        if (running == null) {
            // The world was closed in the middle of a transfer.
            if (getBlockState().getValue(TransferShrine.LIT)) setLit(false);
            return;
        }
        if (!running.isUndisturbed()) {
            stop();
            play(SoundEvents.BEACON_DEACTIVATE);
            return;
        }
        ticks++;
        showFlame(running);
        if (ticks < DURATION_TICKS) return;
        var finished = running;
        stop();
        finish(finished);
    }

    private void stop() {
        running = null;
        setLit(false);
    }

    private void finish(Running done) {
        var spirit = SpiritItems.spiritOf(done.spiritItem()).orElseThrow();
        var result = Transfer.resolve(spirit, Wishes.of(spirit.id()), SurroundingsScan.around(level, worldPosition));
        var moved = result.spirit().remember(Memories.memoryOf(MemoryType.MOVED, level, worldPosition));
        var starter = level.getServer().getPlayerList().getPlayer(done.starter());
        // Its next body has to be used first.
        Notebook.forgetRitual(level.getServer(), spirit.id());
        if (result.potato()) {
            moveToPotato(done, moved, starter);
        } else {
            moveToBody(done, moved, starter);
        }
    }

    private void moveToBody(Running done, Spirit moved, @Nullable ServerPlayer starter) {
        var body = done.body().copy();
        if (body.getItem() instanceof GearItem) moved = feelMetal(moved, GearItems.partsOf(body).main());
        SpiritItems.setSpirit(body, moved);
        body.remove(ModComponents.EMPTIED.get());
        done.seats().from().setItem(emptied(done.spiritItem()));
        done.seats().to().setItem(body);
        play(SoundEvents.TOTEM_USE);
        if (starter != null && !SpiritItems.isAsleep(body)) Speech.sayLine(starter, moved, LineUse.MOVED, RNG);
    }

    private Spirit feelMetal(Spirit spirit, String metal) {
        var after = Mood.afterNewMetal(spirit, metal);
        return Mood.hates(spirit, metal) ? after.remember(Memories.memoryOf(MemoryType.PART_SWAPPED, level, worldPosition)) : after;
    }

    /** A potato that fails again stays the same potato. */
    private void moveToPotato(Running done, Spirit moved, @Nullable ServerPlayer starter) {
        if (done.spiritItem().getItem() instanceof SpiritPotato) {
            var potato = done.spiritItem().copy();
            SpiritItems.setSpirit(potato, moved);
            done.seats().from().setItem(potato);
        } else {
            done.seats().from().setItem(emptied(done.spiritItem()));
            give(SpiritPotato.with(moved, RNG), starter);
        }
        play(SoundEvents.CHICKEN_EGG);
        if (starter == null) return;
        starter.sendSystemMessage(Component.translatable("tsukumogami.transfer.potato", Speech.nameOf(moved)).withStyle(ChatFormatting.GRAY));
        Speech.sayLine(starter, moved, LineUse.POTATO, RNG);
    }

    /** Straight into the inventory, because a fire or a cactus may be part of the surroundings. */
    private void give(ItemStack potato, @Nullable ServerPlayer starter) {
        if (starter != null && starter.isAlive() && starter.level() == level) {
            starter.getInventory().placeItemBackInInventory(potato, Prediction.SERVER_ONLY);
        } else {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), potato);
        }
    }

    private static ItemStack emptied(ItemStack old) {
        if (old.getItem() instanceof SpiritPotato) return new ItemStack(Items.POTATO);
        var empty = old.copy();
        RenameItself.restore(empty);
        empty.remove(ModComponents.SPIRIT.get());
        empty.remove(ModComponents.EXPRESSION.get());
        empty.remove(ModComponents.REFUSES_UNTIL.get());
        empty.set(ModComponents.EMPTIED.get(), Unit.INSTANCE);
        if (empty.has(ModComponents.GROWTH.get())) {
            empty.set(ModComponents.GROWTH.get(), GrowthTracker.growthOf(empty).withoutRitual());
        }
        return empty;
    }

    /** The spirit's own flame flies in a high arc from seat to seat. */
    private void showFlame(Running now) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        double way = ticks / (double) DURATION_TICKS;
        var from = Vec3.atCenterOf(now.seats().from().getBlockPos());
        var to = Vec3.atCenterOf(now.seats().to().getBlockPos());
        var at = from.lerp(to, way).add(0, 0.6 + Math.sin(way * Math.PI), 0);
        int color = SpiritItems.spiritOf(now.spiritItem()).map(spirit -> spirit.face().parts().get(LookLayer.WISP))
                .map(part -> part.color()).orElse(DEFAULT_FLAME);
        serverLevel.sendParticles(new DustParticleOptions(color, 1.6F), at.x, at.y, at.z, 6, 0.08, 0.12, 0.08, 0);
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.01);
    }

    private void setLit(boolean lit) {
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(TransferShrine.LIT, lit));
    }

    private void play(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.7F, 1);
    }
}
