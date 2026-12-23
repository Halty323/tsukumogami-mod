package io.github.halty323.tsukumogami.game.growth;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.notes.Notebook;
import io.github.halty323.tsukumogami.game.shrine.SmallShrineBlockEntity;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What all rituals have in common. */
public final class Rituals {
    private static final int MOOD_GAIN = 10;
    private static final int DEFAULT_LIGHT = 0xFFC850;
    static final RandomGenerator RNG = RandomGenerator.getDefault();

    private Rituals() {}

    /** The ritual of this kind that the item can hold right now. */
    public static <R extends Ritual> Optional<R> readyFor(ItemStack stack, Class<R> kind) {
        var ritual = GrowthTracker.growthOf(stack).ritual().filter(kind::isInstance).map(kind::cast);
        return ritual.isPresent() && GrowthTracker.isReady(stack) ? ritual : Optional.empty();
    }

    /** The only thing that ever raises a rarity. */
    static void finish(ServerPlayer player, ItemStack stack) {
        finish(player, stack, player.blockPosition());
    }

    static void finish(ServerPlayer player, SmallShrineBlockEntity shrine) {
        var item = shrine.item().copy();
        finish(player, item, shrine.getBlockPos());
        shrine.setItem(item);
    }

    private static void finish(ServerPlayer player, ItemStack stack, BlockPos pos) {
        var growth = GrowthTracker.growthOf(stack).afterRitual();
        stack.set(ModComponents.GROWTH.get(), growth);
        var memory = Memories.memoryOf(MemoryType.GREW, player.level(), pos);
        SpiritItems.update(stack, spirit -> spirit.withMood(spirit.mood() + MOOD_GAIN).remember(memory));
        var spirit = SpiritItems.spiritOf(stack).orElseThrow();
        forget(player, spirit.id());
        Notebook.forgetRitual(player.level().getServer(), spirit.id());
        Speech.sayLine(player, spirit, LineUse.GREW, RNG);
        player.sendSystemMessage(Component.translatable("tsukumogami.grew", stack.getHoverName(), GrowthTooltip.name(growth.rarity()),
                growth.rarity().sockets()).withStyle(ChatFormatting.GRAY));
        var level = player.level();
        level.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5F, 1.2F);
        level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1);
        var center = Vec3.atBottomCenterOf(pos).add(0, 1.2, 0);
        level.sendParticles(new DustParticleOptions(GrowthTooltip.color(growth.rarity()), 1.5F),
                center.x, center.y, center.z, 60, 0.5, 0.7, 0.5, 0);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 25, 0.2, 0.3, 0.2, 0.08);
    }

    /** What time a clock on the wall shows. Dimensions without a day follow the overworld. */
    public static Optional<Ritual.TimeOfDay> timeOfDay(Level level) {
        boolean hasDays = level.dimensionType().defaultClock().isPresent();
        return Ritual.TimeOfDay.at(hasDays ? level.getDefaultClockTime() : level.getOverworldClockTime());
    }

    /** Tells the notebook of the player how far a ritual is, in seconds or tales. */
    static void showProgress(ServerPlayer player, UUID spirit, int done) {
        var progress = new HashMap<>(player.getData(ModAttachments.RITUAL_PROGRESS));
        progress.put(spirit, done);
        player.setData(ModAttachments.RITUAL_PROGRESS, progress);
    }

    static void forget(ServerPlayer player, UUID spirit) {
        var progress = new HashMap<>(player.getData(ModAttachments.RITUAL_PROGRESS));
        if (progress.remove(spirit) != null) player.setData(ModAttachments.RITUAL_PROGRESS, progress);
    }

    /** Runs 20 times per second for each small shrine with an item on it. */
    public static void tickShrine(ServerLevel level, SmallShrineBlockEntity shrine, ShrineRitual state) {
        if (readyFor(shrine.item(), Ritual.Remembered.class).isPresent()) PlaceRitual.tick(level, shrine, state);
        else if (readyFor(shrine.item(), Ritual.Tales.class).isEmpty()) state.stop(level);
        else if (state.isRunning()) TalesRitual.tick(level, shrine, state);
    }

    /** The colour of the spirit's own flame. */
    public static int lightColor(Spirit spirit) {
        var part = spirit.face().parts().get(LookLayer.WISP);
        return part == null ? DEFAULT_LIGHT : part.color();
    }

    static void sparkle(ServerLevel level, BlockPos shrine, Spirit spirit, int count) {
        var pos = Vec3.atBottomCenterOf(shrine).add(0, 1.1, 0);
        level.sendParticles(new DustParticleOptions(lightColor(spirit), 1),
                pos.x, pos.y, pos.z, count, 0.4, 0.4, 0.4, 0);
    }
}
