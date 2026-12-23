package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.talented;

import io.github.halty323.tsukumogami.core.Actor;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Bond;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.Bonds;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.Rivalry;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.BondKeeper;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.power.call.Caller;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** How spirits become friends or rivals, and what that changes. */
final class BondsTest {
    private static final int MINUTE = 60;

    private BondsTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("time_together_counts", Stage.on(BondsTest::timeTogetherCounts));
        tests.put("standing_still_does_not_count", Stage.on(BondsTest::standingStillDoesNotCount));
        tests.put("sleeping_spirits_make_no_friends", Stage.on(BondsTest::sleepingSpiritsMakeNoFriends));
        tests.put("surviving_together_counts", Stage.on(BondsTest::survivingTogetherCounts));
        tests.put("bonds_survive_saving_and_death", Stage.on(BondsTest::bondsSurviveSavingAndDeath));
        tests.put("bond_stays_with_the_first_player", Stage.on(BondsTest::bondStaysWithTheFirstPlayer));
        tests.put("rival_bonus_counts_once", Stage.on(BondsTest::rivalBonusCountsOnce));
        tests.put("rivals_keep_the_score", Stage.on(BondsTest::rivalsKeepTheScore));
        tests.put("friends_of_one_kind_call_stronger", Stage.on(BondsTest::friendsOfOneKindCallStronger));
        tests.put("becoming_friends_is_announced", Stage.on(BondsTest::becomingFriendsIsAnnounced));
        tests.put("every_bond_and_duet_has_words", BondsTest::everyBondAndDuetHasWords);
    }

    static Spirit spirit(ItemStack gear) {
        return SpiritItems.spiritOf(gear).orElseThrow();
    }

    static void bond(ServerPlayer player, ItemStack one, ItemStack other, int minutes, boolean rivals) {
        player.setData(ModAttachments.BONDS, player.getData(ModAttachments.BONDS).with(new Bond(spirit(one).id(), spirit(other).id(), minutes, rivals)));
    }

    static void befriend(Stage stage, ItemStack one, ItemStack other) {
        bond(stage.player, one, other, BondStage.FRIENDS_MINUTES, false);
    }

    private static int minutes(ServerPlayer player, ItemStack one, ItemStack other) {
        return player.getData(ModAttachments.BONDS).minutes(spirit(one).id(), spirit(other).id());
    }

    private static void walk(ServerPlayer player, int seconds) {
        // To know where they start.
        GrowthTracker.tick(player);
        for (int i = 0; i < seconds; i++) {
            player.setPos(player.position().add(i % 2 == 0 ? 0.1 : -0.1, 0, 0));
            GrowthTracker.tick(player);
            BondKeeper.spendSecond(player);
        }
    }

    // Time together

    private static void timeTogetherCounts(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        var inTheBag = talented(BodyType.AXE, SpiritKind.LUTE, HAPPY);
        stage.hold(sword);
        stage.wear(helmet);
        stage.player.getInventory().setItem(20, inTheBag);
        walk(stage.player, 3 * MINUTE);
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), 3, "minutes of what is held and worn");
        stage.helper.assertValueEqual(minutes(stage.player, helmet, sword), 3, "minutes the other way round");
        stage.helper.assertValueEqual(minutes(stage.player, sword, inTheBag), 0, "minutes of what is in the bag");
    }

    private static void standingStillDoesNotCount(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        stage.hold(sword);
        stage.wear(helmet);
        for (int i = 0; i < 5 * MINUTE; i++) {
            GrowthTracker.tick(stage.player);
            BondKeeper.spendSecond(stage.player);
        }
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), 0, "minutes");
    }

    private static void sleepingSpiritsMakeNoFriends(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        sword.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        stage.hold(sword);
        stage.wear(helmet);
        walk(stage.player, 2 * MINUTE);
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), 0, "minutes");
    }

    private static void survivingTogetherCounts(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        stage.hold(sword);
        stage.wear(helmet);
        stage.player.setHealth(3);
        BondKeeper.spendSecond(stage.player);
        stage.player.setHealth(20);
        for (int i = 0; i < 9; i++) BondKeeper.spendSecond(stage.player);
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), 0, "minutes before it's sure");
        BondKeeper.spendSecond(stage.player);
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), BondKeeper.SURVIVED_MINUTES, "minutes afterwards");
        stage.player.setHealth(3);
        BondKeeper.spendSecond(stage.player);
        stage.player.setHealth(20);
        for (int i = 0; i < 20; i++) BondKeeper.spendSecond(stage.player);
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), BondKeeper.SURVIVED_MINUTES, "minutes after doing it again at once");
    }

    private static void bondsSurviveSavingAndDeath(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        bond(stage.player, sword, helmet, 120, true);
        var before = stage.player.getData(ModAttachments.BONDS);
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, stage.player.registryAccess());
        stage.player.saveWithoutId(saved);
        stage.player.removeData(ModAttachments.BONDS);
        stage.player.load(TagValueInput.create(ProblemReporter.DISCARDING, stage.player.registryAccess(), saved.buildResult()));
        stage.helper.assertValueEqual(stage.player.getData(ModAttachments.BONDS), before, "bonds after loading");
        var players = stage.helper.getLevel().getServer().getPlayerList();
        var reborn = players.respawn(stage.player, false, Entity.RemovalReason.KILLED);
        try {
            stage.helper.assertValueEqual(reborn.getData(ModAttachments.BONDS), before, "bonds after dying");
        } finally {
            players.remove(reborn);
        }
    }

    private static void bondStaysWithTheFirstPlayer(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        befriend(stage, sword, helmet);
        stage.hold(sword);
        stage.wear(helmet);
        stage.helper.assertTrue(BondKeeper.bestFriend(stage.player, spirit(sword), kind -> true).isPresent(), "the friend isn't found");
        stage.takeOff();
        stage.helper.assertTrue(BondKeeper.bestFriend(stage.player, spirit(sword), kind -> true).isEmpty(), "a friend who isn't there was found");
        walk(stage.player, MINUTE);
        stage.helper.assertValueEqual(minutes(stage.player, sword, helmet), BondStage.FRIENDS_MINUTES, "minutes after the helmet is gone");
    }

    // Rivals

    /** Damage of one talent with these things worn besides it. */
    private static float echo(Stage stage, ItemStack sword) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        stage.hold(sword);
        stage.strike(ravager, 10);
        stage.live(Stage.SECOND);
        float lost = Stage.lost(ravager);
        ravager.discard();
        return lost - 10;
    }

    private static void rivalBonusCountsOnce(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.MIRROR, UPSET);
        var helmet = talented(BodyType.HELMET, SpiritKind.SANDALS, UPSET);
        var boots = talented(BodyType.BOOTS, SpiritKind.LUTE, UPSET);
        float usual = echo(stage, sword);
        stage.helper.assertTrue(usual > 0, "the mirror sword does nothing");
        bond(stage.player, sword, helmet, BondStage.ACQUAINTED_MINUTES, true);
        stage.helper.assertValueEqual(echo(stage, sword), usual, "damage while the rival is somewhere else");
        stage.wear(helmet);
        float better = echo(stage, sword);
        stage.helper.assertTrue(Math.abs(better / usual - 1 - Rivalry.BONUS) < 0.01F, "with a rival, " + better + " instead of " + usual);
        bond(stage.player, sword, boots, BondStage.ACQUAINTED_MINUTES, true);
        stage.wear(boots);
        stage.helper.assertValueEqual(echo(stage, sword), better, "damage with two rivals");
    }

    private static void rivalsKeepTheScore(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        stage.hold(sword);
        stage.wear(helmet);
        stage.helper.assertFalse(BondKeeper.brag(stage.player, spirit(sword), new Random(1)), "somebody brags without a rival");
        bond(stage.player, sword, helmet, BondStage.ACQUAINTED_MINUTES, true);
        var rng = new Random(1);
        for (int i = 0; i < 20; i++) stage.helper.assertFalse(BondKeeper.brag(stage.player, spirit(sword), rng), "somebody brags at 0 to 0");
        var husk = stage.spawn(EntityTypes.HUSK, 0, 0);
        husk.hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000);
        boolean bragged = false;
        for (int i = 0; i < 20; i++) bragged |= BondKeeper.brag(stage.player, spirit(helmet), rng);
        stage.helper.assertTrue(bragged, "nobody brags at 1 to 0");
    }

    // Friends

    private static void friendsOfOneKindCallStronger(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, UPSET);
        var helmet = talented(BodyType.HELMET, SpiritKind.LANTERN, UPSET);
        stage.hold(sword);
        stage.wear(helmet);
        stage.helper.assertValueEqual(Caller.of(stage.player).orElseThrow().level(), 1, "level among strangers");
        befriend(stage, sword, helmet);
        stage.helper.assertValueEqual(Caller.of(stage.player).orElseThrow().level(), 3, "level among friends");
    }

    private static void becomingFriendsIsAnnounced(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        stage.hold(sword);
        stage.wear(helmet);
        bond(stage.player, sword, helmet, BondStage.FRIENDS_MINUTES - 1, false);
        walk(stage.player, MINUTE);
        stage.helper.assertValueEqual(stage.player.getData(ModAttachments.BONDS).stage(spirit(sword).id(), spirit(helmet).id()), BondStage.FRIENDS, "stage");
        stage.helper.assertFalse(stage.player.getData(ModAttachments.SPEECH).isEmpty(), "they have nothing to say about it");
    }

    private static void everyBondAndDuetHasWords(GameTestHelper helper) {
        var one = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var two = talented(BodyType.HELMET, SpiritKind.BROOM, HAPPY);
        var actors = List.of(new Actor(spirit(one), BodyType.SWORD, false), new Actor(spirit(two), BodyType.HELMET, true));
        var book = LineLoader.book(SpiritKind.LANTERN, Friendship.STRANGER);
        for (var stage : List.of(BondStage.FRIENDS, BondStage.INSEPARABLE, BondStage.RIVALS)) {
            var bonds = Bonds.NONE.with(new Bond(spirit(one).id(), spirit(two).id(), BondStage.INSEPARABLE_MINUTES, stage == BondStage.RIVALS));
            helper.assertTrue(book.beginning(stage, actors, bonds, new Random(1)).isPresent(), "nothing to say about becoming " + stage);
            helper.assertTrue(book.conversation(actors, bonds, new Random(1)).isPresent(), "nothing to talk about as " + stage);
        }
        for (var duet : Duet.values()) {
            var players = duet.kinds().stream().map(kind -> new Actor(spirit(talented(BodyType.SWORD, kind, HAPPY)), BodyType.SWORD, false)).toList();
            helper.assertTrue(book.duet(duet, players, Bonds.NONE, new Random(1)).isPresent(), "nothing to say for " + duet);
        }
        helper.succeed();
    }
}
