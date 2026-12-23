package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.game.power.call.BroomFlight;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Broom and mirror: the player flies, and two reflections on brooms attack from the air. */
final class FlyingSquad extends RunningDuet {
    private static final int SECONDS = 20;
    private final BroomFlight flight;
    private final List<Wingman> squad;

    FlyingSquad(ServerPlayer player, Partners partners) {
        super(player, partners, BroomFlight.LONGEST_LANDING + SECONDS * SECOND, false);
        flight = new BroomFlight(player, partners.first(), SECONDS * SECOND);
        squad = List.of(new Wingman(player, partners.first().spirit(), -1), new Wingman(player, partners.first().spirit(), 1));
        squad.forEach(Wingman::shine);
    }

    static boolean hasRoom(ServerPlayer player) {
        return BroomFlight.hasRoom(player);
    }

    @Override
    protected boolean act() {
        squad.forEach(one -> one.fly(damage(1)));
        return flight.tick();
    }

    @Override
    public void end() {
        super.end();
        flight.end();
        for (var one : squad) {
            one.shine();
            one.leave();
        }
    }
}
