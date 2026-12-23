package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import java.util.List;
import java.util.Map;

/**
 * Reads the styles and colours from {@code assets/tsukumogami/spirit_looks.json}.
 * The server picks looks and the client draws them, so both read the file straight from the mod.
 */
public final class LookFile {
    /** Baby zombies can wear the armor too. All of theirs looks the same. */
    public static final String WORN_BY_BABIES = "entity/equipment/humanoid_baby/spirit/plates";

    private static final String PATH = "/assets/tsukumogami/spirit_looks.json";

    private static final Codec<LookBook.Options> OPTIONS = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf(1, 1_000).fieldOf("styles").forGetter(LookBook.Options::styles),
            // The parts of gear have the colours of their materials instead.
            JsonFile.COLOR.listOf(1, 1_000).optionalFieldOf("colors", List.of(0xFFFFFF)).forGetter(LookBook.Options::colors),
            Codec.BOOL.optionalFieldOf("one_picture_per_body", false).forGetter(LookBook.Options::perBody),
            Codec.INT.optionalFieldOf("grains", 0).forGetter(LookBook.Options::grains)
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
        static final LookBook VALUE = JsonFile.read(PATH, BOOK);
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

    /** Where the picture of a worn piece of armor is, laid out like Minecraft's own armor. */
    public static String wornPicturePath(BodyType armor, LookLayer layer, String picture) {
        return wornFolder(armor) + Codecs.lowerCase(armor) + "/" + Codecs.lowerCase(layer) + "/" + picture;
    }

    /** Helmet, chestplate and boots don't share any pixels, so their eyes are in one picture. */
    public static String wornEyesPath(BodyType armor, String picture, int frame, boolean tinted) {
        return wornFolder(armor) + "eyes/" + picture + "/" + frame + (tinted ? "_tinted" : "_fixed");
    }

    private static String wornFolder(BodyType armor) {
        return "entity/equipment/" + (armor == BodyType.LEGGINGS ? "humanoid_leggings" : "humanoid") + "/spirit/";
    }
}
