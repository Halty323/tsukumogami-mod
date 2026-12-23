package io.github.halty323.tsukumogami.core;

/** How a spirit's temperament changes its talent. It never makes one weaker. */
public final class Style {
    /** 2 hearts of the usual 10. */
    private static final float DESPERATE = 0.2F;
    private static final float DESPERATE_FACTOR = 2;
    private static final float PER_STREAK = 0.1F;
    private static final float LONGEST_STREAK_FACTOR = 2;
    public static final int PATIENT_TICKS = 200;
    private static final float RARE_FACTOR = 4;
    public static final float SILLY_CHANCE = 1 / 8F;
    private static final float STEADY_FACTOR = 1.3F;

    /**
     * What just happened to the player.
     *
     * @param healthShare   1 at full health
     * @param streak        monsters killed and ores mined since something hurt the player
     * @param ticksSinceUse how long this spirit has rested
     * @param roll          pure chance, from 0 to 1
     */
    public record StyleState(float healthShare, int streak, long ticksSinceUse, float roll) {}

    private Style() {}

    public static float factor(Temperament temperament, StyleState state) {
        return switch (temperament) {
            case GRUMPY -> 1 + (DESPERATE_FACTOR - 1) * Math.clamp((1 - state.healthShare()) / (1 - DESPERATE), 0, 1);
            case VAIN -> Math.min(1 + PER_STREAK * Math.max(0, state.streak()), LONGEST_STREAK_FACTOR);
            case PATIENT -> state.ticksSinceUse() >= PATIENT_TICKS ? RARE_FACTOR : 1;
            case PLAYFUL -> isSilly(temperament, state) ? RARE_FACTOR : 1;
        };
    }

    /** For armor that works all the time, so there is no single use to wait for. */
    public static float steadyFactor(Temperament temperament, StyleState state) {
        return switch (temperament) {
            case GRUMPY, VAIN -> factor(temperament, state);
            case PATIENT, PLAYFUL -> STEADY_FACTOR;
        };
    }

    /** Whether this use comes with silly sounds. */
    public static boolean isSilly(Temperament temperament, StyleState state) {
        return temperament == Temperament.PLAYFUL && state.roll() < SILLY_CHANCE;
    }
}
