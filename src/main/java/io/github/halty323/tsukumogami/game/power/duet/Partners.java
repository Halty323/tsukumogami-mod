package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.call.Caller;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * Two friends that could do a duet right now.
 *
 * @param both  in the order of {@link Duet#kinds}
 * @param level that of the weaker one, or one more when they are inseparable
 */
public record Partners(Duet duet, List<Caller> both, int level) {
    /** The one in the hand with its best friend, or else the two best friends of all. The player's own game asks this too. */
    public static Optional<Partners> of(Player player) {
        var bonds = player.getData(ModAttachments.BONDS);
        var callers = Caller.all(player);
        var pairs = new ArrayList<List<Caller>>();
        for (int i = 0; i < callers.size(); i++) {
            for (int j = i + 1; j < callers.size(); j++) {
                if (bonds.stage(id(callers.get(i)), id(callers.get(j))).isFriendly()
                        && Duet.of(callers.get(i).spirit().kind(), callers.get(j).spirit().kind()).isPresent()) {
                    pairs.add(List.of(callers.get(i), callers.get(j)));
                }
            }
        }
        return pairs.stream().max(Comparator.<List<Caller>>comparingInt(pair -> pair.getFirst().slot() == EquipmentSlot.MAINHAND ? 1 : 0)
                .thenComparingInt(pair -> bonds.minutes(id(pair.get(0)), id(pair.get(1))))).map(pair -> of(pair, bonds));
    }

    private static Partners of(List<Caller> pair, Bonds bonds) {
        var duet = Duet.of(pair.get(0).spirit().kind(), pair.get(1).spirit().kind()).orElseThrow();
        int level = Math.min(pair.get(0).level(), pair.get(1).level());
        if (bonds.stage(id(pair.get(0)), id(pair.get(1))) == BondStage.INSEPARABLE) level++;
        return new Partners(duet, pair.getFirst().spirit().kind() == duet.kinds().getFirst() ? pair : pair.reversed(), level);
    }

    private static UUID id(Caller caller) {
        return caller.spirit().id();
    }

    Caller first() {
        return both.get(0);
    }

    Caller second() {
        return both.get(1);
    }
}
