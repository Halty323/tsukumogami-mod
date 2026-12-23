package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/** Every line the spirits know. Picks one that fits and fills its gap. */
public record LineBook(List<Line> lines, List<Conversation> conversations) {
    private static final String PLACE = "{place}";
    private static final String DAYS = "{days}";
    private static final int GROUP = 3;

    public LineBook {
        lines = List.copyOf(lines);
        conversations = List.copyOf(conversations);
    }

    /** What can be said while the player and their book are at this stage. */
    public LineBook at(Friendship stage) {
        return new LineBook(lines.stream().filter(line -> fits(line.friendship(), stage)).toList(),
                conversations.stream().filter(conversation -> fits(conversation.friendship(), stage)).toList());
    }

    private static boolean fits(List<Friendship> wanted, Friendship stage) {
        return wanted.isEmpty() || wanted.contains(stage);
    }

    public Optional<String> pick(LineUse use, Spirit spirit, RandomGenerator rng) {
        return pickOne(all(use, spirit), rng);
    }

    /** Everything this spirit could say, with the gaps filled. */
    public List<String> all(LineUse use, Spirit spirit) {
        return lines.stream()
                .filter(line -> line.use() == use)
                .filter(line -> line.temperament().isEmpty() || line.temperament().get() == spirit.temperament())
                .filter(line -> line.quirk().isEmpty() || line.quirk().get() == spirit.quirk())
                .flatMap(line -> fill(line, spirit).stream())
                .toList();
    }

    /** What the spirit complains about: the newest thing it holds against the player, or life in general. */
    public Optional<String> grudge(Spirit spirit, RandomGenerator rng) {
        var newest = spirit.memories().reversed().stream().map(Memory::type).filter(MemoryType::isGrudge).findFirst();
        var about = new LineBook(lines.stream().filter(line -> line.needs().equals(newest)).toList(), List.of());
        return about.pick(LineUse.GRUDGE, spirit, rng).or(() -> pick(LineUse.GRUDGE, spirit, rng));
    }

    /** How the spirit asks for something: with words made for this wish, or else with words that fit any. */
    public Optional<String> wish(Spirit spirit, Wishes.Wish wish, RandomGenerator rng) {
        var about = new LineBook(lines.stream().filter(line -> line.wish().equals(Optional.of(wish))).toList(), List.of());
        var any = new LineBook(lines.stream().filter(line -> line.wish().isEmpty()).toList(), List.of());
        return about.pick(LineUse.WISH, spirit, rng).or(() -> any.pick(LineUse.WISH, spirit, rng));
    }

    /**
     * Only conversations that these spirits can play. When three or more pieces are worn, a group argument comes first. Friends talk twice
     * as often as others.
     */
    public Optional<Conversation.Cast> conversation(List<Actor> actors, Bonds bonds, RandomGenerator rng) {
        var possible = casts(Conversation::isSmallTalk, actors, bonds, rng);
        if (actors.stream().filter(Actor::worn).count() >= GROUP) {
            var groups = possible.stream().filter(cast -> cast.actors().size() >= GROUP).toList();
            if (!groups.isEmpty()) possible = groups;
        }
        var often = new ArrayList<>(possible);
        possible.stream().filter(cast -> stage(cast.actors(), bonds).isFriendly()).forEach(often::add);
        return pickOne(often, rng);
    }

    /** What two spirits say in the moment when they become friends or rivals. */
    public Optional<Conversation.Cast> beginning(BondStage stage, List<Actor> two, Bonds bonds, RandomGenerator rng) {
        return pickOne(casts(conversation -> conversation.begins() && conversation.bond().equals(Optional.of(stage)), two, bonds, rng), rng);
    }

    public Optional<Conversation.Cast> duet(Duet duet, List<Actor> two, Bonds bonds, RandomGenerator rng) {
        return pickOne(casts(conversation -> conversation.duet().equals(Optional.of(duet)), two, bonds, rng), rng);
    }

    private List<Conversation.Cast> casts(Predicate<Conversation> which, List<Actor> actors, Bonds bonds, RandomGenerator rng) {
        return conversations.stream().filter(which)
                .flatMap(one -> Casting.cast(one.roles(), actors, cast -> one.fits(stage(cast, bonds)), rng)
                        .map(cast -> new Conversation.Cast(one, cast)).stream())
                .toList();
    }

    private static BondStage stage(List<Actor> cast, Bonds bonds) {
        return cast.size() < 2 ? BondStage.STRANGERS : bonds.stage(cast.get(0).spirit().id(), cast.get(1).spirit().id());
    }

    /** Empty when the spirit lacks the memory that the line needs. */
    private static Optional<String> fill(Line line, Spirit spirit) {
        if (line.needs().isEmpty()) {
            boolean hasGap = line.text().contains(PLACE) || line.text().contains(DAYS);
            return hasGap ? Optional.empty() : Optional.of(line.text());
        }
        return spirit.memories().reversed().stream()
                .filter(memory -> memory.type() == line.needs().get())
                .findFirst()
                .map(memory -> line.text().replace(PLACE, memory.detail()).replace(DAYS, memory.detail()));
    }

    private static <T> Optional<T> pickOne(List<T> options, RandomGenerator rng) {
        return options.isEmpty() ? Optional.empty() : Optional.of(options.get(rng.nextInt(options.size())));
    }
}
