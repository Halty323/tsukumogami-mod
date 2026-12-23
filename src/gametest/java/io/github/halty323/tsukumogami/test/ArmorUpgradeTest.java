package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.ToolUpgradeTest.upgraded;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.upgrade.ArmorUpgrades;
import io.github.halty323.tsukumogami.test.UpgradingMachineTest.Scene;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the upgrades in armor do on the server. */
final class ArmorUpgradeTest {
    private static final int SECOND = 20;

    private ArmorUpgradeTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        add(tests, "dash_without_the_upgrade_is_refused", ArmorUpgradeTest::dashWithoutTheUpgradeIsRefused);
        add(tests, "dash_respects_the_cooldown", ArmorUpgradeTest::dashRespectsTheCooldown);
        add(tests, "pistons_only_push_a_sneaking_player", ArmorUpgradeTest::pistonsOnlyPushASneakingPlayer);
        add(tests, "piston_jump_does_no_damage", ArmorUpgradeTest::pistonJumpDoesNoDamage);
        add(tests, "falling_off_a_cliff_still_does", ArmorUpgradeTest::fallingOffACliffStillDoes);
        add(tests, "steam_pushes_but_never_hurts", ArmorUpgradeTest::steamPushesButNeverHurts);
        add(tests, "steam_heart_needs_time", ArmorUpgradeTest::steamHeartNeedsTime);
        add(tests, "tea_only_after_the_fight", ArmorUpgradeTest::teaOnlyAfterTheFight);
        add(tests, "four_tea_servers_share_one_timer", ArmorUpgradeTest::fourTeaServersShareOneTimer);
        add(tests, "gyroscopes_add_up", ArmorUpgradeTest::gyroscopesAddUp);
        add(tests, "eye_sees_in_the_dark", ArmorUpgradeTest::eyeSeesInTheDark);
        add(tests, "eye_leaves_potions_alone", ArmorUpgradeTest::eyeLeavesPotionsAlone);
        add(tests, "armor_upgrades_rest_without_a_spirit", ArmorUpgradeTest::armorUpgradesRestWithoutASpirit);
        add(tests, "switched_off_armor_upgrades_do_nothing", ArmorUpgradeTest::switchedOffArmorUpgradesDoNothing);
    }

    private static void add(Map<String, Consumer<GameTestHelper>> tests, String name, Consumer<Scene> test) {
        tests.put(name, UpgradingMachineTest.inScene(scene -> {
            // Players can't be hurt while they are still loading, and for 3 seconds after that.
            scene.player().connection.markClientLoaded();
            scene.player().setInvulnerableTime(0);
            scene.player().getFoodData().setFoodLevel(10); // Well fed players heal by themselves.
            try {
                test.accept(scene);
            } finally {
                scene.helper().getLevel().getEntitiesOfClass(Mob.class, new AABB(scene.center()).inflate(16)).forEach(Entity::discard);
            }
        }));
    }

    private static ItemStack wear(Scene scene, ItemStack armor) {
        scene.player().setItemSlot(armor.get(DataComponents.EQUIPPABLE).slot(), armor);
        return armor;
    }

    private static ItemStack wear(Scene scene, BodyType body, Upgrade upgrade, int level) {
        return wear(scene, upgraded(body, upgrade, level));
    }

    private static void takeOff(Scene scene) {
        for (var slot : EquipmentSlot.values()) if (slot.isArmor()) scene.player().setItemSlot(slot, ItemStack.EMPTY);
    }

    /** The player lives on for a while at the same place. The world around stands still. */
    private static void live(Scene scene, int ticks) {
        var place = scene.player().position();
        for (int i = 0; i < ticks; i++) {
            scene.wait(1);
            scene.player().doTick();
        }
        scene.player().setPos(place);
    }

    private static boolean dashes(Scene scene) {
        boolean allowed = ArmorUpgrades.canDash(scene.player());
        ArmorUpgrades.dash(scene.player());
        boolean winding = scene.player().getCooldowns().isOnCooldown(scene.player().getItemBySlot(EquipmentSlot.FEET));
        scene.helper().assertTrue(!allowed || winding, "a dash without a cooldown");
        return allowed;
    }

    private static void dashWithoutTheUpgradeIsRefused(Scene scene) {
        var helper = scene.helper();
        var player = scene.player();
        helper.assertFalse(dashes(scene), "barefoot");
        var boots = wear(scene, upgraded(BodyType.BOOTS, Upgrade.OIL_CAN, 1));
        helper.assertFalse(dashes(scene), "with other boots");
        helper.assertFalse(player.getCooldowns().isOnCooldown(boots), "a refused dash started the cooldown");
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        player.getInventory().add(upgraded(BodyType.BOOTS, Upgrade.WIND_UP_DASH, 1));
        helper.assertFalse(dashes(scene), "with the boots in the bag");
        wear(scene, BodyType.BOOTS, Upgrade.WIND_UP_DASH, 1);
        var cow = helper.spawn(EntityTypes.COW, new BlockPos(0, 30, 0));
        helper.assertTrue(player.startRiding(cow, true, false), "can't ride");
        helper.assertFalse(dashes(scene), "on a cow");
        player.stopRiding();
        helper.assertTrue(dashes(scene), "with the right boots");
    }

    private static void dashRespectsTheCooldown(Scene scene) {
        var helper = scene.helper();
        var boots = wear(scene, BodyType.BOOTS, Upgrade.WIND_UP_DASH, 3);
        helper.assertTrue(dashes(scene), "the first one");
        live(scene, SECOND);
        helper.assertFalse(dashes(scene), "a second later");
        live(scene, 2 * SECOND - 1);
        helper.assertTrue(scene.player().getCooldowns().isOnCooldown(boots), "a refused dash changed the cooldown");
        helper.assertFalse(dashes(scene), "just too early");
        live(scene, 1);
        helper.assertTrue(dashes(scene), "3 seconds later");
    }

    /** Two hits in a row usually count only once. */
    private static void heal(ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
    }

    /** What Minecraft does on the server when a client leaves the ground. */
    private static void jump(Scene scene, boolean sneaking) {
        scene.player().setShiftKeyDown(sneaking);
        scene.player().setDeltaMovement(Vec3.ZERO);
        scene.player().jumpFromGround();
        scene.player().setShiftKeyDown(false);
    }

    /** Lets the player land and returns how much health it cost. */
    private static float land(Scene scene, double fallen) {
        var player = scene.player();
        heal(player);
        player.causeFallDamage(fallen, 1, player.damageSources().fall());
        return player.getMaxHealth() - player.getHealth();
    }

    private static void pistonsOnlyPushASneakingPlayer(Scene scene) {
        var helper = scene.helper();
        var player = scene.player();
        jump(scene, true);
        double usual = player.getDeltaMovement().y;
        wear(scene, BodyType.LEGGINGS, Upgrade.PISTONS, 3);
        jump(scene, false);
        helper.assertValueEqual(player.getDeltaMovement().y, usual, "speed of a usual jump");
        double last = usual;
        for (int level = 1; level <= 3; level++) {
            wear(scene, BodyType.LEGGINGS, Upgrade.PISTONS, level);
            jump(scene, true);
            helper.assertTrue(player.getDeltaMovement().y > last + 0.1, "level " + level + " jumps with " + player.getDeltaMovement().y);
            last = player.getDeltaMovement().y;
        }
    }

    private static void pistonJumpDoesNoDamage(Scene scene) {
        var helper = scene.helper();
        wear(scene, BodyType.LEGGINGS, Upgrade.PISTONS, 3);
        jump(scene, true);
        helper.assertValueEqual(land(scene, 7.3), 0F, "damage of a piston jump");
        helper.assertTrue(land(scene, 7.3) > 0, "the next fall from the same height does no damage");
        jump(scene, false);
        helper.assertTrue(land(scene, 7.3) > 0, "a fall after a usual jump does no damage");
    }

    private static void fallingOffACliffStillDoes(Scene scene) {
        var player = scene.player();
        double top = player.getY();
        player.setPos(player.getX(), top - 10, player.getZ());
        float usual = land(scene, 10);
        scene.helper().assertTrue(usual > 0, "10 blocks do no damage");
        player.setPos(player.getX(), top, player.getZ());
        wear(scene, BodyType.LEGGINGS, Upgrade.PISTONS, 3);
        jump(scene, true);
        player.setPos(player.getX(), top - 10, player.getZ());
        scene.helper().assertValueEqual(land(scene, 17.3), usual, "damage 10 blocks below the start of the jump");
    }

    private static <T extends Mob> T spawn(Scene scene, EntityType<T> type, double x, double z) {
        return place(scene, scene.helper().spawn(type, new BlockPos(0, 30, 0)), x, z);
    }

    /** Minecraft's test player counts as creative, so other monsters never want to attack it. */
    private static Husk spawnHunter(Scene scene, double x, double z) {
        var level = scene.helper().getLevel();
        var player = scene.player();
        var hunter = new Husk(EntityTypes.HUSK, level) {
            @Override
            public LivingEntity getTarget() {
                return player;
            }
        };
        level.addFreshEntity(hunter);
        return place(scene, hunter, x, z);
    }

    private static <T extends Mob> T place(Scene scene, T mob, double x, double z) {
        mob.setPos(scene.player().position().add(x, 0, z));
        mob.setNoAi(true);
        mob.setDeltaMovement(Vec3.ZERO);
        return mob;
    }

    private static void hurt(Scene scene, LivingEntity attacker) {
        heal(scene.player());
        scene.player().hurtServer(scene.helper().getLevel(), scene.player().damageSources().mobAttack(attacker), 4);
        scene.helper().assertTrue(scene.player().getHealth() < scene.player().getMaxHealth(), "the attack failed");
    }

    /** How fast it moves away from the player, and stops it. */
    private static double pushed(Scene scene, LivingEntity mob) {
        var away = mob.position().subtract(scene.player().position()).multiply(1, 0, 1).normalize();
        double speed = mob.getDeltaMovement().dot(away);
        mob.setDeltaMovement(Vec3.ZERO);
        return speed;
    }

    private static void steamPushesButNeverHurts(Scene scene) {
        var helper = scene.helper();
        wear(scene, BodyType.CHESTPLATE, Upgrade.STEAM_HEART, 1);
        var attacker = spawn(scene, EntityTypes.HUSK, 2, 0);
        var second = spawnHunter(scene, 0, -2);
        var farAway = spawnHunter(scene, -3, -3);
        var others = List.of(spawn(scene, EntityTypes.COW, 1, 1), spawn(scene, EntityTypes.WOLF, -1, 1), spawn(scene, EntityTypes.HUSK, -2, 0));

        hurt(scene, farAway);
        helper.assertValueEqual(pushed(scene, attacker), 0.0, "pushed although the attacker was far away");
        hurt(scene, scene.player());
        helper.assertValueEqual(pushed(scene, second), 0.0, "pushed after the player hurt themselves");
        hurt(scene, attacker);
        helper.assertTrue(pushed(scene, attacker) > 0.8, "the attacker stays");
        helper.assertTrue(pushed(scene, second) > 0.8, "the second attacker stays");
        helper.assertValueEqual(pushed(scene, farAway), 0.0, "speed of the one that is too far away");
        for (var other : others) helper.assertValueEqual(pushed(scene, other), 0.0, "speed of a peaceful " + other.getType());
        for (var mob : List.of(attacker, second)) helper.assertValueEqual(mob.getHealth(), mob.getMaxHealth(), "health after the steam");
    }

    private static void steamHeartNeedsTime(Scene scene) {
        var helper = scene.helper();
        var attacker = spawn(scene, EntityTypes.HUSK, 2, 0);
        for (int level = 1; level <= 3; level++) {
            wear(scene, BodyType.CHESTPLATE, Upgrade.STEAM_HEART, level);
            live(scene, 10 * SECOND);
            hurt(scene, attacker);
            helper.assertTrue(pushed(scene, attacker) > 0.8, "level " + level + ", the first time");
            int ticks = Upgrade.STEAM_HEART.amount(level) * SECOND;
            live(scene, ticks - 1);
            hurt(scene, attacker);
            helper.assertValueEqual(pushed(scene, attacker), 0.0, "level " + level + ", too early");
            live(scene, 1);
            hurt(scene, attacker);
            helper.assertTrue(pushed(scene, attacker) > 0.8, "level " + level + ", after " + ticks + " ticks");
        }
    }

    private static void setHealth(Scene scene, float health, int unhurtTicks) {
        scene.player().setHealth(health);
        scene.player().setData(ModAttachments.LAST_HURT, scene.helper().getLevel().getGameTime() - unhurtTicks);
    }

    private static void teaOnlyAfterTheFight(Scene scene) {
        var helper = scene.helper();
        var player = scene.player();
        wear(scene, BodyType.HELMET, Upgrade.TEA_SERVER, 1);
        setHealth(scene, 10, 0);
        live(scene, 5 * SECOND - 1);
        helper.assertValueEqual(player.getHealth(), 10F, "health during the fight");
        live(scene, 1);
        helper.assertValueEqual(player.getHealth(), 14F, "health after 5 quiet seconds");
        live(scene, 120 * SECOND - 1);
        helper.assertValueEqual(player.getHealth(), 14F, "health before the second cup");
        live(scene, 1);
        helper.assertValueEqual(player.getHealth(), 18F, "health after the second cup");
        player.setHealth(player.getMaxHealth());
        live(scene, 300 * SECOND);
        setHealth(scene, 10, 5 * SECOND);
        live(scene, 1);
        helper.assertValueEqual(player.getHealth(), 14F, "health with a cup that waited");
    }

    private static void fourTeaServersShareOneTimer(Scene scene) {
        wear(scene, BodyType.HELMET, Upgrade.TEA_SERVER, 1);
        wear(scene, BodyType.CHESTPLATE, Upgrade.TEA_SERVER, 3);
        wear(scene, BodyType.LEGGINGS, Upgrade.TEA_SERVER, 2);
        wear(scene, BodyType.BOOTS, Upgrade.TEA_SERVER, 1);
        setHealth(scene, 4, 5 * SECOND);
        live(scene, 60 * SECOND);
        scene.helper().assertValueEqual(scene.player().getHealth(), 8F, "health after one cup");
        live(scene, 1);
        scene.helper().assertValueEqual(scene.player().getHealth(), 12F, "health after two cups");
    }

    private static double resistance(Scene scene) {
        scene.player().doTick();
        return Math.round(scene.player().getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100);
    }

    private static void gyroscopesAddUp(Scene scene) {
        var helper = scene.helper();
        wear(scene, BodyType.HELMET, Upgrade.GYROSCOPE, 1);
        helper.assertValueEqual(resistance(scene), 10.0, "level 1");
        var boots = wear(scene, BodyType.BOOTS, Upgrade.GYROSCOPE, 3);
        helper.assertValueEqual(resistance(scene), 40.0, "levels 1 and 3");
        boots.remove(ModComponents.SPIRIT.get());
        helper.assertValueEqual(resistance(scene), 10.0, "while the boots rest");
        takeOff(scene);
        helper.assertValueEqual(resistance(scene), 0.0, "without armor");
    }

    private static boolean seesInTheDark(Scene scene) {
        return scene.player().hasEffect(MobEffects.NIGHT_VISION);
    }

    /** Where no light gets, and back into the sun. */
    private static void setDark(Scene scene, boolean dark) {
        var level = scene.helper().getLevel();
        scene.setClock(6_000);
        level.updateSkyBrightness();
        // Two blocks above the bottom of the test world is dirt under grass.
        var where = dark ? new Vec3(scene.center().getX(), level.getMinY() + 1 - scene.player().getEyeHeight(), scene.center().getZ())
                : Vec3.atBottomCenterOf(scene.center());
        scene.player().setPos(where);
    }

    private static void eyeSeesInTheDark(Scene scene) {
        var helper = scene.helper();
        setDark(scene, true);
        wear(scene, BodyType.HELMET, Upgrade.CLOCKWORK_EYE, 1);
        live(scene, 1);
        helper.assertFalse(seesInTheDark(scene), "level 1 sees in the dark");
        wear(scene, BodyType.HELMET, Upgrade.CLOCKWORK_EYE, 2);
        for (int i = 0; i < 30 * SECOND; i++) {
            live(scene, 1);
            // Minecraft lets it blink during its last 10 seconds.
            var effect = scene.player().getEffect(MobEffects.NIGHT_VISION);
            helper.assertTrue(effect != null && effect.getDuration() > 10 * SECOND, "blinks after " + i + " ticks");
            helper.assertFalse(effect.isVisible() || effect.showIcon(), "shows particles or an icon");
        }
        setDark(scene, false);
        live(scene, SECOND);
        helper.assertTrue(seesInTheDark(scene), "goes out near every torch");
        for (int i = 0; i < 10 * SECOND; i++) {
            live(scene, 1);
            var effect = scene.player().getEffect(MobEffects.NIGHT_VISION);
            helper.assertTrue(effect == null || effect.getDuration() > 10 * SECOND, "blinks in the light");
        }
        helper.assertFalse(seesInTheDark(scene), "still on in bright light");
        setDark(scene, true);
        live(scene, 1);
        helper.assertTrue(seesInTheDark(scene), "off when it's dark again");
        takeOff(scene);
        live(scene, 1);
        helper.assertFalse(seesInTheDark(scene), "still on without the helmet");
    }

    private static void eyeLeavesPotionsAlone(Scene scene) {
        var helper = scene.helper();
        var player = scene.player();
        for (var other : List.of(new MobEffectInstance(MobEffects.NIGHT_VISION, 400),
                new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, true, false, false))) {
            boolean visible = other.isVisible();
            boolean infinite = other.isInfiniteDuration();
            wear(scene, BodyType.HELMET, Upgrade.CLOCKWORK_EYE, 3);
            setDark(scene, true);
            live(scene, 5);
            player.addEffect(other);
            live(scene, 390);
            var still = player.getEffect(MobEffects.NIGHT_VISION);
            helper.assertTrue(still.isVisible() == visible && still.isInfiniteDuration() == infinite, "the eye replaced a potion");
            setDark(scene, false);
            takeOff(scene);
            live(scene, 1);
            helper.assertTrue(seesInTheDark(scene), "the eye ended a potion");
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** Everything at once, with the strongest upgrades. */
    private static void assertNothingWorks(Scene scene, String why) {
        var helper = scene.helper();
        var player = scene.player();
        var attacker = spawn(scene, EntityTypes.HUSK, 2, 0);
        hurt(scene, attacker);
        helper.assertValueEqual(pushed(scene, attacker), 0.0, "steam, " + why);
        helper.assertFalse(dashes(scene), "a dash, " + why);
        jump(scene, true);
        helper.assertTrue(player.getDeltaMovement().y < 0.5, "a high jump, " + why);
        helper.assertTrue(land(scene, 7.3) > 0, "no fall damage, " + why);
        helper.assertValueEqual(resistance(scene), 0.0, "knockback resistance, " + why);
        setDark(scene, true);
        setHealth(scene, 10, 10 * SECOND);
        live(scene, 1);
        helper.assertValueEqual(player.getHealth(), 10F, "health, " + why);
        helper.assertFalse(seesInTheDark(scene), "sees in the dark, " + why);
    }

    private static void wearEverything(Scene scene, Consumer<ItemStack> change) {
        for (var part : Map.of(BodyType.HELMET, Upgrade.CLOCKWORK_EYE, BodyType.CHESTPLATE, Upgrade.STEAM_HEART,
                BodyType.LEGGINGS, Upgrade.PISTONS, BodyType.BOOTS, Upgrade.WIND_UP_DASH).entrySet()) {
            var armor = upgraded(part.getKey(), part.getValue(), 3);
            armor.set(ModComponents.UPGRADES.get(),
                    new Installed(List.of(part.getValue(), part.getValue(), part.getValue(), Upgrade.TEA_SERVER, Upgrade.GYROSCOPE)));
            change.accept(armor);
            wear(scene, armor);
        }
    }

    private static void armorUpgradesRestWithoutASpirit(Scene scene) {
        wearEverything(scene, armor -> armor.remove(ModComponents.SPIRIT.get()));
        assertNothingWorks(scene, "without a spirit");
        wearEverything(scene, armor -> SleepTest.wearOut(scene.player(), armor));
        assertNothingWorks(scene, "while they sleep");
    }

    private static void switchedOffArmorUpgradesDoNothing(Scene scene) {
        for (var upgrade : Upgrade.values()) ServerConfig.switchFor(upgrade).set(false);
        try {
            wearEverything(scene, armor -> {});
            assertNothingWorks(scene, "while they're switched off");
        } finally {
            for (var upgrade : Upgrade.values()) ServerConfig.switchFor(upgrade).set(true);
        }
    }
}
