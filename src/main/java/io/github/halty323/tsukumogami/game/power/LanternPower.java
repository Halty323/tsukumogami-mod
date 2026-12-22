package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.Powers;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.ServerConfig.Power;
import net.minecraft.world.entity.player.Player;

/** What a lantern spirit shows the player. Only their own client draws it, so nobody else sees it. */
public final class LanternPower {
    private LanternPower() {}

    /** @return 0 when no ores glow */
    public static int oreRadius(Player player) {
        var tool = player.getMainHandItem();
        int level = SpiritPower.level(tool, SpiritKind.LANTERN);
        boolean works = level > 0 && SpiritPower.isTool(tool) && !SpiritPower.isSword(tool) && ServerConfig.isEnabled(Power.ORE_GLOW);
        return works ? Powers.oreRadius(level) : 0;
    }

    /** @return how long a monster stays visible after a hit, or 0 */
    public static int markTicks(Player player) {
        var sword = player.getMainHandItem();
        int level = SpiritPower.level(sword, SpiritKind.LANTERN);
        return level > 0 && SpiritPower.isSword(sword) && ServerConfig.isEnabled(Power.MONSTER_GLOW) ? Powers.markTicks(level) : 0;
    }

    /** @return 0 when no monsters in the dark are visible */
    public static int monsterRadius(Player player) {
        if (!ServerConfig.isEnabled(Power.MONSTER_GLOW)) return 0;
        var levels = SpiritPower.armorLevels(player, SpiritKind.LANTERN);
        return Powers.monsterRadius(levels.stream().mapToInt(level -> level).max().orElse(0), levels.size());
    }
}
