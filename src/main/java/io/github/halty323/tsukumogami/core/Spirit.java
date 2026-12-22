package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One spirit. Immutable: every change gives a new record. */
public record Spirit(UUID id, SpiritKind kind, String name, Temperament temperament, Quirk quirk,
                     int mood, long lastCarried, List<Memory> memories) {
    public static final int MIN_MOOD = -100;
    public static final int MAX_MOOD = 100;
    public static final int MAX_MEMORIES = 20;

    public Spirit {
        mood = Math.clamp(mood, MIN_MOOD, MAX_MOOD);
        memories = List.copyOf(memories);
    }

    public Spirit withMood(int newMood) {
        return new Spirit(id, kind, name, temperament, quirk, newMood, lastCarried, memories);
    }

    public Spirit withLastCarried(long gameTime) {
        return new Spirit(id, kind, name, temperament, quirk, mood, gameTime, memories);
    }

    /** Adds a memory and forgets the oldest ones past {@link #MAX_MEMORIES}. */
    public Spirit remember(Memory memory) {
        var all = new ArrayList<>(memories);
        all.add(memory);
        var newest = all.subList(Math.max(0, all.size() - MAX_MEMORIES), all.size());
        return new Spirit(id, kind, name, temperament, quirk, mood, lastCarried, newest);
    }
}
