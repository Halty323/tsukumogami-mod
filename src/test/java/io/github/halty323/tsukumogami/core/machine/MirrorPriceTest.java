package io.github.halty323.tsukumogami.core.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.machine.ItemValues.Making;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MirrorPriceTest {
    private static final Function<String, String> HOME = kind -> kind.startsWith("nether") ? "nether" : "overworld";

    @Test
    void dearerItemsNeverCostLess() {
        MirrorPrice before = MirrorPrice.of(0, 0, 1);
        for (double value = 0.25; value < 100_000; value *= 1.1) {
            var price = MirrorPrice.of(value, 0, 1);
            assertTrue(price.items() >= before.items() && price.kinds() >= before.kinds() && price.dimensions() >= before.dimensions(), "at " + value);
            assertTrue(price.items() >= 2 * value, "at " + value);
            before = price;
        }
        assertEquals(new MirrorPrice(65_536, 7, 2), MirrorPrice.of(32_768, 0, 1));
        assertEquals(new MirrorPrice(1, 0, 1), MirrorPrice.of(0, 0, 1));
    }

    @Test
    void oneKindPaysAtMostHalf() {
        var price = MirrorPrice.of(100, 0, 1);
        var offerings = Offerings.NONE.withItem("dirt", 5_000);
        assertEquals(100, offerings.missing(price, HOME).items());
        assertEquals(0, offerings.wanted(price, "dirt"));
        assertEquals(100, offerings.wanted(price, "sand"));
        offerings = offerings.withItem("sand", 60).withItem("clay", 60);
        assertTrue(offerings.missing(price, HOME).isNothing());
        assertEquals(0, offerings.wanted(price, "gravel"));
        // The most common things go first, and the rest is still there for the next copy.
        assertEquals(4_900, offerings.pay(price, HOME).items().get("dirt"));
        assertEquals(5_120 - 200, offerings.pay(price, HOME).items().values().stream().mapToDouble(value -> value).sum(), 1e-6);
    }

    @Test
    void diamondNeedsThreeKinds() {
        var price = MirrorPrice.of(1_024, 0, 1);
        assertEquals(3, price.kinds());
        var offerings = Offerings.NONE.withItem("dirt", 1_024).withItem("sand", 1_024);
        for (int i = 0; i < 40; i++) offerings = offerings.withCreature("cow");
        assertEquals(16, offerings.creatures().get("cow"));
        assertEquals(2, offerings.missing(price, HOME).kinds());
        offerings = offerings.withCreature("pig").withCreature("zombie").withCreature("zombie").withCreature("spider");
        assertTrue(offerings.missing(price, HOME).isNothing());
        assertEquals(List.of("cow", "zombie", "pig"), offerings.chosen(price, HOME));
        assertEquals(Map.of("cow", 15, "zombie", 1, "spider", 1), offerings.pay(price, HOME).creatures());
    }

    @Test
    void treasuresNeedTwoDimensions() {
        var price = MirrorPrice.of(20_000, 0, 1);
        var offerings = Offerings.NONE.withItem("dirt", 20_000).withItem("sand", 20_000);
        for (var kind : List.of("cow", "pig", "sheep", "zombie", "spider", "creeper", "skeleton")) {
            offerings = offerings.withCreature(kind).withCreature(kind);
        }
        var missing = offerings.missing(price, HOME);
        assertEquals(1, missing.dimensions());
        assertFalse(missing.isNothing());
        offerings = offerings.withCreature("nether_blaze");
        assertTrue(offerings.missing(price, HOME).isNothing());
        // The blaze has to be one of the seven, although it's the rarest.
        assertTrue(offerings.chosen(price, HOME).contains("nether_blaze"));
        assertEquals(7, offerings.chosen(price, HOME).size());
    }

    @Test
    void everyFurtherCopyCostsAQuarterMore() {
        assertEquals(2_048, MirrorPrice.of(1_024, 0, 1).items());
        assertEquals(2_560, MirrorPrice.of(1_024, 1, 1).items());
        assertEquals(3_200, MirrorPrice.of(1_024, 2, 1).items());
        assertEquals(1_024, MirrorPrice.of(1_024, 0, 0.5).items());
    }

    // What things are worth

    private static Making make(String result, double count, String... needs) {
        return new Making(List.of(needs).stream().map(need -> List.of(need.split("/"))).toList(), result, count, List.of());
    }

    private static double worth(ItemValues values, String item) {
        return values.of(item).orElseThrow();
    }

    @Test
    void cheapestRecipeCounts() {
        var values = ItemValues.compute(Map.of("log", 8.0, "iron", 128.0, "bucket_of_milk", 400.0),
                List.of("log", "iron", "plank", "stick", "pickaxe", "raw_iron", "iron_ore", "block", "flower", "weed", "dye", "cake", "bucket", "circle_a", "circle_b", "gold_from_nothing", "nothing"),
                List.of(make("plank", 4, "log"), make("stick", 4, "plank", "plank"), make("pickaxe", 1, "iron", "iron", "iron", "stick", "stick"),
                        make("iron", 2, "raw_iron"), make("iron", 1, "raw_iron"), make("iron", 2, "iron_ore"), make("block", 1, "raw_iron", "raw_iron"),
                        make("dye", 1, "flower/weed"), make("bucket", 1, "iron", "iron", "iron"),
                        new Making(List.of(List.of("bucket_of_milk"), List.of("plank")), "cake", 1, List.of("bucket")),
                        make("circle_a", 1, "circle_b"), make("circle_b", 1, "circle_a"),
                        make("gold_from_nothing", 1, "nothing"), make("nothing", 2, "gold_from_nothing")),
                item -> 64);
        assertEquals(2, worth(values, "plank"));
        assertEquals(1, worth(values, "stick"));
        assertEquals(386, worth(values, "pickaxe"));
        // What the pounder doubles counts for what comes out of it.
        assertEquals(256, worth(values, "raw_iron"));
        assertEquals(256, worth(values, "iron_ore"));
        assertEquals(512, worth(values, "block"));
        assertEquals(64, worth(values, "dye"));
        assertEquals(400 + 2 - 384, worth(values, "cake"));
        // Two things that can only be made of each other end with the lowest value.
        assertEquals(64, worth(values, "circle_b"));
        assertEquals(64, worth(values, "circle_a"));
        // Who can make more and more of something doesn't need a mirror for it.
        assertEquals(0, worth(values, "gold_from_nothing"), 0.01);
        assertTrue(values.of("unheard_of").isEmpty());
    }

    /** With any recipes that a pack can think of. */
    @Test
    void noLoopEverEarnsAnything() {
        var random = new Random(5);
        for (int world = 0; world < 300; world++) {
            var items = IntStream.range(0, 30).mapToObj(i -> "item" + i).toList();
            var makings = IntStream.range(0, 60).mapToObj(i -> make(items.get(random.nextInt(30)), 1 + random.nextInt(4),
                    IntStream.range(0, 1 + random.nextInt(3)).mapToObj(j -> items.get(random.nextInt(30))).toArray(String[]::new))).toList();
            var file = Map.of("item1", 8.0, "item2", 1_024.0, "item3", 128.0);
            var values = ItemValues.compute(file, items, makings, item -> 64);
            for (var making : makings) {
                double paid = making.needs().stream().mapToDouble(need -> MirrorPrice.of(worth(values, need.getFirst()), 0, 1).items()).sum();
                double got = worth(values, making.result()) * making.count();
                assertTrue(got < paid, making + " earns " + got + " for " + paid);
            }
        }
    }
}
