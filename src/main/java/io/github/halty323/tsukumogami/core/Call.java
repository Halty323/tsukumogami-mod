package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/** What a spirit does when the player calls it. */
public enum Call {
    /** How many flames. */
    SOUL_FLAMES(8, 11, 14, 17, 20),
    /** How many seconds the ride takes. */
    BROOM_RIDE(10, 13, 16, 20, 25),
    /** How many times lightning strikes. */
    STORM(8, 11, 14, 17, 20),
    /** How many seconds the reflection fights. */
    REFLECTION(15, 18, 22, 26, 30),
    /** How many seconds they dance. */
    DANCE(5, 6, 7, 8, 10),
    /** How many blocks far the marked place may be. */
    JOURNEY(500, 1_000, 2_500, 5_000, Integer.MAX_VALUE);

    public static final int COOLDOWN_TICKS = 1_800;
    public static final int FLAME_BLOCKS = 16;
    public static final float FLAME_DAMAGE = 10;
    public static final int STORM_BLOCKS = 12;
    public static final float STORM_DAMAGE = 12;
    public static final int DANCE_BLOCKS = 12;
    /** Besides the usual damage. */
    public static final float DANCER_BONUS = 2;
    public static final float SWAYING_BOSS_BONUS = 0.5F;
    /** After a journey, how long the way back stays open. */
    public static final int WAY_BACK_TICKS = 600;

    private final int[] amounts;

    Call(int... amounts) {
        this.amounts = amounts;
    }

    public static Optional<Call> of(SpiritKind kind) {
        return Optional.ofNullable(switch (kind) {
            case LANTERN -> SOUL_FLAMES;
            case BROOM -> BROOM_RIDE;
            case UMBRELLA -> STORM;
            case MIRROR -> REFLECTION;
            case LUTE -> DANCE;
            case SANDALS -> JOURNEY;
            case BOOK -> null;
        });
    }

    /** What it counts is written beside each call above. */
    public int amount(int level) {
        return TalentNumbers.at(level, amounts);
    }
}
