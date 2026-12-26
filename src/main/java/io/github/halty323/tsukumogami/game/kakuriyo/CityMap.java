package io.github.halty323.tsukumogami.game.kakuriyo;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.slf4j.Logger;

/**
 * Where every part of the city is: {@code data/tsukumogami/city/square.json}. What the parts look like is up to their structure files.
 *
 * @param version worlds with an older city build it again
 * @param wayHome whoever is in it climbs home. It's the lower part of the well on the square
 */
public record CityMap(int version, Optional<BoundingBox> wayHome, List<Part> parts) {
    /** @param at the lowest corner, after turning it */
    public record Part(Identifier part, BlockPos at, Rotation rotation) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("part").forGetter(Part::part),
                BlockPos.CODEC.fieldOf("at").forGetter(Part::at),
                Rotation.CODEC.optionalFieldOf("rotation", Rotation.NONE).forGetter(Part::rotation)
        ).apply(i, Part::new));
    }

    private static final Codec<BoundingBox> BOX = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("from").forGetter(box -> new BlockPos(box.minX(), box.minY(), box.minZ())),
            BlockPos.CODEC.fieldOf("to").forGetter(box -> new BlockPos(box.maxX(), box.maxY(), box.maxZ()))
    ).apply(i, BoundingBox::fromCorners));
    public static final Codec<CityMap> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("version").forGetter(CityMap::version),
            BOX.optionalFieldOf("way_home").forGetter(CityMap::wayHome),
            Part.CODEC.listOf().fieldOf("parts").forGetter(CityMap::parts)
    ).apply(i, CityMap::new));
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Identifier FILE = Tsukumogami.id("city/square.json");
    /** The way home still has to work when somebody breaks the file. */
    private static final CityMap NOTHING = new CityMap(0, Optional.empty(), List.of());

    static CityMap read(MinecraftServer server) {
        return server.getResourceManager().getResource(FILE).flatMap(file -> {
            try (var reader = file.openAsReader()) {
                return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).resultOrPartial(problem -> LOGGER.error("Can't read {}: {}", FILE, problem));
            } catch (Exception problem) {
                LOGGER.error("Can't read {}", FILE, problem);
                return Optional.empty();
            }
        }).orElse(NOTHING);
    }
}
