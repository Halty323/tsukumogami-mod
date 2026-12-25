package io.github.halty323.tsukumogami.core;

import java.util.UUID;
import java.util.random.RandomGenerator;

/** The rules for jewel steel. For the living it's luck. Whoever knows how can make it on purpose. */
public final class JewelSteel {
    /** Its name in {@code gear_materials.json}, and what somebody knows who can make it. */
    public static final String ID = "jewel_steel";
    /** In a hot tatara, one iron dust in so many becomes a lump instead of an ingot. */
    public static final int DUST_PER_LUMP = 64;
    /** What a smelt on purpose takes, from the dust and from the charcoal. */
    public static final int SMELT_AMOUNT = 16;
    public static final int SMELT_TICKS = 2_400;
    /** One spirit in so many loves it, and just as many hate it. */
    private static final int SPIRITS_PER_FEELING = 5;

    public enum Feeling { LOVES, HATES, NONE }

    private JewelSteel() {}

    /** How many of these dusts became lumps. */
    public static int lumps(int dust, RandomGenerator rng) {
        int lumps = 0;
        for (int i = 0; i < dust; i++) if (rng.nextInt(DUST_PER_LUMP) == 0) lumps++;
        return lumps;
    }

    /** Always the same for the same spirit. It comes on top of its {@link Wishes}, so those stay as they were before this steel existed. */
    public static Feeling feelingOf(UUID spiritId) {
        return switch (Math.floorMod(new UUID(~spiritId.getLeastSignificantBits(), spiritId.getMostSignificantBits()).hashCode() * 0x9E3779B9 >>> 8,
                SPIRITS_PER_FEELING)) {
            case 0 -> Feeling.LOVES;
            case 1 -> Feeling.HATES;
            default -> Feeling.NONE;
        };
    }
}
