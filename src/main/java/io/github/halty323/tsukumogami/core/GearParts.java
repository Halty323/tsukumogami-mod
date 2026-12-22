package io.github.halty323.tsukumogami.core;

/** The names of the materials that a piece of gear is made of. */
public record GearParts(String main, String second, String binding) {
    public String get(PartSlot slot) {
        return switch (slot) {
            case MAIN -> main;
            case SECOND -> second;
            case BINDING -> binding;
        };
    }

    public GearParts with(PartSlot slot, String material) {
        return switch (slot) {
            case MAIN -> new GearParts(material, second, binding);
            case SECOND -> new GearParts(main, material, binding);
            case BINDING -> new GearParts(main, second, material);
        };
    }
}
