package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Field.Row;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** What only one kind of spirit can do. On a stand it's for the whole place, on other blocks for what is around them. */
public enum SpiritWork implements Action {
    /** Monsters come out of the smoke. */
    LURE(SpiritKind.LANTERN, Counted.HERE, monsters(), Hanging.STAND, Hanging.BLOCK),
    /** A paper fox hunts monsters. */
    BITE(SpiritKind.LANTERN, Counted.HERE, monsters(), Hanging.STAND, Hanging.BLOCK),
    /** Plants and young animals grow faster. */
    RAIN(SpiritKind.UMBRELLA, Counted.IN_THE_CHESTS, plants(Row.PLANTS), Hanging.STAND, Hanging.BLOCK),
    /** What is ripe goes into the chests, and grows again. */
    HARVEST(SpiritKind.UMBRELLA, Counted.IN_THE_CHESTS, plants(Row.CROPS), Hanging.STAND, Hanging.BLOCK),
    /** For a price. */
    COPY(SpiritKind.MIRROR, Counted.HERE, List.of(new Target.These("one_item", Row.ONE_ITEM, List.of())), Hanging.STAND, Hanging.CHEST),
    /** Pays for copies. */
    OFFER(SpiritKind.MIRROR, Counted.HERE, Target.ITEMS, Hanging.CHEST),
    /** Furnaces and other machines run faster. */
    BEAT(SpiritKind.LUTE, Counted.HERE, List.of(new Target.All("every_machine"), new Target.These("these_machines", Row.MACHINES, List.of())),
            Hanging.STAND, Hanging.BLOCK, Hanging.MACHINE),
    /** Feeds animals, until there are enough of them. */
    RAISE(SpiritKind.LUTE, Counted.HERE, List.of(new Target.Creature(Target.Creature.ANIMALS, "minecraft:cow")), Hanging.STAND, Hanging.BLOCK),
    /** To the other sandal, wherever that is. */
    SEND(SpiritKind.SANDALS, Counted.HERE, Target.ITEMS, Hanging.STAND, Hanging.CHEST, Hanging.MACHINE);

    private final Optional<SpiritKind> needs;
    private final Counted counted;
    private final List<Target> targets;
    private final Set<Hanging> places;

    SpiritWork(SpiritKind needs, Counted counted, List<Target> targets, Hanging first, Hanging... more) {
        this.needs = Optional.of(needs);
        this.counted = counted;
        this.targets = targets;
        places = EnumSet.of(first, more);
    }

    private static List<Target> monsters() {
        return List.of(new Target.All("every_monster"), new Target.Creature(Target.Creature.MONSTERS, Target.Creature.NOBODY));
    }

    private static List<Target> plants(Row row) {
        return List.of(new Target.All("every_plant"), new Target.These("these_plants", row, List.of()));
    }

    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean fits(Hanging where) {
        return places.contains(where);
    }

    @Override
    public Optional<SpiritKind> needs() {
        return needs;
    }

    @Override
    public List<Target> targets() {
        return targets;
    }

    @Override
    public Counted counted() {
        return counted;
    }

    @Override
    public boolean usesChests() {
        return this == COPY || this == OFFER || this == SEND;
    }
}
