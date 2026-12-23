package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.halty323.tsukumogami.core.MachinePlan.Offset;
import io.github.halty323.tsukumogami.game.machine.BookMachinesFile;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BookMachinesTest {
    private static final BookMachines MACHINES = BookMachinesFile.machines();

    @Test void bothMachinesAreInTheFile() {
        assertEquals(Set.of(BookMachines.TATARA, BookMachines.POUNDER), MACHINES.machines().keySet());
        assertThrows(IllegalArgumentException.class, () -> MACHINES.layout("nobody"));
    }

    @Test void layoutsFitAroundOneCore() {
        MACHINES.machines().forEach((id, machine) -> {
            var blocks = machine.plan().blocks();
            assertFalse(blocks.containsKey(new Offset(0, 0, 0)), id + " has a block where its core is");
            for (var at : blocks.keySet()) {
                assertTrue(at.y() >= 0, id + " reaches into the ground at " + at);
                assertTrue(blocks.containsKey(new Offset(-at.x(), at.y(), at.z())), id + " is different on both sides at " + at);
            }
        });
    }

    @Test void theTataraIsAsBigAsPlanned() {
        var blocks = MACHINES.layout(BookMachines.TATARA).blocks();
        assertEquals(2, blocks.values().stream().filter(block -> block.contains("bellows")).count());
        assertEquals(38, blocks.values().stream().filter(block -> block.contains("mud_brick")).count());
        assertEquals(-3, blocks.keySet().stream().mapToInt(Offset::x).min().orElseThrow());
        assertEquals(2, blocks.keySet().stream().mapToInt(Offset::y).max().orElseThrow());
    }

    @Test void mistakesInADrawingAreExplained() {
        var blocks = Map.of("A", "test:a");
        List.of(List.of("AAA"), List.of("AA", "CA"), List.of("A.C", ".C."), List.of("ABA", ".C."), List.of("A..", ".C."), List.of(".C.", ".C."))
                .forEach(layer -> assertThrows(IllegalArgumentException.class,
                        () -> BookMachines.Machine.parse("test:core", blocks, List.of(layer)), layer.toString()));
    }
}
