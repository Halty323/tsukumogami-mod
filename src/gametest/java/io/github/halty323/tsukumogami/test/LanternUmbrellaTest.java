package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.EmaTest.chest;
import static io.github.halty323.tsukumogami.test.EmaTest.count;
import static io.github.halty323.tsukumogami.test.EmaTest.hang;
import static io.github.halty323.tsukumogami.test.EmaTest.say;
import static io.github.halty323.tsukumogami.test.EmaTest.work;
import static io.github.halty323.tsukumogami.test.PlaceTest.workplace;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** What lanterns and umbrellas do in a place. */
final class LanternUmbrellaTest {
    private static final Target EVERY_MONSTER = new Target.All("every_monster");
    private static final Target EVERY_PLANT = new Target.All("every_plant");

    private LanternUmbrellaTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("spirits.only_known_monsters_come", MachineStage.with(LanternUmbrellaTest::onlyKnownMonstersCome));
        tests.put("spirits.bosses_never_come", MachineStage.with(LanternUmbrellaTest::bossesNeverCome));
        tests.put("spirits.at_most_16_alive", MachineStage.with(LanternUmbrellaTest::atMost16Alive));
        tests.put("spirits.fox_leaves_pets_alone", MachineStage.with(LanternUmbrellaTest::foxLeavesPetsAlone));
        tests.put("spirits.plants_grow_faster", MachineStage.with(LanternUmbrellaTest::plantsGrowFaster));
        tests.put("spirits.harvest_plants_again", MachineStage.with(LanternUmbrellaTest::harvestPlantsAgain));
        tests.put("spirits.lightning_stays_outside", MachineStage.with(LanternUmbrellaTest::lightningStaysOutside));
    }

    static void floor(MachineStage stage) {
        for (var pos : BlockPos.betweenClosed(-4, -1, -4, 4, -1, 4)) stage.set(pos.getX(), pos.getY(), pos.getZ(), Blocks.STONE);
    }

    static void mood(YorishiroBlockEntity stand, int mood) {
        SpiritItems.update(stand.item(), spirit -> spirit.withMood(mood));
    }

    private static void set(MachineStage stage, int x, int y, int z, BlockState state) {
        stage.helper.getLevel().setBlock(stage.at(x, y, z), state, 2 | 16);
    }

    private static List<Mob> mobs(MachineStage stage) {
        return stage.helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(stage.center).inflate(5), LivingEntity::isAlive);
    }

    static <T extends Mob> T put(MachineStage stage, EntityType<T> type, int x, int y, int z) {
        var mob = type.create(stage.helper.getLevel(), EntitySpawnReason.COMMAND);
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(stage.at(x, y, z)));
        stage.helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** Seated by somebody who has met these. */
    private static YorishiroBlockEntity lantern(MachineStage stage, EntityType<?>... met) {
        floor(stage);
        for (var type : met) stage.player.awardStat(Stats.ENTITY_KILLED.get(type));
        return workplace(stage, SpiritKind.LANTERN);
    }

    private static void onlyKnownMonstersCome(MachineStage stage) {
        var stand = lantern(stage);
        var plaque = hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.LURE, EVERY_MONSTER));
        work(stage, stand, 400);
        stage.equal(mobs(stage).size(), 0, "monsters that nobody has met");
        stage.equal(plaque.problem().orElseThrow(), Problem.NOBODY_MET, "what the plaque says");

        stage.set(0, 0, 0, Blocks.AIR);
        stand = lantern(stage, EntityTypes.SKELETON, EntityTypes.CREEPER);
        plaque = hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.LURE, EVERY_MONSTER, new Condition.Fewer(6)));
        work(stage, stand, 1_600);
        stage.helper.assertTrue(plaque.problem().isEmpty(), "problem: " + plaque.problem());
        var here = mobs(stage);
        stage.equal(here.size(), 6, "monsters");
        for (var monster : here) {
            stage.helper.assertTrue(monster.is(EntityTypes.SKELETON) || monster.is(EntityTypes.CREEPER), "nobody has met this one: " + monster);
            for (var slot : EquipmentSlot.values()) stage.helper.assertTrue(monster.getItemBySlot(slot).isEmpty(), "it brought something");
            stage.helper.assertFalse(EventHooks.canEntityGrief(stage.helper.getLevel(), monster), "it breaks blocks");
        }
        // Only the ones on the plaque.
        here.forEach(Mob::discard);
        plaque.write(say(SpiritWork.LURE, new Target.Creature(Target.Creature.MONSTERS, "minecraft:creeper")));
        work(stage, stand, 800);
        stage.helper.assertTrue(!mobs(stage).isEmpty() && mobs(stage).stream().allMatch(monster -> monster.is(EntityTypes.CREEPER)), "others came, too");
    }

    private static void bossesNeverCome(MachineStage stage) {
        var stand = lantern(stage, EntityTypes.WITHER, EntityTypes.WARDEN, EntityTypes.ELDER_GUARDIAN, EntityTypes.ENDER_DRAGON, EntityTypes.EVOKER,
                EntityTypes.RAVAGER);
        var plaque = hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.LURE, EVERY_MONSTER));
        work(stage, stand, 600);
        // Not even with a plaque that somebody has made up.
        plaque.write(say(SpiritWork.LURE, new Target.Creature(Target.Creature.MONSTERS, "minecraft:warden")));
        work(stage, stand, 600);
        stage.equal(mobs(stage).size(), 0, "bosses");
    }

    private static void atMost16Alive(MachineStage stage) {
        var stand = lantern(stage, EntityTypes.CAVE_SPIDER);
        mood(stand, 100);
        hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.LURE, EVERY_MONSTER));
        // The first one comes at once, or after 2 seconds in a world that is younger than that.
        work(stage, stand, 41);
        mobs(stage).forEach(Mob::discard);
        work(stage, stand, 40);
        stage.equal(mobs(stage).size(), 1, "monsters after 2 more seconds");
        work(stage, stand, 1_200);
        stage.equal(mobs(stage).size(), 16, "monsters after a minute");
        // Those that have walked out of the rope still count.
        mobs(stage).forEach(monster -> monster.setPos(monster.position().add(0, 12, 0)));
        work(stage, stand, 400);
        stage.equal(mobs(stage).size(), 0, "monsters while 16 stand outside");
        stage.helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(stage.center).inflate(20)).forEach(Mob::discard);
        work(stage, stand, 100);
        stage.helper.assertFalse(mobs(stage).isEmpty(), "nobody comes anymore");
        // Nobody comes while nobody is there.
        mobs(stage).forEach(Mob::discard);
        stage.player.setPos(stage.player.position().add(100, 0, 0));
        work(stage, stand, 200);
        stage.equal(mobs(stage).size(), 0, "monsters without a player");
    }

    private static void foxLeavesPetsAlone(MachineStage stage) {
        var stand = lantern(stage);
        Wolf wolf = put(stage, EntityTypes.WOLF, 2, 0, 0);
        wolf.tame(stage.player);
        var friend = put(stage, EntityTypes.ZOMBIE, 2, 0, 2);
        friend.setCustomName(Component.literal("Bob"));
        var villager = put(stage, EntityTypes.VILLAGER, 0, 0, 2);
        var cow = put(stage, EntityTypes.COW, -2, 0, 2);
        var enemy = put(stage, EntityTypes.HUSK, -2, 0, 0);
        var other = put(stage, EntityTypes.ZOMBIE, 3, 0, -3);
        hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.BITE, EVERY_MONSTER));
        work(stage, stand, 400);
        for (var dear : List.of(wolf, friend, villager, cow)) stage.equal(dear.getHealth(), dear.getMaxHealth(), dear.getName().getString());
        stage.helper.assertTrue(!enemy.isAlive() && !other.isAlive(), "the fox isn't hungry");
        stage.equal(stage.helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(stage.center).inflate(8)).size(), 0, "experience");
        stage.helper.assertTrue(stage.dropped(Items.ROTTEN_FLESH) < 5, "too much rotten flesh");
    }

    private static void plantCanes(MachineStage stage) {
        for (int i = 0; i < 25; i++) stage.set(i % 5, 1, i < 5 ? -1 : i / 5, Blocks.SUGAR_CANE);
    }

    private static int caneAges(MachineStage stage) {
        int all = 0;
        for (int i = 0; i < 25; i++) all += stage.helper.getLevel().getBlockState(stage.at(i % 5, 1, i < 5 ? -1 : i / 5)).getValue(SugarCaneBlock.AGE);
        return all;
    }

    private static void plantsGrowFaster(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.UMBRELLA);
        // A cane counts how often it could have grown.
        plantCanes(stage);
        stage.set(-2, 0, 0, Blocks.FARMLAND);
        Cow calf = put(stage, EntityTypes.COW, -3, 0, -3);
        calf.setAge(-3_000);
        Cow locked = put(stage, EntityTypes.COW, -3, 0, 3);
        locked.setAge(-3_000);
        locked.setAgeLocked(true);
        work(stage, stand, 100);
        stage.equal(caneAges(stage), 0, "growth without rain");
        hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.RAIN, EVERY_PLANT));
        work(stage, stand, 2_000);
        int normal = caneAges(stage);
        // Minecraft picks 3 of 4,096 blocks per tick. The rain of a calm spirit adds three times as many, so that's 110 on average.
        stage.helper.assertTrue(normal > 70 && normal < 150, "growth in a calm mood: " + normal);
        stage.equal(stage.helper.getLevel().getBlockState(stage.at(-2, 0, 0)).getValue(FarmlandBlock.MOISTURE), 7, "moisture");
        stage.helper.assertFalse(calf.isBaby(), "still a calf");
        stage.helper.assertTrue(locked.isBaby(), "it wasn't supposed to grow");
        stage.equal(stand.rain().size(), 1, "clouds");

        plantCanes(stage);
        mood(stand, 100);
        // Twice the same doesn't help.
        stage.set(-4, 0, -4, Blocks.STONE);
        hang(stage, -4, 0, -4, Direction.UP, say(SpiritWork.RAIN, EVERY_PLANT));
        work(stage, stand, 1_600);
        int fast = caneAges(stage);
        stage.helper.assertTrue(fast > 105 && fast < 190, "growth in the best mood: " + fast);
        // Without the spirit it stops.
        stand.giveSpiritTo(stage.player);
        work(stage, stand, 40);
        stage.equal(stand.rain().size(), 0, "clouds without an umbrella");
    }

    private static BlockState crop(CropBlock block, int age) {
        return block.getStateForAge(age);
    }

    private static Target plants(Item... items) {
        return new Target.These("these_plants", Field.Row.CROPS, List.of(items).stream().map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).toList());
    }

    private static void harvestPlantsAgain(MachineStage stage) {
        var level = stage.helper.getLevel();
        var stand = workplace(stage, SpiritKind.UMBRELLA);
        mood(stand, 100);
        var chest = chest(stage, 4, 0, 4);
        for (int x = -4; x < 1; x++) stage.set(x, 0, -4, Blocks.FARMLAND);
        for (int x = -4; x < -1; x++) set(stage, x, 1, -4, crop((CropBlock) Blocks.WHEAT, 7));
        set(stage, -1, 1, -4, crop((CropBlock) Blocks.WHEAT, 5));
        set(stage, 0, 1, -4, crop((CropBlock) Blocks.CARROTS, 7));
        for (int y = 0; y < 3; y++) stage.set(3, y, 0, Blocks.SUGAR_CANE);
        for (int y = 0; y < 3; y++) stage.set(-3, y, 0, y == 2 ? Blocks.KELP : Blocks.KELP_PLANT);
        set(stage, -3, 0, 3, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        stage.set(1, 0, 3, Blocks.PUMPKIN);
        set(stage, 2, 0, 3, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.WEST));
        stage.set(-1, 0, 3, Blocks.PUMPKIN);
        var plaque = hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.HARVEST, plants(Items.WHEAT_SEEDS), new Condition.Fewer(2)));
        work(stage, stand, 200);
        stage.equal(count(chest, Items.WHEAT), 2, "wheat, when two are enough");
        plaque.write(say(SpiritWork.HARVEST, EVERY_PLANT));
        work(stage, stand, 600);
        stage.equal(count(chest, Items.WHEAT), 3, "wheat");
        for (int x = -4; x < -1; x++) stage.equal(level.getBlockState(stage.at(x, 1, -4)), crop((CropBlock) Blocks.WHEAT, 0), "wheat field");
        stage.equal(level.getBlockState(stage.at(-1, 1, -4)), crop((CropBlock) Blocks.WHEAT, 5), "wheat that wasn't ripe");
        stage.equal(level.getBlockState(stage.at(0, 1, -4)), crop((CropBlock) Blocks.CARROTS, 0), "carrots");
        stage.helper.assertTrue(count(chest, Items.CARROT) >= 1 && count(chest, Items.CARROT) <= 4, "carrots: " + count(chest, Items.CARROT));
        stage.equal(count(chest, Items.SUGAR_CANE) + "," + stage.get(3, 0, 0).equals(Blocks.SUGAR_CANE), "2,true", "sugar cane");
        stage.equal(count(chest, Items.KELP), 2, "kelp");
        stage.helper.assertTrue(count(chest, Items.SWEET_BERRIES) >= 2, "berries: " + count(chest, Items.SWEET_BERRIES));
        stage.equal(level.getBlockState(stage.at(-3, 0, 3)).getValue(SweetBerryBushBlock.AGE), 1, "age of the bush");
        stage.equal(count(chest, Items.PUMPKIN), 1, "pumpkins");
        stage.helper.assertTrue(stage.get(-1, 0, 3) == Blocks.PUMPKIN, "somebody has put that pumpkin there");
        for (var item : List.of(Items.WHEAT, Items.WHEAT_SEEDS, Items.CARROT, Items.SUGAR_CANE, Items.KELP, Items.SWEET_BERRIES, Items.PUMPKIN)) {
            stage.equal(stage.dropped(item), 0, item + " on the ground");
        }
        // Nothing is harvested that would have to lie around.
        for (int slot = 0; slot < 27; slot++) chest.setItem(slot, new ItemStack(Items.STICK, 64));
        set(stage, -4, 1, -4, crop((CropBlock) Blocks.WHEAT, 7));
        work(stage, stand, 300);
        stage.equal(level.getBlockState(stage.at(-4, 1, -4)), crop((CropBlock) Blocks.WHEAT, 7), "wheat without room for it");
    }

    private static boolean strikes(MachineStage stage, int x, int y, int z, boolean isCalled) {
        var bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, stage.helper.getLevel());
        bolt.setPos(Vec3.atBottomCenterOf(stage.at(x, y, z)));
        bolt.setVisualOnly(true);
        if (isCalled) bolt.setCause(stage.player);
        boolean strikes = stage.helper.getLevel().addFreshEntity(bolt);
        bolt.discard();
        return strikes;
    }

    private static void lightningStaysOutside(MachineStage stage) {
        var stand = workplace(stage, SpiritKind.UMBRELLA);
        hang(stage, 0, 0, 0, Direction.UP, say(SpiritWork.RAIN, EVERY_PLANT));
        stage.helper.assertTrue(strikes(stage, 2, 3, 2, false), "no lightning anywhere");
        work(stage, stand, 40);
        stage.helper.assertFalse(strikes(stage, 2, 3, 2, false), "lightning inside");
        stage.helper.assertFalse(strikes(stage, 2, 9, 2, false), "lightning on the roof");
        stage.helper.assertTrue(strikes(stage, 2, 3, 2, true), "lightning that the player has called");
        stage.helper.assertTrue(strikes(stage, 6, 3, 2, false), "lightning beside it");
        stage.equal(stand.rope().orElseThrow(), stand.rain().getFirst(), "where it rains");
        stage.helper.assertTrue(stage.get(0, 1, 0) == MachineItems.EMA.get(), "no plaque");
    }
}
