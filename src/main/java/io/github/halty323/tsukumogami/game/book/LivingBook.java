package io.github.halty323.tsukumogami.game.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritNamesFile;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.net.BookScene;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.net.ReadsBook;
import io.github.halty323.tsukumogami.game.prank.Moustache;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** How each player gets their living book, and gets it back. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class LivingBook {
    /** For those who never sleep. */
    public static final int MORNINGS_WITHOUT_SLEEP = 3;
    private static final int SECOND = 20;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private LivingBook() {}

    /** Not after getting up again before the night was over. */
    @SubscribeEvent
    static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.updateLevel() && !event.wakeImmediately()) arrive(player);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SECOND != 0) return;
        if (!player.isAlive() || player.isSpectator()) return;
        lookThroughThings(player);
        watchTheSky(player, player.level().getDefaultClockTime());
    }

    /** How this player and their book get along, as far as the player knows. */
    public static Friendship stage(Player player) {
        return player.getExistingData(ModAttachments.BOOK).map(OwnBook::stage).orElse(Friendship.STRANGER);
    }

    /** The player's own book, if they carry it. */
    public static Optional<ItemStack> carriedBy(Player player) {
        for (var stack : player.getInventory()) if (isCurrent(stack, player)) return Optional.of(stack);
        return Optional.empty();
    }

    /** Whether this is the player's own living book, and not an old copy of it. */
    public static boolean isCurrent(ItemStack stack, Player player) {
        var copy = stack.get(ModComponents.BOOK_COPY.get());
        return copy != null && copy.belongsTo(player)
                && player.getExistingData(ModAttachments.BOOK).filter(book -> book.copy() == copy.copy()).isPresent();
    }

    /** A notebook among the player's things wakes up. Without one, there suddenly is a book. Nothing happens to those who carry theirs. */
    public static void arrive(ServerPlayer player) {
        if (carriedBy(player).isPresent()) return;
        var before = player.getExistingData(ModAttachments.BOOK);
        var book = before.map(OwnBook::nextCopy).orElseGet(() -> new OwnBook(newSpirit(player), 1, Optional.empty()));
        player.setData(ModAttachments.BOOK, book);
        var notebook = silentNotebook(player);
        var stack = notebook.orElseGet(() -> new ItemStack(GrowthItems.NOTEBOOK.get()));
        wake(player, stack, book);
        if (notebook.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            if (before.isEmpty()) player.sendSystemMessage(Component.translatable("tsukumogami.book.arrives").withStyle(ChatFormatting.GRAY));
        }
        var use = before.isPresent() ? LineUse.BOOK_RETURNS : notebook.isPresent() ? LineUse.WAKE : LineUse.BOOK_ARRIVES;
        Speech.sayLine(player, book.spirit(), use, RNG);
        Steps.did(player, Step.BOOK);
    }

    /** An old scholar who lives in paper. */
    private static Spirit newSpirit(ServerPlayer player) {
        return SpiritFactory.create(SpiritKind.BOOK, SpiritNamesFile.names(), player.level().getGameTime(), RNG)
                .withName(OwnBook.NAME)
                .withPersonality(Temperament.GRUMPY, Quirk.HATES_RAIN)
                .withFace(LookFile.book().randomFace(RNG));
    }

    private static Optional<ItemStack> silentNotebook(ServerPlayer player) {
        for (var stack : player.getInventory()) {
            if (stack.is(GrowthItems.NOTEBOOK.get()) && SpiritItems.spiritOf(stack).isEmpty()) return Optional.of(stack);
        }
        return Optional.empty();
    }

    private static void wake(ServerPlayer player, ItemStack stack, OwnBook book) {
        SpiritItems.setSpirit(stack, book.spirit().withLastCarried(player.level().getGameTime()));
        stack.set(ModComponents.BOOK_COPY.get(), new BookCopy(player.getUUID(), book.copy()));
        stack.set(ModComponents.BODY_LOOK.get(), lookAt(book.stage()));
    }

    /** The better it's treated, the better it looks. */
    private static Look lookAt(Friendship stage) {
        return new Look(Map.of(LookLayer.BODY, new Look.Part(Codecs.lowerCase(stage), 0xFFFFFF)));
    }

    /** Only the pages are left. They're the reader's own anyway. */
    private static void silence(ItemStack stack) {
        RenameItself.restore(stack);
        stack.remove(ModComponents.SPIRIT.get());
        stack.remove(ModComponents.BOOK_COPY.get());
        stack.remove(ModComponents.BODY_LOOK.get());
        stack.remove(ModComponents.EXPRESSION.get());
    }

    /** The spirit leaves old copies as soon as somebody has them. */
    public static void lookThroughThings(ServerPlayer player) {
        boolean found = false;
        for (var stack : player.getInventory()) {
            var copy = stack.get(ModComponents.BOOK_COPY.get());
            if (copy == null) continue;
            var owner = copy.belongsTo(player) ? player : player.level().getServer().getPlayerList().getPlayer(copy.owner());
            if (owner == null) continue;
            if (!isCurrent(stack, owner) || owner == player && found) {
                silence(stack);
            } else if (owner == player) {
                found = true;
                remember(player, stack);
            }
        }
    }

    /** What happens to the spirit in the item happens to the player's book. */
    private static void remember(ServerPlayer player, ItemStack stack) {
        var book = player.getData(ModAttachments.BOOK);
        SpiritItems.spiritOf(stack).filter(spirit -> !spirit.equals(book.spirit()))
                .ifPresent(spirit -> player.setData(ModAttachments.BOOK, book.withSpirit(spirit)));
    }

    /** @param clock the time of the world */
    public static void watchTheSky(ServerPlayer player, long clock) {
        var before = player.getData(ModAttachments.SUNRISES);
        var now = before.at(clock);
        if (now.equals(before)) return;
        player.setData(ModAttachments.SUNRISES, now);
        if (now.seen() == before.seen()) return;
        Moustache.wipeOff(player);
        if (now.seen() >= MORNINGS_WITHOUT_SLEEP || player.hasData(ModAttachments.BOOK)) arrive(player);
    }

    public static void isRead(ServerPlayer player, ReadsBook page) {
        boolean opened = page.open() && !player.getData(ModAttachments.READING).open();
        player.setData(ModAttachments.READING, new Reading(page.open(), page.important()));
        if (!opened) return;
        RuinCompass.look(player);
        carriedBy(player).ifPresent(stack -> open(player, stack));
    }

    /** What the player has earned. The book shows it when it's opened next. Works on both sides. */
    public static Friendship earnedStage(Player player) {
        return Friendship.of(Step.count(player.getData(ModAttachments.BOOK_PROGRESS).done()), player.getData(ModAttachments.WRITINGS).size());
    }

    private static void open(ServerPlayer player, ItemStack stack) {
        player.getData(ModAttachments.BOOK).nextScene(earnedStage(player)).ifPresent(stage -> {
            showScene(player, stack, stage);
            Speech.linesFor(player, SpiritKind.BOOK).pick(LineUse.BOOK_SCENE, SpiritItems.spiritOf(stack).orElseThrow(), RNG)
                    .ifPresent(text -> ModPayloads.send(player, new BookScene(text)));
        });
    }

    /** The next step of the friendship: its face, its cover and maybe its name change. */
    public static void showScene(ServerPlayer player, ItemStack stack, Friendship stage) {
        var book = player.getData(ModAttachments.BOOK).withSpirit(SpiritItems.spiritOf(stack).orElseThrow()).afterScene(stage);
        player.setData(ModAttachments.BOOK, book);
        SpiritItems.setSpirit(stack, book.spirit());
        stack.set(ModComponents.BODY_LOOK.get(), lookAt(stage));
    }
}
