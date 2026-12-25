package io.github.halty323.tsukumogami.core.machine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.random.RandomGenerator;

/** The voice in a cursed copy. It says what others have said, a little wrong. */
public final class Echo {
    private static final Map<String, String> WRONG_WAY_ROUND = both(Map.ofEntries(Map.entry("i", "you"), Map.entry("my", "your"), Map.entry("i'm", "you're"),
            Map.entry("yes", "no"), Map.entry("left", "right"), Map.entry("day", "night"), Map.entry("up", "down"), Map.entry("good", "bad"),
            Map.entry("old", "new"), Map.entry("always", "never"), Map.entry("before", "after"), Map.entry("in", "out"), Map.entry("love", "hate"),
            Map.entry("light", "dark"), Map.entry("first", "last"), Map.entry("everybody", "nobody"), Map.entry("more", "less"), Map.entry("this", "that"),
            Map.entry("here", "there"), Map.entry("warm", "cold"), Map.entry("mine", "yours")));
    private static final String LETTERS = "[^\\p{L}']+";

    private Echo() {}

    private static Map<String, String> both(Map<String, String> pairs) {
        var both = new HashMap<>(pairs);
        pairs.forEach((one, other) -> both.put(other, one));
        both.put("me", "you");
        return Map.copyOf(both);
    }

    /** Left and right are the wrong way round. If there's nothing to turn around, two words change places. The end comes twice. */
    public static String of(String said, RandomGenerator rng) {
        var words = new ArrayList<>(List.of(said.strip().split("\\s+")));
        boolean isTurned = false;
        for (int i = 0; i < words.size(); i++) {
            var turned = turn(words.get(i));
            if (i == 0 || words.get(i - 1).matches(".*[.!?]")) turned = inCase(turned, "A");
            isTurned |= !turned.equalsIgnoreCase(words.get(i));
            words.set(i, turned);
        }
        if (!isTurned && words.size() > 2) {
            int first = rng.nextInt(words.size() - 2);
            var word = words.get(first);
            words.set(first, inCase(words.get(first + 1), word));
            words.set(first + 1, inCase(word, words.get(first + 1)));
        }
        var last = words.getLast().replaceAll(LETTERS, "").toLowerCase(Locale.ROOT);
        return last.isEmpty() ? String.join(" ", words) : String.join(" ", words) + " ..." + last + ".";
    }

    private static String turn(String word) {
        var bare = word.replaceAll(LETTERS, "");
        var other = WRONG_WAY_ROUND.get(bare.toLowerCase(Locale.ROOT));
        if (other == null || bare.isEmpty()) return word;
        // "I" is always written like that, wherever it stands.
        var written = other.equals("i") || other.startsWith("i'") ? "I" + other.substring(1) : bare.equals("I") ? other : inCase(other, bare);
        return word.replace(bare, written);
    }

    /** With a capital letter only if the other one has it. */
    private static String inCase(String word, String like) {
        if (word.isEmpty() || like.isEmpty() || word.equals("I") || word.startsWith("I'")) return word;
        var first = word.substring(0, 1);
        return (Character.isUpperCase(like.charAt(0)) ? first.toUpperCase(Locale.ROOT) : first.toLowerCase(Locale.ROOT)) + word.substring(1);
    }
}
