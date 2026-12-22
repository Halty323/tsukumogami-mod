package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** Every line the spirits know. Picks one that fits and fills its gap. */
public record LineBook(List<Line> lines, List<Conversation> conversations) {
    private static final String PLACE = "{place}";

    public LineBook {
        lines = List.copyOf(lines);
        conversations = List.copyOf(conversations);
    }

    public Optional<String> pick(LineUse use, Spirit spirit, RandomGenerator rng) {
        var fitting = lines.stream()
                .filter(line -> line.use() == use)
                .filter(line -> line.temperament().isEmpty() || line.temperament().get() == spirit.temperament())
                .filter(line -> line.quirk().isEmpty() || line.quirk().get() == spirit.quirk())
                .flatMap(line -> fill(line, spirit).stream())
                .toList();
        return pickOne(fitting, rng);
    }

    public Optional<Conversation> conversation(Spirit first, Spirit second, RandomGenerator rng) {
        var fitting = conversations.stream()
                .filter(c -> c.first() == first.kind() && c.second() == second.kind())
                .toList();
        return pickOne(fitting, rng);
    }

    /** Empty when the spirit lacks the memory that the line needs. */
    private static Optional<String> fill(Line line, Spirit spirit) {
        if (line.needs().isEmpty()) {
            return line.text().contains(PLACE) ? Optional.empty() : Optional.of(line.text());
        }
        return spirit.memories().reversed().stream()
                .filter(memory -> memory.type() == line.needs().get())
                .findFirst()
                .map(memory -> line.text().replace(PLACE, memory.detail()));
    }

    private static <T> Optional<T> pickOne(List<T> options, RandomGenerator rng) {
        return options.isEmpty() ? Optional.empty() : Optional.of(options.get(rng.nextInt(options.size())));
    }
}
