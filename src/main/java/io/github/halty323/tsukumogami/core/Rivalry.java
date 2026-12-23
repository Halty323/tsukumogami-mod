package io.github.halty323.tsukumogami.core;

import java.util.SplittableRandom;

/** Some spirits are made for rivalry. It only ever helps the player. */
public final class Rivalry {
    /** How much stronger the talents of both are while they are used together. One rival is enough, and more don't add up. */
    public static final float BONUS = 0.15F;
    private static final double CHANCE = 0.15;
    /** Two that are vain, or two that are grumpy. */
    private static final double CHANCE_WHEN_ALIKE = 0.4;

    private Rivalry() {}

    /** Always the same for these two, in either order. */
    public static boolean between(Spirit one, Spirit other) {
        long mixed = mix(one) ^ mix(other);
        return new SplittableRandom(mixed).nextDouble() < chance(one.temperament(), other.temperament());
    }

    private static long mix(Spirit spirit) {
        var id = spirit.id();
        return new SplittableRandom(id.getMostSignificantBits() * 31 + id.getLeastSignificantBits()).nextLong();
    }

    private static double chance(Temperament one, Temperament other) {
        return one == other && (one == Temperament.VAIN || one == Temperament.GRUMPY) ? CHANCE_WHEN_ALIKE : CHANCE;
    }
}
