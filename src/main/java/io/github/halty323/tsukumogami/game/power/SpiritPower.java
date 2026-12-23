package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.PowerLevel;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Finds the gear with a power that works right now. */
public final class SpiritPower {
    private static final List<EquipmentSlot> ARMOR =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private SpiritPower() {}

    /** @return 1 to 3, up to 2 more with spirit lenses, or 0 without a spirit of this kind or while it sleeps */
    public static int level(ItemStack stack, SpiritKind kind) {
        if (SpiritItems.isAsleep(stack)) return 0;
        return SpiritItems.spiritOf(stack).filter(spirit -> spirit.kind() == kind)
                .map(spirit -> PowerLevel.of(MoodLevel.of(spirit.mood())) + UpgradeItems.activeAmount(stack, Upgrade.SPIRIT_LENS)).orElse(0);
    }

    static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof SpiritBody item && item.body().isTool();
    }

    static boolean isSword(ItemStack stack) {
        return stack.getItem() instanceof SpiritBody item && item.body() == BodyType.SWORD;
    }

    /** The levels of all worn pieces with a spirit of this kind that is awake. */
    static List<Integer> armorLevels(Player player, SpiritKind kind) {
        return worn(player).map(stack -> level(stack, kind)).filter(level -> level > 0).toList();
    }

    /** Armor only. A lantern on somebody's head has no power. */
    static Stream<ItemStack> worn(Player player) {
        return ARMOR.stream().map(player::getItemBySlot)
                .filter(stack -> stack.getItem() instanceof SpiritBody item && item.body().isArmor());
    }
}
