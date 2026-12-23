package io.github.halty323.tsukumogami.core;

/** All rules that change a spirit's mood. */
public final class Mood {
    /** Carrying a spirit makes it happier only up to this mood. */
    static final int CARRYING_LIMIT = 60;
    static final int NEGLECT_COST = 20;
    public static final long TICKS_PER_DAY = 24_000;
    static final long NEGLECT_AFTER_TICKS = 3 * TICKS_PER_DAY;

    private static final int WEARING_OUT_COST = 15;
    private static final int REPAIR_GAIN = 5;
    private static final int LOVED_METAL_GAIN = 10;
    private static final int HATED_METAL_COST = 15;

    private Mood() {}

    public static Spirit afterWearingOut(Spirit spirit) {
        return spirit.withMood(spirit.mood() - WEARING_OUT_COST);
    }

    public static Spirit afterRepair(Spirit spirit) {
        return spirit.withMood(spirit.mood() + REPAIR_GAIN);
    }

    /** After the spirit's body got a main part of another metal, or it moved into a body of that metal. */
    public static Spirit afterNewMetal(Spirit spirit, String material) {
        if (loves(spirit, material)) return spirit.withMood(spirit.mood() + LOVED_METAL_GAIN);
        return hates(spirit, material) ? spirit.withMood(spirit.mood() - HATED_METAL_COST) : spirit;
    }

    private static boolean loves(Spirit spirit, String material) {
        if (material.equals(JewelSteel.ID)) return JewelSteel.feelingOf(spirit.id()) == JewelSteel.Feeling.LOVES;
        return Wishes.of(spirit.id()).loves().isCalled(material);
    }

    public static boolean hates(Spirit spirit, String material) {
        if (material.equals(JewelSteel.ID)) return JewelSteel.feelingOf(spirit.id()) == JewelSteel.Feeling.HATES;
        return Wishes.of(spirit.id()).hates().isCalled(material);
    }

    public static Spirit afterCarriedMinute(Spirit spirit) {
        return spirit.mood() >= CARRYING_LIMIT ? spirit : spirit.withMood(spirit.mood() + 1);
    }

    /** Call whenever the spirit is with a player again. Safe to call often. */
    public static Spirit afterReunion(Spirit spirit, long now) {
        boolean neglected = now - spirit.lastCarried() > NEGLECT_AFTER_TICKS;
        if (!neglected) return spirit.withLastCarried(now);
        long days = (now - spirit.lastCarried()) / TICKS_PER_DAY;
        return spirit.withMood(spirit.mood() - NEGLECT_COST)
                .remember(new Memory(MemoryType.NEGLECTED, String.valueOf(days), now))
                .withLastCarried(now);
    }
}
