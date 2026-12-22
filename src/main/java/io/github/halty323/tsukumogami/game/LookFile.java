package io.github.halty323.tsukumogami.game;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Reads the styles and colours from {@code assets/tsukumogami/spirit_looks.json}.
 * The server picks looks and the client draws them, so both read the file straight from the mod.
 */
public final class LookFile {
    private static final String PATH = "/assets/tsukumogami/spirit_looks.json";

    private static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(text -> text.matches("#[0-9a-fA-F]{6}")
            ? DataResult.success(Integer.parseInt(text.substring(1), 16))
            : DataResult.error(() -> "Not a color like #ffcc00: " + text), color -> "#%06x".formatted(color));

    private static final Codec<LookBook.Options> OPTIONS = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf(1, 1_000).fieldOf("styles").forGetter(LookBook.Options::styles),
            COLOR.listOf(1, 1_000).fieldOf("colors").forGetter(LookBook.Options::colors),
            Codec.BOOL.optionalFieldOf("one_picture_per_body", false).forGetter(LookBook.Options::perBody)
    ).apply(i, LookBook.Options::new));

    private static final Codec<Map<LookLayer, LookBook.Options>> LAYERS = Codec.unboundedMap(Codecs.LOOK_LAYER, OPTIONS);

    private static final Codec<LookBook.Offset> OFFSET = Codec.INT.listOf(2, 2)
            .xmap(xy -> new LookBook.Offset(xy.get(0), xy.get(1)), offset -> List.of(offset.x(), offset.y()));

    private static final Codec<LookBook.Item> ITEM = RecordCodecBuilder.create(i -> i.group(
            LAYERS.fieldOf("layers").forGetter(LookBook.Item::body),
            Codec.unboundedMap(Codecs.LOOK_LAYER, OFFSET).optionalFieldOf("move_face", Map.of())
                    .forGetter(LookBook.Item::offsets)
    ).apply(i, LookBook.Item::new));

    private static final Codec<LookBook> BOOK = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codecs.BODY_TYPE, ITEM).fieldOf("items").forGetter(LookBook::items),
            LAYERS.fieldOf("face").forGetter(LookBook::face)
    ).apply(i, LookBook::new));

    private static final class Loaded {
        static final LookBook VALUE = load();
    }

    private LookFile() {}

    public static LookBook book() {
        return Loaded.VALUE;
    }

    /** Where a sheet is, inside {@code textures} and without {@code .png}. */
    public static String picturePath(BodyType type, LookLayer layer, String picture) {
        var folder = layer.bySpirit() ? "face" : Codecs.lowerCase(type);
        return "spirit/" + folder + "/" + Codecs.lowerCase(layer) + "/" + picture;
    }

    private static LookBook load() {
        try (var in = LookFile.class.getResourceAsStream(PATH)) {
            if (in == null) throw new IllegalStateException("Missing " + PATH);
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return BOOK.parse(JsonOps.INSTANCE, json).getOrThrow(error -> new IllegalStateException(PATH + ": " + error));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
