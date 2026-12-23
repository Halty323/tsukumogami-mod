package io.github.halty323.tsukumogami.core.machine;

import java.util.List;

/** Something that the player fills in, together with what is in it now. The screen of a plaque knows only these. */
public sealed interface Field {
    /** What belongs into a row of items, and how many of it. */
    enum Row {
        ITEMS(9),
        ONE_ITEM(1),
        BLOCKS(9),
        /** What grows. */
        PLANTS(9),
        /** What grows again after a harvest. */
        CROPS(9),
        MACHINES(9);

        private final int most;

        Row(int most) {
            this.most = most;
        }

        public int most() {
            return most;
        }
    }

    /** @param ids of items, such as "minecraft:diamond" */
    record Items(Row row, List<String> ids) implements Field {
        public Items {
            ids = List.copyOf(ids);
        }

        public Items(List<String> ids) {
            this(Row.ITEMS, ids);
        }

        @Override
        public boolean isAllowed() {
            return ids.size() <= row.most() && ids.stream().distinct().count() == ids.size();
        }
    }

    record Number(int number) implements Field {
        public static final int LEAST = 1;
        public static final int MOST = 9_999;

        @Override
        public boolean isAllowed() {
            return number >= LEAST && number <= MOST;
        }
    }

    /**
     * One of several words.
     *
     * @param list what there is to choose from, such as "group"
     */
    record Choice(String list, String chosen) implements Field {
        private static final int LONGEST = 64;

        @Override
        public boolean isAllowed() {
            return !chosen.isEmpty() && chosen.length() <= LONGEST;
        }
    }

    boolean isAllowed();
}
