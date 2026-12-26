package io.github.halty323.tsukumogami.game.kakuriyo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Food on a festival stall. Whoever eats it finds an empty bowl, looks away, and finds a full one. */
public final class Dish extends Block {
    /** They feed as well as the best things that somebody can cook at home. */
    public enum Meal implements StringRepresentable {
        NOODLES("noodles", 8, 0.6F, true),
        SKEWERS("skewers", 8, 0.8F, true),
        SWEETS("sweets", 4, 0.3F, false),
        DUMPLINGS("dumplings", 6, 0.6F, true),
        RICE_BALLS("rice_balls", 5, 0.6F, true),
        FISH("fish", 6, 0.8F, true);

        private final String name;
        private final int nutrition;
        private final float saturation;
        private final boolean steams;

        Meal(String name, int nutrition, float saturation, boolean steams) {
            this.name = name;
            this.nutrition = nutrition;
            this.saturation = saturation;
            this.steams = steams;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        private SoundEvent sound() {
            return this == NOODLES ? SoundEvents.GENERIC_DRINK.value() : SoundEvents.GENERIC_EAT.value();
        }
    }

    public static final EnumProperty<Meal> MEAL = EnumProperty.create("meal", Meal.class);
    /** Seconds without anybody looking at it. */
    static final int REFILL_SECONDS = 5;
    public static final IntegerProperty FULL_IN = IntegerProperty.create("full_in", 0, REFILL_SECONDS);
    private static final int SECOND = 20;
    private static final double FARTHEST_LOOK = 48;
    /** A little more than what is on the widest screens. */
    private static final double EDGE_OF_THE_EYE = Math.cos(Math.toRadians(65));
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 5, 13);

    Dish(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MEAL, Meal.NOODLES).setValue(FULL_IN, 0));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(FULL_IN) > 0) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            var meal = state.getValue(MEAL);
            player.getFoodData().eat(meal.nutrition, meal.saturation);
            server.playSound(null, pos, meal.sound(), SoundSource.PLAYERS, 0.6F, 0.9F + 0.2F * level.getRandom().nextFloat());
            level.gameEvent(player, GameEvent.EAT, pos);
            level.setBlock(pos, state.setValue(FULL_IN, REFILL_SECONDS), UPDATE_ALL);
            level.scheduleTick(pos, this, SECOND);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int left = state.getValue(FULL_IN);
        if (left == 0) return;
        left = isLookedAt(level, pos) ? REFILL_SECONDS : left - 1;
        if (left != state.getValue(FULL_IN)) level.setBlock(pos, state.setValue(FULL_IN, left), UPDATE_CLIENTS);
        if (left > 0) level.scheduleTick(pos, this, SECOND);
    }

    /** Also when something is in between, because that's harder to see than to say. */
    private static boolean isLookedAt(ServerLevel level, BlockPos pos) {
        var middle = Vec3.atCenterOf(pos);
        return level.players().stream().anyMatch(player -> {
            var there = middle.subtract(player.getEyePosition());
            return there.lengthSqr() < FARTHEST_LOOK * FARTHEST_LOOK && there.normalize().dot(player.getLookAngle()) > EDGE_OF_THE_EYE;
        });
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(FULL_IN) > 0 || !state.getValue(MEAL).steams || random.nextInt(7) != 0) return;
        level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.35 + 0.3 * random.nextDouble(), pos.getY() + 0.35, pos.getZ() + 0.35 + 0.3 * random.nextDouble(),
                0, 0.02 + 0.02 * random.nextDouble(), 0);
    }

    /** Builders get the next meal when they put it on top of another one. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var beside = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        return beside.is(this) ? beside.cycle(MEAL).setValue(FULL_IN, 0) : defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MEAL, FULL_IN);
    }
}
