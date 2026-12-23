package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.talented;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.upgrade.ArmorUpgrades;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What is the same for the talents of all spirits. */
final class PowerContextTest {
    private static final int EXTEND = 0;

    private PowerContextTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("placed_ore_never_doubles", Stage.on(PowerContextTest::placedOreNeverDoubles));
        tests.put("pushed_ore_never_doubles", Stage.on(PowerContextTest::pushedOreNeverDoubles));
        tests.put("silk_touch_never_doubles", Stage.on(PowerContextTest::silkTouchNeverDoubles));
        tests.put("powers_dont_start_each_other", Stage.on(PowerContextTest::powersDontStartEachOther));
        tests.put("sparks_only_do_damage", Stage.on(PowerContextTest::sparksOnlyDoDamage));
        tests.put("calm_endermen_are_never_chosen", Stage.on(PowerContextTest::calmEndermenAreNeverChosen));
        tests.put("sleeping_gear_has_no_power", Stage.on(PowerContextTest::sleepingGearHasNoPower));
        tests.put("taking_armor_off_removes_its_bonus", Stage.on(PowerContextTest::takingArmorOffRemovesItsBonus));
        tests.put("strength_setting_counts", Stage.on(PowerContextTest::strengthSettingCounts));
        tests.put("switched_off_powers_do_nothing", Stage.on(PowerContextTest::switchedOffPowersDoNothing));
        tests.put("dash_does_not_block_the_rescue", Stage.on(PowerContextTest::dashDoesNotBlockTheRescue));
    }

    /** Patient spirits that have rested do everything four times as well, so they always copy. */
    static ItemStack surely(BodyType body, SpiritKind kind) {
        return talented(body, kind, UPSET, Temperament.PATIENT, Quirk.LOVES_CHICKENS);
    }

    /** Puts an ore on the block below the center, like a player does. */
    private static void placeOre(Stage stage) {
        stage.set(0, -1, 0, Blocks.STONE);
        var ore = new ItemStack(Items.IRON_ORE);
        stage.hold(ore);
        var below = stage.center.below();
        stage.player.gameMode.useItemOn(stage.player, stage.player.level(), ore, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false));
        stage.helper.assertValueEqual(stage.get(0, 0, 0), Blocks.IRON_ORE, "placed");
    }

    private static int mineIron(Stage stage, ItemStack pickaxe) {
        stage.hold(pickaxe);
        stage.breakCenter();
        int iron = stage.dropped(Items.RAW_IRON) + stage.dropped(Items.IRON_INGOT);
        stage.pickUp();
        return iron;
    }

    private static void placedOreNeverDoubles(Stage stage) {
        for (var kind : List.of(SpiritKind.MIRROR, SpiritKind.LANTERN)) {
            placeOre(stage);
            stage.helper.assertValueEqual(mineIron(stage, surely(BodyType.PICKAXE, kind)), 1, "iron from an ore that " + kind + " knows");
            stage.set(0, 0, 0, Blocks.IRON_ORE);
            stage.helper.assertValueEqual(mineIron(stage, surely(BodyType.PICKAXE, kind)), 2, "iron from a natural ore at the same place, with " + kind);
        }
    }

    private static void pushedOreNeverDoubles(Stage stage) {
        // One that a player has put beside the center, and one that has always been there.
        for (boolean placed : new boolean[] {true, false}) {
            stage.clear();
            if (placed) placeOre(stage);
            else stage.set(0, 0, 0, Blocks.IRON_ORE);
            var level = stage.helper.getLevel();
            var piston = stage.center.west();
            stage.set(-2, 0, 0, Blocks.REDSTONE_BLOCK);
            level.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST), 2 | 16);
            stage.helper.assertTrue(level.getBlockState(piston).triggerEvent(level, piston, EXTEND, Direction.EAST.get3DDataValue()), "didn't push");
            if (level.getBlockEntity(stage.center.east()) instanceof PistonMovingBlockEntity moving) moving.finalTick();
            stage.helper.assertValueEqual(stage.get(1, 0, 0), Blocks.IRON_ORE, "pushed");
            stage.hold(surely(BodyType.PICKAXE, SpiritKind.MIRROR));
            stage.player.gameMode.destroyBlock(stage.center.east());
            stage.helper.assertValueEqual(stage.dropped(Items.RAW_IRON), 1, "iron from a pushed ore, placed before: " + placed);
        }
    }

    private static void silkTouchNeverDoubles(Stage stage) {
        var silkTouch = stage.helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        for (var kind : SpiritKind.relics()) {
            stage.set(0, 0, 0, Blocks.IRON_ORE);
            var pickaxe = surely(BodyType.PICKAXE, kind);
            pickaxe.enchant(silkTouch, 1);
            stage.hold(pickaxe);
            stage.breakCenter();
            // The broom has already put it into the bag.
            int ores = stage.dropped(Items.IRON_ORE) + stage.player.getInventory().countItem(Items.IRON_ORE);
            stage.helper.assertValueEqual(ores, 1, "ores with silk touch and " + kind);
            stage.helper.assertValueEqual(stage.experience(), 0, "experience with silk touch and " + kind);
            stage.pickUp();
            stage.player.getInventory().clearContent();
        }
    }

    private static void powersDontStartEachOther(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.MIRROR, UPSET));
        var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        stage.strike(target, 10);
        stage.live(5 * Stage.SECOND);
        stage.assertLost(target, 10 + 10 * TalentNumbers.echoDamage(1), "a hit that happens twice");

        @SuppressWarnings("removal")
        var friend = stage.helper.makeMockServerPlayerInLevel();
        try {
            friend.setGameMode(GameType.SURVIVAL);
            friend.connection.markClientLoaded();
            friend.setInvulnerableTime(0);
            friend.setPos(stage.player.position().add(1, 0, 0));
            var both = List.<LivingEntity>of(friend, stage.player);
            for (var one : both) one.setItemSlot(EquipmentSlot.CHEST, talented(BodyType.CHESTPLATE, SpiritKind.MIRROR, HAPPY));
            stage.hold(ItemStack.EMPTY);
            friend.hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 10);
            float first = Stage.lost(friend);
            float back = Stage.lost(stage.player);
            stage.helper.assertTrue(first > 0 && back > 0, "nothing was thrown back");
            stage.live(Stage.SECOND);
            stage.assertLost(friend, first, "the one that was hit, after a second,");
            stage.assertLost(stage.player, back, "the attacker, after a second,");
        } finally {
            stage.helper.getLevel().getServer().getPlayerList().remove(friend);
        }
    }

    private static void sparksOnlyDoDamage(Stage stage) {
        for (var kind : SpiritKind.relics()) {
            var sword = surely(BodyType.SWORD, kind);
            sword.set(ModComponents.UPGRADES.get(), new Installed(List.of(Upgrade.LIGHTNING_COIL)));
            stage.hold(sword);
            var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1_000); // A fire jumps when somebody dies.
            target.setHealth(target.getMaxHealth());
            var beside = stage.spawn(EntityTypes.RAVAGER, 3, 0);
            stage.live(Stage.SECOND);
            stage.hit(target);
            stage.live(5 * Stage.SECOND);
            stage.assertLost(beside, 3, "the one that a spark has hit, with " + kind + ",");
            stage.clear();
        }
    }

    private static void calmEndermenAreNeverChosen(Stage stage) {
        for (var kind : List.of(SpiritKind.BROOM, SpiritKind.LANTERN)) {
            stage.hold(talented(BodyType.SWORD, kind, HAPPY));
            var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
            var enderman = stage.spawn(EntityTypes.ENDERMAN, 1.5, 0);
            for (int i = 0; i < 3; i++) stage.strike(target, 1);
            stage.live(2 * Stage.SECOND);
            stage.assertLost(enderman, 0, "a calm enderman near " + kind);
            stage.clear();
        }
        stage.wear(talented(BodyType.HELMET, SpiritKind.LUTE, HAPPY));
        var enderman = stage.spawn(EntityTypes.ENDERMAN, 1.5, 0);
        stage.live(2 * Stage.SECOND);
        stage.helper.assertTrue(enderman.getActiveEffects().isEmpty(), "a calm enderman got sleepy");
    }

    private static void sleepingGearHasNoPower(Stage stage) {
        var pickaxe = surely(BodyType.PICKAXE, SpiritKind.LANTERN);
        pickaxe.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        stage.set(0, 0, 0, Blocks.IRON_ORE);
        stage.hold(pickaxe);
        stage.breakCenter();
        stage.helper.assertValueEqual(stage.dropped(Items.IRON_INGOT), 0, "smelted while asleep");

        var boots = talented(BodyType.BOOTS, SpiritKind.BROOM, HAPPY);
        stage.wear(boots);
        stage.live(Stage.SECOND);
        stage.helper.assertTrue(walkFaster(stage) > 0, "no speed while awake");
        boots.setDamageValue(boots.getMaxDamage() - 1); // Falls asleep in the next tick.
        stage.live(Stage.SECOND);
        stage.helper.assertValueEqual(walkFaster(stage), 0, "speed while asleep");
    }

    /** Percent. */
    private static int walkFaster(Stage stage) {
        double usual = stage.player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        return (int) Math.round((stage.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / usual - 1) * 100);
    }

    private static void takingArmorOffRemovesItsBonus(Stage stage) {
        double step = stage.player.getAttributeValue(Attributes.STEP_HEIGHT);
        stage.wear(talented(BodyType.LEGGINGS, SpiritKind.BROOM, UPSET));
        stage.live(1);
        stage.helper.assertValueEqual(walkFaster(stage), 6, "speed with leggings");
        stage.helper.assertValueEqual(stage.player.getAttributeValue(Attributes.STEP_HEIGHT), step, "step with leggings");
        stage.wear(talented(BodyType.BOOTS, SpiritKind.BROOM, HAPPY));
        stage.live(1);
        stage.helper.assertValueEqual(walkFaster(stage), 18, "speed with leggings and boots");
        stage.helper.assertTrue(stage.player.getAttributeValue(Attributes.STEP_HEIGHT) >= 1, "boots don't step up a block");
        stage.takeOff();
        stage.live(1);
        stage.helper.assertValueEqual(walkFaster(stage), 0, "speed without armor");
        stage.helper.assertValueEqual(stage.player.getAttributeValue(Attributes.STEP_HEIGHT), step, "step without armor");
    }

    private static void strengthSettingCounts(Stage stage) {
        var setting = ServerConfig.strengthSetting();
        stage.wear(talented(BodyType.LEGGINGS, SpiritKind.BROOM, HAPPY));
        try {
            for (double strength : new double[] {0.25, 0.5, 2}) {
                setting.set(strength);
                stage.live(Stage.SECOND);
                stage.helper.assertValueEqual(walkFaster(stage), (int) Math.round(12 * strength), "speed with strength " + strength);
            }
        } finally {
            setting.set(1.0);
        }
    }

    private static void switchedOffPowersDoNothing(Stage stage) {
        var setting = ServerConfig.switchFor(ServerConfig.Power.LANTERN);
        setting.set(false);
        try {
            stage.set(0, 0, 0, Blocks.IRON_ORE);
            stage.hold(surely(BodyType.PICKAXE, SpiritKind.LANTERN));
            stage.breakCenter();
            stage.helper.assertValueEqual(stage.dropped(Items.IRON_INGOT), 0, "smelted while switched off");
        } finally {
            setting.set(true);
        }
    }

    private static void dashDoesNotBlockTheRescue(Stage stage) {
        var boots = Stage.vain(BodyType.BOOTS, SpiritKind.SANDALS, UPSET);
        boots.set(ModComponents.UPGRADES.get(), new Installed(List.of(Upgrade.WIND_UP_DASH)));
        stage.wear(boots);
        stage.helper.assertTrue(ArmorUpgrades.startDash(stage.player), "can't dash");
        stage.helper.assertTrue(stage.player.getCooldowns().isOnCooldown(boots), "the dash needs no time");
        stage.player.hurtServer(stage.helper.getLevel(), stage.player.damageSources().fall(), 1000);
        stage.helper.assertTrue(stage.player.isAlive(), "not rescued");
        stage.helper.assertValueEqual(stage.player.getHealth(), 6F, "health after the rescue");
    }
}
