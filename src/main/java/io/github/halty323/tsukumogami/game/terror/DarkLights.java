package io.github.halty323.tsukumogami.game.terror;

import io.github.halty323.tsukumogami.core.Follower;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/**
 * The lights that have gone out for one player. The world isn't touched: the player only gets told that there's another block. So whoever breaks or
 * uses one, or puts something there, gets the real thing, because Minecraft then sends the real block by itself.
 */
final class DarkLights {
    static final int REACH = 24;
    /** Lights on another floor are none of its business. */
    private static final int HEIGHT = 7;
    /** Farther away than this, nobody would hear how quietly it goes out. */
    private static final double HEARD = 9;
    private static final double IN_VIEW = Math.cos(80 * Mth.DEG_TO_RAD);

    private final ServerPlayer player;
    private final ServerLevel level;
    private final Set<BlockPos> out = new LinkedHashSet<>();

    DarkLights(ServerPlayer player) {
        this.player = player;
        level = player.level();
    }

    /** What the block looks like without its light, or empty when it can't go out. */
    static Optional<BlockState> withoutLight(BlockState state) {
        if (state.getLightEmission() == 0) return Optional.empty();
        if (state.getOptionalValue(BlockStateProperties.LIT).orElse(false)) {
            return Optional.of(state.setValue(BlockStateProperties.LIT, false)).filter(dark -> dark.getLightEmission() == 0);
        }
        // What stands in for these isn't the same block, so the player's game would forget what is inside.
        if (state.hasBlockEntity()) return Optional.empty();
        return switch (state.getBlock()) {
            case WallTorchBlock torch -> Optional.of(BurntOut.WALL_TORCH.get().withPropertiesOf(state));
            case TorchBlock torch -> Optional.of(BurntOut.TORCH.get().defaultBlockState());
            case LanternBlock lantern -> Optional.of(BurntOut.LANTERN.get().withPropertiesOf(state));
            default -> Optional.empty();
        };
    }

    /** Every light around the player that can go out. */
    static List<Follower.Light> around(ServerPlayer player) {
        var level = player.level();
        var here = player.blockPosition();
        var found = new ArrayList<Follower.Light>();
        Predicate<BlockState> canGoOut = state -> withoutLight(state).isPresent();
        for (int x = SectionPos.blockToSectionCoord(here.getX() - REACH); x <= SectionPos.blockToSectionCoord(here.getX() + REACH); x++) {
            for (int z = SectionPos.blockToSectionCoord(here.getZ() - REACH); z <= SectionPos.blockToSectionCoord(here.getZ() + REACH); z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (int y = Math.max(level.getMinSectionY(), SectionPos.blockToSectionCoord(here.getY() - HEIGHT));
                        y <= Math.min(level.getMaxSectionY(), SectionPos.blockToSectionCoord(here.getY() + HEIGHT)); y++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    // Most of them have no light at all, and know that without a look at every block.
                    if (!section.hasOnlyAir() && section.maybeHas(canGoOut)) collect(section, SectionPos.of(x, y, z), here, canGoOut, found);
                }
            }
        }
        return found;
    }

    private static void collect(LevelChunkSection section, SectionPos origin, BlockPos here, Predicate<BlockState> canGoOut, List<Follower.Light> found) {
        for (var offset : BlockPos.betweenClosed(0, 0, 0, 15, 15, 15)) {
            if (!canGoOut.test(section.getBlockState(offset.getX(), offset.getY(), offset.getZ()))) continue;
            var pos = origin.origin().offset(offset);
            if (Math.abs(pos.getY() - here.getY()) > HEIGHT || Math.hypot(pos.getX() - here.getX(), pos.getZ() - here.getZ()) > REACH) continue;
            found.add(new Follower.Light(pos.asLong(), pos.getX() + 0.5, pos.getZ() + 0.5));
        }
    }

    Set<BlockPos> out() {
        return out;
    }

    void goOut(BlockPos pos) {
        if (!level.isLoaded(pos)) return;
        withoutLight(level.getBlockState(pos)).ifPresent(dark -> {
            out.add(pos);
            player.connection.send(new ClientboundBlockUpdatePacket(pos, dark));
            hiss(Vec3.atCenterOf(pos));
        });
    }

    private void hiss(Vec3 light) {
        var ears = player.getEyePosition();
        double far = light.distanceTo(ears);
        var heard = ears.lerp(light, Math.min(1, HEARD / Math.max(0.1, far)));
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.CANDLE_EXTINGUISH), SoundSource.BLOCKS,
                heard.x, heard.y, heard.z, 1, 0.75F, player.getRandom().nextLong()));
        level.sendParticles(player, ParticleTypes.SMOKE, false, false, light.x, light.y + 0.2, light.z, 5, 0.05, 0.1, 0.05, 0.01);
    }

    /** The player sees again what is really there, whatever that is by now. */
    void comeBack(BlockPos pos) {
        if (!out.remove(pos)) return;
        // In another dimension there's another block at the same place.
        if (player.level() == level && level.isLoaded(pos)) player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
    }

    void allComeBack() {
        List.copyOf(out).forEach(this::comeBack);
    }

    /** Only those that the player isn't looking at. */
    void comeBackUnseen() {
        var view = Vec3.directionFromRotation(0, player.getYHeadRot());
        for (var pos : List.copyOf(out)) {
            var way = Vec3.atCenterOf(pos).subtract(player.getEyePosition()).horizontal().normalize();
            if (way.dot(view) < IN_VIEW) comeBack(pos);
        }
    }

    /** The nearest one that is still on. */
    Optional<BlockPos> lightNear(Vec3 place, double distance) {
        return around(player).stream().map(light -> BlockPos.of(light.pos())).filter(pos -> !out.contains(pos) && pos.closerToCenterThan(place, distance))
                .min(Comparator.comparingDouble(pos -> pos.distToCenterSqr(place)));
    }
}
