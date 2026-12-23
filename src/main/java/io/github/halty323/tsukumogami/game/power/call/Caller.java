package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.BondKeeper;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.power.SpiritPower;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The spirit that answers when a player calls.
 *
 * @param slot  where its gear is
 * @param level 1 to 5
 */
public record Caller(EquipmentSlot slot, Spirit spirit, int level, Call call) {
    /** The hand comes first. */
    private static final List<EquipmentSlot> SLOTS =
            List.of(EquipmentSlot.MAINHAND, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** The player's own game asks this too, for the ring beside the hotbar. */
    public static Optional<Caller> of(Player player) {
        return SLOTS.stream().flatMap(slot -> of(player, slot).stream()).findFirst();
    }

    /** Everybody who could come. */
    public static List<Caller> all(Player player) {
        return SLOTS.stream().flatMap(slot -> of(slot, player.getItemBySlot(slot)).stream()).toList();
    }

    /** A friend of the same kind helps. */
    private static Optional<Caller> of(Player player, EquipmentSlot slot) {
        return of(slot, player.getItemBySlot(slot)).map(caller -> BondKeeper.bestFriend(player, caller.spirit(), caller.spirit().kind()::equals).isEmpty()
                ? caller : new Caller(slot, caller.spirit(), caller.level() + BondKeeper.FRIEND_LEVELS, caller.call()));
    }

    private static Optional<Caller> of(EquipmentSlot slot, ItemStack stack) {
        if (!(stack.getItem() instanceof GearItem) || SpiritItems.isAsleep(stack)) return Optional.empty();
        return SpiritItems.spiritOf(stack).flatMap(spirit -> Call.of(spirit.kind())
                .map(call -> new Caller(slot, spirit, SpiritPower.level(stack, spirit.kind()), call)));
    }

    int amount() {
        return amount(call, level);
    }

    /** What {@link Call#amount} says, with the server's setting for the strength of all powers. */
    public static int amount(Call call, int level) {
        int amount = call.amount(level);
        return amount == Integer.MAX_VALUE ? amount : Math.max(1, Math.round(amount * ServerConfig.strength()));
    }

    /** Whether the player still has the gear. A tool may go back into the bag, but armor has to stay on. */
    boolean isStillThere(ServerPlayer player) {
        return slot == EquipmentSlot.MAINHAND
                ? SpiritItems.awakeCarriedBy(player).stream().anyMatch(this::isIn)
                : isIn(player.getItemBySlot(slot)) && !SpiritItems.isAsleep(player.getItemBySlot(slot));
    }

    private boolean isIn(ItemStack stack) {
        return stack.getItem() instanceof GearItem && SpiritItems.spiritOf(stack).filter(one -> one.id().equals(spirit.id())).isPresent();
    }
}
