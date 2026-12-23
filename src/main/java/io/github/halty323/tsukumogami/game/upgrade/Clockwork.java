package io.github.halty323.tsukumogami.game.upgrade;

import io.github.halty323.tsukumogami.game.ModAttachments;
import net.minecraft.server.level.ServerPlayer;

/** What the upgrades of one player are doing. Not saved. */
public final class Clockwork {
    static final int PAUSE_TICKS = 40;

    private boolean running;
    boolean sparkUsed;
    int spin;
    int idleTicks = PAUSE_TICKS;
    /** Game time. */
    long nextTea;

    /** Whether an upgrade or a spirit is working for this player right now. */
    public static boolean isRunning(ServerPlayer player) {
        return player.getData(ModAttachments.CLOCKWORK).running;
    }

    /** Lets an upgrade or a spirit break blocks or hurt monsters. Meanwhile, that starts no other upgrade and no other power. */
    public static void quietly(ServerPlayer player, Runnable work) {
        var clockwork = player.getData(ModAttachments.CLOCKWORK);
        boolean before = clockwork.running;
        clockwork.running = true;
        try {
            work.run();
        } finally {
            clockwork.running = before;
        }
    }
}
