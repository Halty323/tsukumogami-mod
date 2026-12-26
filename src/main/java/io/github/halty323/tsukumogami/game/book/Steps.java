package io.github.halty323.tsukumogami.game.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.net.ChapterRead;
import io.github.halty323.tsukumogami.game.net.ChaptersLearned;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.ruin.WritingLoader;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Notices what the player has done, turns it into advancements, and those into chapters of the living book. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Steps extends SimpleCriterionTrigger<Steps.Did> {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, Tsukumogami.ID);
    /** Written as {@code "trigger": "tsukumogami:did", "conditions": {"step": "gear"}}. */
    private static final DeferredHolder<CriterionTrigger<?>, Steps> DID = TRIGGERS.register("did", Steps::new);
    private static final int SECOND = 20;

    record Did(Optional<Holder<LootItemCondition>> player, Step step) implements SimpleInstance {
        static final Codec<Did> CODEC = RecordCodecBuilder.create(i -> i.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Did::player),
                Codecs.STEP.fieldOf("step").forGetter(Did::step)
        ).apply(i, Did::new));
    }

    private Steps() {}

    @Override
    public Codec<Did> codec() {
        return Did.CODEC;
    }

    public static void did(ServerPlayer player, Step step) {
        DID.get().trigger(player, instance -> instance.step() == step);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SECOND != 0 || player.isSpectator()) return;
        for (var step : done(player)) did(player, step);
    }

    /** What can be seen from the player's things and notes. So players who have done it in an older version, or got it from a friend, aren't left out. */
    static Set<Step> done(ServerPlayer player) {
        var done = EnumSet.noneOf(Step.class);
        if (player.hasData(ModAttachments.BOOK)) done.add(Step.BOOK);
        for (var stack : player.getInventory()) {
            var spirit = SpiritItems.spiritOf(stack).filter(one -> one.kind() != SpiritKind.BOOK);
            if (spirit.isPresent()) done.add(Step.SPIRIT);
            if (spirit.filter(one -> one.wishesKnown() > 0).isPresent()) done.add(Step.WISH);
            if (!(stack.getItem() instanceof GearItem)) continue;
            done.add(Step.GEAR);
            if (spirit.isPresent()) done.add(Step.MOVED);
            var rarity = GrowthTracker.growthOf(stack).rarity();
            if (rarity != Rarity.COMMON) done.add(Step.UNCOMMON);
            if (rarity == Rarity.LEGENDARY) done.add(Step.LEGENDARY);
            var upgrades = stack.get(ModComponents.UPGRADES.get());
            if (upgrades != null && !upgrades.sockets().isEmpty()) done.add(Step.UPGRADE);
        }
        for (var page : player.getData(ModAttachments.NOTES).pages()) {
            if (page.ritual().isPresent()) done.add(Step.FORTUNE);
            if (page.machineKnown()) done.add(Step.DREAM);
        }
        return done;
    }

    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!wanted().contains(event.getAdvancement().id().toString())) return;
        var player = event.getEntity();
        updateProgress(player);
        // Before the first morning, there's no book in which it could be written.
        if (!player.hasData(ModAttachments.BOOK)) return;
        BookLoader.index().openedBy(event.getAdvancement().id().toString()).stream().findFirst()
                .ifPresent(chapter -> ModPayloads.send(player, new ChaptersLearned(chapter.id())));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) updateProgress(player);
    }

    /** The advancements that the book is interested in. Any of them can open a chapter, also one from another mod or pack. */
    private static Set<String> wanted() {
        var wanted = new HashSet<String>();
        for (var step : Step.values()) wanted.add(step.id());
        for (var chapter : BookLoader.index().chapters()) chapter.unlockedBy().ifPresent(wanted::add);
        return wanted;
    }

    public static boolean hasDone(ServerPlayer player, Step step) {
        return hasDone(player, step.id());
    }

    private static boolean hasDone(ServerPlayer player, String advancement) {
        var holder = player.level().getServer().getAdvancements().get(Identifier.parse(advancement));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Players' games only know the advancements that they can see, so they get our own list. */
    public static void updateProgress(ServerPlayer player) {
        var before = player.getData(ModAttachments.BOOK_PROGRESS);
        var done = new HashSet<String>();
        for (var id : wanted()) {
            if (hasDone(player, id)) done.add(id);
        }
        var after = before.withDone(done);
        if (!after.equals(before)) player.setData(ModAttachments.BOOK_PROGRESS, after);
    }

    public static void isRead(ServerPlayer player, ChapterRead read) {
        if (BookLoader.index().chapters().stream().noneMatch(chapter -> chapter.id().equals(read.chapter()))) return;
        player.setData(ModAttachments.BOOK_PROGRESS, player.getData(ModAttachments.BOOK_PROGRESS).withRead(read.chapter()));
    }

    /** When a player joins, and for everybody after {@code /reload}. */
    @SubscribeEvent
    static void onDatapackSync(OnDatapackSyncEvent event) {
        var contents = BookContents.of(BookLoader.index().chapters(), event.getPlayerList().getServer().getRecipeManager(), WritingLoader.writings());
        event.getRelevantPlayers().forEach(player -> ModPayloads.send(player, contents));
    }
}
