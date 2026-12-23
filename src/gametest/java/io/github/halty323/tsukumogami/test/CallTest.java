package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.box;
import static io.github.halty323.tsukumogami.test.Stage.lost;
import static io.github.halty323.tsukumogami.test.Stage.talented;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.core.PowerTimes;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ModEffects;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.power.Apparition;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import io.github.halty323.tsukumogami.game.power.SpiritDamage;
import io.github.halty323.tsukumogami.game.power.call.BroomRide;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import io.github.halty323.tsukumogami.game.power.call.Journey;
import io.github.halty323.tsukumogami.game.power.call.RunningCall;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What happens when a player calls a spirit. Test players have no network, so these call it directly. */
final class CallTest {
    private static final int COOLDOWN = Call.COOLDOWN_TICKS;

    private CallTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("call_needs_its_cooldown", Stage.on(CallTest::callNeedsItsCooldown));
        tests.put("rejoining_keeps_the_cooldown", Stage.on(CallTest::rejoiningKeepsTheCooldown));
        tests.put("call_without_monsters_is_not_used_up", Stage.on(CallTest::callWithoutMonstersIsNotUsedUp));
        tests.put("only_awake_gear_can_be_called", Stage.on(CallTest::onlyAwakeGearCanBeCalled));
        tests.put("flames_find_monsters_only", Stage.on(CallTest::flamesFindMonstersOnly));
        tests.put("broom_lands_softly", Stage.on(CallTest::broomLandsSoftly));
        tests.put("broom_needs_room", Stage.on(CallTest::broomNeedsRoom));
        tests.put("broom_comes_back_from_the_void", Stage.on(CallTest::broomComesBackFromTheVoid));
        tests.put("dropped_gear_ends_the_call", Stage.on(CallTest::droppedGearEndsTheCall));
        tests.put("dying_during_a_call_ends_all_of_them", Stage.on(CallTest::dyingDuringACallEndsAllOfThem));
        tests.put("spirits_stay_away_from_thorns", Stage.on(CallTest::spiritsStayAwayFromThorns));
        tests.put("lightning_sets_nothing_on_fire", Stage.on(CallTest::lightningSetsNothingOnFire));
        tests.put("reflection_drops_nothing", Stage.on(CallTest::reflectionDropsNothing));
        tests.put("dancing_monsters_dont_attack", Stage.on(CallTest::dancingMonstersDontAttack));
        tests.put("sandals_go_and_come_back", Stage.on(CallTest::sandalsGoAndComeBack));
        tests.put("sandals_never_end_in_a_wall", Stage.on(CallTest::sandalsNeverEndInAWall));
        tests.put("marked_place_in_another_dimension_is_said_plainly", Stage.on(CallTest::markedPlaceInAnotherDimension));
    }

    private static boolean call(Stage stage) {
        return Calls.call(stage.player, false);
    }

    private static void assertCalled(Stage stage, boolean expected, String when) {
        stage.helper.assertValueEqual(call(stage), expected, "somebody came " + when);
    }

    private static List<Apparition> spirits(Stage stage) {
        return stage.helper.getLevel().getEntitiesOfClass(Apparition.class, new AABB(stage.center).inflate(12));
    }

    private static void assertGone(Stage stage, String when) {
        stage.helper.assertTrue(spirits(stage).isEmpty() && stage.player.getData(ModAttachments.RUNNING_CALLS).isEmpty(), "somebody is still there " + when);
    }

    // For all of them

    private static void callNeedsItsCooldown(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LUTE, UPSET));
        stage.spawn(EntityTypes.RAVAGER, 0, 0);
        assertCalled(stage, true, "the first time");
        stage.helper.assertValueEqual(spirits(stage).size(), 1, "spirits beside the player");
        assertCalled(stage, false, "at once again");
        // Another spirit of the same kind is just as tired, but one of another kind isn't.
        stage.hold(ItemStack.EMPTY);
        stage.wear(talented(BodyType.HELMET, SpiritKind.LUTE, HAPPY));
        assertCalled(stage, false, "from the helmet");
        stage.wear(talented(BodyType.CHESTPLATE, SpiritKind.UMBRELLA, HAPPY));
        assertCalled(stage, true, "from the chestplate");
        stage.wear(talented(BodyType.CHESTPLATE, SpiritKind.LUTE, HAPPY));
        stage.live(COOLDOWN - 1);
        assertGone(stage, "a minute later");
        assertCalled(stage, false, "too early");
        stage.live(1);
        assertCalled(stage, true, "after 90 seconds");
        stage.helper.assertTrue(Calls.call(stage.player, true), "the command has to wait");
        stage.helper.assertValueEqual(spirits(stage).size(), 1, "spirits after two calls of the same kind");
    }

    /** Such as from the thorns of whoever a spirit has hit. */
    private static void dyingDuringACallEndsAllOfThem(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LUTE, HAPPY));
        stage.spawn(EntityTypes.RAVAGER, 0, 0);
        assertCalled(stage, true, "for a dance");
        var running = stage.player.getData(ModAttachments.RUNNING_CALLS);
        running.add(new RunningCall(stage.player, List.of(), COOLDOWN, false) {
            @Override
            protected boolean act() {
                player.setHealth(1);
                player.hurtServer(level(), player.damageSources().generic(), 100);
                return true;
            }
        });
        stage.helper.assertValueEqual(running.size(), 2, "calls");
        stage.live(1);
        stage.helper.assertTrue(stage.player.isDeadOrDying(), "nobody died");
        assertGone(stage, "after the player's death");
    }

    /** A guardian only hurts whoever touches it. */
    private static void spiritsStayAwayFromThorns(Stage stage) {
        var guardian = stage.spawn(EntityTypes.GUARDIAN, 0, 0);
        for (var type : List.of(SpiritDamage.BLOW, SpiritDamage.SOUL_FIRE)) SpiritDamage.hurt(stage.player, guardian, type, 5);
        stage.assertLost(guardian, 10, "the guardian");
        stage.assertLost(stage.player, 0, "the player");
    }

    private static void rejoiningKeepsTheCooldown(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LUTE, UPSET));
        stage.spawn(EntityTypes.RAVAGER, 0, 0);
        assertCalled(stage, true, "the first time");
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, stage.player.registryAccess());
        stage.player.saveWithoutId(saved);
        var before = stage.player.getData(ModAttachments.POWER_TIMES);
        stage.player.setData(ModAttachments.POWER_TIMES, PowerTimes.ALL_READY);
        stage.player.load(TagValueInput.create(ProblemReporter.DISCARDING, stage.player.registryAccess(), saved.buildResult()));
        stage.helper.assertValueEqual(stage.player.getData(ModAttachments.POWER_TIMES), before, "times after loading");
        assertCalled(stage, false, "after rejoining");
    }

    private static void callWithoutMonstersIsNotUsedUp(Stage stage) {
        for (var kind : List.of(SpiritKind.LANTERN, SpiritKind.UMBRELLA, SpiritKind.LUTE)) {
            stage.hold(talented(BodyType.PICKAXE, kind, HAPPY));
            stage.spawn(EntityTypes.COW, 0, 0);
            assertCalled(stage, false, "for a cow, " + kind);
            stage.spawn(EntityTypes.HUSK, 2, 0);
            assertCalled(stage, true, "for a husk, " + kind);
            stage.clear();
        }
    }

    private static void onlyAwakeGearCanBeCalled(Stage stage) {
        stage.spawn(EntityTypes.HUSK, 2, 0);
        assertCalled(stage, false, "to an empty hand");
        var relic = new ItemStack(ModItems.OLD_LUTE.get());
        SpiritItems.setSpirit(relic, SpiritItems.spiritOf(talented(BodyType.SWORD, SpiritKind.LUTE, HAPPY)).orElseThrow());
        stage.hold(relic);
        assertCalled(stage, false, "from a relic");
        var sword = talented(BodyType.SWORD, SpiritKind.LUTE, HAPPY);
        sword.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
        stage.hold(sword);
        assertCalled(stage, false, "from a sword that sleeps");
        stage.wear(talented(BodyType.BOOTS, SpiritKind.LUTE, HAPPY));
        assertCalled(stage, true, "from the boots instead");

        ServerConfig.switchFor(ServerConfig.Power.CALLS).set(false);
        try {
            stage.live(COOLDOWN);
            assertCalled(stage, false, "although calls are switched off");
        } finally {
            ServerConfig.switchFor(ServerConfig.Power.CALLS).set(true);
        }
    }

    // Lantern

    private static void flamesFindMonstersOnly(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LANTERN, UPSET));
        var one = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var two = stage.spawn(EntityTypes.RAVAGER, 4, 0);
        var hidden = stage.spawn(EntityTypes.RAVAGER, 0, 6);
        stage.fill(box(-7, 0, 4, 7, 5, 4), Blocks.STONE);
        var peaceful = List.<LivingEntity>of(stage.spawn(EntityTypes.VILLAGER, 1, -2), stage.spawn(EntityTypes.WOLF, -1, -2));
        assertCalled(stage, true, "for two ravagers");
        stage.live(8 * Stage.SECOND);
        stage.assertLost(one, 40, "the first one");
        stage.assertLost(two, 40, "the second one");
        stage.assertLost(hidden, 0, "the one behind a wall");
        for (var friend : peaceful) stage.assertLost(friend, 0, friend.getType().toString());
        assertGone(stage, "after the last flame");
    }

    // Broom

    private static boolean fallHurts(Stage stage) {
        stage.player.setHealth(stage.player.getMaxHealth());
        stage.player.damageCooldownTime = 0;
        stage.player.causeFallDamage(30, 1, stage.player.damageSources().fall());
        boolean hurt = lost(stage.player) > 0;
        stage.player.setHealth(stage.player.getMaxHealth());
        return hurt;
    }

    private static void broomLandsSoftly(Stage stage) {
        stage.hold(talented(BodyType.PICKAXE, SpiritKind.BROOM, UPSET));
        assertCalled(stage, true, "for a flight");
        stage.helper.assertTrue(stage.player.getVehicle() instanceof BroomRide, "the player rides " + stage.player.getVehicle());
        var broom = (BroomRide) stage.player.getVehicle();
        stage.live(10 * Stage.SECOND - 1);
        stage.helper.assertFalse(broom.isLanding(), "lands too early");
        stage.live(2);
        stage.helper.assertTrue(broom.isLanding(), "doesn't land after 10 seconds");
        stage.live(5 * Stage.SECOND);
        stage.helper.assertTrue(stage.player.getVehicle() == broom, "the player lost the broom in the air");
        broom.setOnGround(true);
        stage.live(1);
        stage.helper.assertTrue(stage.player.getVehicle() == null, "still rides on the ground");
        assertGone(stage, "after landing");

        stage.player.setData(ModAttachments.POWER_TIMES, PowerTimes.ALL_READY);
        assertCalled(stage, true, "for a second flight");
        stage.player.stopRiding();
        stage.live(1);
        assertGone(stage, "after the player got off in the air");
        stage.helper.assertFalse(fallHurts(stage), "the fall after a flight hurts");
        stage.helper.assertTrue(fallHurts(stage), "the next fall doesn't hurt");
    }

    private static void broomNeedsRoom(Stage stage) {
        stage.hold(talented(BodyType.PICKAXE, SpiritKind.BROOM, UPSET));
        stage.player.setPos(Vec3.atBottomCenterOf(stage.center));
        stage.fill(box(-1, -1, -1, 1, 1, 1), Blocks.STONE);
        stage.fill(box(-1, 0, 0, 1, 0, 0), Blocks.AIR);
        assertCalled(stage, false, "to a hole that is too low");
        stage.fill(box(-1, 1, 0, 1, 1, 0), Blocks.AIR);
        assertCalled(stage, true, "to a hole that is high enough");
    }

    private static void broomComesBackFromTheVoid(Stage stage) {
        var level = stage.helper.getLevel();
        stage.spawn(EntityTypes.COW, 0, 0);
        stage.hold(talented(BodyType.PICKAXE, SpiritKind.BROOM, UPSET));
        assertCalled(stage, true, "for a flight");
        var broom = stage.player.getVehicle();
        stage.live(1);
        var far = stage.center.offset(300, 0, 300);
        level.getChunkAt(far);
        for (var pos : BlockPos.betweenClosed(far.atY(level.getMinY()), far)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        broom.setPos(Vec3.atBottomCenterOf(far));
        for (int i = 0; i <= 10 * Stage.SECOND; i++) {
            stage.setGameTime(level.getGameTime() + 1);
            stage.player.doTick();
        }
        stage.helper.assertTrue(stage.player.getVehicle() == null, "still flies");
        stage.helper.assertTrue(stage.player.position().distanceTo(Vec3.atCenterOf(stage.center)) < 10, "landed at " + stage.player.position());
        stage.helper.assertTrue(SafePlace.isSafe(level, stage.player.blockPosition()), "no safe ground");
    }

    private static void droppedGearEndsTheCall(Stage stage) {
        for (var kind : List.of(SpiritKind.BROOM, SpiritKind.LUTE, SpiritKind.MIRROR)) {
            var monster = stage.spawn(EntityTypes.HUSK, 2, 0);
            stage.hold(talented(BodyType.SWORD, kind, HAPPY));
            assertCalled(stage, true, "from the hand, " + kind);
            stage.player.getInventory().setSelectedSlot(3);
            stage.live(1);
            stage.helper.assertFalse(spirits(stage).isEmpty(), kind + " left because the player holds something else");
            stage.player.getInventory().clearContent();
            stage.live(1);
            assertGone(stage, "without the sword, " + kind);
            stage.helper.assertFalse(monster.hasEffect(ModEffects.DANCING), "still dances");
            stage.helper.assertTrue(stage.helper.getLevel().getEntitiesOfClass(Mannequin.class, new AABB(stage.center).inflate(20)).isEmpty(),
                    "the reflection is still there");

            stage.player.setData(ModAttachments.POWER_TIMES, PowerTimes.ALL_READY);
            stage.wear(talented(BodyType.CHESTPLATE, kind, HAPPY));
            assertCalled(stage, true, "from the chestplate, " + kind);
            var armor = stage.player.getItemBySlot(EquipmentSlot.CHEST);
            stage.takeOff();
            stage.player.getInventory().add(armor);
            stage.live(1);
            assertGone(stage, "after the chestplate went into the bag, " + kind);
            stage.player.getInventory().clearContent();
            stage.clear();
        }
        stage.helper.assertFalse(fallHurts(stage), "the fall from a broom that is suddenly gone hurts");
    }

    // Umbrella

    private static void lightningSetsNothingOnFire(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.UMBRELLA, UPSET));
        var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var creeper = stage.spawn(EntityTypes.CREEPER, 3, 0);
        creeper.setHealth(1_000);
        creeper.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1_000);
        creeper.setHealth(1_000);
        var villager = stage.spawn(EntityTypes.VILLAGER, 0, 1);
        var pig = stage.spawn(EntityTypes.PIG, 1, 0);
        assertCalled(stage, true, "with rain");
        int seen = 0;
        for (int i = 0; i < 8 * Stage.SECOND; i++) {
            stage.live(1);
            for (var bolt : stage.helper.getLevel().getEntitiesOfClass(LightningBolt.class, new AABB(stage.center).inflate(12))) {
                if (bolt.tickCount++ == 0) seen++;
                bolt.tick();
            }
        }
        stage.helper.assertValueEqual(seen, 8, "strikes");
        stage.assertLost(target, 48, "the ravager");
        stage.assertLost(creeper, 48, "the creeper");
        stage.helper.assertFalse(creeper.isPowered(), "the creeper is charged");
        for (var friend : List.of(villager, pig)) {
            stage.assertLost(friend, 0, friend.getType().toString());
            stage.helper.assertTrue(friend.isAlive() && !friend.isOnFire(), friend.getType() + " was hit");
        }
        for (var pos : box(-Stage.SIZE, 0, -Stage.SIZE, Stage.SIZE, 1, Stage.SIZE)) {
            stage.helper.assertValueEqual(stage.get(pos.getX(), pos.getY(), pos.getZ()), Blocks.AIR, "something burns at " + pos);
        }
    }

    // Mirror

    private static void reflectionDropsNothing(Stage stage) {
        var sword = talented(BodyType.SWORD, SpiritKind.MIRROR, UPSET);
        stage.hold(sword);
        stage.wear(talented(BodyType.HELMET, SpiritKind.MIRROR, HAPPY));
        var target = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        stage.live(1);
        assertCalled(stage, true, "from the mirror");
        var found = stage.helper.getLevel().getEntitiesOfClass(Mannequin.class, new AABB(stage.center).inflate(20));
        stage.helper.assertValueEqual(found.size(), 1, "reflections");
        var reflection = found.getFirst();
        stage.helper.assertTrue(ItemStack.matches(reflection.getMainHandItem(), sword), "holds " + reflection.getMainHandItem());
        reflection.setPos(target.position().add(0, 0, -2));
        stage.live(1);
        double damage = stage.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        stage.helper.assertTrue(Math.abs(lost(target) - damage) < 0.01, "one hit did " + lost(target) + " instead of " + damage);
        stage.live(3 * Stage.SECOND);
        stage.helper.assertTrue(lost(target) >= 3 * damage, "all hits did " + lost(target));

        reflection.hurtServer(stage.helper.getLevel(), stage.player.damageSources().mobAttack(target), 1_000);
        reflection.hurtServer(stage.helper.getLevel(), stage.player.damageSources().genericKill(), 1_000);
        stage.helper.assertTrue(reflection.isAlive(), "somebody killed the reflection");
        stage.helper.assertFalse(reflection.shouldBeSaved(), "the world would save it");
        stage.live(12 * Stage.SECOND);
        stage.helper.assertTrue(reflection.isRemoved(), "still there after 15 seconds");
        stage.helper.assertValueEqual(stage.dropped(sword.getItem()), 0, "swords that it dropped");
        stage.helper.assertValueEqual(stage.dropped(stage.player.getItemBySlot(EquipmentSlot.HEAD).getItem()), 0, "helmets that it dropped");
    }

    // Lute

    private static void dancingMonstersDontAttack(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.LUTE, UPSET));
        var dancer = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var boss = stage.spawn(EntityTypes.WARDEN, 3, 0);
        var villager = stage.spawn(EntityTypes.VILLAGER, -3, 0);
        assertCalled(stage, true, "with music");
        stage.helper.assertValueEqual(stage.hurtBy(dancer, 10), 0F, "damage from a dancer");
        stage.helper.assertTrue(stage.hurtBy(boss, 10) > 0, "the boss dances too");
        stage.helper.assertTrue(dancer.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "the dancer walks");
        stage.hold(ItemStack.EMPTY);
        stage.player.getInventory().add(talented(BodyType.SWORD, SpiritKind.LUTE, UPSET));
        for (var one : List.of(dancer, boss, villager)) stage.hit(one);
        stage.assertLost(dancer, 30, "the dancer");
        stage.assertLost(boss, 15, "the boss");
        stage.assertLost(villager, 10, "the villager");
        stage.live(5 * Stage.SECOND);
        stage.helper.assertTrue(stage.hurtBy(dancer, 10) > 0, "still dances after 5 seconds");
        stage.helper.assertTrue(dancer.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "still can't walk");
    }

    // Sandals

    private static void walkAway(Stage stage, double z) {
        stage.player.setPos(Vec3.atBottomCenterOf(stage.center).add(0, 0, z));
    }

    private static boolean isAt(Stage stage, double z) {
        return stage.player.position().distanceTo(Vec3.atBottomCenterOf(stage.center).add(0, 0, z)) < 0.5;
    }

    private static void sandalsGoAndComeBack(Stage stage) {
        stage.spawn(EntityTypes.COW, 5, 0); // On a floor.
        stage.hold(talented(BodyType.SWORD, SpiritKind.SANDALS, UPSET));
        walkAway(stage, -5);
        assertCalled(stage, true, "to mark a place");
        walkAway(stage, 5);
        assertCalled(stage, true, "right after marking");
        stage.helper.assertTrue(isAt(stage, -5), "went to " + stage.player.position());
        stage.live(20 * Stage.SECOND);
        assertCalled(stage, true, "for the way back");
        stage.helper.assertTrue(isAt(stage, 5), "came back to " + stage.player.position());
        assertCalled(stage, false, "before 90 seconds are over");
        stage.player.setShiftKeyDown(true);
        assertCalled(stage, true, "to mark another place");
        stage.player.setShiftKeyDown(false);
        stage.live(COOLDOWN);
        walkAway(stage, 0);
        assertCalled(stage, true, "after 90 seconds");
        stage.helper.assertTrue(isAt(stage, 5), "went to " + stage.player.position() + " instead of the second mark");
        stage.live(30 * Stage.SECOND);
        assertCalled(stage, false, "for a way back that has closed");

        stage.live(COOLDOWN);
        stage.player.setPos(stage.player.position().add(501, 0, 0));
        var far = stage.player.position();
        assertCalled(stage, false, "from too far away");
        stage.helper.assertTrue(stage.player.position().equals(far), "moved although it's too far");
        stage.player.setPos(far.subtract(10, 0, 0));
        assertCalled(stage, true, "from just near enough");
    }

    private static void sandalsNeverEndInAWall(Stage stage) {
        stage.spawn(EntityTypes.COW, 5, 0);
        stage.hold(talented(BodyType.SWORD, SpiritKind.SANDALS, UPSET));
        walkAway(stage, 0);
        assertCalled(stage, true, "to mark a place");
        walkAway(stage, 7);
        stage.fill(box(-2, 0, -2, 2, 5, 2), Blocks.STONE);
        assertCalled(stage, true, "although somebody built a tower there");
        stage.helper.assertTrue(SafePlace.isSafe(stage.helper.getLevel(), stage.player.blockPosition()), "ended at " + stage.player.position());

        stage.live(COOLDOWN + Call.WAY_BACK_TICKS);
        walkAway(stage, 7);
        stage.fill(box(-Stage.SIZE, 0, -Stage.SIZE, Stage.SIZE, 6, 5), Blocks.STONE);
        assertCalled(stage, false, "to a mountain without a cave");
        stage.helper.assertTrue(isAt(stage, 7), "moved to " + stage.player.position());
        stage.helper.assertTrue(stage.player.getData(ModAttachments.POWER_TIMES).ticksUntil(Call.JOURNEY, stage.helper.getLevel().getGameTime()) == 0,
                "the call is used up");
    }

    private static void markedPlaceInAnotherDimension(Stage stage) {
        stage.hold(talented(BodyType.SWORD, SpiritKind.SANDALS, HAPPY));
        var mark = new Journey.Stop(GlobalPos.of(Level.NETHER, stage.center), 0);
        stage.player.setData(ModAttachments.JOURNEY, new Journey(Optional.of(mark), Optional.empty(), 0));
        var before = stage.player.position();
        assertCalled(stage, false, "across dimensions");
        stage.helper.assertTrue(stage.player.position().equals(before), "moved");
    }
}
