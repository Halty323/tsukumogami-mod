package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.BlocksNearby;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Gives a tatara more air when somebody lands on it, or when a redstone signal comes. */
public final class Bellows extends Block {
    /** Where its handle is. The air comes out at the other end. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** For a moment after each step. */
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final double SHORTEST_FALL = 0.5;
    private static final int TICKS_TO_RISE = 12;
    /** From one bellows to the core of the tatara. */
    private static final int DISTANCE = 4;
    private static final VoxelShape FULL_OF_AIR = Block.box(0, 0, 0, 16, 12, 16);
    private static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 7, 16);
    /** Feet sink into the leather. It stays the same, so that nobody gets stuck when it rises. */
    private static final VoxelShape SOLID = Block.box(0, 0, 0, 16, 9, 16);

    Bellows(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PRESSED, false).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PRESSED, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** It's soft, so nobody gets hurt. */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {
        if (distance >= SHORTEST_FALL) press(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean moved) {
        boolean powered = level.hasNeighborSignal(pos);
        if (level.isClientSide() || powered == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, powered), UPDATE_CLIENTS);
        if (powered) press(level, pos);
    }

    /** One step on it. Without a tatara it only blows some dust around. */
    public static void press(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(level instanceof ServerLevel serverLevel) || !(state.getBlock() instanceof Bellows)) return;
        level.setBlock(pos, state.setValue(PRESSED, true), UPDATE_CLIENTS);
        level.scheduleTick(pos, state.getBlock(), TICKS_TO_RISE);
        level.playSound(null, pos, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.BLOCKS, 0.4F, 0.7F + level.getRandom().nextFloat() * 0.2F);
        var nozzle = Vec3.atCenterOf(pos).relative(state.getValue(FACING).getOpposite(), 0.5);
        serverLevel.sendParticles(ParticleTypes.POOF, nozzle.x(), nozzle.y() - 0.2, nozzle.z(), 3, 0.1, 0.05, 0.1, 0.02);
        BlocksNearby.of(TataraBlockEntity.class, level, pos, DISTANCE)
                .filter(tatara -> tatara.machine().containsKey(pos) && tatara.isComplete())
                .findFirst().ifPresent(TataraBlockEntity::blow);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PRESSED)) level.setBlock(pos, state.setValue(PRESSED, false), UPDATE_CLIENTS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PRESSED) ? FLAT : FULL_OF_AIR;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SOLID;
    }
}
