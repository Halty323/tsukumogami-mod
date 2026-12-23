package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Field.Row;
import java.util.List;

/** What a plaque is about. */
public interface Target extends Part<Target> {
    Target EVERYTHING = new All("everything");
    /** For everything that is done with items. */
    List<Target> ITEMS = List.of(EVERYTHING, new These(List.of()), new Except(List.of()), new Group("ores"));

    boolean matches(ItemKey item);

    /** The items that it mentions by name. */
    default List<String> named() {
        return List.of();
    }

    /** Whether something still has to be filled in. */
    default boolean isEmpty() {
        return false;
    }

    /** Whatever there is. */
    record All(String id) implements Target {
        @Override
        public boolean matches(ItemKey item) {
            return true;
        }
    }

    /** @param row what may be named */
    record These(String id, Row row, List<String> named) implements Target {
        public These(List<String> named) {
            this("these", Row.ITEMS, named);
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
            return List.of(new Field.Items(row, named));
        }

        @Override
        public Target with(List<Field> fields) {
            return new These(id, row, ((Field.Items) fields.getFirst()).ids());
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

    /** @param list the list with the groups that can be chosen */
    record Group(String list, String group) implements Target {
        public static final String ITEMS = "group";
        /** Only those with something that can stand in the world. */
        public static final String BLOCKS = "block_group";

        public Group(String group) {
            this(ITEMS, group);
        }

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
            return List.of(new Field.Choice(list, group));
        }

        @Override
        public Target with(List<Field> fields) {
            return new Group(list, ((Field.Choice) fields.getFirst()).chosen());
        }
    }

    /**
     * One kind of creature.
     *
     * @param list which ones can be chosen
     * @param kind such as "minecraft:zombie"
     */
    record Creature(String list, String kind) implements Target {
        public static final String MONSTERS = "monster";
        public static final String ANIMALS = "animal";

        @Override
        public String id() {
            return list;
        }

        @Override
        public boolean matches(ItemKey item) {
            return kind.equals(item.id());
        }

        @Override
        public boolean isEmpty() {
            return kind.equals(NOBODY);
        }

        @Override
        public List<Field> fields() {
            return List.of(new Field.Choice(list, kind));
        }

        @Override
        public Target with(List<Field> fields) {
            return new Creature(list, ((Field.Choice) fields.getFirst()).chosen());
        }

        /** Stands there as long as there is no creature to choose from. */
        public static final String NOBODY = "nobody";
    }
}
