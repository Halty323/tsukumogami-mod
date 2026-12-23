package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class FriendshipTest {
    @Test void friendshipStages() {
        assertEquals(Friendship.STRANGER, Friendship.of(0, 0));
        assertEquals(Friendship.STRANGER, Friendship.of(2, 0));
        assertEquals(Friendship.TOLERATED, Friendship.of(3, 0));
        assertEquals(Friendship.TOLERATED, Friendship.of(1, 2));
        assertEquals(Friendship.COMPANION, Friendship.of(7, 0));
        assertEquals(Friendship.COMPANION, Friendship.of(12, 1));
        assertEquals(Friendship.FRIEND, Friendship.of(12, 2));
        assertEquals(Friendship.FRIEND, Friendship.of(12, 6));
    }

    private static final OwnBook NEW = new OwnBook(Spirits.spirit(SpiritKind.BOOK).withName(OwnBook.NAME), 1, Optional.empty());

    @Test void eachStageHasItsOwnScene() {
        assertEquals(Optional.of(Friendship.STRANGER), NEW.nextScene(Friendship.FRIEND));
        var known = NEW.afterScene(Friendship.STRANGER);
        assertEquals(Optional.empty(), known.nextScene(Friendship.STRANGER));
        assertEquals(Optional.of(Friendship.TOLERATED), known.nextScene(Friendship.FRIEND));
        assertEquals(Optional.of(Friendship.COMPANION), known.afterScene(Friendship.TOLERATED).nextScene(Friendship.FRIEND));
        assertEquals(Optional.empty(), known.afterScene(Friendship.FRIEND).nextScene(Friendship.STRANGER));
    }

    @Test void onlyCompanionsLearnItsRealName() {
        assertEquals(OwnBook.NAME, NEW.afterScene(Friendship.TOLERATED).spirit().name());
        assertEquals(OwnBook.REAL_NAME, NEW.afterScene(Friendship.COMPANION).spirit().name());
        assertEquals(OwnBook.REAL_NAME, NEW.afterScene(Friendship.FRIEND).nextCopy().spirit().name());
    }

    @Test void sunrisesAreCountedOnce() {
        var sky = Sunrises.BEFORE_THE_FIRST.at(500).at(23_999);
        assertEquals(0, sky.seen());
        sky = sky.at(24_000).at(24_020).at(30_000);
        assertEquals(1, sky.seen());
        // Somebody set the clock back.
        sky = sky.at(100);
        assertEquals(1, sky.seen());
        assertEquals(2, sky.at(24_100).seen());
    }

    @Test void theBookIsNoRelic() {
        assertFalse(SpiritKind.relics().contains(SpiritKind.BOOK));
        assertEquals(SpiritKind.values().length - 1, SpiritKind.relics().size());
        assertTrue(Call.of(SpiritKind.BOOK).isEmpty());
        for (var body : BodyType.values()) assertTrue(Talent.of(SpiritKind.BOOK, body).isEmpty());
    }
}
