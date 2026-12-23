package io.github.halty323.tsukumogami.core;

/** What a block in a machine is there for. Its letter stands for it in the drawings in {@code machine_looks.json}. */
public enum MachinePart {
    PILLAR('P'),
    WALL('W'),
    /** Lies across pillars and carries other blocks. */
    BEAM('B'),
    /** Lies on top. Only hanging lights may touch it. */
    ROOF('R'),
    /** Stands on another block. */
    LIGHT('L'),
    HANGING_LIGHT('H'),
    /** Stands on the ground beside the machine. */
    ORNAMENT('O'),
    /** Lies on another block. */
    TOPPING('T');

    private final char letter;

    MachinePart(char letter) {
        this.letter = letter;
    }

    public char letter() {
        return letter;
    }
}
