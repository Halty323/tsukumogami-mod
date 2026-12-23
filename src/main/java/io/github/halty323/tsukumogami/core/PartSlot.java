package io.github.halty323.tsukumogami.core;

/** The three parts of every piece of gear. */
public enum PartSlot {
    /** The head of a tool or the plates of armor. */
    MAIN,
    /** The handle of a tool or the lining of armor. */
    SECOND,
    /** The binding of a tool or the cords of armor. */
    BINDING;

    /** How many items this part costs. */
    public int amount(BodyType type) {
        if (this != MAIN) return 2;
        return switch (type) {
            case PICKAXE, AXE -> 3;
            case SHOVEL -> 1;
            case SWORD -> 2;
            case HELMET -> 5;
            case CHESTPLATE -> 8;
            case LEGGINGS -> 7;
            case BOOTS -> 4;
            case LANTERN, BROOM, POTATO, UMBRELLA, MIRROR, LUTE, SANDALS, BOOK -> throw new IllegalArgumentException(type + " has no parts");
        };
    }
}
