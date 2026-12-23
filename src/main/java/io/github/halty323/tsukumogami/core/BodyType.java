package io.github.halty323.tsukumogami.core;

/** What kind of item a spirit lives in. Unlike its {@link SpiritKind}, this changes when the spirit moves. */
public enum BodyType {
    LANTERN, BROOM, PICKAXE, AXE, SHOVEL, SWORD, HELMET, CHESTPLATE, LEGGINGS, BOOTS, POTATO,
    UMBRELLA, MIRROR, LUTE, SANDALS;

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
