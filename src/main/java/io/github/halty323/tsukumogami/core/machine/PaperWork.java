package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Field.Row;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What paper people do with the blocks in front of a plaque. Every spirit can fold some.
 *
 * @param reach how many blocks wide and high, one of {@link #REACHES}
 */
public record PaperWork(Task task, String reach) implements Action {
    public enum Task {
        BREAK(new Target.All("every_block"), blocks(), blockGroup()),
        PLACE(blocks(), blockGroup()),
        USE(new Target.All("hand"), new Target.These(List.of()));

        private final List<Target> targets;

        Task(Target... targets) {
            this.targets = List.of(targets);
        }

        private static Target blocks() {
            return new Target.These("these_blocks", Row.BLOCKS, List.of());
        }

        private static Target blockGroup() {
            return new Target.Group(Target.Group.BLOCKS, "stone");
        }
    }

    /** The name of the list with all {@link #REACHES}. */
    public static final String REACH = "reach";
    public static final List<String> REACHES = List.of("1", "3", "5");
    static final List<PaperWork> ALL = Arrays.stream(Task.values()).map(task -> new PaperWork(task, REACHES.getFirst())).toList();

    /** How many blocks in each direction, not counting the one in the middle. */
    public int blocksAround() {
        return Math.max(0, REACHES.indexOf(reach));
    }

    @Override
    public String id() {
        return task.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean fits(Hanging where) {
        return where != Hanging.STAND;
    }

    @Override
    public List<Target> targets() {
        return task.targets;
    }

    @Override
    public Counted counted() {
        return Counted.IN_THE_CHESTS;
    }

    @Override
    public List<Field> fields() {
        return List.of(new Field.Choice(REACH, reach));
    }

    @Override
    public Action with(List<Field> fields) {
        return new PaperWork(task, ((Field.Choice) fields.getFirst()).chosen());
    }
}
