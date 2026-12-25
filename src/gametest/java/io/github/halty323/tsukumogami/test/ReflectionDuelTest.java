package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.CopyTest.cursed;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.LanternUmbrellaTest.floor;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.FightLevel;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import io.github.halty323.tsukumogami.game.machine.copy.CopyMark;
import io.github.halty323.tsukumogami.game.machine.copy.CopyVoice;
import io.github.halty323.tsukumogami.game.machine.copy.DuelPicture;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel.Result;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel.State;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** Players against themselves. */
final class ReflectionDuelTest {
    /** Longer than any fight in which every tick has a hit. */
    private static final int LONG = 1_200;

    private ReflectionDuelTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("duel.winning_lifts_the_curse", MachineStage.with(ReflectionDuelTest::winningLiftsTheCurse));
        tests.put("duel.one_fight_frees_the_whole_stack", MachineStage.with(ReflectionDuelTest::oneFightFreesTheWholeStack));
        tests.put("duel.losing_costs_nothing", MachineStage.with(ReflectionDuelTest::losingCostsNothing));
        tests.put("duel.losing_uses_no_totem", MachineStage.with(ReflectionDuelTest::losingUsesNoTotem));
        tests.put("duel.logging_out_ends_it", MachineStage.with(ReflectionDuelTest::loggingOutEndsIt));
        tests.put("duel.broken_mirror_ends_it", MachineStage.with(ReflectionDuelTest::brokenMirrorEndsIt));
        tests.put("duel.thing_survives_a_restart", MachineStage.with(ReflectionDuelTest::thingSurvivesARestart));
        tests.put("duel.no_one_is_frozen_afterwards", MachineStage.with(ReflectionDuelTest::noOneIsFrozenAfterwards));
        tests.put("duel.strong_gear_still_needs_the_hits", MachineStage.with(ReflectionDuelTest::strongGearStillNeedsTheHits));
        tests.put("duel.talents_and_duets_dont_skip_the_fight", MachineStage.with(ReflectionDuelTest::talentsAndDuetsDontSkipTheFight));
        tests.put("duel.lute_cannot_charm_it", MachineStage.with(ReflectionDuelTest::luteCannotCharmIt));
        tests.put("duel.call_still_works", MachineStage.with(ReflectionDuelTest::callStillWorks));
        tests.put("duel.reflection_drops_no_gear", MachineStage.with(ReflectionDuelTest::reflectionDropsNoGear));
        tests.put("duel.nobody_is_hurt_during_the_scene", MachineStage.with(ReflectionDuelTest::nobodyIsHurtDuringTheScene));
        tests.put("duel.spectators_are_not_darkened", MachineStage.with(ReflectionDuelTest::spectatorsAreNotDarkened));
        tests.put("duel.friends_may_help", MachineStage.with(ReflectionDuelTest::friendsMayHelp));
        tests.put("duel.nobody_leaves_the_rope", MachineStage.with(ReflectionDuelTest::nobodyLeavesTheRope));
        tests.put("duel.it_hits_back", MachineStage.with(ReflectionDuelTest::itHitsBack));
        tests.put("duel.curse_fades_where_nobody_fights", MachineStage.with(ReflectionDuelTest::curseFadesWhereNobodyFights));
    }

    // Helpers

    /** A mirror in a room with a floor, also outside of the rope. The player stands inside and can be hurt. */
    static YorishiroBlockEntity room(MachineStage stage) {
        floor(stage);
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) stage.set(x, -1, z, Blocks.STONE);
        var stand = workplace(stage, SpiritKind.MIRROR);
        prepare(stage, stage.player);
        work(stage, stand, 1);
        return stand;
    }

    private static void prepare(MachineStage stage, ServerPlayer player) {
        player.connection.markClientLoaded();
        player.setInvulnerableTime(0);
        player.getFoodData().setFoodLevel(10);
        player.setHealth(player.getMaxHealth());
        player.setPos(Vec3.atBottomCenterOf(stage.at(0, 0, 3)));
    }

    static ReflectionDuel start(MachineStage stage, YorishiroBlockEntity stand, Item item) {
        stage.hold(cursed(stage, item));
        ReflectionDuel.problem(stage.player, stand, stage.player.getMainHandItem()).ifPresent(problem -> stage.helper.fail("can't start: " + problem));
        return ReflectionDuel.start(stage.player, stand, stage.player.getMainHandItem()).orElseThrow();
    }

    static void play(MachineStage stage, YorishiroBlockEntity stand, ReflectionDuel duel, int ticks) {
        for (int i = 0; i < ticks; i++) {
            work(stage, stand, 1);
            if (!duel.reflection().isRemoved()) duel.reflection().tick();
            duel.fakes().forEach(fake -> fake.tick());
        }
    }

    private static void skipScene(MachineStage stage, YorishiroBlockEntity stand, ReflectionDuel duel) {
        play(stage, stand, duel, DuelPicture.SCENE_TICKS + 1);
        stage.equal(duel.state(), State.FIRST_HALF, "after the scene");
    }

    /** @param hit runs every tick. @return how long it took */
    private static int fight(MachineStage stage, YorishiroBlockEntity stand, ReflectionDuel duel, Runnable hit) {
        int ticks = 0;
        while (!duel.isOver() && ticks++ < LONG) {
            stage.player.setHealth(stage.player.getMaxHealth());
            hit.run();
            play(stage, stand, duel, 1);
        }
        stage.helper.assertTrue(duel.isOver(), "still fighting, health " + duel.reflection().getHealth());
        return ticks;
    }

    private static void win(MachineStage stage, YorishiroBlockEntity stand, ReflectionDuel duel) {
        fight(stage, stand, duel, () -> duel.reflection().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000));
    }

    private static void bringToDarkness(MachineStage stage, YorishiroBlockEntity stand, ReflectionDuel duel) {
        for (int i = 0; i < LONG && duel.state() == State.FIRST_HALF; i++) {
            stage.player.setHealth(stage.player.getMaxHealth());
            duel.reflection().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000);
            play(stage, stand, duel, 1);
        }
        stage.equal(duel.state(), State.SECOND_HALF, "after half of its health");
        stage.equal(duel.fakes().size(), 2, "fakes");
    }

    private static void hurt(ServerPlayer player, float damage) {
        player.setInvulnerableTime(0);
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), player.damageSources().lava(), damage);
    }

    private static ItemStack find(ServerPlayer player, Item item) {
        return player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(item)).findFirst().orElse(ItemStack.EMPTY);
    }

    // Winning

    private static void winningLiftsTheCurse(MachineStage stage) {
        var stand = room(stage);
        stage.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        var duel = start(stage, stand, Items.NETHERITE_SWORD);
        stage.helper.assertTrue(stage.player.getMainHandItem().isEmpty() && stand.kept().is(Items.NETHERITE_SWORD), "the mirror doesn't keep it");
        stage.helper.assertTrue(duel.reflection().getMainArm() != stage.player.getMainArm(), "it holds everything like the player");
        skipScene(stage, stand, duel);
        win(stage, stand, duel);
        var sword = find(stage.player, Items.NETHERITE_SWORD);
        stage.equal(CopyMark.of(sword).map(CopyMark::state).orElse(null), CopyMark.State.WON_BACK, "the sword");
        stage.helper.assertTrue(stand.kept().isEmpty() && stand.duel().isEmpty(), "the stand still keeps something");
        stage.equal(duel.reflection().picture().phase(), DuelPicture.Phase.SHATTERS, "how it goes");
        play(stage, stand, duel, DuelPicture.SHATTER_TICKS + DuelPicture.SHARD_TICKS + 1);
        stage.helper.assertTrue(duel.reflection().isRemoved(), "it's still there");
    }

    private static void oneFightFreesTheWholeStack(MachineStage stage) {
        var stand = room(stage);
        for (int i = 0; i < 3; i++) BehindGlass.add(stand.item(), new ItemStack(Items.DIAMOND), List.of("minecraft:cow"), 0);
        BehindGlass.add(stand.item(), new ItemStack(Items.NETHERITE_INGOT), List.of("minecraft:cow"), 0);
        var duel = ReflectionDuel.start(stage.player, stand, ItemStack.EMPTY).orElseThrow();
        // The dearest one counts.
        stage.equal(duel.fightLevel(), ReflectionDuel.levelOf(stage.helper.getLevel(), stand, new ItemStack(Items.NETHERITE_INGOT)), "level");
        skipScene(stage, stand, duel);
        win(stage, stand, duel);
        stage.equal(stage.player.getInventory().countItem(Items.DIAMOND) + "," + stage.player.getInventory().countItem(Items.NETHERITE_INGOT), "3,1", "diamonds and netherite");
        stage.equal(BehindGlass.count(stand.item()), 0, "behind the glass");
    }

    // Losing

    private static void losingCostsNothing(MachineStage stage) {
        var stand = room(stage);
        stage.player.giveExperienceLevels(5);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        hurt(stage.player, 1_000);
        stage.equal(stage.player.getHealth(), 1F, "health after a deadly hit");
        // Whatever else happens in this moment doesn't kill either.
        hurt(stage.player, 1_000);
        stage.helper.assertTrue(stage.player.isAlive(), "dead");
        play(stage, stand, duel, 1);
        stage.helper.assertTrue(duel.isOver(), "it goes on");
        stage.equal(stage.player.getHealth(), 2F, "health outside");
        stage.helper.assertFalse(stand.rope().orElseThrow().isInside(stage.player.blockPosition()), "still inside");
        stage.equal(stage.player.experienceLevel, 5, "levels");
        stage.helper.assertTrue(CopyMark.isCursed(find(stage.player, Items.DIAMOND_SWORD)), "where is the sword?");
        stage.equal(duel.reflection().picture().phase(), DuelPicture.Phase.LEAVES, "how it goes");
        play(stage, stand, duel, DuelPicture.LEAVE_TICKS + 1);
        stage.helper.assertTrue(duel.reflection().isRemoved(), "it's still there");
        // At once, once more.
        prepare(stage, stage.player);
        start(stage, stand, Items.DIAMOND_SWORD).end(Result.GONE);
    }

    private static void losingUsesNoTotem(MachineStage stage) {
        var stand = room(stage);
        stage.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        stage.wear(Stage.talented(BodyType.BOOTS, SpiritKind.SANDALS, Stage.HAPPY));
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        var times = stage.player.getData(ModAttachments.POWER_TIMES);
        hurt(stage.player, 1_000);
        play(stage, stand, duel, 1);
        stage.helper.assertTrue(duel.isOver() && stage.player.isAlive(), "it goes on");
        stage.helper.assertTrue(stage.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "the totem is gone");
        stage.equal(stage.player.getData(ModAttachments.POWER_TIMES), times, "what the sandals did");
        // Afterwards everything works as usual.
        hurt(stage.player, 1_000);
        stage.helper.assertTrue(stage.player.isAlive() && stage.player.getOffhandItem().isEmpty(), "the totem doesn't work anymore");
        stage.takeOff();
    }

    private static void loggingOutEndsIt(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        EventHooks.firePlayerLoggedOut(stage.player);
        stage.helper.assertTrue(duel.isOver() && ReflectionDuel.of(stage.player).isEmpty(), "it goes on");
        stage.helper.assertTrue(CopyMark.isCursed(find(stage.player, Items.DIAMOND_SWORD)) && stand.kept().isEmpty(), "where is the sword?");
    }

    private static void brokenMirrorEndsIt(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        stage.helper.getLevel().destroyBlock(stage.center, true);
        stage.helper.assertTrue(duel.isOver(), "it goes on without a stand");
        stage.equal(stage.player.getInventory().countItem(Items.DIAMOND_SWORD) + stage.dropped(Items.DIAMOND_SWORD), 1, "swords");
        // The same when somebody takes the mirror.
        stage.player.getInventory().clearContent();
        stage.clear();
        var next = room(stage);
        var second = start(stage, next, Items.DIAMOND_SWORD);
        next.giveSpiritTo(stage.player);
        play(stage, next, second, 1);
        stage.helper.assertTrue(second.isOver(), "it goes on without a mirror");
        stage.equal(stage.player.getInventory().countItem(Items.DIAMOND_SWORD), 1, "swords");
    }

    private static void thingSurvivesARestart(MachineStage stage) {
        var stand = room(stage);
        start(stage, stand, Items.DIAMOND_SWORD);
        var after = stage.reload(YorishiroBlockEntity.class, stand);
        stage.helper.assertTrue(ReflectionDuel.of(stage.player).isEmpty() && after.duel().isEmpty(), "it goes on after a restart");
        work(stage, after, 1);
        stage.equal(stage.player.getInventory().countItem(Items.DIAMOND_SWORD) + stage.dropped(Items.DIAMOND_SWORD), 1, "swords");
    }

    private static void noOneIsFrozenAfterwards(MachineStage stage) {
        var stand = room(stage);
        for (var state : List.of(State.SCENE, State.FIRST_HALF, State.SECOND_HALF)) {
            for (var result : Result.values()) {
                var what = state + " " + result;
                prepare(stage, stage.player);
                stage.player.getInventory().clearContent();
                var duel = start(stage, stand, Items.ELYTRA);
                if (state == State.SCENE) play(stage, stand, duel, 100);
                else skipScene(stage, stand, duel);
                if (state == State.SECOND_HALF) bringToDarkness(stage, stand, duel);
                play(stage, stand, duel, 11);
                if (state != State.FIRST_HALF) stage.helper.assertTrue(stage.player.hasEffect(MobEffects.DARKNESS), what + ": the light is on");
                stage.equal(duel.state(), state, what);
                duel.end(result);
                stage.helper.assertTrue(ReflectionDuel.of(stage.player).isEmpty() && stand.duel().isEmpty(), what + ": it goes on");
                stage.helper.assertFalse(stage.player.hasEffect(MobEffects.DARKNESS), what + ": it's still dark");
                stage.equal(stage.player.getInventory().countItem(Items.ELYTRA), 1, what + ": elytra");
                stage.player.setHealth(10);
                hurt(stage.player, 1);
                stage.equal(stage.player.getHealth(), 9F, what + ": health after a scratch");
                var outside = Vec3.atBottomCenterOf(stage.at(6, 0, 6));
                stage.player.setPos(outside);
                play(stage, stand, duel, DuelPicture.LEAVE_TICKS + 1);
                stage.equal(stage.player.position(), outside, what + ": where the player is");
                stage.helper.assertTrue(duel.reflection().isRemoved(), what + ": it's still there");
            }
        }
    }

    // How hard it is

    private static void strongGearStillNeedsTheHits(MachineStage stage) {
        var stand = room(stage);
        for (var item : List.of(Items.DIAMOND_SWORD, Items.NETHERITE_SWORD, Items.ELYTRA)) {
            var duel = start(stage, stand, item);
            skipScene(stage, stand, duel);
            var level = duel.fightLevel();
            stage.equal(duel.reflection().getMaxHealth(), stage.player.getMaxHealth() * level.health(), item + ": health");
            int ticks = fight(stage, stand, duel, () ->
                    duel.reflection().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000));
            int fewest = (level.fewestHits() - 1) * FightLevel.TICKS_PER_HIT;
            stage.helper.assertTrue(ticks >= fewest, item + " took " + ticks + " ticks instead of " + fewest);
            prepare(stage, stage.player);
        }
        stage.equal(ReflectionDuel.levelOf(stage.helper.getLevel(), stand, cursed(stage, Items.ELYTRA)), FightLevel.TREASURE, "elytra");
    }

    private static void talentsAndDuetsDontSkipTheFight(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        int ticks = fight(stage, stand, duel, () -> {
            SpiritDamage.hurt(stage.player, duel.reflection(), SpiritDamage.BLOW, 1_000);
            SpiritDamage.hurt(stage.player, duel.reflection(), SpiritDamage.SOUL_FIRE, 1_000);
            duel.reflection().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000);
        });
        int fewest = (duel.fightLevel().fewestHits() - 1) * FightLevel.TICKS_PER_HIT;
        stage.helper.assertTrue(ticks >= fewest, ticks + " ticks instead of " + fewest);
    }

    private static void luteCannotCharmIt(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        stage.helper.assertTrue(Targets.isBoss(duel.reflection()), "it's no boss");
        stage.helper.assertTrue(Targets.isHostile(duel.reflection(), stage.player), "spirits don't fight it");
        var lute = Stage.talented(BodyType.SWORD, SpiritKind.LUTE, Stage.HAPPY);
        stage.hold(lute);
        for (int i = 0; i < 40 && !duel.isOver(); i++) {
            stage.player.setHealth(stage.player.getMaxHealth());
            duel.reflection().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1);
            play(stage, stand, duel, 1);
            stage.helper.assertTrue(Targets.isFairGame(stage.player, duel.reflection()), "it's charmed");
        }
        stage.equal(duel.reflection().getActiveEffects().size(), 0, "effects");
        Calls.call(stage.player, true);
        play(stage, stand, duel, 20);
        stage.equal(duel.isOver(), false, "danced away");
    }

    private static void callStillWorks(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        stage.hold(Stage.talented(BodyType.SWORD, SpiritKind.LANTERN, Stage.HAPPY));
        stage.helper.assertTrue(Calls.call(stage.player, true), "the flames see no monster");
        stage.player.getInventory().clearContent();
        stage.player.getData(ModAttachments.RUNNING_CALLS).clear();
    }

    private static void reflectionDropsNoGear(MachineStage stage) {
        var stand = room(stage);
        stage.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        stage.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        stage.helper.assertTrue(duel.reflection().getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "it wears nothing");
        stage.equal(duel.reflection().getArmorValue(), 0, "its armor");
        skipScene(stage, stand, duel);
        win(stage, stand, duel);
        play(stage, stand, duel, DuelPicture.SHATTER_TICKS + DuelPicture.SHARD_TICKS + 1);
        var around = new AABB(stage.center).inflate(8);
        stage.equal(stage.helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).size(), 0, "things that it dropped");
        stage.helper.assertFalse(stage.helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, around).isEmpty(), "no experience");
        stage.equal(stage.player.getInventory().countItem(Items.DIAMOND_CHESTPLATE), 1, "chestplates");
    }

    // The scene

    private static void nobodyIsHurtDuringTheScene(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        for (int i = 0; i < DuelPicture.SCENE_TICKS - 1; i++) {
            play(stage, stand, duel, 1);
            hurt(stage.player, 5);
            duel.reflection().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000);
        }
        stage.equal(duel.state(), State.SCENE, "state");
        stage.equal(stage.player.getHealth(), stage.player.getMaxHealth(), "health");
        stage.equal(duel.reflection().getHealth(), duel.reflection().getMaxHealth(), "its health");
        // Nobody can skip what they have never seen.
        duel.skipScene(stage.player);
        stage.equal(duel.state(), State.SCENE, "skipped the first time");
        play(stage, stand, duel, 2);
        hurt(stage.player, 5);
        stage.equal(stage.player.getHealth(), stage.player.getMaxHealth() - 5, "health in the fight");
        duel.end(Result.GONE);
        prepare(stage, stage.player);
        var second = start(stage, stand, Items.DIAMOND_SWORD);
        play(stage, stand, second, 5);
        second.skipScene(stage.player);
        stage.equal(second.state(), State.FIRST_HALF, "skipped the second time");
    }

    private static void spectatorsAreNotDarkened(MachineStage stage) {
        var stand = room(stage);
        @SuppressWarnings("removal")
        var watcher = stage.helper.makeMockServerPlayerInLevel();
        try {
            watcher.setGameMode(GameType.SURVIVAL);
            watcher.setPos(Vec3.atBottomCenterOf(stage.at(6, 0, 0)));
            var duel = start(stage, stand, Items.DIAMOND_SWORD);
            play(stage, stand, duel, 120);
            stage.equal(stage.player.hasEffect(MobEffects.DARKNESS) + "," + watcher.hasEffect(MobEffects.DARKNESS), "true,false", "who is in the dark");
            var picture = duel.reflection().picture();
            stage.equal(picture.isAround(stage.player) + "," + picture.isAround(watcher), "true,false", "who is around");
            stage.equal(duel.reflection().getMaxHealth(), 20 * duel.fightLevel().health(), "health with somebody who only watches");
        } finally {
            stage.helper.getLevel().getServer().getPlayerList().remove(watcher);
        }
    }

    // Others

    private static void friendsMayHelp(MachineStage stage) {
        var stand = room(stage);
        @SuppressWarnings("removal")
        var friend = stage.helper.makeMockServerPlayerInLevel();
        try {
            friend.setGameMode(GameType.SURVIVAL);
            prepare(stage, friend);
            var duel = start(stage, stand, Items.DIAMOND_SWORD);
            skipScene(stage, stand, duel);
            stage.equal(duel.reflection().getMaxHealth(), 20 * duel.fightLevel().health() * 1.6F, "health with a friend");
            duel.reflection().hurtServer(friend.level(), friend.damageSources().playerAttack(friend), 1);
            stage.equal(duel.reflection().getProfile().partialProfile().id(), friend.getGameProfile().id(), "whom it looks like");
            // Whoever falls is out, and the other one goes on.
            hurt(friend, 1_000);
            play(stage, stand, duel, 1);
            stage.equal(friend.getHealth() + "," + stand.rope().orElseThrow().isInside(friend.blockPosition()) + "," + duel.isOver(), "2.0,false,false", "the friend");
            stage.equal(duel.reflection().getProfile().partialProfile().id(), stage.player.getGameProfile().id(), "whom it looks like alone");
            win(stage, stand, duel);
            stage.equal(friend.getInventory().countItem(Items.DIAMOND_SWORD) + "," + stage.player.getInventory().countItem(Items.DIAMOND_SWORD), "0,1", "swords");
        } finally {
            stage.helper.getLevel().getServer().getPlayerList().remove(friend);
        }
    }

    private static void nobodyLeavesTheRope(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        var inside = stage.player.position();
        stage.player.setPos(Vec3.atBottomCenterOf(stage.at(6, 0, 3)));
        play(stage, stand, duel, 1);
        stage.equal(stage.player.position(), inside, "pulled back");
        // But not across the whole world.
        stage.player.setPos(inside.add(60, 0, 0));
        play(stage, stand, duel, 1);
        stage.equal(duel.isOver() + "," + stage.player.getX(), "true," + (inside.x + 60), "somebody was brought away");
        stage.helper.assertTrue(CopyMark.isCursed(find(stage.player, Items.DIAMOND_SWORD)), "where is the sword?");
    }

    private static void itHitsBack(MachineStage stage) {
        var stand = room(stage);
        var duel = start(stage, stand, Items.DIAMOND_SWORD);
        skipScene(stage, stand, duel);
        stage.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        float health = stage.player.getMaxHealth();
        int hits = 0;
        for (int i = 0; i < 300 && hits < 3; i++) {
            stage.player.damageCooldownTime = 0;
            play(stage, stand, duel, 1);
            if (stage.player.getHealth() == health) continue;
            hits++;
            stage.helper.assertTrue(Math.abs(health - stage.player.getHealth() - health * duel.fightLevel().share()) < 0.01, "a hit took " + (health - stage.player.getHealth()));
            stage.player.setHealth(health);
        }
        stage.equal(hits, 3, "hits in 15 seconds against somebody who stands still");
        // A pillar doesn't help.
        stage.player.damageCooldownTime = 0;
        for (int y = 0; y < 3; y++) stage.set(3, y, 3, Blocks.STONE);
        stage.player.setPos(Vec3.atBottomCenterOf(stage.at(3, 3, 3)));
        for (int i = 0; i < 400 && stage.player.getHealth() == health; i++) play(stage, stand, duel, 1);
        stage.helper.assertTrue(stage.player.getHealth() < health, "safe on a pillar");
    }

    private static void curseFadesWhereNobodyFights(MachineStage stage) {
        ServerConfig.duelSetting().set(false);
        try {
            var stand = room(stage);
            long now = stage.helper.getLevel().getGameTime();
            stage.hold(cursed(stage, Items.DIAMOND_SWORD));
            var mark = CopyMark.of(stage.player.getMainHandItem()).orElseThrow();
            stage.player.getMainHandItem().set(ModComponents.COPY.get(), new CopyMark(mark.state(), mark.maker(), mark.creatures(), now));
            BehindGlass.add(stand.item(), new ItemStack(Items.DIAMOND), List.of(), now);
            stage.helper.assertTrue(ReflectionDuel.start(stage.player, stand, stage.player.getMainHandItem()).isEmpty(), "somebody fights");
            CopyVoice.tick(stage.player, new Random(1));
            work(stage, stand, 5);
            stage.helper.assertTrue(CopyMark.isCursed(stage.player.getMainHandItem()) && BehindGlass.count(stand.item()) == 1, "too early");
            stage.setGameTime(now + 24_001);
            CopyVoice.tick(stage.player, new Random(1));
            work(stage, stand, 5);
            stage.helper.assertFalse(CopyMark.isCursed(stage.player.getMainHandItem()), "still cursed after a day");
            stage.equal(stage.dropped(Items.DIAMOND) + "," + BehindGlass.count(stand.item()), "1,0", "diamonds outside and inside");
        } finally {
            ServerConfig.duelSetting().set(true);
        }
    }
}
