package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * What a spirit wants around it when it moves to another body, and how it feels about metals.
 *
 * @param loves never the same as {@code hates}
 */
public record Wishes(Warmth warmth, Company company, Metal loves, Metal hates) {
    public static final int COUNT = 3;
    static final int OFFERING_GAIN = 5;

    /** One thing that a spirit can ask for. */
    public sealed interface Wish {}

    public enum Warmth implements Wish { HOT, COLD }

    public enum Company implements Wish { WATER, PLANTS, BOOKS }

    public enum Metal implements Wish {
        COPPER, IRON, GOLD;

        /** Whether this is the name of the metal in {@code gear_materials.json}. */
        boolean isCalled(String material) {
            return name().toLowerCase(Locale.ROOT).equals(material);
        }
    }

    /** Always the same for the same spirit, in every version of the mod. */
    public static Wishes of(UUID spiritId) {
        var rng = new Random(spiritId.getMostSignificantBits() * 31 + spiritId.getLeastSignificantBits());
        var metals = Metal.values();
        int loves = rng.nextInt(metals.length);
        int hates = (loves + 1 + rng.nextInt(metals.length - 1)) % metals.length;
        return new Wishes(Warmth.values()[rng.nextInt(2)], Company.values()[rng.nextInt(3)], metals[loves], metals[hates]);
    }

    /** In the order in which the spirit tells them. */
    public List<Wish> inOrder() {
        return List.of(warmth, company, loves);
    }

    /** Teaches the next wish, or cheers the spirit up when all are known. Empty when it had enough for today. */
    public static Optional<Spirit> afterOffering(Spirit spirit, long now) {
        if (spirit.wishesKnown() < COUNT) return Optional.of(spirit.withWishesKnown(spirit.wishesKnown() + 1));
        long since = now - spirit.lastOffering();
        // The clock runs backwards when an item was brought over from another world.
        if (since >= 0 && since < Mood.TICKS_PER_DAY) return Optional.empty();
        return Optional.of(spirit.withMood(spirit.mood() + OFFERING_GAIN).withLastOffering(now));
    }
}
