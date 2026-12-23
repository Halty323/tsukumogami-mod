package io.github.halty323.tsukumogami.core.machine;

import java.util.List;
import java.util.function.Predicate;

/** When a plaque counts. */
public interface Condition extends Part<Condition> {
    /** @param redstone whether the plaque gets a signal */
    record Moment(boolean day, boolean rain, boolean redstone) {}

    /** Whether it's the right moment, no matter how many things are here. */
    default boolean holds(Moment moment) {
        return true;
    }

    /** Fewer than this many things have to be here. */
    default int fewerThan() {
        return Integer.MAX_VALUE;
    }

    /** More than this many things have to be here. */
    default int moreThan() {
        return -1;
    }

    record Always() implements Condition {
        @Override
        public String id() {
            return "always";
        }
    }

    record Fewer(int number) implements Condition {
        @Override
        public String id() {
            return "fewer";
        }

        @Override
        public int fewerThan() {
            return number;
        }

        @Override
        public List<Field> fields() {
            return List.of(new Field.Number(number));
        }

        @Override
        public Condition with(List<Field> fields) {
            return new Fewer(((Field.Number) fields.getFirst()).number());
        }
    }

    record More(int number) implements Condition {
        @Override
        public String id() {
            return "more";
        }

        @Override
        public int moreThan() {
            return number;
        }

        @Override
        public List<Field> fields() {
            return List.of(new Field.Number(number));
        }

        @Override
        public Condition with(List<Field> fields) {
            return new More(((Field.Number) fields.getFirst()).number());
        }
    }

    /** Depends on the world around the plaque. */
    record When(String id, Predicate<Moment> when) implements Condition {
        @Override
        public boolean holds(Moment moment) {
            return when.test(moment);
        }
    }
}
