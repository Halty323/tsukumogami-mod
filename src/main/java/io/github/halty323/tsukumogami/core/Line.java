package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Optional;

/**
 * A line a spirit can say. Every condition that is present must match the spirit.
 *
 * @param wish       the only wish this line is about
 * @param friendship at which stages between the player and their book it's said, or empty for all of them
 */
public record Line(LineUse use, String text, Optional<Temperament> temperament, Optional<Quirk> quirk,
                   Optional<MemoryType> needs, Optional<Wishes.Wish> wish,
                   List<Friendship> friendship) {}
