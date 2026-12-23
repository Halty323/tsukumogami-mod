package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class NotesTest {
    private static final Ritual RITUAL = new Ritual.Tales(9);
    private final Spirit lantern = SpiritFactory.create(SpiritKind.LANTERN, Spirits.NAMES, 0, new Random(1));
    private final Spirit broom = SpiritFactory.create(SpiritKind.BROOM, Spirits.NAMES, 0, new Random(2));

    @Test
    void eachSpiritHasOnePageAndTheNewestComesFirst() {
        var notes = Notes.EMPTY.learnRitual(lantern, BodyType.PICKAXE, RITUAL).learnMachine(broom, BodyType.BOOTS)
                .learnRitual(lantern, BodyType.PICKAXE, new Ritual.Tales(7));
        assertEquals(List.of(lantern.id(), broom.id()), notes.pages().stream().map(Page::spirit).toList());
        assertEquals(Optional.of(new Ritual.Tales(7)), notes.pages().getFirst().ritual());
    }

    @Test
    void ritualAndMachineShareAPage() {
        var notes = Notes.EMPTY.learnRitual(lantern, BodyType.PICKAXE, RITUAL).learnMachine(lantern, BodyType.AXE);
        assertEquals(List.of(new Page(lantern.id(), lantern.name(), BodyType.AXE, Optional.of(RITUAL), true)), notes.pages());
        assertEquals(notes, notes.learnRitual(lantern, BodyType.AXE, RITUAL));
    }

    @Test
    void aFinishedRitualLeavesThePage() {
        var notes = Notes.EMPTY.learnMachine(lantern, BodyType.PICKAXE).learnRitual(lantern, BodyType.PICKAXE, RITUAL)
                .forgetRitual(lantern.id());
        assertEquals(Optional.empty(), notes.page(lantern.id()).orElseThrow().ritual());
        assertTrue(notes.page(lantern.id()).orElseThrow().machineKnown());
        assertEquals(notes, notes.forgetRitual(broom.id()));
        assertFalse(notes.page(broom.id()).isPresent());
    }
}
