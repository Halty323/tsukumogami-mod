package io.github.halty323.tsukumogami.test;

import com.mojang.datafixers.util.Pair;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.Place;
import io.github.halty323.tsukumogami.core.RuinWay;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.RuinCompass;
import io.github.halty323.tsukumogami.game.ruin.RelicSpot;
import io.github.halty323.tsukumogami.game.ruin.RelicSpotBlockEntity;
import io.github.halty323.tsukumogami.game.ruin.Ruins;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Relics that wait in a ruin, and the book's way there. */
final class RelicSpotTest {
    private RelicSpotTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("taking_the_relic_gives_one_spirit", Stage.on(RelicSpotTest::takingTheRelicGivesOneSpirit));
        tests.put("two_players_cannot_both_take_it", Stage.on(RelicSpotTest::twoPlayersCannotBothTakeIt));
        tests.put("found_spirit_remembers_its_ruin", Stage.on(RelicSpotTest::foundSpiritRemembersItsRuin));
        tests.put("relic_cannot_be_broken", Stage.on(RelicSpotTest::relicCannotBeBroken));
        tests.put("umbrella_hops_when_nobody_looks", Stage.on(RelicSpotTest::umbrellaHopsWhenNobodyLooks));
        tests.put("sandals_turn_around_once", Stage.on(RelicSpotTest::sandalsTurnAroundOnce));
        tests.put("lantern_lights_up_for_visitors", Stage.on(RelicSpotTest::lanternLightsUpForVisitors));
        tests.put("lantern_goes_out_at_the_well", Stage.on(RelicSpotTest::lanternGoesOutAtTheWell));
        tests.put("compass_forgets_visited_ruins", Stage.on(RelicSpotTest::compassForgetsVisitedRuins));
        tests.put("no_ruin_is_said_plainly", Stage.on(RelicSpotTest::noRuinIsSaidPlainly));
        tests.put("search_runs_only_once", Stage.on(RelicSpotTest::searchRunsOnlyOnce));
    }

    static RelicSpotBlockEntity put(Stage stage, BlockPos pos, SpiritKind kind) {
        var level = stage.helper.getLevel();
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level),
                "setblock %d %d %d tsukumogami:relic_spot[facing=north]{kind:\"%s\"}".formatted(pos.getX(), pos.getY(), pos.getZ(), kind.name().toLowerCase(Locale.ROOT)));
        var spot = (RelicSpotBlockEntity) level.getBlockEntity(pos);
        RuinTest.tick(level, spot);
        return spot;
    }

    static void use(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static long spirits(ServerPlayer player) {
        return SpiritItems.carriedBy(player).size();
    }

    private static void takingTheRelicGivesOneSpirit(Stage stage) {
        for (var kind : SpiritKind.relics()) {
            stage.player.getInventory().clearContent();
            put(stage, stage.center, kind);
            use(stage.player, stage.center);
            stage.helper.assertValueEqual(spirits(stage.player), 1L, "spirits after taking a " + kind);
            var spirit = SpiritItems.spiritOf(stage.player.getMainHandItem());
            stage.helper.assertTrue(spirit.filter(one -> one.kind() == kind).isPresent(), "It isn't a " + kind + ": " + spirit);
            stage.helper.assertTrue(stage.get(0, 0, 0) == Blocks.AIR, "The place is still there");
        }
    }

    private static void twoPlayersCannotBothTakeIt(Stage stage) {
        put(stage, stage.center, SpiritKind.LUTE);
        @SuppressWarnings("removal")
        var other = stage.helper.makeMockServerPlayerInLevel();
        try {
            other.getInventory().clearContent();
            other.setPos(stage.player.position());
            var state = stage.helper.getLevel().getBlockState(stage.center);
            var hit = new BlockHitResult(Vec3.atCenterOf(stage.center), Direction.UP, stage.center, false);
            state.useWithoutItem(stage.helper.getLevel(), stage.player, hit);
            state.useWithoutItem(stage.helper.getLevel(), other, hit);
            stage.helper.assertValueEqual(spirits(stage.player) + spirits(other), 1L, "spirits of both players");
        } finally {
            stage.helper.getLevel().getServer().getPlayerList().remove(other);
        }
    }

    private static void foundSpiritRemembersItsRuin(Stage stage) {
        put(stage, stage.center, SpiritKind.SANDALS);
        use(stage.player, stage.center);
        var memories = SpiritItems.spiritOf(stage.player.getMainHandItem()).orElseThrow().memories();
        stage.helper.assertValueEqual(memories.size(), 1, "memories");
        stage.helper.assertValueEqual(memories.getFirst().type(), MemoryType.ABANDONED, "what it remembers");
        stage.helper.assertValueEqual(memories.getFirst().place(), Optional.of(Memories.placeOf(stage.helper.getLevel(), stage.center)), "where that was");
    }

    private static void relicCannotBeBroken(Stage stage) {
        put(stage, stage.center, SpiritKind.MIRROR);
        var state = stage.helper.getLevel().getBlockState(stage.center);
        stage.helper.assertValueEqual(state.getDestroyProgress(stage.player, stage.helper.getLevel(), stage.center), 0F, "progress of breaking it");
        state.attack(stage.helper.getLevel(), stage.center, stage.player);
        stage.helper.assertValueEqual(spirits(stage.player), 1L, "spirits after a punch");
    }

    /** The relic lives on for a while, even if it moves. */
    private static BlockPos live(Stage stage, BlockPos pos, int ticks) {
        var level = stage.helper.getLevel();
        for (int i = 0; i < ticks; i++) {
            stage.setGameTime(level.getGameTime() + 1);
            for (var near : List.of(pos, pos.north(), pos.south(), pos.east(), pos.west())) {
                if (level.getBlockEntity(near) instanceof RelicSpotBlockEntity spot) {
                    pos = near;
                    break;
                }
            }
            RuinTest.tick(level, (RelicSpotBlockEntity) level.getBlockEntity(pos));
        }
        return pos;
    }

    private static void umbrellaHopsWhenNobodyLooks(Stage stage) {
        stage.fill(Stage.box(-6, -1, -6, 6, -1, 6), Blocks.OAK_PLANKS);
        stage.lookFrom(new Vec3(0, 0.6, -5));
        var start = stage.center;
        put(stage, start, SpiritKind.UMBRELLA);
        stage.helper.assertValueEqual(live(stage, start, 100), start, "its place while somebody looks");
        stage.player.setYRot(180);
        stage.player.setYHeadRot(180);
        var after = live(stage, start, 40);
        stage.helper.assertValueEqual(after, start.north(), "its place when nobody looks");
        stage.helper.assertValueEqual(live(stage, after, 100), after, "its place before anybody has looked again");
        stage.helper.assertTrue(stage.get(0, 0, 0) == Blocks.AIR, "It is in two places");
    }

    private static void sandalsTurnAroundOnce(Stage stage) {
        stage.lookFrom(new Vec3(0, 1, -4));
        put(stage, stage.center, SpiritKind.SANDALS);
        live(stage, stage.center, 20);
        var facing = stage.helper.getLevel().getBlockState(stage.center).getValue(RelicSpot.FACING);
        for (int turn = 0; turn < 2; turn++) {
            stage.player.setYRot(180);
            stage.player.setYHeadRot(180);
            live(stage, stage.center, 60);
            stage.helper.assertValueEqual(stage.helper.getLevel().getBlockState(stage.center).getValue(RelicSpot.FACING), facing.getOpposite(), "where they point");
            stage.lookFrom(new Vec3(0, 1, -4));
            live(stage, stage.center, 20);
        }
    }

    private static void lanternLightsUpForVisitors(Stage stage) {
        stage.lookFrom(new Vec3(0, 0, -12));
        put(stage, stage.center, SpiritKind.LANTERN);
        live(stage, stage.center, 10);
        var level = stage.helper.getLevel();
        stage.helper.assertFalse(level.getBlockState(stage.center).getValue(RelicSpot.LIT), "It shines for nobody");
        stage.lookFrom(new Vec3(0, 0, -4));
        live(stage, stage.center, 10);
        stage.helper.assertTrue(level.getBlockState(stage.center).getValue(RelicSpot.LIT), "It doesn't shine");
        use(stage.player, stage.center);
        stage.helper.assertValueEqual(spirits(stage.player), 1L, "spirits");
    }

    /** A ruin that only consists of a well, and isn't really built. */
    private static StructureStart ruinAt(Stage stage, BlockPos pos) {
        var level = stage.helper.getLevel();
        var ruin = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(Ruins.TAG).get(0);
        var well = level.registryAccess().getOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL, Tsukumogami.id("ruin/yard_2"))).value().getTemplates().stream()
                .map(Pair::getFirst).filter(piece -> piece instanceof SinglePoolElement single && single.getTemplateLocation().getPath().equals("ruin/well"))
                .findFirst().orElseThrow();
        var box = well.getBoundingBox(level.getServer().getStructureTemplateManager(), pos, Rotation.NONE);
        var piece = new PoolElementStructurePiece(level.getServer().getStructureTemplateManager(), well, pos, 0, Rotation.NONE, box, LiquidSettings.APPLY_WATERLOGGING);
        return new StructureStart(ruin.value(), ChunkPos.containing(pos), 0, new PiecesContainer(List.of(piece)));
    }

    private static void lanternGoesOutAtTheWell(Stage stage) {
        var level = stage.helper.getLevel();
        var lantern = Stage.talented(BodyType.PICKAXE, SpiritKind.LANTERN, 0);
        var broom = Stage.talented(BodyType.AXE, SpiritKind.BROOM, 0);
        stage.player.getInventory().setItem(3, lantern);
        stage.player.getInventory().setItem(4, broom);
        stage.live(Stage.SECOND);
        stage.helper.assertFalse(lantern.has(ModComponents.WENT_OUT.get()), "It went out without a well");
        var start = ruinAt(stage, stage.center.offset(-5, -5, -7));
        var chunk = level.getChunk(start.getChunkPos().x(), start.getChunkPos().z());
        var before = Map.copyOf(chunk.getAllStarts());
        chunk.setStartForStructure(start.getStructure(), start);
        // The player may stand in the next chunk.
        var here = level.getChunk(stage.player.blockPosition());
        here.addReferenceForStructure(start.getStructure(), start.getChunkPos().pack());
        try {
            stage.live(Stage.SECOND);
            stage.helper.assertTrue(lantern.has(ModComponents.WENT_OUT.get()), "It still burns");
            stage.helper.assertFalse(broom.has(ModComponents.WENT_OUT.get()), "A broom has no flame");
            stage.helper.assertTrue(stage.player.getData(ModAttachments.BOOK_PROGRESS).done().contains(Step.FARM.id()), "They haven't been to a farm");
            stage.player.setPos(stage.player.position().add(20, 0, 0));
            stage.live(Stage.SECOND);
            stage.helper.assertFalse(lantern.has(ModComponents.WENT_OUT.get()), "It doesn't burn again");
        } finally {
            chunk.setAllStarts(before);
            here.setAllReferences(Map.of());
        }
    }

    private static RuinWay way(Stage stage) {
        return stage.player.getData(ModAttachments.RUIN_WAY);
    }

    private static void compassForgetsVisitedRuins(Stage stage) {
        var ruin = stage.center.offset(300, 0, 300);
        var known = new RuinWay(Optional.of(Memories.placeOf(stage.helper.getLevel(), ruin)), Optional.empty());
        stage.player.setData(ModAttachments.RUIN_WAY, known);
        RuinCompass.visit(stage.player, ruinAt(stage, ruin.offset(200, 0, 0)));
        stage.helper.assertValueEqual(way(stage), known, "the way after a visit to another ruin");
        RuinCompass.visit(stage.player, ruinAt(stage, ruin));
        stage.helper.assertValueEqual(way(stage), RuinWay.UNKNOWN, "the way after the visit");
    }

    private static void noRuinIsSaidPlainly(Stage stage) {
        RuinCompass.look(stage.player);
        stage.helper.assertValueEqual(way(stage).ruin(), Optional.empty(), "a ruin in a world without any");
        stage.helper.assertTrue(way(stage).searchedAt().isPresent(), "It hasn't searched");
    }

    private static void searchRunsOnlyOnce(Stage stage) {
        var here = Memories.placeOf(stage.helper.getLevel(), stage.player.blockPosition());
        var known = new RuinWay(Optional.of(new Place(here.dimension(), 5_000, 64, 0)), Optional.empty());
        stage.player.setData(ModAttachments.RUIN_WAY, known);
        RuinCompass.look(stage.player);
        stage.helper.assertValueEqual(way(stage), known, "a known way");
        var nothing = new RuinWay(Optional.empty(), Optional.of(new Place(here.dimension(), here.x() + 500, here.y(), here.z())));
        stage.player.setData(ModAttachments.RUIN_WAY, nothing);
        RuinCompass.look(stage.player);
        stage.helper.assertValueEqual(way(stage), nothing, "what it knows after it has searched nearby");
        stage.player.setData(ModAttachments.RUIN_WAY, new RuinWay(Optional.empty(), Optional.of(new Place(here.dimension(), here.x() + 5_000, here.y(), here.z()))));
        RuinCompass.look(stage.player);
        stage.helper.assertValueEqual(way(stage).searchedAt(), Optional.of(here), "where it has searched after a long way");
    }
}
