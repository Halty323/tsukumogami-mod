package io.github.halty323.tsukumogami.test;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.ruin.RelicSpotBlockEntity;
import io.github.halty323.tsukumogami.game.ruin.RuinBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HayBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** The buildings of abandoned farms, and how they fit together. */
final class RuinTest {
    /** Larger ones can't be loaded with a structure block, and then nobody could rebuild them. */
    private static final int LARGEST = 48;
    /** Far above everything that other tests build. */
    private static final int HEIGHT = 120;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    static final List<String> FARMHOUSES = List.of("farmhouse_1", "farmhouse_2", "farmhouse_3");

    private RuinTest() {}

    static void addTo(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("every_piece_loads", helper -> forEveryPiece(helper, RuinTest::pieceLoads));
        tests.put("every_piece_fits_a_structure_block", helper -> forEveryPiece(helper, RuinTest::pieceFitsAStructureBlock));
        tests.put("every_path_leads_somewhere", helper -> forEveryPiece(helper, RuinTest::pathsLeadSomewhere));
        tests.put("fences_and_stairs_know_their_neighbours", helper -> forEveryPiece(helper, RuinTest::fencesAndStairsKnowTheirNeighbours));
        tests.put("every_farmhouse_has_two_different_relics", RuinTest::everyFarmhouseHasTwoDifferentRelics);
        tests.put("every_farmhouse_has_one_found_writing", RuinTest::everyFarmhouseHasOneFoundWriting);
        tests.put("well_is_climbable", RuinTest::wellIsClimbable);
    }

    private interface PieceTest {
        void run(GameTestHelper helper, String name, SinglePoolElement piece, StructureTemplate template);
    }

    /** Every building that can be part of a ruin. */
    private static void forEveryPiece(GameTestHelper helper, PieceTest test) {
        int count = 0;
        for (var pool : pools(helper).listElements().filter(pool -> pool.key().identifier().getNamespace().equals(Tsukumogami.ID)).toList()) {
            for (var weighted : pool.value().getTemplates()) {
                if (!(weighted.getFirst() instanceof SinglePoolElement piece)) continue;
                var id = piece.getTemplateLocation();
                test.run(helper, id.getPath(), piece, template(helper.getLevel(), id)
                        .orElseThrow(() -> helper.assertionException(pool.key().identifier() + " needs " + id)));
                count++;
            }
        }
        helper.assertTrue(count >= 14, "only " + count + " pieces");
        helper.succeed();
    }

    private static HolderLookup.RegistryLookup<StructureTemplatePool> pools(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
    }

    static Optional<StructureTemplate> template(ServerLevel level, Identifier id) {
        return level.getServer().getStructureTemplateManager().get(id);
    }

    /** Builds a piece high up in the air. The caller has to clear it. */
    static BlockPos place(GameTestHelper helper, String piece, StructurePlaceSettings settings) {
        var origin = helper.absolutePos(new BlockPos(0, HEIGHT, 0));
        var template = template(helper.getLevel(), Tsukumogami.id("ruin/" + piece)).orElseThrow();
        template.placeInWorld(helper.getLevel(), origin, origin, settings.setKnownShape(true), helper.getLevel().getRandom(), FLAGS);
        return origin;
    }

    static StructurePlaceSettings withProcessors(GameTestHelper helper, String list) {
        var settings = new StructurePlaceSettings();
        helper.getLevel().registryAccess().getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, Tsukumogami.id(list))).value().list()
                .forEach(settings::addProcessor);
        return settings;
    }

    static Iterable<BlockPos> blocks(GameTestHelper helper, String piece, BlockPos origin) {
        var size = template(helper.getLevel(), Tsukumogami.id("ruin/" + piece)).orElseThrow().getSize();
        return BlockPos.betweenClosed(origin, origin.offset(size).offset(-1, -1, -1));
    }

    static void clear(GameTestHelper helper, String piece, BlockPos origin) {
        for (var pos : blocks(helper, piece, origin)) helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
    }

    private static void pieceLoads(GameTestHelper helper, String name, SinglePoolElement piece, StructureTemplate template) {
        helper.assertTrue(template.getSize().getY() > 1, name + " is empty");
    }

    private static void pieceFitsAStructureBlock(GameTestHelper helper, String name, SinglePoolElement piece, StructureTemplate template) {
        var size = template.getSize();
        helper.assertTrue(Math.max(size.getX(), Math.max(size.getY(), size.getZ())) <= LARGEST, name + " is too large: " + size);
    }

    private static void pathsLeadSomewhere(GameTestHelper helper, String name, SinglePoolElement piece, StructureTemplate template) {
        for (var jigsaw : jigsaws(template)) {
            var pool = pools(helper).get(jigsaw.pool());
            helper.assertTrue(pool.isPresent(), name + " leads to " + jigsaw.pool().identifier() + ", which doesn't exist");
            for (var next : pool.get().value().getTemplates()) {
                if (!(next.getFirst() instanceof SinglePoolElement other)) continue;
                boolean fits = jigsaws(template(helper.getLevel(), other.getTemplateLocation()).orElseThrow()).stream()
                        .anyMatch(end -> end.name().equals(jigsaw.target()));
                helper.assertTrue(fits, other.getTemplateLocation() + " has no " + jigsaw.target() + " for " + name);
            }
        }
    }

    private static List<StructureTemplate.JigsawBlockInfo> jigsaws(StructureTemplate template) {
        return template.getJigsaws(BlockPos.ZERO, Rotation.NONE);
    }

    /** Structures are built without telling the blocks about each other. So a fence that looks wrong in the file stays wrong. */
    private static void fencesAndStairsKnowTheirNeighbours(GameTestHelper helper, String path, SinglePoolElement piece, StructureTemplate template) {
        var name = path.substring("ruin/".length());
        var level = helper.getLevel();
        var origin = place(helper, name, new StructurePlaceSettings());
        var wrong = new ArrayList<String>();
        for (var pos : blocks(helper, name, origin)) {
            var state = level.getBlockState(pos);
            var better = Block.updateFromNeighbourShapes(state, level, pos);
            // Mushroom stems are the plaster. They only have one side.
            if (state.getBlock() instanceof HugeMushroomBlock) continue;
            if (better != state && better.is(state.getBlock())) wrong.add(pos.subtract(origin).toShortString() + ": " + state + " should be " + better);
        }
        clear(helper, name, origin);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong blocks in " + name + ", such as " + wrong.stream().limit(6).collect(Collectors.joining("; ")));
    }

    /** What the relics of a building are, after they have woken up. */
    static List<RelicSpotBlockEntity> relics(GameTestHelper helper, String piece, BlockPos origin) {
        var found = new ArrayList<RelicSpotBlockEntity>();
        for (var pos : blocks(helper, piece, origin)) {
            if (!(helper.getLevel().getBlockEntity(pos) instanceof RelicSpotBlockEntity spot)) continue;
            tick(helper.getLevel(), spot);
            found.add(spot);
        }
        return found;
    }

    static void tick(ServerLevel level, RelicSpotBlockEntity spot) {
        var state = spot.getBlockState();
        BlockEntityTicker<RelicSpotBlockEntity> ticker = state.getTicker(level, RuinBlocks.RELIC_SPOT_ENTITY.get());
        ticker.tick(level, spot.getBlockPos(), state, spot);
    }

    static Set<SpiritKind> kinds(List<RelicSpotBlockEntity> relics) {
        return relics.stream().flatMap(spot -> SpiritItems.spiritOf(spot.relic()).stream()).map(spirit -> spirit.kind()).collect(Collectors.toCollection(TreeSet::new));
    }

    private static void everyFarmhouseHasTwoDifferentRelics(GameTestHelper helper) {
        for (var name : FARMHOUSES) {
            var origin = place(helper, name, withProcessors(helper, "weathering"));
            var relics = relics(helper, name, origin);
            var kinds = kinds(relics);
            clear(helper, name, origin);
            helper.assertValueEqual(relics.size(), 2, "relics in " + name);
            helper.assertValueEqual(kinds.size(), 2, "different relics in " + name);
        }
        helper.succeed();
    }

    private static void everyFarmhouseHasOneFoundWriting(GameTestHelper helper) {
        for (var name : List.of("farmhouse_1", "farmhouse_2", "farmhouse_3", "warm_house")) {
            var origin = place(helper, name, new StructurePlaceSettings());
            int writings = 0;
            for (var pos : blocks(helper, name, origin)) {
                if (!(helper.getLevel().getBlockEntity(pos) instanceof ChestBlockEntity chest)) continue;
                chest.unpackLootTable(null);
                for (int slot = 0; slot < chest.getContainerSize(); slot++) if (chest.getItem(slot).is(RuinBlocks.FOUND_WRITING.get())) writings++;
            }
            clear(helper, name, origin);
            helper.assertValueEqual(writings, 1, "found writings in " + name);
        }
        helper.succeed();
    }

    /** From the hay at the bottom, the ladder must lead over the rim. */
    private static void wellIsClimbable(GameTestHelper helper) {
        var level = helper.getLevel();
        var well = template(level, Tsukumogami.id("ruin/well")).orElseThrow();
        var shaft = template(level, Tsukumogami.id("ruin/well_shaft")).orElseThrow();
        var down = jigsaws(well).stream().filter(jigsaw -> jigsaw.pool().identifier().getPath().equals("ruin/well_shaft")).findFirst().orElseThrow();
        var up = jigsaws(shaft).getFirst();
        var origin = place(helper, "well", withProcessors(helper, "weathering"));
        var below = origin.offset(down.pos()).below().subtract(up.pos());
        shaft.placeInWorld(level, below, below, withProcessors(helper, "weathering").setKnownShape(true), level.getRandom(), FLAGS);
        BlockPos bottom = null;
        for (var pos : blocks(helper, "well_shaft", below)) if (level.getBlockState(pos).getBlock() instanceof LadderBlock) {
            bottom = pos.immutable();
            break;
        }
        int rungs = 0;
        while (level.getBlockState(bottom.above(rungs)).getBlock() instanceof LadderBlock) rungs++;
        var rim = bottom.above(rungs - 1);
        boolean reachesTheRim = !level.getBlockState(rim.north()).isAir() && level.getBlockState(rim.north().above()).isAir();
        long hay = BlockPos.betweenClosedStream(bottom, bottom.offset(1, 0, 1)).map(level::getBlockState).filter(state -> state.getBlock() instanceof HayBlock).count();
        clear(helper, "well", origin);
        clear(helper, "well_shaft", below);
        helper.assertTrue(rungs >= 13, "only " + rungs + " rungs");
        helper.assertTrue(reachesTheRim, "The ladder ends below the rim");
        helper.assertValueEqual(hay, 3L, "hay at the bottom");
        helper.succeed();
    }
}
