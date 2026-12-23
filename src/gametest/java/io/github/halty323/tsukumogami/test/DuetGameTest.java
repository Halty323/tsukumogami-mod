package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.Stage.HAPPY;
import static io.github.halty323.tsukumogami.test.Stage.SECOND;
import static io.github.halty323.tsukumogami.test.Stage.UPSET;
import static io.github.halty323.tsukumogami.test.Stage.lost;
import static io.github.halty323.tsukumogami.test.Stage.talented;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import io.github.halty323.tsukumogami.game.power.call.Dance;
import io.github.halty323.tsukumogami.game.power.duet.Duets;
import io.github.halty323.tsukumogami.game.power.duet.Partners;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Two friends do something together. Test players have no network, so these start it directly. */
final class DuetGameTest {
    /** Like the happy spirits in these tests. */
    private static final int LEVEL = 3;

    private DuetGameTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("strangers_cannot_duet", Stage.on(DuetGameTest::strangersCannotDuet));
        tests.put("rivals_cannot_duet", Stage.on(DuetGameTest::rivalsCannotDuet));
        tests.put("spirit_in_the_hand_chooses_the_duet", Stage.on(DuetGameTest::spiritInTheHandChooses));
        tests.put("lower_level_counts", Stage.on(DuetGameTest::lowerLevelCounts));
        tests.put("duet_needs_its_cooldown", Stage.on(DuetGameTest::duetNeedsItsCooldown));
        tests.put("duet_without_monsters_is_not_used_up", Stage.on(DuetGameTest::duetWithoutMonstersIsNotUsedUp));
        tests.put("duets_never_hurt_pets", Stage.on(DuetGameTest::duetsNeverHurtPets));
        tests.put("taken_off_gear_ends_the_duet", Stage.on(DuetGameTest::takenOffGearEndsTheDuet));
        tests.put("every_duet_leaves_nothing_behind", Stage.on(DuetGameTest::everyDuetLeavesNothingBehind));
        tests.put("firestorm_pulls_and_burns", Stage.on(DuetGameTest::firestormPullsAndBurns));
        tests.put("fox_wedding_heals_and_burns", Stage.on(DuetGameTest::foxWeddingHealsAndBurns));
        tests.put("hall_of_flames_jumps", Stage.on(DuetGameTest::hallOfFlamesJumps));
        tests.put("summer_festival_ends_with_fireworks", Stage.on(DuetGameTest::summerFestivalEndsWithFireworks));
        tests.put("will_o_the_wisp_cannot_be_hurt", Stage.on(DuetGameTest::willOTheWispCannotBeHurt));
        tests.put("typhoon_lifts_and_drops", Stage.on(DuetGameTest::typhoonLiftsAndDrops));
        tests.put("flying_squad_attacks_from_the_air", Stage.on(DuetGameTest::flyingSquadAttacks));
        tests.put("cleaners_bring_everything_and_keep_their_weapons", Stage.on(DuetGameTest::cleanersBringEverything));
        tests.put("express_delivery_lands_with_a_crash", Stage.on(DuetGameTest::expressDeliveryLandsWithACrash));
        tests.put("express_delivery_never_ends_in_lava", Stage.on(DuetGameTest::expressDeliveryNeverEndsInLava));
        tests.put("mirrors_throw_everything_back", Stage.on(DuetGameTest::mirrorsThrowEverythingBack));
        tests.put("every_hit_is_a_beat", Stage.on(DuetGameTest::everyHitIsABeat));
        tests.put("falling_star_needs_room", Stage.on(DuetGameTest::fallingStarNeedsRoom));
        tests.put("choir_heals_no_villager_twice", Stage.on(DuetGameTest::choirHealsNoVillagerTwice));
        tests.put("choir_fights_at_its_own_strength", Stage.on(DuetGameTest::choirFightsAtItsOwnStrength));
        tests.put("everywhere_at_once_strikes_all_once", Stage.on(DuetGameTest::everywhereAtOnceStrikesAllOnce));
        tests.put("marchers_follow_and_forget", Stage.on(DuetGameTest::marchersFollowAndForget));
        tests.put("bosses_dont_march", Stage.on(DuetGameTest::bossesDontMarch));
    }

    /** One in the hand and one on the head, who are friends. */
    private static void pair(Stage stage, Duet duet, int mood) {
        var held = talented(BodyType.SWORD, duet.kinds().get(0), mood);
        var worn = talented(BodyType.HELMET, duet.kinds().get(1), HAPPY);
        stage.hold(held);
        stage.wear(worn);
        BondsTest.befriend(stage, held, worn);
    }

    private static void perform(Stage stage, Duet duet) {
        pair(stage, duet, HAPPY);
        stage.helper.assertValueEqual(Partners.of(stage.player).map(Partners::duet), Optional.of(duet), "duet of the two");
        stage.helper.assertTrue(Duets.start(stage.player, true), duet + " doesn't start");
    }

    private static void assertStarts(Stage stage, boolean expected, String when) {
        stage.helper.assertValueEqual(Duets.start(stage.player, false), expected, "a duet starts " + when);
    }

    /** The player and these live on. The player stays where they are, unless something carries them. */
    private static void live(Stage stage, int ticks, Entity... others) {
        for (int i = 0; i < ticks; i++) {
            if (stage.player.isPassenger()) {
                stage.setGameTime(stage.helper.getLevel().getGameTime() + 1);
                stage.player.doTick();
                if (stage.player.getVehicle() != null) stage.player.getVehicle().positionRider(stage.player);
            } else {
                stage.live(1);
            }
            for (var other : others) {
                if (other.isRemoved()) continue;
                other.tickCount++;
                other.tick();
            }
        }
    }

    private static <T extends Entity> List<T> around(Stage stage, Class<T> type) {
        return stage.helper.getLevel().getEntitiesOfClass(type, new AABB(stage.center).inflate(16), one -> one != stage.player);
    }

    /** Far enough away for a jump, and with a monster in sight. */
    private static void aim(Stage stage) {
        stage.player.setPos(Vec3.atBottomCenterOf(stage.center).add(0, 0, -6));
        stage.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atBottomCenterOf(stage.center).add(0, 0, 5));
    }

    private static boolean isOver(Stage stage) {
        return stage.player.getData(ModAttachments.RUNNING_CALLS).isEmpty();
    }

    // For all of them

    private static void strangersCannotDuet(Stage stage) {
        stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var sword = talented(BodyType.SWORD, SpiritKind.LANTERN, HAPPY);
        var helmet = talented(BodyType.HELMET, SpiritKind.LUTE, HAPPY);
        stage.hold(sword);
        assertStarts(stage, false, "alone");
        stage.wear(helmet);
        assertStarts(stage, false, "with a stranger");
        BondsTest.bond(stage.player, sword, helmet, BondStage.ACQUAINTED_MINUTES, false);
        assertStarts(stage, false, "after half an hour");
        BondsTest.bond(stage.player, sword, helmet, BondStage.FRIENDS_MINUTES, false);
        assertStarts(stage, true, "with a friend");
    }

    private static void rivalsCannotDuet(Stage stage) {
        stage.spawn(EntityTypes.RAVAGER, 0, 0);
        pair(stage, Duet.SUMMER_FESTIVAL, HAPPY);
        BondsTest.bond(stage.player, stage.player.getMainHandItem(), stage.player.getItemBySlot(EquipmentSlot.HEAD), 1_000, true);
        assertStarts(stage, false, "with a rival");
    }

    private static void spiritInTheHandChooses(Stage stage) {
        pair(stage, Duet.SUMMER_FESTIVAL, HAPPY);
        var boots = talented(BodyType.BOOTS, SpiritKind.SANDALS, HAPPY);
        stage.wear(boots);
        var helmet = stage.player.getItemBySlot(EquipmentSlot.HEAD);
        BondsTest.bond(stage.player, helmet, boots, 1_000, false);
        stage.helper.assertValueEqual(Partners.of(stage.player).map(Partners::duet), Optional.of(Duet.SUMMER_FESTIVAL), "with the lantern in the hand");
        stage.hold(ItemStack.EMPTY);
        stage.helper.assertValueEqual(Partners.of(stage.player).map(Partners::duet), Optional.of(Duet.MARCHING_BAND), "with an empty hand");
    }

    private static void lowerLevelCounts(Stage stage) {
        pair(stage, Duet.SUMMER_FESTIVAL, UPSET);
        stage.helper.assertValueEqual(Partners.of(stage.player).orElseThrow().level(), 1, "level with an upset lantern");
        BondsTest.bond(stage.player, stage.player.getMainHandItem(), stage.player.getItemBySlot(EquipmentSlot.HEAD), BondStage.INSEPARABLE_MINUTES, false);
        stage.helper.assertValueEqual(Partners.of(stage.player).orElseThrow().level(), 2, "level when they are inseparable");
        pair(stage, Duet.SUMMER_FESTIVAL, HAPPY);
        stage.helper.assertValueEqual(Partners.of(stage.player).orElseThrow().level(), LEVEL, "level of two happy ones");
    }

    private static void duetNeedsItsCooldown(Stage stage) {
        stage.spawn(EntityTypes.RAVAGER, 0, 0);
        pair(stage, Duet.THUNDER_DRUMS, HAPPY);
        assertStarts(stage, true, "the first time");
        assertStarts(stage, false, "at once again");
        stage.helper.assertTrue(Calls.call(stage.player, false), "the umbrella can't be called during its duet");
        pair(stage, Duet.HOUSE_OF_MIRRORS, HAPPY);
        assertStarts(stage, false, "with another friend");
        stage.live(Duet.COOLDOWN_TICKS - 1);
        assertStarts(stage, false, "too early");
        stage.live(1);
        assertStarts(stage, true, "after 4 minutes");
        stage.helper.assertValueEqual(stage.player.getData(ModAttachments.DUETS_SEEN), List.of(Duet.THUNDER_DRUMS, Duet.HOUSE_OF_MIRRORS), "duets in the book");
    }

    private static void duetWithoutMonstersIsNotUsedUp(Stage stage) {
        stage.spawn(EntityTypes.COW, 0, 0);
        for (var duet : List.of(Duet.FIRESTORM, Duet.HALL_OF_FLAMES, Duet.SUMMER_FESTIVAL, Duet.TYPHOON, Duet.BIG_CLEANING, Duet.CHOIR, Duet.EVERYWHERE_AT_ONCE,
                Duet.MARCHING_BAND)) {
            pair(stage, duet, HAPPY);
            assertStarts(stage, false, "for a cow, " + duet);
        }
        stage.helper.assertValueEqual(stage.player.getData(ModAttachments.POWER_TIMES).duet(), 0L, "the two are tired");
    }

    private static void duetsNeverHurtPets(Stage stage) {
        var wolf = stage.spawn(EntityTypes.WOLF, 1.5, 1);
        wolf.tame(stage.player);
        var villager = stage.spawn(EntityTypes.VILLAGER, -1.5, 1);
        for (var duet : Duet.values()) {
            var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 1);
            aim(stage);
            perform(stage, duet);
            live(stage, 30 * SECOND, ravager);
            stage.assertLost(wolf, 0, "the wolf during " + duet);
            stage.assertLost(villager, 0, "the villager during " + duet);
            ravager.discard();
        }
    }

    private static void takenOffGearEndsTheDuet(Stage stage) {
        perform(stage, Duet.WILL_O_THE_WISP);
        double fast = stage.player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        stage.takeOff();
        stage.live(2);
        stage.helper.assertTrue(isOver(stage), "the duet goes on without the helmet");
        stage.helper.assertTrue(stage.player.getAttributeValue(Attributes.MOVEMENT_SPEED) < fast / 2, "the player is still fast");
    }

    private static void everyDuetLeavesNothingBehind(Stage stage) {
        for (var duet : Duet.values()) {
            var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 1);
            ravager.setPermanentlyInvulnerable(true);
            aim(stage);
            perform(stage, duet);
            live(stage, 5);
            stage.takeOff();
            live(stage, 2);
            stage.helper.assertTrue(isOver(stage), duet + " goes on");
            stage.helper.assertFalse(stage.player.isPassenger(), "the player still rides after " + duet);
            var left = around(stage, Entity.class).stream().filter(one -> one != ravager && !(one instanceof LightningBolt)).toList();
            stage.helper.assertTrue(left.isEmpty(), duet + " leaves " + left);
            stage.helper.assertFalse(Dance.isDancing(ravager), "the ravager still dances after " + duet);
            ravager.discard();
        }
    }

    // One by one

    private static void firestormPullsAndBurns(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var other = stage.spawn(EntityTypes.RAVAGER, 5, 0);
        stage.lookFrom(new Vec3(0, 1, -2.5));
        perform(stage, Duet.FIRESTORM);
        live(stage, 2 * SECOND);
        stage.helper.assertTrue(lost(ravager) >= 20, "the ravager lost only " + lost(ravager));
        stage.helper.assertTrue(other.getDeltaMovement().x < -0.1, "the other one isn't pulled in: " + other.getDeltaMovement());
        live(stage, 8 * SECOND);
        stage.helper.assertTrue(isOver(stage), "it burns for more than 10 seconds");
    }

    private static void foxWeddingHealsAndBurns(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 3);
        stage.player.setHealth(2);
        perform(stage, Duet.FOX_WEDDING);
        live(stage, 5 * SECOND);
        stage.helper.assertTrue(stage.player.getHealth() >= 11, "the player has only " + stage.player.getHealth());
        stage.helper.assertTrue(lost(ravager) >= 15, "the ravager lost only " + lost(ravager));
    }

    private static void hallOfFlamesJumps(Stage stage) {
        var one = stage.spawn(EntityTypes.RAVAGER, -3, 1);
        var other = stage.spawn(EntityTypes.RAVAGER, 3, 1);
        perform(stage, Duet.HALL_OF_FLAMES);
        live(stage, SECOND / 2);
        stage.assertLost(one, 30, "the first one");
        stage.assertLost(other, 30, "the second one");
        live(stage, 5 * SECOND);
        stage.helper.assertTrue(isOver(stage) && !one.isAlive() && !other.isAlive(), "after 12 jumps, one is still alive");
    }

    private static void summerFestivalEndsWithFireworks(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 2);
        perform(stage, Duet.SUMMER_FESTIVAL);
        live(stage, 8 * SECOND, ravager);
        stage.assertLost(ravager, 0, "the ravager while it dances");
        stage.assertLost(stage.player, 0, "the player");
        live(stage, SECOND, ravager);
        stage.assertLost(ravager, 60, "the ravager after the bang");
        stage.helper.assertTrue(isOver(stage), "the festival goes on");
    }

    private static void willOTheWispCannotBeHurt(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        perform(stage, Duet.WILL_O_THE_WISP);
        float before = stage.player.getHealth();
        stage.player.hurtServer(stage.helper.getLevel(), stage.player.damageSources().mobAttack(ravager), 10);
        stage.player.hurtServer(stage.helper.getLevel(), stage.player.damageSources().lava(), 10);
        stage.helper.assertValueEqual(stage.player.getHealth(), before, "health");
        stage.player.setPos(ravager.position());
        live(stage, SECOND);
        stage.helper.assertTrue(lost(ravager) > 5, "the trail burns only " + lost(ravager));
        live(stage, 11 * SECOND);
        stage.helper.assertTrue(isOver(stage) && stage.hurtBy(ravager, 4) > 0, "nothing hurts the player afterwards");
    }

    private static void typhoonLiftsAndDrops(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 4, 4);
        ravager.setNoAi(false);
        perform(stage, Duet.TYPHOON);
        double before = ravager.getY();
        live(stage, 2 * SECOND, ravager);
        stage.helper.assertTrue(ravager.getY() > before + 15, "it's only " + (ravager.getY() - before) + " blocks up");
        live(stage, 5 * SECOND, ravager);
        stage.helper.assertTrue(isOver(stage) && lost(ravager) > 30, "the ravager lost only " + lost(ravager));
    }

    private static void flyingSquadAttacks(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 5);
        perform(stage, Duet.FLYING_SQUAD);
        stage.helper.assertTrue(stage.player.isPassenger(), "the player doesn't fly");
        stage.helper.assertValueEqual(around(stage, Mannequin.class).size(), 2, "reflections");
        live(stage, 2 * SECOND);
        stage.helper.assertTrue(lost(ravager) > 10, "the ravager lost only " + lost(ravager));
    }

    private static void cleanersBringEverything(Stage stage) {
        var husk = stage.spawn(EntityTypes.HUSK, 0, 2);
        husk.setNoAi(false);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        husk.setItemSlot(EquipmentSlot.MAINHAND, sword.copy());
        var golem = stage.spawn(EntityTypes.IRON_GOLEM, 6, 6);
        husk.setTarget(golem);
        var level = stage.helper.getLevel();
        var emerald = new ItemEntity(level, stage.center.getX() + 3.5, stage.center.getY(), stage.center.getZ() + 3.5, new ItemStack(Items.EMERALD, 7));
        level.addFreshEntity(emerald);
        for (int i = 0; i < 2 * SECOND; i++) emerald.tick();
        perform(stage, Duet.BIG_CLEANING);
        live(stage, 10 * SECOND, husk, emerald);
        stage.helper.assertTrue(emerald.distanceTo(stage.player) < 4 || !emerald.isAlive(), "the emeralds are " + emerald.distanceTo(stage.player) + " blocks away");
        stage.helper.assertTrue(ItemStack.matches(husk.getMainHandItem(), sword), "the husk holds " + husk.getMainHandItem());
        stage.helper.assertTrue(husk.getTarget() == null, "the husk remembers too early");
        stage.assertLost(stage.player, 0, "the player");
        live(stage, 11 * SECOND, emerald);
        stage.helper.assertTrue(isOver(stage) && husk.getTarget() == golem, "the husk has forgotten the golem");
        stage.helper.assertTrue(ItemStack.matches(husk.getMainHandItem(), sword), "the husk holds " + husk.getMainHandItem() + " afterwards");
    }

    private static void expressDeliveryLandsWithACrash(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 1, 5);
        aim(stage);
        perform(stage, Duet.EXPRESS_DELIVERY);
        live(stage, 2 * SECOND);
        stage.helper.assertTrue(isOver(stage) && !stage.player.isPassenger(), "the player is still on the way");
        stage.helper.assertTrue(stage.player.getZ() > stage.center.getZ() + 3, "the player only got to " + stage.player.position().subtract(Vec3.atBottomCenterOf(stage.center)));
        stage.assertLost(ravager, 40, "the ravager");
        stage.assertLost(stage.player, 0, "the player");
    }

    private static void expressDeliveryNeverEndsInLava(Stage stage) {
        stage.spawn(EntityTypes.COW, 0, -6);
        stage.fill(Stage.box(-7, -1, 0, 7, -1, 7), Blocks.LAVA);
        stage.player.setPos(Vec3.atBottomCenterOf(stage.center).add(0, 0, -7));
        stage.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atBottomCenterOf(stage.center).add(0, -1, 7));
        pair(stage, Duet.EXPRESS_DELIVERY, HAPPY);
        if (!Duets.start(stage.player, true)) return;
        live(stage, 2 * SECOND);
        stage.helper.assertFalse(stage.player.isInLava(), "the player landed in lava");
    }

    private static void mirrorsThrowEverythingBack(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 4);
        perform(stage, Duet.HOUSE_OF_MIRRORS);
        stage.helper.assertValueEqual(stage.hurtBy(ravager, 6), 0F, "damage of the player");
        stage.assertLost(ravager, 18, "the ravager");
        var level = stage.helper.getLevel();
        var arrow = new Arrow(level, ravager, new ItemStack(Items.ARROW), null);
        arrow.setPos(stage.player.getEyePosition().add(0, 0, 3.5));
        arrow.setDeltaMovement(0, 0, -1.5);
        level.addFreshEntity(arrow);
        live(stage, 1);
        stage.helper.assertTrue(arrow.getOwner() == stage.player && arrow.getDeltaMovement().z > 1, "the arrow still flies to the player: " + arrow.getDeltaMovement());
        stage.helper.assertTrue(stage.hurt(stage.player.damageSources().starve(), 2) > 0, "the dome feeds the player");
    }

    private static void everyHitIsABeat(Stage stage) {
        var one = stage.spawn(EntityTypes.RAVAGER, 0, 0);
        var other = stage.spawn(EntityTypes.RAVAGER, 5, 3);
        perform(stage, Duet.THUNDER_DRUMS);
        stage.live(1);
        one.hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1);
        stage.assertLost(other, 20, "the other one");
        stage.helper.assertTrue(lost(one) > 20, "the one that was hit lost only " + lost(one));
    }

    private static void fallingStarNeedsRoom(Stage stage) {
        stage.spawn(EntityTypes.COW, 5, 5);
        stage.fill(Stage.box(-7, 8, -7, 7, 8, 7), Blocks.STONE);
        pair(stage, Duet.FALLING_STAR, HAPPY);
        assertStarts(stage, false, "in a cave");
        stage.fill(Stage.box(-7, 8, -7, 7, 8, 7), Blocks.AIR);
        var ravager = stage.spawn(EntityTypes.RAVAGER, 0, 3);
        var place = stage.player.position();
        assertStarts(stage, true, "under the sky");
        live(stage, SECOND);
        stage.helper.assertTrue(stage.player.getY() > place.y + 11, "the player is only " + (stage.player.getY() - place.y) + " blocks up");
        live(stage, 6 * SECOND);
        stage.helper.assertTrue(isOver(stage) && stage.player.position().distanceTo(place) < 5, "the player lands " + stage.player.position().distanceTo(place) + " blocks away");
        stage.assertLost(ravager, 80, "the ravager");
        stage.assertLost(stage.player, 0, "the player");
    }

    private static void choirFightsAtItsOwnStrength(Stage stage) {
        var ravager = stage.spawn(EntityTypes.RAVAGER, 2, 2);
        perform(stage, Duet.CHOIR);
        var copies = around(stage, Ravager.class).stream().filter(one -> one != ravager).toList();
        stage.helper.assertValueEqual(copies.size(), 1, "reflections of the ravager");
        live(stage, 3 * SECOND);
        stage.helper.assertTrue(lost(ravager) >= 24, "the ravager lost only " + lost(ravager));
        float strong = lost(ravager);
        copies.getFirst().hurtServer(stage.helper.getLevel(), stage.player.damageSources().playerAttack(stage.player), 1_000);
        copies.getFirst().kill(stage.helper.getLevel());
        stage.helper.assertTrue(stage.dropped(Items.SADDLE) == 0, "the reflection drops a saddle");
        live(stage, 1);
        stage.helper.assertTrue(isOver(stage) && ravager.isAlive() && lost(ravager) == strong, "nobody is left to fight, but they go on");
    }

    /** Somebody has just given it a golden apple. */
    private static void choirHealsNoVillagerTwice(Stage stage) {
        var patient = stage.spawn(EntityTypes.ZOMBIE_VILLAGER, 2, 2);
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, patient.registryAccess());
        patient.saveWithoutId(saved);
        var tag = saved.buildResult();
        tag.putInt("ConversionTime", 5);
        patient.load(TagValueInput.create(ProblemReporter.DISCARDING, patient.registryAccess(), tag));
        stage.helper.assertTrue(patient.isConverting(), "the golden apple doesn't work");
        perform(stage, Duet.CHOIR);
        var copy = around(stage, ZombieVillager.class).stream().filter(one -> one != patient).findFirst().orElseThrow();
        live(stage, 10, copy);
        stage.helper.assertTrue(around(stage, Villager.class).isEmpty(), "a reflection turns into a villager");
    }

    private static void everywhereAtOnceStrikesAllOnce(Stage stage) {
        var ravagers = List.of(stage.spawn(EntityTypes.RAVAGER, 5, 5), stage.spawn(EntityTypes.RAVAGER, -5, 5), stage.spawn(EntityTypes.RAVAGER, 0, 2));
        perform(stage, Duet.EVERYWHERE_AT_ONCE);
        live(stage, 3 * SECOND);
        for (var ravager : ravagers) stage.helper.assertTrue(lost(ravager) > 10 && lost(ravager) == lost(ravagers.getFirst()), "one lost " + lost(ravager));
        stage.helper.assertTrue(isOver(stage), "it takes too long");
    }

    private static void marchersFollowAndForget(Stage stage) {
        var one = stage.spawn(EntityTypes.HUSK, 0, 0);
        one.setNoAi(false);
        // Monsters never go for a test player, who is always creative.
        var golem = stage.spawn(EntityTypes.IRON_GOLEM, 6, 6);
        one.setTarget(golem);
        perform(stage, Duet.MARCHING_BAND);
        for (int i = 0; i < 4 * SECOND; i++) {
            stage.player.setPos(stage.player.position().add(i < 40 ? -0.15 : 0, 0, 0));
            live(stage, 1, one);
        }
        double distance = one.distanceTo(stage.player);
        stage.helper.assertTrue(distance > 0.7 && distance < 3, "the husk is " + distance + " blocks behind");
        stage.assertLost(stage.player, 0, "the player");
        live(stage, 12 * SECOND);
        stage.helper.assertTrue(isOver(stage) && one.getTarget() == golem, "the husk has forgotten the golem");
    }

    private static void bossesDontMarch(Stage stage) {
        stage.spawn(EntityTypes.WARDEN, 3, 3);
        pair(stage, Duet.MARCHING_BAND, HAPPY);
        assertStarts(stage, false, "for a warden alone");
    }
}
