package io.github.halty323.tsukumogami.test;

import static io.github.halty323.tsukumogami.test.BenchTest.spiritGear;
import static io.github.halty323.tsukumogami.test.GameTests.withPlayer;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A free place high up in the air for a player and some blocks. The player stands north of {@code center} and looks at it. */
class Stage {
    static final int SIZE = 7;
    private static final int HEIGHT = 24;
    static final int SECOND = 20;
    /** Moods for level 1 and level 3. */
    static final int UPSET = -50;
    static final int HAPPY = 100;

    /** Every spirit is a new one. */
    private static int spirits;

    final GameTestHelper helper;
    final ServerPlayer player;
    final BlockPos center;

    Stage(GameTestHelper helper, ServerPlayer player) {
        this(helper, player, 30);
    }

    /** @param height a test that lasts longer than a tick needs its own, because the places of other tests are near */
    Stage(GameTestHelper helper, ServerPlayer player, int height) {
        this.helper = helper;
        this.player = player;
        this.center = helper.absolutePos(new BlockPos(0, height, 0));
        load();
    }

    /** Runs a test with a player who can be hurt, and sets the time back afterwards. */
    static Consumer<GameTestHelper> on(Consumer<Stage> test) {
        return withPlayer((helper, player) -> {
            var stage = new Stage(helper, player);
            long gameTime = helper.getLevel().getGameTime();
            stage.clear();
            // Players can't be hurt while they are still loading, and for 3 seconds after that.
            player.connection.markClientLoaded();
            player.setInvulnerableTime(0);
            player.getFoodData().setFoodLevel(10); // Well fed players heal by themselves.
            try {
                test.accept(stage);
            } finally {
                stage.setGameTime(gameTime);
                stage.clear();
            }
        });
    }

    /** The stage can reach into the next chunk. Nobody finds a monster there before that chunk is ready. */
    private void load() {
        loadAround(helper.getLevel(), center);
    }

    static void loadAround(ServerLevel level, BlockPos center) {
        ChunkPos.rangeClosed(ChunkPos.containing(center), 1).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
        while (level.getChunkSource().pollTask()) {}
    }

    void clear() {
        for (var pos : BlockPos.betweenClosed(center.offset(-SIZE, -4, -SIZE), center.offset(SIZE, HEIGHT, SIZE))) {
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        }
        helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(center).inflate(16), entity -> !(entity instanceof Player))
                .forEach(Entity::discard);
        player.setShiftKeyDown(false);
        lookFrom(new Vec3(0, 0, -2.5));
    }

    /** Looks at the middle of the center block. */
    void lookFrom(Vec3 offset) {
        player.setPos(Vec3.atCenterOf(center).add(offset).subtract(0, player.getEyeHeight(), 0));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(center));
    }

    void set(int x, int y, int z, Block block) {
        helper.getLevel().setBlock(center.offset(x, y, z), block.defaultBlockState(), 2 | 16);
    }

    Block get(int x, int y, int z) {
        return helper.getLevel().getBlockState(center.offset(x, y, z)).getBlock();
    }

    static Set<BlockPos> box(int x, int y, int z, int toX, int toY, int toZ) {
        var box = new HashSet<BlockPos>();
        BlockPos.betweenClosed(x, y, z, toX, toY, toZ).forEach(pos -> box.add(pos.immutable()));
        return box;
    }

    void fill(Set<BlockPos> box, Block block) {
        box.forEach(pos -> set(pos.getX(), pos.getY(), pos.getZ(), block));
    }

    /** Which blocks of the box are gone. */
    Set<BlockPos> gone(Set<BlockPos> box) {
        var gone = new HashSet<>(box);
        gone.removeIf(pos -> get(pos.getX(), pos.getY(), pos.getZ()) != Blocks.AIR);
        return gone;
    }

    void hold(ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    void breakCenter() {
        player.gameMode.destroyBlock(center);
    }

    /** Breaks the center block in the front of a wall, and returns what else is gone. */
    Set<BlockPos> breakWall(Block block) {
        var wall = box(-3, -3, 0, 3, 3, 3);
        fill(wall, block);
        breakCenter();
        return gone(wall);
    }

    /** Iron gear with a spirit that is awake. A grumpy one just does what the numbers say while the player is healthy. */
    static ItemStack talented(BodyType body, SpiritKind kind, int mood) {
        return talented(body, kind, mood, Temperament.GRUMPY, Quirk.LOVES_CHICKENS);
    }

    /** The same for a player who isn't healthy. A vain spirit is only better after a kill or an ore. */
    static ItemStack vain(BodyType body, SpiritKind kind, int mood) {
        return talented(body, kind, mood, Temperament.VAIN, Quirk.LOVES_CHICKENS);
    }

    static ItemStack talented(BodyType body, SpiritKind kind, int mood, Temperament temperament, Quirk quirk) {
        var gear = spiritGear(body, kind, ++spirits);
        SpiritItems.update(gear, spirit -> spirit.withMood(mood).withPersonality(temperament, quirk));
        return gear;
    }

    void wear(ItemStack armor) {
        player.setItemSlot(armor.get(DataComponents.EQUIPPABLE).slot(), armor);
    }

    void takeOff() {
        for (var slot : EquipmentSlot.values()) if (slot.isArmor()) player.setItemSlot(slot, ItemStack.EMPTY);
    }

    // Others

    /** On a floor, where the player can stand too. */
    <T extends LivingEntity> T spawn(EntityType<T> type, double x, double z) {
        fill(box(-SIZE, -1, -SIZE, SIZE, -1, SIZE), Blocks.SMOOTH_STONE);
        player.setPos(player.getX(), Math.max(center.getY(), player.getY()), player.getZ());
        var entity = helper.spawn(type, new BlockPos(0, 30, 0));
        entity.setPos(Vec3.atBottomCenterOf(center).add(x, 0, z));
        if (entity instanceof Mob mob) mob.setNoAi(true);
        return entity;
    }

    /** The first hit of a new swing. */
    void swing(LivingEntity target) {
        player.doTick();
        hit(target);
    }

    void hit(LivingEntity target) {
        target.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10);
    }

    static float lost(LivingEntity entity) {
        return entity.getMaxHealth() - entity.getHealth();
    }

    void assertLost(LivingEntity entity, float health, String who) {
        helper.assertTrue(Math.abs(lost(entity) - health) < 0.01F, who + " lost " + lost(entity) + " instead of " + health);
    }

    /** A full swing of the sword in the player's hand, with exactly this damage. */
    void strike(LivingEntity target, float damage) {
        live(SECOND);
        target.damageCooldownTime = 0;
        target.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), damage);
    }

    /** @return how much health a hit from this damage costs the player, who is healthy before and after it */
    float hurt(DamageSource source, float damage) {
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), source, damage);
        float lost = lost(player);
        player.setHealth(player.getMaxHealth());
        return lost;
    }

    float hurtBy(LivingEntity attacker, float damage) {
        return hurt(player.damageSources().mobAttack(attacker), damage);
    }

    /** What lies around. */
    int dropped(Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(8), drop -> drop.getItem().is(item)).stream()
                .mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    int experience() {
        return helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(center).inflate(8)).stream().mapToInt(ExperienceOrb::getValue).sum();
    }

    void pickUp() {
        helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(center).inflate(8), one -> one instanceof ItemEntity || one instanceof ExperienceOrb)
                .forEach(Entity::discard);
    }

    // Time

    void setGameTime(long time) {
        ((ServerLevelData) helper.getLevel().getLevelData()).setGameTime(time);
    }

    /** The player lives on for a while at the same place. The world around stands still. */
    void live(int ticks) {
        var place = player.position();
        for (int i = 0; i < ticks; i++) {
            setGameTime(helper.getLevel().getGameTime() + 1);
            player.doTick();
            player.setPos(place);
        }
    }
}
