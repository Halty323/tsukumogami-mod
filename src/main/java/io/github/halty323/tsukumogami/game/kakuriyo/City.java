package io.github.halty323.tsukumogami.game.kakuriyo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Streets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Builds the city, one part per tick, while the first player is still on the way down. In the game, it's only built once. After that, whatever
 * builders change stays.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class City extends SavedData {
    /** No neighbour reacts, nothing drops, and everybody who is there sees it. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Where some wake up in the night. */
    private static final Identifier ROOM = Tsukumogami.id("city/taken_room");
    private static final Codec<BoundingBox> BOX = BoundingBox.CODEC;
    private static final Codec<City> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("version").forGetter(city -> city.version),
            Codec.INT.fieldOf("next").forGetter(city -> city.next),
            BOX.listOf().fieldOf("built").forGetter(city -> List.copyOf(city.built))
    ).apply(i, City::new));
    private static final SavedDataType<City> TYPE = new SavedDataType<>(Tsukumogami.id("city"), City::new, CODEC);

    /** What is being built, or was. 0 is nothing. */
    private int version;
    /** The part that comes next. */
    private int next;
    /** The places of all parts, so that a new version can clear them. */
    private final List<BoundingBox> built;
    /** Only read when it's needed. */
    private Optional<CityMap> map = Optional.empty();
    private boolean isWanted;

    private City() {
        this(0, 0, List.of());
    }

    private City(int version, int next, List<BoundingBox> built) {
        this.version = version;
        this.next = next;
        this.built = new ArrayList<>(built);
    }

    static City of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private CityMap readMap(ServerLevel level) {
        if (map.isEmpty()) map = Optional.of(CityMap.read(level.getServer()));
        return map.get();
    }

    /** Somebody is on their way. */
    public static void prepare(ServerLevel level) {
        var city = of(level);
        // A data pack may have changed it since the last time.
        city.map = Optional.empty();
        city.isWanted = true;
    }

    /** Somebody arrives, and the ground has to be there. */
    public static void finish(ServerLevel level) {
        var city = of(level);
        while (!city.isComplete(level)) city.buildNext(level);
    }

    /** Somebody is about to wake up in the room. The rest of the city can wait. */
    static Optional<BoundingBox> finishRoom(ServerLevel level) {
        prepare(level);
        var city = of(level);
        var map = city.readMap(level);
        var room = map.parts().stream().filter(part -> part.part().equals(ROOM)).findFirst();
        while (room.isPresent() && !city.isComplete(level) && (city.version < map.version() || city.next <= map.parts().indexOf(room.get()))) city.buildNext(level);
        return room.flatMap(part -> boxOf(level, part));
    }

    /** For builders who have changed a structure file. What was built in the game goes away with the old parts. */
    public static void buildAgain(ServerLevel level) {
        prepare(level);
        var city = of(level);
        city.version = 0;
        city.setDirty();
    }

    private boolean isComplete(ServerLevel level) {
        return version >= readMap(level).version() && next >= readMap(level).parts().size();
    }

    public static boolean isBuilt(ServerLevel level) {
        return of(level).isComplete(level);
    }

    /** One part of it, or takes one part of an older city away. */
    private void buildNext(ServerLevel level) {
        var map = readMap(level);
        if (version < map.version()) {
            if (!built.isEmpty()) {
                clear(level, built.removeLast());
                setDirty();
                return;
            }
            version = map.version();
            next = 0;
        }
        if (next < map.parts().size()) {
            var part = map.parts().get(next++);
            place(level, part).ifPresent(built::add);
        }
        setDirty();
    }

    private static Optional<BoundingBox> place(ServerLevel level, CityMap.Part part) {
        return level.getServer().getStructureTemplateManager().get(part.part()).map(template -> {
            var box = boxOf(part, template);
            load(level, box);
            var settings = new StructurePlaceSettings().setRotation(part.rotation()).setKnownShape(true).setIgnoreEntities(false)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
            var origin = template.getZeroPositionWithTransform(part.at(), Mirror.NONE, part.rotation());
            template.placeInWorld(level, origin, origin, settings, level.getRandom(), QUIETLY);
            return box;
        });
    }

    private static BoundingBox boxOf(CityMap.Part part, StructureTemplate template) {
        return BoundingBox.fromCorners(part.at(), part.at().offset(template.getSize(part.rotation())).offset(-1, -1, -1));
    }

    private static Optional<BoundingBox> boxOf(ServerLevel level, CityMap.Part part) {
        return level.getServer().getStructureTemplateManager().get(part.part()).map(template -> boxOf(part, template));
    }

    private static void clear(ServerLevel level, BoundingBox box) {
        load(level, box);
        for (var pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY);
        }
    }

    private static void load(ServerLevel level, BoundingBox box) {
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= SectionPos.blockToSectionCoord(box.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= SectionPos.blockToSectionCoord(box.maxZ()); z++) level.getChunk(x, z);
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(Kakuriyo.LEVEL)) tick(level);
    }

    /** Runs 20 times per second, also when nobody is there. */
    public static void tick(ServerLevel level) {
        var city = of(level);
        boolean isSomebodyThere = level.players().stream().anyMatch(player -> !Falling.isRunning(player) && !TakenAway.isRunning(player));
        // Somebody may have come without a well.
        if (isSomebodyThere) {
            if (!city.isComplete(level)) finish(level);
        } else if (city.isWanted) {
            if (city.isComplete(level)) city.isWanted = false;
            else city.buildNext(level);
        }
    }

    /** Runs 20 times per second for every player who is there and doesn't fall. */
    static void watch(ServerPlayer player) {
        if (player.isSpectator()) return;
        if (map(player.level()).wayHome().filter(box -> box.isInside(player.blockPosition())).isPresent()) {
            Kakuriyo.goHome(player);
            return;
        }
        if (Streets.isOutside(player.getX(), player.getY(), player.getZ())) {
            if (!player.getAbilities().flying) Kakuriyo.backToTheSquare(player);
            return;
        }
        Streets.at(player.getX(), player.getZ()).ifPresent(step -> goOn(player, step));
    }

    public static CityMap map(ServerLevel level) {
        return of(level).readMap(level);
    }

    /** They keep walking, and look in the same direction as before. In the fog, nobody notices that it's another street. */
    private static void goOn(ServerPlayer player, Streets.Step step) {
        if (player.isPassenger()) player.stopRiding();
        player.connection.teleport(new PositionMoveRotation(new Vec3(step.x(), 0, step.z()), Vec3.ZERO, step.turns() ? 180 : 0, 0), Relative.ALL);
    }
}
