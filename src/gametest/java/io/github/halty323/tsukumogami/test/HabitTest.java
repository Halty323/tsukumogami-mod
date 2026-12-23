package io.github.halty323.tsukumogami.test;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Habit;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Temperament;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Checks what the quirks of spirits do for the player. */
final class HabitTest {
    private HabitTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("chickens_follow", Stage.on(HabitTest::chickensFollow));
        tests.put("every_hundredth_pays", Stage.on(HabitTest::everyHundredthPays));
        tests.put("creepers_keep_away", Stage.on(HabitTest::creepersKeepAway));
        tests.put("same_habit_does_not_add_up", Stage.on(HabitTest::sameHabitDoesNotAddUp));
        tests.put("meals_fill_up_more", Stage.on(HabitTest::mealsFillUpMore));
        tests.put("gold_flies_to_the_player", Stage.on(HabitTest::goldFliesToThePlayer));
    }

    private static ItemStack with(BodyType body, Quirk quirk) {
        return Stage.talented(body, SpiritKind.LANTERN, Stage.UPSET, Temperament.GRUMPY, quirk);
    }

    private static void chickensFollow(Stage stage) {
        var chicken = stage.spawn(EntityTypes.CHICKEN, 5, 0);
        chicken.setNoAi(false);
        chicken.setOnGround(true);
        stage.live(Stage.SECOND);
        stage.helper.assertTrue(chicken.getNavigation().isDone(), "A chicken follows somebody without a spirit");
        stage.hold(with(BodyType.PICKAXE, Quirk.LOVES_CHICKENS));
        stage.live(Stage.SECOND);
        var goal = chicken.getNavigation().getTargetPos();
        stage.helper.assertTrue(goal != null && goal.closerToCenterThan(stage.player.position(), 2.5), "The chicken goes to " + goal);
    }

    private static void everyHundredthPays(Stage stage) {
        stage.hold(with(BodyType.PICKAXE, Quirk.COUNTS_EVERYTHING));
        for (int i = 1; i <= Habit.COUNTS_TO; i++) {
            stage.helper.assertValueEqual(stage.player.totalExperience, 0, "experience before block " + i);
            stage.set(0, 0, 0, Blocks.STONE);
            stage.breakCenter();
        }
        stage.helper.assertValueEqual(stage.player.totalExperience, Habit.EXPERIENCE_FOR_COUNTING, "experience for a hundred blocks");
    }

    private static void creepersKeepAway(Stage stage) {
        var creeper = stage.spawn(EntityTypes.CREEPER, 3, 0);
        var zombie = stage.spawn(EntityTypes.ZOMBIE, 0, 3);
        stage.helper.assertTrue(mayHunt(creeper, stage), "A creeper should hunt somebody without a cat");
        stage.wear(with(BodyType.BOOTS, Quirk.THINKS_ITS_A_CAT));
        stage.helper.assertFalse(mayHunt(creeper, stage), "The creeper hunts a cat");
        stage.helper.assertTrue(mayHunt(zombie, stage), "Zombies aren't afraid of cats");
        creeper.setNoAi(false);
        creeper.setOnGround(true);
        // It looks for a random place, and not every try finds one.
        boolean runsAway = IntStream.range(0, 100).anyMatch(i -> creeper.goalSelector.getAvailableGoals().stream()
                .filter(goal -> goal.getGoal() instanceof AvoidEntityGoal<?>).anyMatch(WrappedGoal::canUse));
        stage.helper.assertTrue(runsAway, "The creeper doesn't run away");
    }

    /** Players in game tests count as creative, so monsters never keep them as a target. */
    private static boolean mayHunt(Mob monster, Stage stage) {
        return !CommonHooks.onLivingChangeTarget(monster, stage.player, LivingChangeTargetEvent.LivingTargetType.MOB_TARGET).isCanceled();
    }

    private static void sameHabitDoesNotAddUp(Stage stage) {
        stage.hold(with(BodyType.PICKAXE, Quirk.HOARDS_SHINY_THINGS));
        stage.live(1);
        stage.helper.assertValueEqual(stage.player.getLuck(), 1F, "luck with one spirit");
        stage.wear(with(BodyType.HELMET, Quirk.HOARDS_SHINY_THINGS));
        stage.wear(with(BodyType.BOOTS, Quirk.HOARDS_SHINY_THINGS));
        stage.live(1);
        stage.helper.assertValueEqual(stage.player.getLuck(), 1F, "luck with three spirits");
        stage.hold(ItemStack.EMPTY);
        stage.takeOff();
        stage.live(1);
        stage.helper.assertValueEqual(stage.player.getLuck(), 0F, "luck without them");
    }

    private static void mealsFillUpMore(Stage stage) {
        stage.wear(with(BodyType.HELMET, Quirk.EATS_EVERYTHING));
        stage.player.getFoodData().setFoodLevel(5);
        stage.hold(new ItemStack(Items.APPLE));
        stage.player.startUsingItem(InteractionHand.MAIN_HAND);
        stage.live(2 * Stage.SECOND);
        stage.helper.assertValueEqual(stage.player.getFoodData().getFoodLevel(), 5 + 4 + Habit.EXTRA_FOOD, "food after an apple");
    }

    private static void goldFliesToThePlayer(Stage stage) {
        stage.hold(with(BodyType.PICKAXE, Quirk.HOARDS_SHINY_THINGS));
        var level = stage.helper.getLevel();
        var gold = new ItemEntity(level, stage.player.getX() + 6, stage.player.getY(), stage.player.getZ(), new ItemStack(Items.GOLD_INGOT), 0, 0, 0);
        var dirt = new ItemEntity(level, stage.player.getX() + 6, stage.player.getY(), stage.player.getZ(), new ItemStack(Items.DIRT), 0, 0, 0);
        level.addFreshEntity(gold);
        level.addFreshEntity(dirt);
        stage.live(1);
        stage.helper.assertTrue(gold.getDeltaMovement().x < 0, "The gold stays where it is");
        stage.helper.assertTrue(dirt.getDeltaMovement().x == 0, "Dirt isn't shiny");
    }
}
