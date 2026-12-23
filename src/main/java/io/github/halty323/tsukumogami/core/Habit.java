package io.github.halty323.tsukumogami.core;

/** What a spirit's quirk does for the player. Two spirits with the same quirk don't add up. */
public final class Habit {
    public static final int DARK_LIGHT_LEVEL = 4;
    /** By how much the player mines and hits faster in the dark. */
    public static final float FASTER_IN_THE_DARK = 0.4F;
    /** How much more damage they do in the rain. */
    public static final float STRONGER_IN_THE_RAIN = 0.5F;
    public static final int FEATHER_FALL_BLOCKS = 3;
    public static final int COUNTS_TO = 100;
    /** Three levels' worth at level 10. */
    public static final int EXPERIENCE_FOR_COUNTING = 80;
    public static final int CAT_BLOCKS = 8;
    public static final int LUCK = 1;
    public static final int SHINY_BLOCKS = 8;
    public static final int EXTRA_FOOD = 2;
    public static final float FASTER_AT_NIGHT = 0.15F;

    private Habit() {}

    public static float workFaster(Quirk quirk, int light) {
        return quirk == Quirk.AFRAID_OF_THE_DARK && light <= DARK_LIGHT_LEVEL ? FASTER_IN_THE_DARK : 0;
    }

    public static float moreDamage(Quirk quirk, boolean raining) {
        return quirk == Quirk.HATES_RAIN && raining ? STRONGER_IN_THE_RAIN : 0;
    }

    public static float walkFaster(Quirk quirk, boolean night) {
        return quirk == Quirk.SLEEPWALKS && night ? FASTER_AT_NIGHT : 0;
    }

    public static int luck(Quirk quirk) {
        return quirk == Quirk.HOARDS_SHINY_THINGS ? LUCK : 0;
    }

    /** @param counted blocks and hits, with the newest one */
    public static boolean paysAt(int counted) {
        return counted > 0 && counted % COUNTS_TO == 0;
    }
}
