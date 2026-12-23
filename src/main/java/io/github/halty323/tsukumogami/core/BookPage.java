package io.github.halty323.tsukumogami.core;

import java.util.List;
import java.util.Optional;

/** One page of the living book. What it explains never depends on mood or friendship. Only the remarks do. */
public sealed interface BookPage {
    List<Remark> remarks();

    /**
     * What the book has to say about a page, in the margin.
     *
     * @param moods      when it says that, or empty for always
     * @param friendship to whom it says that, or empty for everybody
     */
    record Remark(String text, List<MoodLevel> moods, List<Friendship> friendship) {
        public Remark {
            moods = List.copyOf(moods);
            friendship = List.copyOf(friendship);
        }

        private boolean fits(MoodLevel mood, Friendship stage) {
            return (moods.isEmpty() || moods.contains(mood)) && (friendship.isEmpty() || friendship.contains(stage));
        }

        private int conditions() {
            return (moods.isEmpty() ? 0 : 1) + (friendship.isEmpty() ? 0 : 1);
        }
    }

    /**
     * @param text    one paragraph per line. {@code {key.use}} becomes the key that does that.
     * @param picture 120×80 pixels, in {@code textures/gui/book}
     * @param needs   what the player has to know before this page is in their book
     */
    record Text(Optional<String> title, String text, Optional<String> picture, Optional<String> needs, List<Remark> remarks) implements BookPage {
        public Text {
            remarks = List.copyOf(remarks);
        }
    }

    /**
     * How to craft something.
     *
     * @param recipes by their ids, up to three
     */
    record Recipes(List<String> recipes, String text, List<Remark> remarks) implements BookPage {
        public Recipes {
            recipes = List.copyOf(recipes);
            remarks = List.copyOf(remarks);
        }
    }

    /**
     * A big machine, turning slowly, with the list of its blocks.
     *
     * @param machine its id in {@code book_machines.json}
     */
    record Machine(String machine, String text, List<Remark> remarks) implements BookPage {
        public Machine {
            remarks = List.copyOf(remarks);
        }
    }

    /** A page that is different for each player. */
    record Live(Subject subject, List<Remark> remarks) implements BookPage {
        public Live {
            remarks = List.copyOf(remarks);
        }
    }

    enum Subject {
        /** The way to the nearest ruin. */
        COMPASS,
        /** The family album, and behind each portrait what the player has learned about that spirit's gear. */
        SPIRITS,
        /** Which of the player's spirits are friends, and which are rivals. */
        PAIRS,
        /** What two friends can do together, as far as the player has seen it. */
        DUETS,
        /** What all of the player's gear asks for next. */
        RITUALS,
        /** The machines that the player has dreamt of. */
        MACHINES,
        WRITINGS,
        /** Nothing. The book doesn't like to talk about it. */
        BLANK
    }

    /** @param number chooses between remarks that fit equally well */
    default Optional<String> remark(MoodLevel mood, Friendship stage, int number) {
        var fitting = remarks().stream().filter(remark -> remark.fits(mood, stage)).toList();
        int most = fitting.stream().mapToInt(Remark::conditions).max().orElse(0);
        var best = fitting.stream().filter(remark -> remark.conditions() == most).toList();
        return best.isEmpty() ? Optional.empty() : Optional.of(best.get(Math.floorMod(number, best.size())).text());
    }
}
