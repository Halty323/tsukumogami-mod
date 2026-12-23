package io.github.halty323.tsukumogami.core;

/** How the living book thinks of its owner. It only ever grows, and it never locks any help away. */
public enum Friendship {
    STRANGER(0), TOLERATED(3), COMPANION(7), FRIEND(14),
    /** Belongs to the story, so there are no points for it yet. */
    FAMILY(Integer.MAX_VALUE);

    private final int points;

    Friendship(int points) {
        this.points = points;
    }

    /** One for each advancement of this mod, and one for each found writing. */
    public int points() {
        return points;
    }

    /**
     * @param advancements how many steps of the mod the player has done
     * @param writings     how many different ones they have found
     */
    public static Friendship of(int advancements, int writings) {
        int points = advancements + writings;
        var stage = STRANGER;
        for (var each : values()) if (points >= each.points) stage = each;
        return stage;
    }

    public boolean isAtLeast(Friendship other) {
        return compareTo(other) >= 0;
    }

    public Friendship next() {
        return this == FAMILY ? FAMILY : values()[ordinal() + 1];
    }
}
