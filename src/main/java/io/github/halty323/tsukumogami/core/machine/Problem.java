package io.github.halty323.tsukumogami.core.machine;

import java.util.Locale;

/** Why a plaque does nothing, or not all that it says. */
public enum Problem {
    /** Nobody has put a rope around it. */
    NO_ROPE,
    /** No spirit sits on a stand here, or it's asleep. */
    NO_SPIRIT,
    /** It hangs on a locked chest, or on one whose treasure nobody has seen yet. */
    OFF_LIMITS,
    /** Nobody has said yet what it's about. */
    NOTHING_CHOSEN,
    /** Its conditions are never true together. */
    NEVER,
    /** It was written for another place. */
    WRONG_PLACE,
    /** Another kind of spirit has to sit on the stand. */
    WRONG_SPIRIT,
    /** Another plaque here takes away what this one brings. */
    TAKEN_AWAY,
    /** Another plaque here brings what this one takes away. */
    BROUGHT_BACK,
    /** Another plaque says that this mustn't be touched. */
    LEFT_ALONE,
    /** The lantern only knows monsters that its owner has met. */
    NOBODY_MET,
    /** Sandals only send something when the second one sits somewhere else. */
    NO_OTHER_SANDAL,
    /** The settings of this world say that spirits don't do this here. */
    SWITCHED_OFF,
    /** Too many others hang here already. */
    ONE_TOO_MANY;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
