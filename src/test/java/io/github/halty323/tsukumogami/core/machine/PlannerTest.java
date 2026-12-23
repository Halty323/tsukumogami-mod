package io.github.halty323.tsukumogami.core.machine;

import static io.github.halty323.tsukumogami.core.machine.Carrying.BRING;
import static io.github.halty323.tsukumogami.core.machine.Carrying.LEAVE;
import static io.github.halty323.tsukumogami.core.machine.Carrying.SORT;
import static io.github.halty323.tsukumogami.core.machine.Carrying.SWEEP;
import static io.github.halty323.tsukumogami.core.machine.Carrying.TAKE;
import static io.github.halty323.tsukumogami.core.machine.TestRoom.item;
import static io.github.halty323.tsukumogami.core.machine.TestRoom.tool;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.core.machine.Condition.Fewer;
import io.github.halty323.tsukumogami.core.machine.Condition.Moment;
import io.github.halty323.tsukumogami.core.machine.Condition.More;
import io.github.halty323.tsukumogami.core.machine.Target.Everything;
import io.github.halty323.tsukumogami.core.machine.Target.Group;
import io.github.halty323.tsukumogami.core.machine.Target.These;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlannerTest {
    private static final ItemKey IRON = item("ore_iron");
    private static final ItemKey GOLD = item("ore_gold");
    private static final ItemKey COAL = item("fuel_coal");
    private static final ItemKey BREAD = item("food_bread");
    private static final These ONLY_IRON = new These(List.of(IRON.id()));

    // Sorting

    @Test void eachItemGetsItsOwnChest() {
        var room = new TestRoom().hang(null, SORT);
        var kinds = List.of("a_1", "a_2", "b_1", "b_2", "c_1");
        for (int i = 0; i < 6; i++) {
            var chest = room.chest(27);
            for (int j = 0; j < kinds.size(); j++) room.put(chest, item(kinds.get(j)), 10 + i * j);
        }
        room.run();
        for (var box : room.boxes.values()) assertTrue(box.kinds().size() <= 1, room::toString);
        for (var places : room.places().values()) assertEquals(1, places.size(), room::toString);
        assertEquals(kinds.size(), room.places().size());
    }

    @Test void tidyRoomsStayAsTheyAre() {
        var room = new TestRoom().hang(null, SORT);
        for (var item : List.of(IRON, GOLD, COAL)) room.put(room.chest(27), 5, item, 30);
        room.run();
        assertEquals(0, room.moves);
    }

    @Test void itMovesAsLittleAsPossible() {
        var room = new TestRoom().hang(null, SORT);
        var first = room.chest(27);
        var second = room.chest(27);
        room.put(first, IRON, 3).put(first, GOLD, 500).put(second, IRON, 500).put(second, GOLD, 3).run();
        assertEquals(2, room.moves, room::toString);
        assertEquals(Set.of(GOLD.id()), first.kinds());
    }

    @Test void fullHomeGoesOnInTheNextChest() {
        var room = new TestRoom().hang(null, SORT);
        var iron = room.chest(4);
        room.chest(4);
        room.chest(4);
        room.put(iron, IRON, 4 * 64).run();
        room.lie(IRON, 64);
        room.lie(GOLD, 5);
        room.hang(null, SWEEP).run();
        assertEquals(Set.of(1, 2), room.places().get(IRON.id()), room::toString);
        assertEquals(Set.of(3), room.places().get(GOLD.id()), room::toString);
    }

    @Test void similarItemsShareWhenThereAreTooManyKinds() {
        var room = new TestRoom().hang(null, SORT);
        for (int i = 0; i < 3; i++) room.chest(9);
        for (int kind = 0; kind < 3; kind++) {
            for (int group = 0; group < 3; group++) room.put(room.boxes.get(kind + 1), item("xyz".charAt(group) + "_" + kind), 20 * (group + 1));
        }
        room.run();
        for (var box : room.boxes.values()) {
            assertEquals(3, box.kinds().size(), room::toString);
            assertEquals(1, box.groups().size(), room::toString);
        }
    }

    @Test void homesStayWhenAChestIsEmptied() {
        var room = new TestRoom().hang(null, SORT).hang(null, SWEEP);
        var iron = room.chest(9);
        var gold = room.chest(9);
        room.chest(9);
        room.put(iron, IRON, 10).put(gold, GOLD, 10).run();
        iron.items[0] = null;
        room.lie(COAL, 5);
        room.lie(IRON, 5);
        room.run();
        assertEquals(Set.of(IRON.id()), iron.kinds());
        assertEquals(Set.of(COAL.id()), room.boxes.get(3).kinds());
    }

    @Test void emptyHomeIsGivenAwayWhenNoChestIsFree() {
        var room = new TestRoom().hang(null, SORT).hang(null, SWEEP);
        var iron = room.chest(9);
        var gold = room.chest(9);
        room.put(iron, IRON, 10).put(gold, GOLD, 10).run();
        iron.items[0] = null;
        room.lie(COAL, 5);
        room.run();
        assertEquals(Set.of(COAL.id()), iron.kinds());
        room.lie(IRON, 5);
        room.run();
        assertEquals(Set.of(GOLD.id(), IRON.id()), gold.kinds(), "ores live together");
    }

    @Test void aNewChestTakesTheLargestShared() {
        var room = new TestRoom().hang(null, SORT);
        var first = room.chest(27);
        room.put(first, IRON, 640).put(first, GOLD, 200).put(first, COAL, 5).run();
        assertEquals(0, room.moves);
        var second = room.chest(27);
        room.run();
        assertEquals(Set.of(IRON.id()), second.kinds(), room::toString);
        assertEquals(Set.of(GOLD.id(), COAL.id()), first.kinds());
    }

    @Test void sortsEvenWhenEverySlotIsFull() {
        var room = new TestRoom().hang(null, SORT);
        for (int i = 0; i < 4; i++) {
            var chest = room.chest(9);
            for (int slot = 0; slot < 9; slot++) room.put(chest, slot, item("a_" + (i + slot) % 4), 64);
        }
        room.run();
        for (var box : room.boxes.values()) assertEquals(1, box.kinds().size(), room::toString);
    }

    @Test void allPickaxesLiveTogether() {
        var room = new TestRoom().hang(null, SORT);
        for (int i = 0; i < 3; i++) {
            var chest = room.chest(9);
            room.put(chest, 0, tool("tool_pickaxe", i), 1).put(chest, 1, tool("tool_axe", i), 1);
        }
        room.run();
        assertEquals(1, room.places().get("tool_pickaxe").size(), room::toString);
        assertEquals(1, room.places().get("tool_axe").size(), room::toString);
    }

    @Test void onlySomeItemsAreSorted() {
        var room = new TestRoom().hang(null, SORT, new Group("ore"));
        for (int i = 0; i < 3; i++) room.put(room.chest(9), IRON, 5).put(room.boxes.get(i + 1), GOLD, 5).put(room.boxes.get(i + 1), BREAD, 5);
        room.run();
        assertEquals(1, room.places().get(IRON.id()).size());
        assertEquals(1, room.places().get(GOLD.id()).size());
        assertEquals(3, room.places().get(BREAD.id()).size());
    }

    // Plaques

    @Test void keepsExactly64() {
        var room = new TestRoom();
        var iron = room.chest(9);
        var wanted = room.chest(9);
        room.put(iron, IRON, 200).hang(wanted, BRING, ONLY_IRON, new Fewer(64)).run();
        assertEquals(64, wanted.count(IRON.id()));
        room.put(wanted, 5, IRON, 30).hang(wanted, TAKE, ONLY_IRON, new More(64)).run();
        assertEquals(64, wanted.count(IRON.id()), room::toString);
        assertEquals(166, iron.count(IRON.id()));
        wanted.counts[0] = 20;
        wanted.items[5] = null;
        room.run();
        assertEquals(64, wanted.count(IRON.id()), room::toString);
    }

    @Test void takeAwayBeatsBringHere() {
        var room = new TestRoom();
        var chest = room.chest(9);
        var other = room.chest(9);
        room.put(chest, IRON, 100).put(chest, BREAD, 3).hang(chest, BRING, new Everything()).hang(chest, TAKE, ONLY_IRON).run();
        assertEquals(Set.of(BREAD.id()), chest.kinds());
        assertEquals(100, other.count(IRON.id()));
    }

    @Test void theFirstPlaqueCountsMost() {
        var room = new TestRoom();
        var source = room.chest(9);
        var first = room.chest(2);
        var second = room.chest(9);
        room.put(second, IRON, 200).put(source, IRON, 100).hang(first, BRING, ONLY_IRON).hang(second, BRING, ONLY_IRON).run();
        assertEquals(128, first.count(IRON.id()), room::toString);
        assertEquals(172, second.count(IRON.id()));
    }

    @Test void bringingBeatsSorting() {
        var room = new TestRoom().hang(null, SORT);
        var iron = room.chest(9);
        var workshop = room.chest(9);
        room.put(iron, IRON, 200).put(iron, GOLD, 10).put(workshop, GOLD, 10).hang(workshop, BRING, ONLY_IRON, new Fewer(32)).run();
        assertEquals(32, workshop.count(IRON.id()));
        assertEquals(Set.of(IRON.id()), workshop.kinds(), "only what the plaque says lives there");
    }

    @Test void threePlaquesRunAFurnace() {
        var room = new TestRoom().hang(null, SORT);
        var chest = room.chest(27);
        room.chest(27);
        room.chest(27);
        var ingot = item("metal_iron");
        room.put(chest, IRON, 200).put(chest, COAL, 200).put(chest, BREAD, 1);
        var top = room.machine(1, ChestView.Door.OPEN);
        var side = room.machine(1, onlyTakes(COAL));
        var bottom = room.machine(1, onlyGives());
        room.put(bottom, 0, ingot, 12);
        room.hang(top, BRING, ONLY_IRON).hang(side, BRING, new Everything(), new Fewer(16)).hang(bottom, TAKE).run();
        assertEquals(64, top.count(IRON.id()), room::toString);
        assertEquals(16, side.count(COAL.id()));
        assertEquals(0, bottom.count(ingot.id()));
        assertEquals(1, room.places().get(ingot.id()).size());
    }

    @Test void leftAloneMeansLeftAlone() {
        var room = new TestRoom().hang(null, SORT).hang(null, LEAVE, new These(List.of(BREAD.id())));
        var alone = room.chest(9);
        var messy = room.chest(9);
        room.chest(9);
        room.put(alone, IRON, 5).put(alone, BREAD, 5).put(messy, BREAD, 5).put(messy, IRON, 5).put(messy, GOLD, 5).hang(alone, LEAVE).run();
        assertEquals(Set.of(IRON.id(), BREAD.id()), alone.kinds());
        assertEquals(5, alone.count(IRON.id()));
        assertEquals(5, messy.count(BREAD.id()));
        assertEquals(2, room.places().get(GOLD.id()).size() + room.places().get(BREAD.id()).size() - 1, room::toString);
    }

    @Test void blockedChestsWait() {
        var room = new TestRoom().hang(null, SORT);
        var iron = room.chest(9);
        var gold = room.chest(9);
        room.chest(9);
        room.put(iron, IRON, 100).put(gold, GOLD, 100).run();
        room.put(gold, IRON, 3);
        iron.blocked = true;
        room.run();
        assertEquals(0, room.moves, room::toString);
        iron.isFarAway = true;
        room.run();
        assertEquals(0, room.moves, room::toString);
        assertEquals(List.of(iron.id), room.homes.of(IRON.id()));
        iron.blocked = iron.isFarAway = false;
        room.run();
        assertEquals(103, iron.count(IRON.id()));
    }

    @Test void saysWhatThereIsTooMuchOf() {
        var room = new TestRoom().hang(null, SORT).hang(null, SWEEP);
        var chest = room.chest(3);
        room.put(chest, IRON, 128).put(chest, GOLD, 64);
        room.lie(COAL, 1);
        room.run();
        assertEquals(Optional.of(IRON.id()), room.tooMuchOf());
        assertEquals(1, room.lying.size());
    }

    // Everything at once

    private static ChestView.Door onlyTakes(ItemKey only) {
        return new ChestView.Door() {
            @Override
            public boolean takes(int slot, ItemKey item) {
                return item.id().equals(only.id());
            }

            @Override
            public boolean gives(int slot) {
                return false;
            }
        };
    }

    private static ChestView.Door onlyGives() {
        return new ChestView.Door() {
            @Override
            public boolean takes(int slot, ItemKey item) {
                return false;
            }

            @Override
            public boolean gives(int slot) {
                return true;
            }
        };
    }

    /** Whether the plaque changes anything in a room that is made for it. */
    private static boolean doesSomething(Hanging where, Action action, Target target, List<Condition> conditions) {
        for (int here : new int[] {0, 5, 90}) {
            for (int variation = 0; variation < 16; variation++) {
                var with = roomFor(where, action, target, conditions, here, variation, true).run();
                var without = roomFor(where, action, target, conditions, here, variation, false).run();
                if (!with.places().equals(without.places()) || with.lying.size() != without.lying.size()) return true;
            }
        }
        return false;
    }

    private static TestRoom roomFor(Hanging where, Action action, Target target, List<Condition> conditions, int here, int variation, boolean isHung) {
        var room = new TestRoom();
        room.moment = new Moment((variation & 1) == 0, (variation & 2) == 0, (variation & 4) == 0);
        var first = where == Hanging.MACHINE ? room.machine(9, ChestView.Door.OPEN) : room.chest(9);
        room.chest(9);
        room.chest(9);
        if (here > 0) room.put(first, IRON, here).put(first, GOLD, here);
        int there = (variation & 8) == 0 ? 100 : 10;
        if (action != TAKE) room.put(room.boxes.get(2), IRON, there).put(room.boxes.get(2), GOLD, there);
        room.lie(IRON, 30);
        room.lie(GOLD, 30);
        if (action == LEAVE) room.hang(null, SORT).hang(null, SWEEP);
        var box = where == Hanging.STAND ? null : first;
        if (isHung) {
            room.hang(box, action, target, conditions.toArray(Condition[]::new));
            if (action == SORT && box != null) {
                var plaque = room.plaques.removeLast();
                room.plaques.add(new Plaque(plaque.id(), plaque.sentence(), plaque.chest(), Set.of(1, 2, 3), room.moment));
            }
        }
        return room;
    }

    @Test void everySentenceTheScreenOffersDoesSomething() {
        for (var where : List.of(Hanging.STAND, Hanging.CHEST, Hanging.MACHINE)) {
            for (var action : Parts.actions()) {
                if (!action.fits(where)) continue;
                for (var prototype : Parts.targetsFor(action)) {
                    var target = switch (prototype) {
                        case These these -> ONLY_IRON;
                        case Target.Except except -> new Target.Except(List.of(COAL.id(), GOLD.id()));
                        case Group group -> new Group("ore");
                        default -> prototype;
                    };
                    for (var condition : Parts.conditions()) {
                        for (var second : Parts.conditions()) {
                            var when = condition instanceof More ? List.of(new More(2), second) : List.of(condition, second);
                            if (new Sentence(action, target, when).problem().isPresent()) continue;
                            assertTrue(doesSomething(where, action, target, when), () -> where + " " + new Sentence(action, target, when));
                        }
                    }
                }
            }
        }
    }

    private static final List<ItemKey> KINDS = List.of(IRON, GOLD, COAL, BREAD, item("ore_tin"), item("food_apple"), item("fuel_log"),
            new ItemKey("mob_pearl", "mob", 0, 16));

    private static ItemKey randomItem(Random random) {
        return random.nextInt(6) == 0 ? tool(random.nextBoolean() ? "tool_axe" : "tool_sword", random.nextInt(4)) : KINDS.get(random.nextInt(KINDS.size()));
    }

    private static TestRoom randomRoom(long seed) {
        var random = new Random(seed);
        var room = new TestRoom();
        room.moment = new Moment(random.nextBoolean(), random.nextBoolean(), random.nextBoolean());
        room.cranes = 1 + random.nextInt(4);
        int fill = random.nextInt(11);
        int chests = 1 + random.nextInt(7);
        for (int i = 0; i < chests; i++) {
            var box = room.chest(1 + random.nextInt(8));
            for (int slot = 0; slot < box.items.length; slot++) {
                if (random.nextInt(10) >= fill) continue;
                var item = randomItem(random);
                room.put(box, slot, item, random.nextInt(3) == 0 ? item.most() : 1 + random.nextInt(item.most()));
            }
        }
        for (int i = random.nextInt(3); i > 0; i--) {
            var box = room.machine(1 + random.nextInt(2), random.nextBoolean() ? ChestView.Door.OPEN : random.nextBoolean() ? onlyGives() : onlyTakes(COAL));
            if (random.nextBoolean()) room.put(box, 0, randomItem(random), 1);
        }
        for (int i = random.nextInt(4); i > 0; i--) room.lie(randomItem(random), 1);
        for (int i = 1 + random.nextInt(5); i > 0; i--) {
            var action = Parts.actions().get(random.nextInt(Parts.actions().size()));
            var box = random.nextInt(3) == 0 ? null : room.boxes.get(1 + random.nextInt(room.boxes.size()));
            var target = switch (random.nextInt(4)) {
                case 0 -> new Everything();
                case 1 -> new These(List.of(randomItem(random).id(), "ore_none"));
                case 2 -> new Target.Except(List.of(randomItem(random).id()));
                default -> new Group(randomItem(random).group());
            };
            var conditions = new Condition[1 + random.nextInt(3)];
            for (int j = 0; j < conditions.length; j++) {
                var condition = Parts.conditions().get(random.nextInt(Parts.conditions().size()));
                conditions[j] = condition instanceof Fewer ? new Fewer(1 + random.nextInt(150)) : condition instanceof More ? new More(1 + random.nextInt(100))
                        : condition;
            }
            room.hang(box, action, target, conditions);
            if (box != null && action == SORT) {
                var plaque = room.plaques.removeLast();
                var around = Set.copyOf(random.ints(3, 1, room.boxes.size() + 1).boxed().toList());
                var all = new java.util.HashSet<>(around);
                all.add(box.id);
                room.plaques.add(new Plaque(plaque.id(), plaque.sentence(), plaque.chest(), all, room.moment));
            }
        }
        return room;
    }

    @Test void itAlwaysComesToRest() {
        long end = System.nanoTime() + 5_000_000_000L;
        int rooms = 0;
        for (long seed = 0; rooms < 2_000 || System.nanoTime() < end; seed++) {
            var room = randomRoom(seed);
            var before = room.toString();
            var items = room.all();
            try {
                room.run();
                assertEquals(items, room.all());
            } catch (AssertionError | RuntimeException e) {
                throw new AssertionError("seed " + seed + ": " + e.getMessage() + "\nbefore\n" + before + "\nafter\n" + room, e);
            }
            rooms++;
        }
        System.out.println(rooms + " rooms came to rest");
    }

    /** With nothing but sorting, everything ends up at home, however full the room is. */
    @Test void sortingIsNeverHalfDone() {
        for (long seed = 0; seed < 3_000; seed++) {
            var room = randomRoom(seed);
            room.plaques.clear();
            room.lying.clear();
            room.boxes.values().removeIf(box -> box.isMachine);
            room.hang(null, SORT).run();
            var last = room;
            room.places().forEach((kind, places) -> assertTrue(last.homes.all().getOrDefault(kind, List.of()).containsAll(places),
                    () -> "seed of " + kind + "\n" + last));
            int moves = room.moves;
            room.run();
            assertEquals(0, room.moves, () -> "after " + moves + " moves\n" + last);
            assertFalse(room.homes.all().values().stream().anyMatch(homes -> Set.copyOf(homes).size() != homes.size()), room::toString);
        }
    }
}
