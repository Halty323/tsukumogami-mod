package io.github.halty323.tsukumogami.game.terror;

import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What a player sees where a light has gone out that Minecraft itself can't put out. These blocks are only pictures: the server never puts one
 * anywhere, and there's no way to get one.
 */
public final class BurntOut {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Tsukumogami.ID);

    static final DeferredBlock<Torch> TORCH = BLOCKS.registerBlock("burnt_out_torch", Torch::new, ofWood());
    static final DeferredBlock<WallTorch> WALL_TORCH = BLOCKS.registerBlock("burnt_out_wall_torch", WallTorch::new, ofWood());
    static final DeferredBlock<LanternBlock> LANTERN = BLOCKS.registerBlock("burnt_out_lantern", LanternBlock::new,
            properties -> properties.noLootTable().forceSolidOn().strength(3.5F).sound(BlockSoundSets.LANTERN).noOcclusion());

    private BurntOut() {}

    /** It breaks as fast as the real one, so nobody notices anything while they break it. */
    private static UnaryOperator<Properties> ofWood() {
        return properties -> properties.noLootTable().noCollision().instabreak().sound(BlockSoundSets.WOOD);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }

    static final class Torch extends TorchBlock {
        Torch(Properties properties) {
            super(ParticleTypes.SMOKE, properties);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
    }

    static final class WallTorch extends WallTorchBlock {
        WallTorch(Properties properties) {
            super(ParticleTypes.SMOKE, properties);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
    }
}
