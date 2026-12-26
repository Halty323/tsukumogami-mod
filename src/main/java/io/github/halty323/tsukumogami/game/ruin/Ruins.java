package io.github.halty323.tsukumogami.game.ruin;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.RuinCompass;
import io.github.halty323.tsukumogami.game.book.Steps;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The abandoned farms, and what happens to players just by being there. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Ruins {
    public static final TagKey<Structure> TAG = TagKey.create(Registries.STRUCTURE, Tsukumogami.id("ruin"));
    private static final Identifier WELL = Tsukumogami.id("ruin/well");
    private static final Identifier WELL_SHAFT = Tsukumogami.id("ruin/well_shaft");
    /** Lanterns don't want to be here. */
    static final int WELL_RADIUS = 8;
    private static final int SECOND = 20;
    private static final long TICKS_BETWEEN_EXCUSES = 6_000;
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private Ruins() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SECOND != 0 || !player.isAlive() || player.isSpectator()) return;
        at(player.level(), player.blockPosition()).ifPresent(ruin -> {
            Steps.did(player, Step.FARM);
            RuinCompass.visit(player, ruin);
        });
        darken(player, isNearWell(player.level(), player.blockPosition()));
    }

    /** The ruin that somebody stands in. */
    public static Optional<StructureStart> at(ServerLevel level, BlockPos pos) {
        return Optional.ofNullable(level.structureManager().getStructureWithPieceAt(pos, TAG));
    }

    static boolean isNearWell(ServerLevel level, BlockPos pos) {
        return farmWithWellNear(level, pos).isPresent();
    }

    /** The way down in the well that somebody stands next to or is in. */
    public static Optional<BoundingBox> shaftNear(ServerLevel level, BlockPos pos) {
        return farmWithWellNear(level, pos).flatMap(farm -> farm.getPieces().stream().filter(piece -> isPart(piece, WELL_SHAFT)).findFirst())
                .map(StructurePiece::getBoundingBox);
    }

    private static Optional<StructureStart> farmWithWellNear(ServerLevel level, BlockPos pos) {
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var starts = level.structureManager().startsForStructure(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()),
                structure -> structures.wrapAsHolder(structure).is(TAG));
        for (var start : starts) for (var piece : start.getPieces()) if (isAtWell(piece, pos)) return Optional.of(start);
        return Optional.empty();
    }

    private static boolean isAtWell(StructurePiece piece, BlockPos pos) {
        return isPart(piece, WELL) && piece.getBoundingBox().getCenter().closerThan(pos, WELL_RADIUS + 1) || isPart(piece, WELL_SHAFT) && piece.getBoundingBox().isInside(pos);
    }

    private static boolean isPart(StructurePiece piece, Identifier template) {
        return piece instanceof PoolElementStructurePiece part && part.getElement() instanceof SinglePoolElement single && single.getTemplateLocation().equals(template);
    }

    /** Every lantern goes out here. Ask it why, and it will talk about something else. */
    static void darken(ServerPlayer player, boolean nearWell) {
        for (var stack : SpiritItems.carriedBy(player)) {
            var spirit = SpiritItems.spiritOf(stack).orElseThrow();
            if (spirit.kind() != SpiritKind.LANTERN || stack.has(ModComponents.WENT_OUT.get()) == nearWell) continue;
            if (!nearWell) {
                stack.remove(ModComponents.WENT_OUT.get());
                continue;
            }
            stack.set(ModComponents.WENT_OUT.get(), Unit.INSTANCE);
            long now = player.level().getGameTime();
            if (now - player.getData(ModAttachments.LAST_EXCUSE) < TICKS_BETWEEN_EXCUSES) continue;
            if (Speech.sayLine(player, spirit, LineUse.WENT_OUT, RNG)) player.setData(ModAttachments.LAST_EXCUSE, now);
        }
    }
}
