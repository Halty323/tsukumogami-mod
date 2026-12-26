package io.github.halty323.tsukumogami.game.machine.copy;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.Echo;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.net.Glimpse;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.prank.Prank;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import io.github.halty323.tsukumogami.game.prank.RefuseSwing;
import io.github.halty323.tsukumogami.game.prank.RenameItself;
import io.github.halty323.tsukumogami.game.prank.SwapWithFood;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What lives in a cursed copy. It's no spirit: it has no power, no mood, no wishes and no friends. It only repeats. */
public final class CopyVoice {
    /** Letters that are the wrong way round. */
    private static final Style MIRRORED = Style.EMPTY.withFont(new FontDescription.Resource(Tsukumogami.id("mirrored")));
    private static final int ANSWERS_ONE_IN = 3;
    public static final int TICKS_TOO_LATE = 45;
    private static final int TICKS_OF_SILENCE = 2_400;
    private static final int REFUSES_TICKS = 60;
    private static final int TICKS_BETWEEN_GLIMPSES = 5 * 60 * 60 * 20;
    private static final int TICKS_PER_LOOK = 20;
    private static final List<Prank> PRANKS = List.of(new SwapWithFood(), new RefuseTheSwing(), new RenameItself());

    private CopyVoice() {}

    /** The echoes that a player carries. When a real spirit lives in the same thing, the echo is quiet. */
    public static List<ItemStack> carriedBy(ServerPlayer player) {
        var echoes = new ArrayList<ItemStack>();
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (CopyMark.isCursed(stack) && SpiritItems.spiritOf(stack).isEmpty()) echoes.add(stack);
        }
        return echoes;
    }

    /** From right to left. */
    public static MutableComponent mirrored(String text) {
        return Component.literal(new StringBuilder(text).reverse().toString()).withStyle(MIRRORED);
    }

    /** Runs 20 times per second for every player. */
    public static void tick(ServerPlayer player, RandomGenerator rng) {
        long now = player.level().getGameTime();
        var echoes = carriedBy(player);
        if (echoes.isEmpty()) return;
        for (var stack : echoes) {
            RenameItself.restoreIfOver(stack, now);
            RefuseSwing.endIfOver(stack, now);
            if (!ServerConfig.isDuelEnabled()) CopyMark.fade(stack, now);
        }
        if (!FollowerScene.isRunning(player) && now % TICKS_PER_LOOK == 0 && rng.nextInt(TICKS_BETWEEN_GLIMPSES / TICKS_PER_LOOK) == 0) showWhoDied(player, echoes, rng);
    }

    /** A spirit of this player has said something. */
    public static void hear(ServerPlayer player, String text, RandomGenerator rng) {
        var echoes = carriedBy(player);
        long now = player.level().getGameTime();
        if (echoes.isEmpty() || now < player.getData(ModAttachments.ECHO_QUIET_UNTIL) || rng.nextInt(ANSWERS_ONE_IN) != 0) return;
        player.setData(ModAttachments.ECHO_QUIET_UNTIL, now + TICKS_OF_SILENCE);
        var name = echoes.get(rng.nextInt(echoes.size())).getHoverName().getString();
        Speech.echoLater(player, mirrored(name), Echo.of(text, rng), TICKS_TOO_LATE);
    }

    /** While somebody walks behind the player, a spirit tells them not to turn around. This one wants to see it. */
    public static void whisperBack(ServerPlayer player, RandomGenerator rng) {
        var echoes = carriedBy(player);
        if (echoes.isEmpty()) return;
        var name = echoes.get(rng.nextInt(echoes.size())).getHoverName().getString();
        Speech.whisper(player, mirrored(name), mirrored("Turn around."));
    }

    /** @return false when it can't do anything right now */
    public static boolean playPrank(ServerPlayer player, ItemStack echo, RandomGenerator rng) {
        var possible = PRANKS.stream().filter(prank -> prank.canRun(player, echo)).toList();
        if (possible.isEmpty()) return false;
        possible.get(rng.nextInt(possible.size())).run(player, echo, rng);
        return true;
    }

    /** For three seconds, like a spirit that is furious. But the echo doesn't say why. */
    private static final class RefuseTheSwing implements Prank {
        @Override
        public boolean canRun(ServerPlayer player, ItemStack echo) {
            return echo == player.getMainHandItem() && (echo.has(DataComponents.TOOL) || echo.has(DataComponents.WEAPON));
        }

        @Override
        public void run(ServerPlayer player, ItemStack echo, RandomGenerator rng) {
            echo.set(ModComponents.REFUSES_UNTIL.get(), player.level().getGameTime() + REFUSES_TICKS);
        }
    }

    /** Only its owner sees it, for a moment, at the edge of the view. */
    public static boolean showWhoDied(ServerPlayer player, List<ItemStack> echoes, RandomGenerator rng) {
        if (Pranks.isBadMoment(player) || !ServerConfig.isTerrorEnabled()) return false;
        var dead = echoes.stream().flatMap(stack -> CopyMark.of(stack).stream())
                .filter(mark -> mark.maker().filter(player.getUUID()::equals).isPresent()).flatMap(mark -> mark.creatures().stream())
                .map(Identifier::tryParse).filter(id -> id != null).toList();
        if (dead.isEmpty()) return false;
        ModPayloads.send(player, new Glimpse(dead.get(rng.nextInt(dead.size()))));
        return true;
    }
}
