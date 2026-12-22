package io.github.halty323.tsukumogami.core;

/** How long a player waits between two pieces of mischief of the same kind. */
public record Timings(Timing prank, Timing cryptic, Timing conversation, Timing chatter) {
    private static final long MINUTE = 1_200;

    public static final Timings DEFAULT = new Timings(
            new Timing(30 * MINUTE, 60 * MINUTE),
            new Timing(120 * MINUTE, 240 * MINUTE),
            new Timing(30 * MINUTE, 60 * MINUTE),
            new Timing(10 * MINUTE, 20 * MINUTE));

    public Timings withPrank(Timing timing) {
        return new Timings(timing, cryptic, conversation, chatter);
    }

    Timing of(MischiefKind kind) {
        return switch (kind) {
            case PRANK -> prank;
            case CRYPTIC -> cryptic;
            case CONVERSATION -> conversation;
            case CHATTER -> chatter;
        };
    }
}
