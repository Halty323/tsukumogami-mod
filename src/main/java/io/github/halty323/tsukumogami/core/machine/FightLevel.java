package io.github.halty323.tsukumogami.core.machine;

/** How hard the fight against the player's own reflection is. It measures itself against the player, so better gear never makes it trivial. */
public enum FightLevel {
    FINE(0, 2, 0.15F, 10),
    PRECIOUS(4_096, 4, 0.2F, 20),
    TREASURE(16_384, 7, 0.3F, 35);

    /** All that hits within this time counts as one hit. */
    public static final int TICKS_PER_HIT = 10;
    /** Every friend makes it so much healthier. */
    public static final float PER_FRIEND = 0.6F;

    /** How rare Minecraft says a thing is. */
    public enum ItemRarity { COMMON, UNCOMMON, RARE, EPIC }

    private final double from;
    private final float health;
    private final float share;
    private final int fewestHits;

    FightLevel(double from, float health, float share, int fewestHits) {
        this.from = from;
        this.health = health;
        this.share = share;
        this.fewestHits = fewestHits;
    }

    /** What counts is the value or the rarity, whichever is higher. */
    public static FightLevel of(double value, ItemRarity rarity) {
        var level = switch (rarity) {
            case COMMON, UNCOMMON -> FINE;
            case RARE -> PRECIOUS;
            case EPIC -> TREASURE;
        };
        for (var one : values()) {
            if (value >= one.from && one.compareTo(level) > 0) level = one;
        }
        return level;
    }

    /** Compared to the player's. */
    public float health() {
        return health;
    }

    /** How much of the player's health one hit takes. */
    public float share() {
        return share;
    }

    public int fewestHits() {
        return fewestHits;
    }

    /** Whether it can do what the player's spirits do when they are called. */
    public boolean callsSpirits() {
        return this != FINE;
    }

    /** Whether the lights go out once more and there are three of it. */
    public boolean hasSecondHalf() {
        return this == TREASURE;
    }

    /** How many things about it aren't quite right. */
    public int oddities() {
        return ordinal() + 1;
    }
}
