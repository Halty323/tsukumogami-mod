package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.MachinePlan.Offset;
import io.github.halty323.tsukumogami.game.upgrade.MachineLooksFile;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class MachinePlanTest {
    private static final MachineLooks LOOKS = MachineLooksFile.looks();
    private static final Offset CORE = new Offset(0, 0, 0);

    /** The same ones in every run. */
    private static Stream<UUID> spirits(int count) {
        var rng = new Random(1);
        return Stream.generate(() -> new UUID(rng.nextLong(), rng.nextLong())).limit(count);
    }

    private static MachineLooks oneOfEach(String pillar, String... otherPillars) {
        var theme = new EnumMap<MachinePart, List<String>>(MachinePart.class);
        for (var part : MachinePart.values()) theme.put(part, List.of("test:" + part.name().toLowerCase()));
        theme.put(MachinePart.PILLAR, Stream.concat(Stream.of(pillar), Stream.of(otherPillars)).toList());
        var shape = MachineLooks.Shape.parse(List.of(List.of(".....", ".PWP.", "..C..", ".....", ".....")));
        return new MachineLooks(Map.of("test", theme), Map.of("test", shape));
    }

    @Test void sameSpiritSameMachine() {
        spirits(100).forEach(spirit -> assertEquals(MachinePlan.of(spirit, LOOKS), MachinePlan.of(spirit, MachineLooksFile.looks())));
    }

    @Test void everyMachineIsMirroredAndSmall() {
        spirits(10_000).forEach(spirit -> {
            var blocks = MachinePlan.of(spirit, LOOKS).blocks();
            assertTrue(blocks.size() >= 12 && blocks.size() <= 18, () -> blocks.size() + " blocks: " + blocks);
            blocks.forEach((at, block) -> {
                assertTrue(Math.abs(at.x()) <= 2 && at.y() >= 0 && at.y() <= 3 && Math.abs(at.z()) <= 2, () -> "too far away: " + at);
                assertEquals(block, blocks.get(new Offset(-at.x(), at.y(), at.z())), () -> "not mirrored at " + at);
            });
            assertEquals(blocks.keySet(), standing(blocks.keySet()), "some blocks float");
        });
    }

    /** Everything that is connected to a block on the ground, side by side. */
    private static Set<Offset> standing(Set<Offset> blocks) {
        var found = new HashSet<Offset>();
        var next = new ArrayDeque<Offset>();
        blocks.stream().filter(at -> at.y() == 0).forEach(next::add);
        while (!next.isEmpty()) {
            var at = next.remove();
            if (!blocks.contains(at) || !found.add(at)) continue;
            for (int step = -1; step <= 1; step += 2) {
                next.add(new Offset(at.x() + step, at.y(), at.z()));
                next.add(new Offset(at.x(), at.y() + step, at.z()));
                next.add(new Offset(at.x(), at.y(), at.z() + step));
            }
        }
        return found;
    }

    @Test void ownerCanReachTheCore() {
        for (var shape : LOOKS.shapes().entrySet()) {
            for (var free : List.of(CORE, new Offset(0, 1, 0), new Offset(0, 0, -1), new Offset(0, 1, -1),
                    new Offset(0, 0, -2), new Offset(0, 1, -2))) {
                assertFalse(shape.getValue().parts().containsKey(free), () -> shape.getKey() + " blocks the way at " + free);
            }
        }
    }

    @Test void atLeast1000DifferentMachines() {
        assertTrue(spirits(10_000).map(spirit -> MachinePlan.of(spirit, LOOKS)).distinct().count() >= 1_000);
        assertEquals(6, LOOKS.themes().size());
        assertEquals(6, LOOKS.shapes().size());
    }

    @Test void everyChoiceIsUsed() {
        var used = new HashMap<String, Integer>();
        spirits(10_000).forEach(spirit -> MachinePlan.of(spirit, LOOKS).blocks().values().stream().distinct()
                .forEach(block -> used.merge(block, 1, Integer::sum)));
        for (var theme : LOOKS.themes().values()) {
            theme.values().forEach(choices -> choices.stream().filter(block -> !block.equals(MachineLooks.NOTHING))
                    .forEach(block -> assertTrue(used.containsKey(block), () -> "nobody uses " + block)));
        }
    }

    @Test void buildsFromTheGroundUp() {
        spirits(100).forEach(spirit -> {
            int height = 0;
            for (var at : MachinePlan.of(spirit, LOOKS).blocks().keySet()) {
                assertTrue(at.y() >= height, "it starts with the roof");
                height = at.y();
            }
        });
    }

    @Test void unknownBlockNameFallsBack() {
        var looks = oneOfEach("test:gone", "test:oak", "test:birch");
        var known = looks.withOnly(block -> !block.equals("test:gone"));
        var before = new HashSet<String>();
        spirits(100).forEach(spirit -> {
            var pillar = MachinePlan.of(spirit, looks).blocks().get(new Offset(1, 0, 1));
            var now = MachinePlan.of(spirit, known).blocks().get(new Offset(1, 0, 1));
            before.add(pillar);
            if (pillar.equals("test:gone")) assertTrue(Set.of("test:oak", "test:birch").contains(now), now);
            else assertEquals(pillar, now, "another block changed, too");
        });
        assertEquals(Set.of("test:gone", "test:oak", "test:birch"), before);

        var nothingLeft = MachinePlan.of(new UUID(1, 2), looks.withOnly(block -> false)).blocks().values();
        assertEquals(Set.of(MachineLooks.FALLBACK), Set.copyOf(nothingLeft));
    }

    @Test void newThemeLeavesOldMachinesAlone() {
        var themes = new HashMap<>(oneOfEach("test:oak").themes());
        var shapes = oneOfEach("test:oak").shapes();
        themes.put("second", oneOfEach("test:birch").themes().get("test"));
        var before = new MachineLooks(themes, shapes);
        themes.put("third", oneOfEach("test:new").themes().get("test"));
        var after = new MachineLooks(themes, shapes);
        var pillars = new HashSet<String>();
        spirits(100).forEach(spirit -> {
            var old = MachinePlan.of(spirit, before);
            var now = MachinePlan.of(spirit, after);
            var pillar = now.blocks().get(new Offset(1, 0, 1));
            pillars.add(pillar);
            if (!pillar.equals("test:new")) assertEquals(old, now);
        });
        assertEquals(Set.of("test:oak", "test:birch", "test:new"), pillars);
    }

    @Test void ornamentsCanBeLeftOut() {
        var theme = new EnumMap<MachinePart, List<String>>(MachinePart.class);
        for (var part : MachinePart.values()) theme.put(part, List.of("test:block"));
        theme.put(MachinePart.ORNAMENT, List.of(MachineLooks.NOTHING));
        var shape = MachineLooks.Shape.parse(List.of(List.of(".....", ".PWP.", "O.C.O", ".....", ".....")));
        var plan = MachinePlan.of(new UUID(1, 2), new MachineLooks(Map.of("test", theme), Map.of("test", shape)));
        assertEquals(Set.of(new Offset(-1, 0, 1), new Offset(0, 0, 1), new Offset(1, 0, 1)), plan.blocks().keySet());
    }

    @Test void mistakesInDrawingsAreExplained() {
        assertMistake("P....", "P....", ".....", "..C..", ".....", ".....");
        assertMistake("X", ".....", ".X.X.", "..C..", ".....", ".....");
        assertMistake("5", ".....", ".P.P.", "..C..", ".....");
        assertMistake("5", ".....", ".P.P", "..C..", ".....", ".....");
        assertMistake("core", ".....", ".P.P.", ".....", ".....", ".....");
        assertMistake("core", ".....", "C...C", "..C..", ".....", ".....");
    }

    private static void assertMistake(String named, String... rows) {
        var error = assertThrows(IllegalArgumentException.class, () -> MachineLooks.Shape.parse(List.of(List.of(rows))));
        assertTrue(error.getMessage().contains(named), () -> error.getMessage() + " doesn't mention " + named);
    }
}
