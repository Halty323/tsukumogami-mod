package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.box;
import static io.github.halty323.tsukumogami.test.Stage.lost;
import static io.github.halty323.tsukumogami.test.Stage.talented;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent.LivingTargetType;

/** What spirits do in swords. */
final class WeaponTalentTest {
    private WeaponTalentTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("soul_fire_jumps", Stage.on(WeaponTalentTest::soulFireJumps));
        tests.put("soul_fire_burns_between_quick_hits", Stage.on(WeaponTalentTest::soulFireBurnsBetweenQuickHits));
        tests.put("soul_fire_never_hits_pets", Stage.on(WeaponTalentTest::soulFireNeverHitsPets));
        tests.put("third_hit_throws_back", Stage.on(WeaponTalentTest::thirdHitThrowsBack));
        tests.put("blocked_hit_charges_the_next", Stage.on(WeaponTalentTest::blockedHitChargesTheNext));
        tests.put("other_hand_still_works_with_an_umbrella_sword", Stage.on(WeaponTalentTest::otherHandStillWorks));
        tests.put("reflection_hits_once_only", Stage.on(WeaponTalentTest::reflectionHitsOnceOnly));
        tests.put("charmed_monster_forgets", Stage.on(WeaponTalentTest::charmedMonsterForgets));
        tests.put("bosses_are_never_charmed", Stage.on(WeaponTalentTest::bossesAreNeverCharmed));
        tests.put("far_strike_hits_harder", Stage.on(WeaponTalentTest::farStrikeHitsHarder));
        tests.put("behind_the_target_is_safe_ground", Stage.on(WeaponTalentTest::behindTheTargetIsSafeGround));
    }

    // Lantern

    private static void soulFireJumps(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LANTERN, UPSET));
        var first = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var near = stage.spawn(EntityTypes.RAVAGER, 2.5, 0);
        var second = stage.spawn(EntityTypes.RAVAGER, 0, 3);
        var third = stage.spawn(EntityTypes.RAVAGER, -4, 0);
        float wholeFire = TalentNumbers.soulFireDamage(1) * TalentNumbers.SOUL_FIRE_SECONDS;
        stage.strike(first, 1);
        stage.live(5 * Stage.SECOND);
        stage.assertLost(first, 1 + wholeFire, "the burning one");
        stage.assertLost(near, 0, "the one beside it");

        for (var one : List.of(first, near, second, third)) one.setHealth(one.getMaxHealth());
        stage.strike(first, 1);
        stage.live(1);
        stage.strike(first, 1);
        stage.live(5 * Stage.SECOND);
        stage.assertLost(near, wholeFire, "the nearest one");
        stage.assertLost(second, wholeFire, "the second one");
        stage.assertLost(third, 0, "the third one");

        for (var one : List.of(near, second, third)) one.setHealth(one.getMaxHealth());
        stage.strike(first, 1000);
        stage.live(5 * Stage.SECOND);
        stage.helper.assertTrue(lost(near) > 0 && lost(second) > 0, "the fire of a dead monster doesn't jump");
        stage.assertLost(third, 0, "the third one after that");
    }

    /** Each hit lights the fire again, and a sword hits again before a second is over. */
    private static void soulFireBurnsBetweenQuickHits(Stage stage) {
        stage.hold(Stage.talented(BodyType.SWORD, SpiritKind.LANTERN, Stage.UPSET));
        var golem = stage.spawn(EntityTypes.IRON_GOLEM, 0, 3);
        for (int i = 0; i < 6; i++) {
            golem.damageCooldownTime = 0;
            golem.hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1);
            stage.live(12);
        }
        stage.assertLost(golem, 6 + 3 * TalentNumbers.soulFireDamage(1), "the golem");
    }

    private static void soulFireNeverHitsPets(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY));
        var target = stage.spawn(EntityTypes.HUSK, 0, 0);
        var peaceful = List.<LivingEntity>of(stage.spawn(EntityTypes.WOLF, 1, 0), stage.spawn(EntityTypes.VILLAGER, -1, 0),
                stage.spawn(EntityTypes.IRON_GOLEM, 0, 2), stage.spawn(EntityTypes.COW, 2, 0));
        stage.strike(target, 1000);
        stage.live(5 * Stage.SECOND);
        for (var one : peaceful) stage.assertLost(one, 0, one.getType().toString());
    }

    // Broom

    private static void thirdHitThrowsBack(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.BROOM, UPSET));
        var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var beside = stage.spawn(EntityTypes.HUSK, 1.5, -1);
        var wolf = stage.spawn(EntityTypes.WOLF, -1.5, -1);
        stage.strike(target, 10);
        stage.strike(target, 10);
        stage.assertLost(beside, 0, "the one beside it after two hits");
        stage.helper.assertValueEqual(beside.getDeltaMovement().horizontalDistance(), 0.0, "speed after two hits");
        stage.strike(target, 10);
        float swept = 10 * TalentNumbers.sweepDamage(1);
        stage.assertLost(target, 30 + swept, "the target");
        // The husk's own armor takes a little.
        stage.helper.assertTrue(lost(beside) > 0.8F * swept && lost(beside) <= swept, "the one beside it lost " + lost(beside));
        stage.helper.assertTrue(beside.getDeltaMovement().horizontalDistance() > 0.4, "the one beside it stays");
        stage.assertLost(wolf, 0, "the wolf");
        stage.helper.assertValueEqual(wolf.getDeltaMovement().horizontalDistance(), 0.0, "speed of the wolf");
        beside.setHealth(beside.getMaxHealth());
        stage.strike(target, 10);
        stage.assertLost(beside, 0, "the one beside it after the fourth hit");
    }

    // Umbrella

    private static void blockedHitChargesTheNext(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.UMBRELLA, UPSET);
        stage.hold(sword);
        var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        stage.live(1);
        stage.helper.assertTrue(sword.has(DataComponents.BLOCKS_ATTACKS), "can't block");
        stage.player.gameMode.useItem(stage.player, stage.player.level(), sword, InteractionHand.MAIN_HAND);
        stage.live(5);
        stage.helper.assertTrue(stage.player.isBlocking(), "doesn't block");
        stage.helper.assertValueEqual(stage.hurtBy(target, 6), 0F, "damage from the front");
        stage.player.stopUsingItem();
        stage.strike(target, 10);
        float charged = 10 + 10 * TalentNumbers.parryBonus(1);
        stage.assertLost(target, charged, "the target of the hit after a block");
        stage.strike(target, 10);
        stage.assertLost(target, charged + 10, "the target of the hit after that");

        sword.setDamageValue(sword.getMaxDamage() - 1); // Falls asleep in the next tick.
        stage.live(2);
        stage.helper.assertFalse(sword.has(DataComponents.BLOCKS_ATTACKS), "blocks while asleep");
    }

    private static void otherHandStillWorks(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.UMBRELLA, UPSET);
        stage.hold(sword);
        stage.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BREAD));
        stage.live(1);
        stage.player.gameMode.useItem(stage.player, stage.player.level(), sword, InteractionHand.MAIN_HAND);
        stage.helper.assertFalse(stage.player.isUsingItem(), "blocks instead of eating");
        stage.player.getFoodData().setFoodLevel(20);
        stage.player.gameMode.useItem(stage.player, stage.player.level(), sword, InteractionHand.MAIN_HAND);
        stage.helper.assertTrue(stage.player.isUsingItem(), "doesn't block with a full stomach");
    }

    // Mirror

    private static void reflectionHitsOnceOnly(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.MIRROR, HAPPY));
        var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        stage.strike(target, 10);
        stage.assertLost(target, 10, "the target at once");
        stage.live(TalentNumbers.ECHO_TICKS);
        stage.assertLost(target, 10 + 10 * TalentNumbers.echoDamage(3), "the target half a second later");
        stage.live(5 * Stage.SECOND);
        stage.assertLost(target, 10 + 10 * TalentNumbers.echoDamage(3), "the target much later");
    }

    // Lute

    private static final int MANY = 300;

    private static void charmedMonsterForgets(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LUTE, HAPPY));
        var monster = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var other = stage.spawn(EntityTypes.HUSK, 4, 0);
        int hits = 0;
        while (!monster.hasData(ModAttachments.CHARMED) && hits++ < MANY) {
            stage.strike(monster, 0.01F);
        }
        stage.helper.assertTrue(hits < MANY, "never charmed");
        stage.helper.assertTrue(monster.getTarget() == other, "the target is " + monster.getTarget());
        // Minecraft never lets monsters want a test player, so this only asks.
        stage.helper.assertTrue(CommonHooks.onLivingChangeTarget(monster, stage.player, LivingTargetType.MOB_TARGET).isCanceled(),
                "wants to attack its friend");
        float health = stage.player.getHealth();
        stage.player.damageCooldownTime = 0;
        stage.player.hurtServer(stage.helper.getLevel(), stage.player.damageSources().mobAttack(monster), 5);
        stage.helper.assertValueEqual(stage.player.getHealth(), health, "health after its attack");

        stage.hold(ItemStack.EMPTY);
        stage.live(TalentNumbers.CHARMED_SECONDS * Stage.SECOND);
        stage.helper.assertFalse(monster.hasData(ModAttachments.CHARMED), "still charmed");
        stage.helper.assertTrue(monster.getTargetUnchecked() == null, "still has a target");
        stage.helper.assertTrue(stage.hurtBy(monster, 5) > 0, "its attacks do nothing any more");
    }

    private static void bossesAreNeverCharmed(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LUTE, HAPPY));
        for (var type : List.of(EntityTypes.WARDEN, EntityTypes.WITHER, EntityTypes.ELDER_GUARDIAN)) {
            Mob boss = (Mob) stage.spawn(type, 0, 0);
            for (int i = 0; i < 100; i++) stage.strike(boss, 0.01F);
            stage.helper.assertFalse(boss.hasData(ModAttachments.CHARMED), type + " is charmed");
            stage.clear();
        }
    }

    // Sandals

    /** They look at each other. */
    private static void lookAt(Stage stage, LivingEntity target, double blocks) {
        target.setYHeadRot(180);
        stage.player.setPos(target.position().add(0, 0, -blocks - target.getBbWidth() / 2));
        stage.player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        stage.live(Stage.SECOND);
        target.damageCooldownTime = 0;
    }

    private static void farStrikeHitsHarder(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.SANDALS, UPSET));
        var target = stage.spawn(EntityTypes.IRON_GOLEM, 0, 0);
        lookAt(stage, target, 2);
        stage.player.attack(target);
        float usual = lost(target);
        stage.helper.assertTrue(usual > 0, "the usual hit does nothing");
        stage.helper.assertTrue(stage.player.getZ() < target.getZ(), "a near hit moves the player");
        lookAt(stage, target, 5);
        stage.helper.assertTrue(stage.player.isWithinEntityInteractionRange(target, 0), "can't reach it");
        stage.player.attack(target);
        float expected = usual + usual * (1 + TalentNumbers.FAR_STRIKE_BONUS);
        stage.helper.assertTrue(Math.abs(lost(target) - expected) < 0.1F, "lost " + lost(target) + " instead of " + expected);
        stage.helper.assertTrue(stage.player.getZ() > target.getZ(), "not behind the target");
        lookAt(stage, target, 5);
        stage.helper.assertFalse(stage.player.isWithinEntityInteractionRange(target, 0), "reaches that far again after a second");
    }

    private static void behindTheTargetIsSafeGround(Stage stage) {
        // Behind it there is lava, then a wall, and in the end nothing at all.
        for (int round = 0; round < 3; round++) {
            stage.hold(talented(BodyType.SWORD, SpiritKind.SANDALS, UPSET));
            var target = stage.spawn(EntityTypes.IRON_GOLEM, 0, 0);
            switch (round) {
                case 0 -> stage.fill(box(-1, 0, 1, 1, 0, 3), Blocks.LAVA);
                case 1 -> stage.fill(box(-3, 0, 1, 3, 3, 1), Blocks.STONE);
                default -> {
                    stage.fill(box(-Stage.SIZE, -1, -Stage.SIZE, Stage.SIZE, -1, Stage.SIZE), Blocks.AIR);
                    stage.set(0, -1, 0, Blocks.STONE);
                }
            }
            stage.live(TalentNumbers.FAR_STRIKE_COOLDOWN_SECONDS * Stage.SECOND); // Minecraft lets all swords rest together.
            lookAt(stage, target, 5);
            var before = stage.player.position();
            stage.player.attack(target);
            var after = stage.player.position();
            boolean moved = after.distanceTo(before) > 1;
            stage.helper.assertValueEqual(moved, round < 2, "moved in round " + round);
            if (moved) stage.helper.assertTrue(SafePlace.isSafe(stage.helper.getLevel(), stage.player.blockPosition()), "unsafe in round " + round);
            stage.helper.assertTrue(lost(target) > 0, "no damage in round " + round);
            stage.clear();
        }
    }
}
