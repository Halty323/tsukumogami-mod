package io.github.halty323.tsukumogami.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;
import org.junit.jupiter.api.Test;

class TalentTest {
    @Test void everyKindHasATalentForEveryBody() {
        var found = EnumSet.noneOf(Talent.class);
        for (var kind : SpiritKind.relics()) {
            for (var body : BodyType.values()) {
                var talent = Talent.of(kind, body);
                assertEquals(body.isTool() || body.isArmor(), talent.isPresent(), kind + " in " + body);
                talent.ifPresent(one -> {
                    assertEquals(kind, one.kind());
                    found.add(one);
                });
            }
        }
        assertEquals(EnumSet.allOf(Talent.class), found);
        assertEquals(Optional.of(Talent.VEIN), Talent.of(SpiritKind.BROOM, BodyType.SHOVEL));
        assertEquals(Optional.of(Talent.CHARM), Talent.of(SpiritKind.LUTE, BodyType.SWORD));
        assertEquals(Optional.of(Talent.RESCUE), Talent.of(SpiritKind.SANDALS, BodyType.HELMET));
    }

    @Test void everyKindCanBeCalled() {
        for (var kind : SpiritKind.relics()) assertTrue(Call.of(kind).isPresent(), kind + " can't be called");
    }

    @Test void higherLevelsAreNeverWorse() {
        List<IntToDoubleFunction> higherIsBetter = List.of(TalentNumbers::secondIngotChance, TalentNumbers::thirdIngotChance,
                TalentNumbers::soulFireDamage, TalentNumbers::soulFireJumps, TalentNumbers::lessFireDamage, TalentNumbers::veinBlocks,
                TalentNumbers::sweepDamage, TalentNumbers::walkFaster, TalentNumbers::dodgeChance, TalentNumbers::holdBackBlocks,
                TalentNumbers::parryBonus, level -> -TalentNumbers.shelterSeconds(level), TalentNumbers::copyChance,
                TalentNumbers::echoDamage, TalentNumbers::thrownBack, TalentNumbers::experienceTimes, TalentNumbers::charmChance,
                TalentNumbers::lullaby, TalentNumbers::flyingToolBlocks, TalentNumbers::farStrikeBlocks,
                level -> -TalentNumbers.rescueSeconds(level));
        for (int number = 0; number < higherIsBetter.size(); number++) {
            var table = higherIsBetter.get(number);
            for (int level = 1; level < 5; level++) {
                assertTrue(table.applyAsDouble(level + 1) >= table.applyAsDouble(level), "table " + number + " at level " + level);
            }
            assertTrue(table.applyAsDouble(5) > table.applyAsDouble(1), "table " + number + " never gets better");
        }
        for (var call : Call.values()) {
            for (int level = 1; level < 5; level++) assertTrue(call.amount(level + 1) > call.amount(level), call + " at level " + level);
        }
    }

    @Test void levelsOutsideTheTablesCountAsTheNearest() {
        assertEquals(TalentNumbers.veinBlocks(1), TalentNumbers.veinBlocks(0));
        assertEquals(TalentNumbers.veinBlocks(5), TalentNumbers.veinBlocks(9));
        assertEquals(Call.STORM.amount(5), Call.STORM.amount(9));
    }

    @Test void chancesAreChances() {
        for (int level = 1; level <= 5; level++) {
            for (var chance : List.of(TalentNumbers.secondIngotChance(level), TalentNumbers.thirdIngotChance(level),
                    TalentNumbers.dodgeChance(level), TalentNumbers.copyChance(level), TalentNumbers.charmChance(level))) {
                assertTrue(chance >= 0 && chance <= 1, chance + " at level " + level);
            }
        }
    }
}
