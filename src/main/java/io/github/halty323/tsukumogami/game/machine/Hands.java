package io.github.halty323.tsukumogami.game.machine;

import com.mojang.authlib.GameProfile;
import io.github.halty323.tsukumogami.Tsukumogami;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jspecify.annotations.Nullable;

/**
 * Does with blocks what a player would do. Everything goes through a player that isn't really there, with the id of the spirit's owner, so other
 * mods can protect their land against it.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class Hands {
    private static final UUID NOBODY = UUID.nameUUIDFromBytes("tsukumogami:paper_people".getBytes(StandardCharsets.UTF_8));
    private static final String NAME = "[Paper People]";
    private static final List<ItemStack> NO_ITEMS = List.of();
    /** From its eyes to the middle of the block. */
    private static final double DISTANCE = 1.2;

    /** Where the drops go while a paper person breaks something. */
    private static @Nullable List<ItemStack> collected;

    private final ServerLevel level;

    /**
     * @param isGood   whether something has happened
     * @param leftover everything that it has in its hands now
     */
    record Result(boolean isGood, List<ItemStack> leftover) {
        static final Result NOTHING = new Result(false, NO_ITEMS);
    }

    Hands(ServerLevel level) {
        this.level = level;
    }

    private FakePlayer player(@Nullable UUID owner, BlockPos pos, Direction looks, ItemStack held) {
        var player = FakePlayerFactory.get(level, new GameProfile(owner == null ? NOBODY : owner, NAME));
        if (player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        var eyes = Vec3.atCenterOf(pos).subtract(Vec3.atLowerCornerOf(looks.getUnitVec3i()).scale(DISTANCE));
        player.snapTo(eyes.x, eyes.y - player.getEyeHeight(), eyes.z, looks.getAxis().isVertical() ? 0 : looks.toYRot(),
                looks == Direction.DOWN ? 90 : looks == Direction.UP ? -90 : 0);
        player.setOnGround(true);
        return player;
    }

    /** Everything that it holds. Afterwards it holds nothing. */
    private static List<ItemStack> empty(FakePlayer player) {
        var left = new ArrayList<ItemStack>();
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!inventory.getItem(slot).isEmpty()) left.add(inventory.getItem(slot).copy());
        }
        inventory.clearContent();
        return left;
    }

    // Breaking

    /** The one that suits the block best. Nothing is made of netherite here. */
    static ItemStack toolFor(BlockState state) {
        return Stream.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE).map(ItemStack::new)
                .max(Comparator.comparingDouble((ItemStack tool) -> tool.isCorrectToolForDrops(state) ? 1_000 + tool.getDestroySpeed(state)
                        : tool.getDestroySpeed(state))).orElseThrow();
    }

    boolean mayTouch(@Nullable UUID owner, BlockPos pos) {
        return level.isLoaded(pos) && level.mayInteract(player(owner, pos, Direction.DOWN, ItemStack.EMPTY), pos);
    }

    /** Whether the owner could open a chest or a machine. Mods that protect land refuse the click. */
    boolean mayOpen(@Nullable UUID owner, BlockPos pos) {
        if (!mayTouch(owner, pos)) return false;
        var click = CommonHooks.onRightClickBlock(player(owner, pos, Direction.DOWN, ItemStack.EMPTY), InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
        return !click.isCanceled() && !click.getUseBlock().isFalse();
    }

    /** @return what comes out of it */
    Result breakBlock(@Nullable UUID owner, BlockPos pos, Direction looks) {
        if (!mayTouch(owner, pos)) return Result.NOTHING;
        var player = player(owner, pos, looks, toolFor(level.getBlockState(pos)));
        var drops = new ArrayList<ItemStack>();
        collected = drops;
        try {
            boolean isGood = player.gameMode.destroyBlock(pos);
            return new Result(isGood, drops);
        } finally {
            collected = null;
            player.getInventory().clearContent();
        }
    }

    /** For plants that stay, but younger. @return what comes out of it */
    Result replaceBlock(@Nullable UUID owner, BlockPos pos, BlockState after) {
        if (!mayTouch(owner, pos)) return Result.NOTHING;
        var state = level.getBlockState(pos);
        var player = player(owner, pos, Direction.DOWN, toolFor(state));
        var drops = new ArrayList<ItemStack>();
        collected = drops;
        try {
            if (CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, player, pos, state).isCanceled()) return Result.NOTHING;
            Block.dropResources(state, level, pos, null, player, player.getMainHandItem());
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
            return new Result(level.setBlockAndUpdate(pos, after), drops);
        } finally {
            collected = null;
            player.getInventory().clearContent();
        }
    }

    /** Late, so that other mods have already changed what comes out. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(BlockDropsEvent event) {
        if (collected == null || !(event.getBreaker() instanceof FakePlayer)) return;
        for (var drop : event.getDrops()) collected.add(drop.getItem().copy());
        event.getDrops().clear();
        event.setDroppedExperience(0);
    }

    // Placing and using

    Result placeBlock(@Nullable UUID owner, BlockPos pos, Direction looks, ItemStack held) {
        if (!mayTouch(owner, pos)) return new Result(false, List.of(held));
        var player = player(owner, pos, looks, held);
        var result = player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), looks.getOpposite(), pos, false));
        return new Result(result.consumesAction(), empty(player));
    }

    /**
     * On whatever is there: an animal, the block, or the ground below it. Or just into the air, for buckets.
     *
     * @param isTaboo what it never touches
     */
    Result use(@Nullable UUID owner, BlockPos pos, Direction looks, ItemStack held, Predicate<BlockPos> isTaboo) {
        if (!mayTouch(owner, pos)) return new Result(false, List.of(held));
        var player = player(owner, pos, looks, held);
        boolean isGood = useOnCreatures(player, pos) || useOnBlocks(player, pos, looks, isTaboo) || !held.isEmpty()
                && player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND).consumesAction();
        player.stopUsingItem();
        return new Result(isGood, empty(player));
    }

    private boolean useOnCreatures(FakePlayer player, BlockPos pos) {
        for (var creature : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), LivingEntity::isAlive)) {
            if (creature instanceof Player || creature instanceof AbstractVillager) continue;
            if (player.interactOn(creature, InteractionHand.MAIN_HAND, creature.position()).consumesAction()) return true;
        }
        return false;
    }

    private boolean useOnBlocks(FakePlayer player, BlockPos pos, Direction looks, Predicate<BlockPos> isTaboo) {
        var state = level.getBlockState(pos);
        if (!state.isAir() && !isTaboo.test(pos) && useOn(player, pos, looks.getOpposite())) return true;
        var below = pos.below();
        return state.canBeReplaced() && !level.getBlockState(below).canBeReplaced() && !isTaboo.test(below) && useOn(player, below, Direction.UP);
    }

    private boolean useOn(FakePlayer player, BlockPos pos, Direction side) {
        var at = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.5));
        return player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at, side, pos, false))
                .consumesAction();
    }
}
