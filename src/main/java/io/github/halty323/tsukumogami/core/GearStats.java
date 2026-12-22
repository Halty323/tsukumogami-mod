package io.github.halty323.tsukumogami.core;

import java.util.Map;

/**
 * What a piece of gear can do. Without a spirit, this is all there is.
 *
 * @param damage           added to what every tool of this kind does
 * @param fallDamage       -0.08 means 8% less
 * @param moveSpeed        0.02 means 2% faster
 * @param repairEveryTicks 0 when it doesn't repair itself
 */
public record GearStats(int durability, float speed, float damage, int armor, float toughness, float knockbackResistance,
                        float fallDamage, float moveSpeed, int repairEveryTicks) {

    /** @param materials all materials by name. An unknown one counts as the first that fits. */
    public static GearStats of(BodyType type, GearParts parts, Map<String, GearMaterial> materials) {
        var main = known(PartSlot.MAIN, type, parts, materials).main().orElseThrow();
        var second = effect(PartSlot.SECOND, type, parts, materials);
        var binding = effect(PartSlot.BINDING, type, parts, materials);
        float factor = second.durability() * binding.durability();
        float knockbackResistance = second.knockbackResistance() + binding.knockbackResistance();
        float fallDamage = second.fallDamage() + binding.fallDamage();
        float moveSpeed = second.moveSpeed() + binding.moveSpeed();
        int repair = Math.max(second.repairEveryTicks(), binding.repairEveryTicks());
        if (type.isTool()) {
            var tool = main.tool();
            return new GearStats(Math.round(tool.durability() * factor),
                    tool.speed() * second.miningSpeed() * binding.miningSpeed(),
                    tool.damage() + second.damage() + binding.damage(),
                    0, 0, knockbackResistance, fallDamage, moveSpeed, repair);
        }
        var armor = main.armor();
        return new GearStats(Math.round(armor.durability() * durabilityUnits(type) * factor), 0, 0,
                armor.points().get(type), armor.toughness(), knockbackResistance, fallDamage, moveSpeed, repair);
    }

    /** The material in this place, or the first one that fits when it's unknown there. */
    public static GearMaterial known(PartSlot slot, BodyType type, GearParts parts, Map<String, GearMaterial> materials) {
        var chosen = materials.get(parts.get(slot));
        if (chosen != null && chosen.fits(slot, type)) return chosen;
        return materials.values().stream().filter(material -> material.fits(slot, type)).findFirst().orElseThrow();
    }

    private static GearMaterial.Effect effect(PartSlot slot, BodyType type, GearParts parts, Map<String, GearMaterial> materials) {
        return known(slot, type, parts, materials).effect(slot, type).orElse(GearMaterial.Effect.NONE);
    }

    /** The same as in Minecraft's ArmorType. */
    private static int durabilityUnits(BodyType type) {
        return switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
            default -> throw new IllegalArgumentException(type + " is not armor");
        };
    }
}
