package io.github.halty323.tsukumogami.core.machine;

/** What comes out of the mirror. */
public enum Curse {
    ORDINARY,
    /** It grows legs. */
    RUNS_AWAY,
    /** It can be used, but it isn't quite right until its owner has won it back. */
    CURSED,
    /** It isn't out yet. */
    BEHIND_THE_GLASS;

    private static final double RUNS_AWAY_CHANCE = 0.25;

    /**
     * @param isSingle whether it's a thing that never stacks and never becomes a block, so that it can be told apart from a real one
     * @param random   from 0 to 1
     */
    public static Curse of(double value, boolean isSingle, double random) {
        if (value < MirrorPrice.VALUABLE) return ORDINARY;
        if (value < MirrorPrice.DEAR) return random < RUNS_AWAY_CHANCE ? RUNS_AWAY : ORDINARY;
        return isSingle ? CURSED : BEHIND_THE_GLASS;
    }
}
