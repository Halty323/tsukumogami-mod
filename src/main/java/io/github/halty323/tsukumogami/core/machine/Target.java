package io.github.halty323.tsukumogami.core.machine;

import java.util.List;

/** What a plaque is about. */
public interface Target extends Part<Target> {
    boolean matches(ItemKey item);

    /** The items that it mentions by name. */
    default List<String> named() {
        return List.of();
    }

    /** Whether something still has to be filled in. */
    default boolean isEmpty() {
        return false;
    }

    record Everything() implements Target {
        @Override
        public String id() {
            return "everything";
        }

        @Override
        public boolean matches(ItemKey item) {
            return true;
        }
    }

    record These(List<String> named) implements Target {
        @Override
        public String id() {
            return "these";
        }

        @Override
        public boolean matches(ItemKey item) {
            return named.contains(item.id());
        }

        @Override
        public boolean isEmpty() {
            return named.isEmpty();
        }

        @Override
        public List<Field> fields() {
            return List.of(new Field.Items(named));
        }

        @Override
        public Target with(List<Field> fields) {
            return new These(((Field.Items) fields.getFirst()).ids());
        }
    }

    record Except(List<String> named) implements Target {
        @Override
        public String id() {
            return "except";
        }

        @Override
        public boolean matches(ItemKey item) {
            return !named.contains(item.id());
        }

        @Override
        public boolean isEmpty() {
            return named.isEmpty();
        }

        @Override
        public List<Field> fields() {
            return List.of(new Field.Items(named));
        }

        @Override
        public Target with(List<Field> fields) {
            return new Except(((Field.Items) fields.getFirst()).ids());
        }
    }

    record Group(String group) implements Target {
        /** The list with the groups. */
        public static final String LIST = "group";

        @Override
        public String id() {
            return "group";
        }

        @Override
        public boolean matches(ItemKey item) {
            return group.equals(item.group());
        }

        @Override
        public List<Field> fields() {
            return List.of(new Field.Choice(LIST, group));
        }

        @Override
        public Target with(List<Field> fields) {
            return new Group(((Field.Choice) fields.getFirst()).chosen());
        }
    }
}
