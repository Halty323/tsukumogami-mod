package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One spirit. Immutable: every change gives a new record.
 *
 * @param face         the layers that belong to the spirit, and stay with it in any item
 * @param wishesKnown  how many of its {@link Wishes} it has told
 * @param lastOffering when it last enjoyed an offering
 */
public record Spirit(UUID id, SpiritKind kind, String name, Temperament temperament, Quirk quirk,
                     int mood, long lastCarried, List<Memory> memories, Look face, int wishesKnown, long lastOffering) {
    public static final int MIN_MOOD = -100;
    public static final int MAX_MOOD = 100;
    public static final int MAX_MEMORIES = 20;
    /** Long enough ago for the first offering of a new world. */
    public static final long NEVER = -Mood.TICKS_PER_DAY;

    public Spirit {
        mood = Math.clamp(mood, MIN_MOOD, MAX_MOOD);
        memories = List.copyOf(memories);
    }

    public Spirit withName(String newName) {
        return new Spirit(id, kind, newName, temperament, quirk, mood, lastCarried, memories, face, wishesKnown, lastOffering);
    }

    public Spirit withPersonality(Temperament newTemperament, Quirk newQuirk) {
        return new Spirit(id, kind, name, newTemperament, newQuirk, mood, lastCarried, memories, face, wishesKnown, lastOffering);
    }

    public Spirit withMood(int newMood) {
        return new Spirit(id, kind, name, temperament, quirk, newMood, lastCarried, memories, face, wishesKnown, lastOffering);
    }

    public Spirit withLastCarried(long gameTime) {
        return new Spirit(id, kind, name, temperament, quirk, mood, gameTime, memories, face, wishesKnown, lastOffering);
    }

    public Spirit withFace(Look newFace) {
        return new Spirit(id, kind, name, temperament, quirk, mood, lastCarried, memories, newFace, wishesKnown, lastOffering);
    }

    public Spirit withWishesKnown(int known) {
        return new Spirit(id, kind, name, temperament, quirk, mood, lastCarried, memories, face, known, lastOffering);
    }

    public Spirit withLastOffering(long gameTime) {
        return new Spirit(id, kind, name, temperament, quirk, mood, lastCarried, memories, face, wishesKnown, gameTime);
    }

    /** Forgets the oldest memories, so that only this many are left. */
    public Spirit withNewestMemories(int count) {
        var newest = memories.subList(Math.max(0, memories.size() - count), memories.size());
        return new Spirit(id, kind, name, temperament, quirk, mood, lastCarried, newest, face, wishesKnown, lastOffering);
    }

    /** Adds a memory and forgets the oldest ones past {@link #MAX_MEMORIES}. */
    public Spirit remember(Memory memory) {
        var all = new ArrayList<>(memories);
        all.add(memory);
        return new Spirit(id, kind, name, temperament, quirk, mood, lastCarried, all, face, wishesKnown, lastOffering)
                .withNewestMemories(MAX_MEMORIES);
    }
}
