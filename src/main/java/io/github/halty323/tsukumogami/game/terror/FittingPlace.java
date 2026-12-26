package io.github.halty323.tsukumogami.game.terror;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;
import io.github.halty323.tsukumogami.game.prank.Pranks;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;

/** Where somebody can walk behind the player: in the dark, on a way with lights, and when nothing else is going on. */
public final class FittingPlace {
    /** What is missing. */
    public enum Missing {
        SWITCHED_OFF, RUNNING, WRONG_GAME_MODE, NO_SPIRIT, BUSY, NOT_ON_THE_GROUND, TOO_BRIGHT, MONSTERS, TOO_SHORT_A_WALK, TOO_FEW_LIGHTS;

        public Component text() {
            return Component.translatable("tsukumogami.command.follower." + Codecs.lowerCase(this));
        }
    }

    static final double FAR_FROM_MONSTERS = 24;
    /** In blocks: as far behind the player as the first step. */
    private static final double SHORTEST_WALK = 12;
    static final int FEWEST_LIGHTS = 3;
    /** What is left of daylight deep inside a building or a cave. */
    private static final int BRIGHTEST_SKY = 3;

    private FittingPlace() {}

    /** The living book isn't one of them. It writes, and doesn't whisper. */
    static List<ItemStack> whoCouldWhisper(ServerPlayer player) {
        return SpiritItems.awakeCarriedBy(player).stream()
                .filter(stack -> SpiritItems.spiritOf(stack).orElseThrow().kind() != SpiritKind.BOOK).toList();
    }

    /** Checks what is quick to find out first. */
    public static Optional<Missing> missing(ServerPlayer player) {
        if (!ServerConfig.isTerrorEnabled() || !ServerConfig.isFollowerEnabled()) return Optional.of(Missing.SWITCHED_OFF);
        if (FollowerScene.isRunning(player)) return Optional.of(Missing.RUNNING);
        if (!player.gameMode.isSurvival()) return Optional.of(Missing.WRONG_GAME_MODE);
        if (whoCouldWhisper(player).isEmpty()) return Optional.of(Missing.NO_SPIRIT);
        if (Pranks.isBadMoment(player) || isBusy(player)) return Optional.of(Missing.BUSY);
        if (!player.onGround() || player.isPassenger() || player.isInWater()) return Optional.of(Missing.NOT_ON_THE_GROUND);
        if (!isDark(player)) return Optional.of(Missing.TOO_BRIGHT);
        if (player.getData(ModAttachments.FOLLOWED).trail().length() < SHORTEST_WALK) return Optional.of(Missing.TOO_SHORT_A_WALK);
        if (isMonsterWithin(player, FAR_FROM_MONSTERS)) return Optional.of(Missing.MONSTERS);
        if (FollowerScene.lightsBehind(player) < FEWEST_LIGHTS) return Optional.of(Missing.TOO_FEW_LIGHTS);
        return Optional.empty();
    }

    /** With something that is a scene of its own. */
    static boolean isBusy(ServerPlayer player) {
        return player.isSleeping() || ReflectionDuel.of(player).isPresent() || !player.getData(ModAttachments.RITUAL_PROGRESS).isEmpty();
    }

    private static boolean isDark(ServerPlayer player) {
        return player.level().isDarkOutside() || player.level().getBrightness(LightLayer.SKY, player.blockPosition()) <= BRIGHTEST_SKY;
    }

    static boolean isMonsterWithin(ServerPlayer player, double blocks) {
        return !player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(blocks), mob -> mob instanceof Enemy && mob.isAlive()).isEmpty();
    }

    /** One that is only in the next cave doesn't count, until it has noticed the player. */
    static boolean isMonsterComing(ServerPlayer player, double near) {
        return !player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FAR_FROM_MONSTERS), mob -> mob instanceof Enemy && mob.isAlive()
                && (mob.getTarget() == player || mob.distanceTo(player) < near)).isEmpty();
    }
}
