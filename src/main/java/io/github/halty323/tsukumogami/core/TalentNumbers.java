package io.github.halty323.tsukumogami.core;

/**
 * All numbers of the talents. Levels are 1 to 5: up to 3 from {@link PowerLevel} and up to 2 from spirit lenses.
 * Chances and percentages are parts of 1. A {@link Style} may multiply most of them.
 *
 * <p>With a happy spirit (3) in diamond gear, a sword does about twice the damage of a netherite one, and a pickaxe that melts or
 * copies ores brings home about twice as much, when all of them have the same enchantments.
 */
public final class TalentNumbers {
    // Lantern
    public static final int SOUL_FIRE_SECONDS = 4;
    public static final int SOUL_FIRE_JUMP_BLOCKS = 5;
    public static final int ATTACKERS_BURN_SECONDS = 3;
    /** From here on, lava is just warm water. */
    public static final float FIREPROOF = 1;
    // Broom
    public static final int SWEEP_EVERY = 3;
    public static final int SWEEP_BLOCKS = 4;
    public static final float MOST_DODGES = 0.5F;
    // Umbrella
    public static final int HOLD_BACK_SECONDS = 10;
    public static final int PIECES_TO_GLIDE = 2;
    // Mirror
    public static final int ECHO_TICKS = 10;
    public static final float MOST_THROWN_BACK = 1.5F;
    // Lute
    public static final int CHARMED_SECONDS = 15;
    public static final int LULLABY_BLOCKS = 8;
    public static final float SLOWEST = 0.6F;
    // Sandals
    public static final int FLYING_TOOL_COOLDOWN_SECONDS = 3;
    public static final int FAR_STRIKE_COOLDOWN_SECONDS = 3;
    /** Besides the usual damage. */
    public static final float FAR_STRIKE_BONUS = 3;
    public static final int RESCUED_HEARTS = 3;
    public static final int RESCUE_BLOCKS = 16;

    private TalentNumbers() {}

    /** Every table goes through here, so no level is too low or too high. */
    static float at(int level, float... numbers) {
        return numbers[Math.clamp(level, 1, numbers.length) - 1];
    }

    static int at(int level, int... numbers) {
        return numbers[Math.clamp(level, 1, numbers.length) - 1];
    }

    // Lantern

    public static float secondIngotChance(int level) {
        return at(level, 0.5F, 0.75F, 1, 1, 1);
    }

    public static float thirdIngotChance(int level) {
        return at(level, 0, 0, 0.25F, 0.5F, 0.75F);
    }

    /** Per second. */
    public static float soulFireDamage(int level) {
        return at(level, 7, 10, 13, 16, 20);
    }

    public static int soulFireJumps(int level) {
        return at(level, 2, 3, 4, 5, 6);
    }

    /** Per piece. */
    public static float lessFireDamage(int level) {
        return at(level, 0.35F, 0.55F, 0.75F, 0.9F, 1);
    }

    // Broom

    /** Blocks of a vein, with the first one. */
    public static int veinBlocks(int level) {
        return at(level, 16, 32, 64, 96, 128);
    }

    /** Of the damage of the third hit. */
    public static float sweepDamage(int level) {
        return at(level, 1.2F, 1.6F, 2.1F, 2.5F, 3);
    }

    /** Per piece. */
    public static float walkFaster(int level) {
        return at(level, 0.06F, 0.09F, 0.12F, 0.15F, 0.18F);
    }

    /** Per piece. */
    public static float dodgeChance(int level) {
        return at(level, 0.04F, 0.06F, 0.09F, 0.12F, 0.15F);
    }

    // Umbrella

    public static int holdBackBlocks(int level) {
        return at(level, 2, 3, 4, 5, 6);
    }

    /** Besides the usual damage. */
    public static float parryBonus(int level) {
        return at(level, 1.5F, 2.2F, 3, 3.7F, 4.5F);
    }

    /** Seconds until the next hit can be swallowed. */
    public static float shelterSeconds(int level) {
        return at(level, 20, 15, 10, 8, 6);
    }

    // Mirror

    public static float copyChance(int level) {
        return at(level, 0.4F, 0.6F, 0.8F, 0.9F, 1);
    }

    /** Of the damage of the first hit. */
    public static float echoDamage(int level) {
        return at(level, 0.8F, 1, 1.2F, 1.35F, 1.5F);
    }

    /** Per piece. */
    public static float thrownBack(int level) {
        return at(level, 0.2F, 0.3F, 0.4F, 0.5F, 0.6F);
    }

    // Lute

    /** How many times the usual experience. */
    public static float experienceTimes(int level) {
        return at(level, 3, 5, 7, 9, 11);
    }

    public static float charmChance(int level) {
        return at(level, 0.12F, 0.18F, 0.25F, 0.32F, 0.4F);
    }

    /** Per piece. */
    public static float lullaby(int level) {
        return at(level, 0.08F, 0.11F, 0.15F, 0.18F, 0.2F);
    }

    // Sandals

    public static int flyingToolBlocks(int level) {
        return at(level, 10, 16, 24, 32, 40);
    }

    public static int farStrikeBlocks(int level) {
        return at(level, 6, 7, 8, 9, 10);
    }

    /** Until the next rescue. */
    public static int rescueSeconds(int level) {
        return at(level, 480, 360, 240, 180, 120);
    }
}
