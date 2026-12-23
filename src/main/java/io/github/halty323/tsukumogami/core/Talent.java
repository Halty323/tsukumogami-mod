package io.github.halty323.tsukumogami.core;

import java.util.Arrays;
import java.util.Optional;

/** The big thing that a spirit does in a piece of gear. The numbers are in {@link TalentNumbers}. */
public enum Talent {
    /** Ores drop smelted, and more of it. */
    SMELTING(SpiritKind.LANTERN, Use.TOOL),
    /** Sets monsters on fire, and the fire jumps on. */
    SOUL_FIRE(SpiritKind.LANTERN, Use.WEAPON),
    /** Fire and lava hurt less, and attackers burn. */
    FIREPROOF(SpiritKind.LANTERN, Use.ARMOR),
    /** An ore takes its whole vein with it. */
    VEIN(SpiritKind.BROOM, Use.TOOL),
    /** Every third hit throws everything back. */
    THIRD_SWEEP(SpiritKind.BROOM, Use.WEAPON),
    /** Faster, and some hits miss. */
    SWEPT_AWAY(SpiritKind.BROOM, Use.ARMOR),
    /** Lava, water and gravel stay where they are. */
    HOLD_BACK(SpiritKind.UMBRELLA, Use.TOOL),
    /** Blocks, and a blocked hit makes the next one stronger. */
    PARRY(SpiritKind.UMBRELLA, Use.WEAPON),
    /** Swallows a whole hit now and then, and two pieces glide. */
    SHELTER(SpiritKind.UMBRELLA, Use.ARMOR),
    /** Copies what an ore drops. */
    COPY(SpiritKind.MIRROR, Use.TOOL),
    /** Every hit happens again. */
    ECHO(SpiritKind.MIRROR, Use.WEAPON),
    /** Throws damage back at the attacker. */
    THROW_BACK(SpiritKind.MIRROR, Use.ARMOR),
    /** More experience. */
    APPLAUSE(SpiritKind.LUTE, Use.TOOL),
    /** Monsters change sides for a while. */
    CHARM(SpiritKind.LUTE, Use.WEAPON),
    /** Monsters nearby are slower. */
    LULLABY(SpiritKind.LUTE, Use.ARMOR),
    /** The tool flies ahead and comes back. */
    FLYING_TOOL(SpiritKind.SANDALS, Use.TOOL),
    /** A strike from afar that ends behind the target. */
    FAR_STRIKE(SpiritKind.SANDALS, Use.WEAPON),
    /** Carries the player away from a deadly hit. */
    RESCUE(SpiritKind.SANDALS, Use.ARMOR);

    public enum Use {
        TOOL, WEAPON, ARMOR;

        /** @return empty for bodies that nobody can work, fight or dress with */
        static Optional<Use> of(BodyType body) {
            if (body == BodyType.SWORD) return Optional.of(WEAPON);
            if (body.isTool()) return Optional.of(TOOL);
            return body.isArmor() ? Optional.of(ARMOR) : Optional.empty();
        }
    }

    private final SpiritKind kind;
    private final Use use;

    Talent(SpiritKind kind, Use use) {
        this.kind = kind;
        this.use = use;
    }

    public SpiritKind kind() {
        return kind;
    }

    public Use use() {
        return use;
    }

    /** @return empty for old objects and the potato */
    public static Optional<Talent> of(SpiritKind kind, BodyType body) {
        return Use.of(body).flatMap(use ->
                Arrays.stream(values()).filter(talent -> talent.kind == kind && talent.use == use).findFirst());
    }
}
