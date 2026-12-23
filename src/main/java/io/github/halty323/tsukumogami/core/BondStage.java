package io.github.halty323.tsukumogami.core;

/** What two spirits are to each other. It never gets worse. */
public enum BondStage {
    STRANGERS, ACQUAINTED,
    /** They can do a duet. */
    FRIENDS, INSEPARABLE,
    /** They'll never be friends, and they enjoy it. */
    RIVALS;

    /** Also when rivals find out. */
    public static final int ACQUAINTED_MINUTES = 30;
    public static final int FRIENDS_MINUTES = 90;
    public static final int INSEPARABLE_MINUTES = 300;

    /**
     * @param minutes how long they have been used together
     * @param rivals  whether these two are made for rivalry
     */
    public static BondStage of(int minutes, boolean rivals) {
        if (minutes < ACQUAINTED_MINUTES) return STRANGERS;
        if (rivals) return RIVALS;
        return minutes < FRIENDS_MINUTES ? ACQUAINTED : minutes < INSEPARABLE_MINUTES ? FRIENDS : INSEPARABLE;
    }

    public boolean isFriendly() {
        return this == FRIENDS || this == INSEPARABLE;
    }
}
