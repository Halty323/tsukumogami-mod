package io.github.halty323.tsukumogami.core;

import java.util.Map;
import java.util.Optional;

/**
 * What a material does in each place where it can be used.
 *
 * @param item    the item it's paid with, or a tag that starts with #
 * @param returns the item that comes back when the part is taken out
 * @param color   0xRRGGBB
 * @param grained whether tools made of it show a pattern of waves, different for each one
 */
public record GearMaterial(String item, String returns, int color, boolean grained, Optional<Main> main, Optional<Effect> handle,
                           Optional<Effect> lining, Optional<Effect> binding) {
    /**
     * A head or plates.
     *
     * @param likeMinecrafts the name Minecraft gives its own gear of this metal, for mining levels and sounds
     */
    public record Main(String likeMinecrafts, ToolNumbers tool, ArmorNumbers armor) {}

    /** @param axeDamage what an axe has on top of {@code damage}, because Minecraft balances axes for each metal */
    public record ToolNumbers(int durability, float speed, float damage, float axeDamage, float axeSpeed, int enchantability) {}

    public record ArmorNumbers(int durability, Map<BodyType, Integer> points, float toughness, int enchantability) {}

    /** Durability and mining speed are factors, the rest is added. */
    public record Effect(float durability, float miningSpeed, float damage, float knockbackResistance,
                         float fallDamage, float moveSpeed, int repairEveryTicks) {
        static final Effect NONE = new Effect(1, 1, 0, 0, 0, 0, 0);
    }

    public boolean fits(PartSlot slot, BodyType type) {
        return slot == PartSlot.MAIN ? main.isPresent() : effect(slot, type).isPresent();
    }

    Optional<Effect> effect(PartSlot slot, BodyType type) {
        return switch (slot) {
            case MAIN -> Optional.empty();
            case SECOND -> type.isTool() ? handle : lining;
            case BINDING -> binding;
        };
    }
}
