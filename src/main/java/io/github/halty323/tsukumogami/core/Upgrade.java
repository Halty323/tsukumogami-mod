package io.github.halty323.tsukumogami.core;

import java.util.function.Predicate;

/** A clockwork part for a socket of a piece of gear. Several of the same kind make it stronger. */
public enum Upgrade {
    /** How many blocks deep it digs. {@link #hammerSize} says how wide and high. */
    SPRING_HAMMER(body -> body == BodyType.PICKAXE, 1, 2, 3),
    /** How many logs of a tree fall at once. */
    CLOCKWORK_SAW(body -> body == BodyType.AXE, 16, 48, 128),
    /** How many blocks behind the first one it digs. */
    DRILL(body -> body == BodyType.SHOVEL, 2, 4, 7),
    /** The percentage of the damage that jumps on. It hits as many more monsters as its level. */
    LIGHTNING_COIL(body -> body == BodyType.SWORD, 30, 40, 50),
    /** How many times nearer things look. Level 2 also sees in the dark, and level 3 shows health. */
    CLOCKWORK_EYE(body -> body == BodyType.HELMET, 3, 3, 8),
    /** Seconds until it can blast attackers away again. */
    STEAM_HEART(body -> body == BodyType.CHESTPLATE, 10, 7, 4),
    /** How many blocks high a crouching player jumps. */
    PISTONS(body -> body == BodyType.LEGGINGS, 3, 5, 7),
    /** How many blocks far a dash goes. */
    WIND_UP_DASH(body -> body == BodyType.BOOTS, 4, 6, 8),
    /** By how much the spirit's own power grows. */
    SPIRIT_LENS(body -> body.isTool() || body.isArmor(), 1, 2),
    /** The percentage of wear that it saves. */
    OIL_CAN(body -> body.isTool() || body.isArmor(), 25, 45, 60),
    /** How many blocks further the player reaches. Hits reach half a block further for each. */
    EXTENDING_ARM(BodyType::isTool, 1, 2, 3),
    /** By how many percent it gets faster during work without a pause. */
    FLYWHEEL(BodyType::isTool, 15, 30, 45),
    /** The percentage of knockback that it takes away. */
    GYROSCOPE(BodyType::isArmor, 10, 20, 30),
    /** Seconds between two cups of tea. */
    TEA_SERVER(BodyType::isArmor, 120, 90, 60);

    private final Predicate<BodyType> fits;
    private final int[] amounts;

    Upgrade(Predicate<BodyType> fits, int... amounts) {
        this.fits = fits;
        this.amounts = amounts;
    }

    /** A spring hammer grows with its pickaxe: 3 by 3, 4 by 4 and at last 5 by 5 blocks. */
    public static int hammerSize(Rarity rarity) {
        return switch (rarity) {
            case COMMON, UNCOMMON -> 3;
            case RARE, EPIC -> 4;
            case LEGENDARY -> 5;
        };
    }

    public boolean fits(BodyType body) {
        return fits.test(body);
    }

    public int maxLevel() {
        return amounts.length;
    }

    /** What the number of this upgrade is at a level, from 1. What it counts is written beside each upgrade above. */
    public int amount(int level) {
        return amounts[level - 1];
    }
}
