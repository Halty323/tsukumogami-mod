package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.box;
import static io.github.halty323.tsukumogami.test.Stage.vain;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModEffects;
import io.github.halty323.tsukumogami.game.power.LanternPower;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** What spirits do in armor. */
final class ArmorTalentTest {
    private static final List<BodyType> SUIT = List.of(BodyType.HELMET, BodyType.CHESTPLATE, BodyType.LEGGINGS, BodyType.BOOTS);
    private static final int MANY = 3_000;

    private ArmorTalentTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("lava_swim_with_full_suit", Stage.on(ArmorTalentTest::lavaSwimWithFullSuit));
        tests.put("attackers_of_lanterns_burn", Stage.on(ArmorTalentTest::attackersOfLanternsBurn));
        tests.put("dodge_is_capped", Stage.on(ArmorTalentTest::dodgeIsCapped));
        tests.put("swallowed_hit_has_a_timer", Stage.on(ArmorTalentTest::swallowedHitHasATimer));
        tests.put("two_umbrellas_take_no_fall_damage", Stage.on(ArmorTalentTest::twoUmbrellasTakeNoFallDamage));
        tests.put("mirrors_throw_damage_back", Stage.on(ArmorTalentTest::mirrorsThrowDamageBack));
        tests.put("lullaby_slows_monsters", Stage.on(ArmorTalentTest::lullabySlowsMonsters));
        tests.put("rescue_works_once", Stage.on(ArmorTalentTest::rescueWorksOnce));
        tests.put("rescue_leaves_the_totem", Stage.on(ArmorTalentTest::rescueLeavesTheTotem));
    }

    private static void wearSuit(Stage stage, SpiritKind kind, int mood, int lenses) {
        for (var body : SUIT) {
            var armor = vain(body, kind, mood);
            armor.set(ModComponents.UPGRADES.get(), new Installed(Collections.nCopies(lenses, Upgrade.SPIRIT_LENS)));
            stage.wear(armor);
        }
        stage.live(Stage.SECOND);
    }

    // Lantern

    private static void lavaSwimWithFullSuit(Stage stage) {
        var lava = stage.player.damageSources().lava();
        float usual = stage.hurt(lava, 10);
        stage.wear(vain(BodyType.HELMET, SpiritKind.UMBRELLA, UPSET));
        float withHelmet = stage.hurt(lava, 10);
        stage.wear(vain(BodyType.HELMET, SpiritKind.LANTERN, UPSET));
        float share = stage.hurt(lava, 10) / withHelmet;
        stage.helper.assertTrue(share > 0.6F && share < 0.66F, "one lantern lets " + share + " of the damage through");
        stage.helper.assertTrue(usual > 0 && !LanternPower.swimsInLava(stage.player), "swims with one lantern");
        wearSuit(stage, SpiritKind.LANTERN, UPSET, 0);
        stage.helper.assertValueEqual(stage.hurt(lava, 10), 0F, "damage with four lanterns");
        stage.helper.assertTrue(LanternPower.swimsInLava(stage.player), "can't swim with four lanterns");
        stage.player.igniteForSeconds(10);
        stage.hurt(stage.player.damageSources().onFire(), 1);
        stage.helper.assertFalse(stage.player.isOnFire(), "still burns");
        stage.takeOff();
        stage.live(1);
        stage.helper.assertFalse(LanternPower.swimsInLava(stage.player), "swims without armor");
    }

    private static void attackersOfLanternsBurn(Stage stage) {
        stage.wear(vain(BodyType.CHESTPLATE, SpiritKind.LANTERN, UPSET));
        var attacker = stage.spawn(EntityTypes.HUSK, 0, 0);
        stage.helper.assertTrue(stage.hurtBy(attacker, 4) > 0, "the attack failed");
        stage.helper.assertTrue(attacker.isOnFire(), "the attacker doesn't burn");
    }

    // Broom

    private static double dodged(Stage stage) {
        var attacker = stage.spawn(EntityTypes.HUSK, 0, 0);
        int dodged = 0;
        for (int i = 0; i < MANY; i++) if (stage.hurtBy(attacker, 4) == 0) dodged++;
        return (double) dodged / MANY;
    }

    private static void dodgeIsCapped(Stage stage) {
        wearSuit(stage, SpiritKind.BROOM, HAPPY, 2);
        double most = dodged(stage);
        stage.helper.assertTrue(most > 0.45 && most < 0.55, "a full suit dodges " + most);
        stage.takeOff();
        stage.wear(vain(BodyType.HELMET, SpiritKind.BROOM, UPSET));
        double least = dodged(stage);
        stage.helper.assertTrue(least > 0.02 && least < 0.06, "one calm broom dodges " + least);
    }

    // Umbrella

    private static void swallowedHitHasATimer(Stage stage) {
        stage.wear(vain(BodyType.HELMET, SpiritKind.UMBRELLA, UPSET));
        stage.wear(vain(BodyType.BOOTS, SpiritKind.UMBRELLA, UPSET));
        var attacker = stage.spawn(EntityTypes.HUSK, 0, 0);
        for (int round = 0; round < 2; round++) {
            stage.helper.assertTrue(stage.hurt(stage.player.damageSources().starve(), 1) > 0, "hunger was swallowed");
            stage.helper.assertValueEqual(stage.hurtBy(attacker, 6), 0F, "damage of the first hit in round " + round);
            stage.helper.assertTrue(stage.hurtBy(attacker, 6) > 0, "the second hit was swallowed too");
            stage.live(20 * Stage.SECOND - 1);
            stage.helper.assertTrue(stage.hurtBy(attacker, 6) > 0, "swallowed too early");
            stage.live(1);
        }
    }

    private static void twoUmbrellasTakeNoFallDamage(Stage stage) {
        stage.wear(vain(BodyType.HELMET, SpiritKind.UMBRELLA, UPSET));
        var attacker = stage.spawn(EntityTypes.HUSK, 0, 0);
        stage.hurtBy(attacker, 6); // Now the shelter rests.
        stage.player.causeFallDamage(13, 1, stage.player.damageSources().fall());
        stage.helper.assertTrue(Stage.lost(stage.player) > 0, "no fall damage with one umbrella");
        stage.player.setHealth(stage.player.getMaxHealth());
        stage.wear(vain(BodyType.BOOTS, SpiritKind.UMBRELLA, UPSET));
        stage.player.causeFallDamage(100, 1, stage.player.damageSources().fall());
        stage.assertLost(stage.player, 0, "the player with two umbrellas");
    }

    // Mirror

    private static void mirrorsThrowDamageBack(Stage stage) {
        var attacker = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        stage.wear(vain(BodyType.HELMET, SpiritKind.MIRROR, UPSET));
        stage.hurt(stage.player.damageSources().playerAttack(stage.player), 10);
        stage.assertLost(attacker, 0, "somebody who did nothing");
        stage.hurtBy(attacker, 10);
        float one = Stage.lost(attacker);
        wearSuit(stage, SpiritKind.MIRROR, HAPPY, 2);
        attacker.setHealth(attacker.getMaxHealth());
        stage.hurtBy(attacker, 10);
        // One piece throws back 20 %, and the suit would throw back 240 %.
        stage.helper.assertTrue(one > 0 && Math.abs(Stage.lost(attacker) / one - 1.5 / 0.2) < 0.01, "thrown back: " + one + " and " + Stage.lost(attacker));
    }

    // Lute

    private static void lullabySlowsMonsters(Stage stage) {
        wearSuit(stage, SpiritKind.LUTE, HAPPY, 0);
        var near = stage.spawn(EntityTypes.HUSK, 0, 0);
        var farAway = stage.spawn(EntityTypes.HUSK, 0, 7);
        var boss = stage.spawn(EntityTypes.WARDEN, 3, 0);
        double usual = near.getAttributeValue(Attributes.MOVEMENT_SPEED);
        stage.live(Stage.SECOND);
        stage.helper.assertTrue(Math.abs(near.getAttributeValue(Attributes.MOVEMENT_SPEED) / usual - 0.4) < 0.01, "speed near the lutes");
        stage.helper.assertFalse(farAway.hasEffect(ModEffects.LULLABY), "sleepy from far away");
        stage.helper.assertFalse(boss.hasEffect(ModEffects.LULLABY), "a sleepy boss");
        int missed = 0;
        for (int i = 0; i < MANY; i++) if (stage.hurtBy(near, 4) == 0) missed++;
        stage.helper.assertTrue(Math.abs((double) missed / MANY - 0.6) < 0.05, "missed " + missed + " of " + MANY);
    }

    // Sandals

    private static void die(Stage stage) {
        stage.player.damageCooldownTime = 0;
        stage.player.hurtServer(stage.helper.getLevel(), stage.player.damageSources().fall(), 1000);
    }

    private static void rescueWorksOnce(Stage stage) {
        stage.fill(box(-Stage.SIZE, -1, -Stage.SIZE, Stage.SIZE, -1, Stage.SIZE), Blocks.SMOOTH_STONE);
        stage.wear(vain(BodyType.CHESTPLATE, SpiritKind.SANDALS, UPSET));
        stage.wear(vain(BodyType.BOOTS, SpiritKind.SANDALS, HAPPY));
        die(stage);
        stage.helper.assertTrue(stage.player.isAlive(), "not rescued");
        stage.helper.assertValueEqual(stage.player.getHealth(), 2F * TalentNumbers.RESCUED_HEARTS, "health after the rescue");
        stage.helper.assertTrue(SafePlace.isSafe(stage.helper.getLevel(), stage.player.blockPosition()), "rescued to an unsafe place");
        // The happier one counts.
        stage.live(TalentNumbers.rescueSeconds(3) * Stage.SECOND);
        die(stage);
        stage.helper.assertTrue(stage.player.isAlive(), "not rescued again after 4 minutes");
        stage.live(Stage.SECOND);
        die(stage);
        stage.helper.assertFalse(stage.player.isAlive(), "rescued again after a second");
    }

    private static void rescueLeavesTheTotem(Stage stage) {
        stage.wear(vain(BodyType.BOOTS, SpiritKind.SANDALS, UPSET));
        stage.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        die(stage);
        stage.helper.assertTrue(stage.player.isAlive() && stage.player.getOffhandItem().isEmpty(), "the totem comes first");
        die(stage);
        stage.helper.assertTrue(stage.player.isAlive(), "not rescued after the totem");
    }
}
