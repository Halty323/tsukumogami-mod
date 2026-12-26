package io.github.halty323.tsukumogami.game.prank;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.kakuriyo.Kakuriyo;
import io.github.halty323.tsukumogami.game.terror.FollowerScene;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class Pranks {
    private static final List<Prank> ALL = List.of(new SwapWithFood(), new CreeperHiss(), new RenameItself(), new RefuseSwing(), new SnapShut(),
            new Moustache());
    private static final int SAFE_TICKS_AFTER_HIT = 200;
    private static final float THREE_HEARTS = 6;
    /** The spirit gloats a moment later, so the prank has time to work. */
    private static final int TICKS_UNTIL_LINE = 60;

    private Pranks() {}

    /** @return false when no prank can run right now */
    public static boolean runOne(ServerPlayer player, ItemStack spiritItem, RandomGenerator rng) {
        var possible = ALL.stream().filter(prank -> prank.canRun(player, spiritItem)).toList();
        if (possible.isEmpty()) return false;
        var prank = possible.get(rng.nextInt(possible.size()));
        prank.run(player, spiritItem, rng);
        if (!prank.gloats()) return true;
        SpiritItems.spiritOf(spiritItem).ifPresent(spirit -> Speech.linesFor(player, spirit.kind())
                .pick(LineUse.PRANK, spirit, rng)
                .ifPresent(text -> Speech.sayLater(player, spirit, text, TICKS_UNTIL_LINE)));
        return true;
    }

    /** Mischief must be fun, so it never happens in danger or while a container is open. In Kakuriyo, nobody dares to. */
    public static boolean isBadMoment(ServerPlayer player) {
        return player.level().getGameTime() - player.getData(ModAttachments.LAST_HURT) < SAFE_TICKS_AFTER_HIT
                || player.containerMenu != player.inventoryMenu
                || player.fallDistance > 1
                || player.isFallFlying()
                || player.isInLava()
                || player.getHealth() < THREE_HEARTS
                || FollowerScene.isRunning(player)
                || Falling.isRunning(player)
                || Kakuriyo.isIn(player);
    }
}
