package io.github.halty323.tsukumogami.core;

/** Ticks left until each kind of mischief. One per player, shared by all of their spirits. */
public record MischiefState(long prankIn, long crypticIn, long conversationIn, long chatterIn) {
    long get(MischiefKind kind) {
        return switch (kind) {
            case PRANK -> prankIn;
            case CRYPTIC -> crypticIn;
            case CONVERSATION -> conversationIn;
            case CHATTER -> chatterIn;
        };
    }

    public MischiefState with(MischiefKind kind, long ticks) {
        return switch (kind) {
            case PRANK -> new MischiefState(ticks, crypticIn, conversationIn, chatterIn);
            case CRYPTIC -> new MischiefState(prankIn, ticks, conversationIn, chatterIn);
            case CONVERSATION -> new MischiefState(prankIn, crypticIn, ticks, chatterIn);
            case CHATTER -> new MischiefState(prankIn, crypticIn, conversationIn, ticks);
        };
    }
}
