package io.github.halty323.tsukumogami.core;

/** The numbers behind what spirits do for the player. Every level is one from {@link PowerLevel}. */
public final class Powers {
    private Powers() {}

    /** A lantern in a tool makes ores glow this many blocks around the player. */
    public static int oreRadius(int level) {
        return 1 + 2 * level;
    }

    /** Ores glow for three of every ten seconds, so they don't cover the view all the time. */
    public static boolean oresGlowAt(long time) {
        return time % 200 < 60;
    }

    /** A lantern in a sword lights up what the player hits. */
    public static int markTicks(int level) {
        return 100 * level;
    }

    /**
     * Lanterns in armor light up monsters in the dark.
     *
     * @param level the highest of all pieces
     */
    public static int monsterRadius(int level, int pieces) {
        return pieces == 0 ? 0 : 4 + 4 * level + 2 * (pieces - 1);
    }

    /** A broom in armor sweeps an arrow aside. Several pieces add up. */
    public static float sweepChance(int level) {
        return 0.01F + 0.03F * level;
    }
}
