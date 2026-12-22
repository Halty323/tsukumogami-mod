package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.Mischief;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

final class SpiritItemTest {
    private SpiritItemTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("spirit_survives_saving", SpiritItemTest::spiritSurvivesSaving);
        tests.put("copies_change_separately", SpiritItemTest::copiesChangeSeparately);
        tests.put("carried_relic_wakes_once", withPlayer(SpiritItemTest::carriedRelicWakesOnce));
        tests.put("every_spirit_has_lines", SpiritItemTest::everySpiritHasLines);
    }

    static ItemStack lantern() {
        var stack = new ItemStack(ModItems.OLD_LANTERN.get());
        SpiritItems.setSpirit(stack, SpiritFactory.create(SpiritKind.LANTERN, 0, new Random(7)));
        return stack;
    }

    private static void spiritSurvivesSaving(GameTestHelper helper) {
        var stack = lantern();
        var spirit = SpiritItems.spiritOf(stack).orElseThrow().withMood(-30)
                .remember(new Memory(MemoryType.PLAYER_DEATH, "Swamp", 5));
        SpiritItems.setSpirit(stack, spirit);

        var ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        var loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();

        helper.assertValueEqual(SpiritItems.spiritOf(loaded).orElseThrow(), spirit, "spirit");
        helper.succeed();
    }

    private static void copiesChangeSeparately(GameTestHelper helper) {
        var first = lantern();
        var second = first.copy();
        SpiritItems.setSpirit(first, SpiritItems.spiritOf(first).orElseThrow().withMood(50));

        helper.assertValueEqual(SpiritItems.spiritOf(first).orElseThrow().mood(), 50, "changed mood");
        helper.assertValueEqual(SpiritItems.spiritOf(second).orElseThrow().mood(), 0, "untouched mood");
        helper.succeed();
    }

    private static void carriedRelicWakesOnce(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player) {
        player.getInventory().setItem(20, new ItemStack(ModItems.OLD_BROOM.get()));
        Mischief.tick(player);
        var spirit = SpiritItems.spiritOf(player.getInventory().getItem(20)).orElseThrow();
        helper.assertValueEqual(spirit.kind(), SpiritKind.BROOM, "kind");

        Mischief.tick(player);
        helper.assertValueEqual(SpiritItems.spiritOf(player.getInventory().getItem(20)).orElseThrow(), spirit, "spirit");
    }

    private static void everySpiritHasLines(GameTestHelper helper) {
        for (var kind : SpiritKind.values()) {
            var book = LineLoader.book(kind);
            var stranger = SpiritFactory.create(kind, 0, new Random(1));
            for (var use : LineUse.values()) {
                helper.assertTrue(book.pick(use, stranger, new Random(1)).isPresent(),
                        "a new " + kind + " has nothing to say for " + use);
            }
            helper.assertFalse(book.conversations().isEmpty(), "no conversations");
        }
        helper.succeed();
    }
}
