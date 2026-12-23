package io.github.halty323.tsukumogami.core;

/** What kind of item a spirit lives in. Unlike its {@link SpiritKind}, this changes when the spirit moves. */
public enum BodyType {
    LANTERN, BROOM, PICKAXE, AXE, SHOVEL, SWORD, HELMET, CHESTPLATE, LEGGINGS, BOOTS, POTATO,
    UMBRELLA, MIRROR, LUTE, SANDALS, BOOK;

    /** The old object that spirits of this kind wake up in. */
    public static BodyType of(SpiritKind kind) {
        return switch (kind) {
            case LANTERN -> LANTERN;
            case BROOM -> BROOM;
            case UMBRELLA -> UMBRELLA;
            case MIRROR -> MIRROR;
            case LUTE -> LUTE;
            case SANDALS -> SANDALS;
            case BOOK -> BOOK;
        };
    }

    public boolean isTool() {
        return switch (this) {
            case PICKAXE, AXE, SHOVEL, SWORD -> true;
            default -> false;
        };
    }

    public boolean isArmor() {
        return switch (this) {
            case HELMET, CHESTPLATE, LEGGINGS, BOOTS -> true;
            default -> false;
        };
    }
}
