package io.github.halty323.tsukumogami.core;

import java.util.List;

/**
 * Some roles, and what they say one after another.
 *
 * @param friendship at which stages between the player and their book it takes place, or empty for all of them
 */
public record Conversation(List<Role> roles, List<Said> lines, List<Friendship> friendship) {
    /** A conversation and who plays each of its roles. */
    public record Cast(Conversation conversation, List<Actor> actors) {}

    public Conversation {
        roles = List.copyOf(roles);
        lines = List.copyOf(lines);
        friendship = List.copyOf(friendship);
        for (var line : lines) {
            if (line.role() < 0 || line.role() >= roles.size()) {
                throw new IllegalArgumentException("There is no role " + line.role() + " for: " + line.text());
            }
        }
    }
}
