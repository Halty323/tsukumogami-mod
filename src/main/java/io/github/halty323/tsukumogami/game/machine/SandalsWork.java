package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Plaque;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.Place.Task;
import io.github.halty323.tsukumogami.game.net.PaperStep;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/** Sends things to the stand where the other sandal is. They arrive when somebody is near it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class SandalsWork implements Work {
    private static final int[] TICKS_PER_PARCEL = {60, 60, 40, 30, 20};
    /** On the side without a spirit. */
    private static final int USUAL = 3;
    private static final int RUNNER = 200;

    private final ServerLevel level;
    private final Place place;
    private long sentAt;
    private int nextTask;

    SandalsWork(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    @Override
    public void tick(long now) {
        if (now < sentAt) sentAt = now;
        int mood = place.mood(SpiritKind.SANDALS);
        if (now - sentAt < TICKS_PER_PARCEL[(mood == 0 ? USUAL : mood) - 1]) return;
        sentAt = now;
        var tasks = place.tasks(SpiritWork.SEND::equals);
        if (tasks.isEmpty()) return;
        var stand = place.sandal().orElse(null);
        var pair = stand == null ? null : stand.pair().filter(Parcels.Pair::isComplete).orElse(null);
        if (pair == null) return;
        for (int i = 0; i < tasks.size(); i++) {
            if (send(tasks.get(Math.floorMod(nextTask++, tasks.size())), stand, pair)) return;
        }
    }

    private boolean send(Task task, YorishiroBlockEntity stand, Parcels.Pair pair) {
        var stores = place.stores();
        var storage = task.storage() == Plaque.ON_THE_STAND ? null : place.container(task.storage()).orElse(null);
        if (storage == null && task.storage() != Plaque.ON_THE_STAND) return false;
        int most = Integer.MAX_VALUE;
        if (task.isCounting()) {
            var wanted = Stores.about(task.target());
            int count = storage == null ? stores.count(wanted) : stores.count(storage, wanted);
            if (!task.sentence().countHolds(count)) return false;
            most = count - Math.max(0, task.sentence().moreThan());
        }
        var found = (storage == null ? stores.find(item -> Stores.about(task.target()).test(item.getItem()))
                : stores.find(storage, item -> Stores.about(task.target()).test(item.getItem()))).orElse(null);
        if (found == null) return false;
        var parcels = Parcels.of(level.getServer());
        var taken = stores.take(found, Math.min(most, Math.min(found.count(), found.item().toStack().getMaxStackSize())));
        if (taken.isEmpty()) return false;
        var rest = parcels.send(pair, stand.here(), taken);
        boolean isGone = rest.getCount() < taken.getCount();
        var homeless = stores.put(stores.putBack(found, rest));
        if (!homeless.isEmpty()) Block.popResource(level, found.storage().pos().above(), homeless);
        if (isGone) {
            var from = Vec3.atCenterOf(stand.getBlockPos());
            var way = found.storage().landing().subtract(from).multiply(1, 0, 1);
            var at = from.add(way.lengthSqr() < 0.01 ? new Vec3(0.8, 0, 0) : way.normalize().scale(0.8)).add(0, -0.5, 0);
            PaperStep.show(level, new PaperStep(stand.getBlockPos(), RUNNER, PaperStep.Kind.PERSON, at, from, taken, 12));
            stand.sparkle();
        }
        return isGone;
    }

    // Leaving the second one somewhere

    @SubscribeEvent
    static void onUse(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK || event.getPlayer() == null || !event.getPlayer().isSecondaryUseActive()
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof YorishiroBlockEntity stand) || !stand.isFree()) return;
        var spirit = SpiritItems.spiritOf(event.getItemStack()).filter(one -> one.kind() == SpiritKind.SANDALS);
        if (spirit.isEmpty()) return;
        if (event.getPlayer() instanceof ServerPlayer player) {
            stand.leaveSecond(spirit.get().id());
            player.sendOverlayMessage(Component.translatable("tsukumogami.sandals.left"));
        }
        event.cancelWithResult(InteractionResult.SUCCESS);
    }

    static Component describe(GlobalPos there) {
        var pos = there.pos();
        var dimension = there.dimension().identifier();
        return Component.translatable("tsukumogami.sandals.place", pos.getX(), pos.getY(), pos.getZ(),
                Component.translatableWithFallback(dimension.toLanguageKey("dimension"), dimension.getPath().replace('_', ' ')));
    }

    /** What the screen of a stand says about its pair. */
    static Optional<Component> describe(YorishiroBlockEntity stand) {
        var pair = stand.pair().orElse(null);
        if (pair == null) return Optional.empty();
        var there = pair.otherSide(stand.here());
        if (there.isEmpty()) return Optional.of(Component.translatable("tsukumogami.sandals.first_is_away"));
        int waiting = pair.waitingAt(stand.here());
        int beyond = pair.waitingBeyond(stand.here());
        var text = Component.translatable("tsukumogami.sandals.other", describe(there.get()));
        if (waiting > 0) text.append(" ").append(Component.translatable("tsukumogami.sandals.no_room", waiting));
        else if (beyond > 0) text.append(" ").append(Component.translatable("tsukumogami.sandals.waiting", beyond));
        return Optional.of(text);
    }
}
