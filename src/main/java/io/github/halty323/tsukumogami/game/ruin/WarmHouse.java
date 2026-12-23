package io.github.halty323.tsukumogami.game.ruin;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/**
 * A house in the mountains where the fire burns and nobody is at home. Whoever finds it may take one thing, and it brings
 * luck. In Japan it's called <a href="https://en.wikipedia.org/wiki/Mayoiga">mayoiga</a>.
 */
final class WarmHouse {
    static final Identifier TEMPLATE = Tsukumogami.id("ruin/warm_house");
    /** What goes out, and what is eaten by whoever lives here. */
    private static final List<Block> CHANGED = List.of(Blocks.CAMPFIRE, Blocks.CANDLE, Blocks.LANTERN, Blocks.CAKE);
    private static final int TICKS_UNTIL_THE_BOOK_DARES = 100;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private WarmHouse() {}

    /** Only changes what came with the house and is still the same. */
    static void goDark(ServerPlayer player, House house) {
        var level = player.level();
        var template = level.getServer().getStructureTemplateManager().get(TEMPLATE);
        if (template.isEmpty()) return;
        var settings = new StructurePlaceSettings().setRotation(house.rotation());
        for (var block : CHANGED) {
            for (var before : template.get().filterBlocks(house.origin(), settings, block)) {
                if (level.getBlockState(before.pos()).equals(before.state())) goOut(level, before.pos(), before.state());
            }
        }
        for (var marker : template.get().filterBlocks(house.origin(), settings, RuinBlocks.RELIC_MARKER.get())) vanish(level, marker.pos(), house);
        level.playSound(null, player.blockPosition(), SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.6F);
        level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 0.5F);
        LivingBook.carriedBy(player).flatMap(SpiritItems::spiritOf)
                .ifPresent(book -> Speech.linesFor(player, SpiritKind.BOOK).pick(LineUse.BOOK_WARM_HOUSE, book, RNG)
                        .ifPresent(text -> Speech.sayLater(player, book, text, TICKS_UNTIL_THE_BOOK_DARES)));
    }

    private static void goOut(ServerLevel level, BlockPos pos, BlockState state) {
        boolean canGoOut = state.hasProperty(BlockStateProperties.LIT);
        level.setBlock(pos, canGoOut ? state.setValue(BlockStateProperties.LIT, false) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        smoke(level, pos);
    }

    private static void vanish(ServerLevel level, BlockPos pos, House house) {
        if (!(level.getBlockEntity(pos) instanceof RelicSpotBlockEntity spot) || spot.house().filter(house::equals).isEmpty()) return;
        spot.clear();
        smoke(level, pos);
    }

    private static void smoke(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.15, 0.15, 0.15, 0.01);
    }
}
