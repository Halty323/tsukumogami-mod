package io.github.halty323.tsukumogami.core;

/**
 * How a move to another body went.
 *
 * @param spirit how the spirit is afterwards
 * @param score  the fulfilled wishes, minus one if the metal it hates was near
 * @param potato whether it missed the new body and landed in a potato
 */
public record Transfer(Spirit spirit, int score, boolean potato) {
    public static Transfer resolve(Spirit spirit, Wishes wishes, Surroundings surroundings) {
        int score = (int) wishes.inOrder().stream().filter(surroundings::fulfil).count();
        if (surroundings.fulfil(wishes.hates())) score--;
        int all = spirit.memories().size();
        return switch (score) {
            case 3 -> new Transfer(after(spirit, 10, all), score, false);
            case 2 -> new Transfer(after(spirit, 25, (all * 2 + 2) / 3), score, false);
            case 1 -> new Transfer(after(spirit, 50, (all + 1) / 2), score, false);
            default -> new Transfer(after(spirit, 60, all), score, true);
        };
    }

    private static Spirit after(Spirit spirit, int moodCost, int memoriesKept) {
        return spirit.withMood(spirit.mood() - moodCost).withNewestMemories(memoriesKept);
    }
}
