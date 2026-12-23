package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/**
 * The living book of one player. It belongs to them, whatever happens to the item.
 *
 * @param copy  the number of the item it lives in. In all earlier ones, only paper is left.
 * @param shown the last stage of the friendship that the player has seen, or nothing before they have opened it
 */
public record OwnBook(Spirit spirit, int copy, Optional<Friendship> shown) {
    /** How it introduces itself. */
    public static final String NAME = "Kobun-sensei";
    /** Scrap paper. It only tells its companions. */
    public static final String REAL_NAME = "Hogo";

    public Friendship stage() {
        return shown.orElse(Friendship.STRANGER);
    }

    public OwnBook withSpirit(Spirit newSpirit) {
        return new OwnBook(newSpirit, copy, shown);
    }

    /** After the item was lost. */
    public OwnBook nextCopy() {
        return new OwnBook(spirit, copy + 1, shown);
    }

    /** The first one before it's opened for the first time, and then one for each step up to the stage that was earned. */
    public Optional<Friendship> nextScene(Friendship earned) {
        if (shown.isEmpty()) return Optional.of(Friendship.STRANGER);
        return earned.compareTo(stage()) > 0 ? Optional.of(stage().next()) : Optional.empty();
    }

    public OwnBook afterScene(Friendship stage) {
        var name = stage.isAtLeast(Friendship.COMPANION) ? REAL_NAME : NAME;
        return new OwnBook(spirit.withName(name), copy, Optional.of(stage));
    }
}
