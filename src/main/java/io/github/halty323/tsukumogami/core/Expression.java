package io.github.halty323.tsukumogami.core;

/**
 * A face that a spirit makes for a moment instead of its usual one.
 *
 * @param since the game time when it starts, which can be in the future
 */
public record Expression(Type type, long since, int ticks) {
    static final int BLINK_TICKS = 3;

    public enum Type { UNCANNY, SCARED }

    public boolean lastsAt(long time) {
        return time >= since && time < since + ticks;
    }

    /** The eyes close when the face changes and when it changes back. */
    boolean blinksAt(long time) {
        return lastsAt(time) && (time < since + BLINK_TICKS || time >= since + ticks - BLINK_TICKS);
    }

    public boolean isUncannyAt(long time) {
        return type == Type.UNCANNY && lastsAt(time) && !blinksAt(time);
    }
}
