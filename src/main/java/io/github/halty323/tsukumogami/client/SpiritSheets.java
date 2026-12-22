package io.github.halty323.tsukumogami.client;

import com.mojang.serialization.MapCodec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.game.LookFile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.Unstitcher;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Cuts every picture sheet named in {@code spirit_looks.json} into single frames.
 * The frames stand side by side. The upper row gets the chosen colour, the lower row keeps its own colours.
 */
final class SpiritSheets implements SpriteSource {
    static final MapCodec<SpiritSheets> CODEC = MapCodec.unit(new SpiritSheets());

    /** The rows of a sheet, from back to front. */
    enum Row { TINTED, FIXED }

    static Identifier frame(String picturePath, int frame, Row row) {
        return Tsukumogami.id(picturePath + "/" + frame + (row == Row.TINTED ? "_tinted" : "_fixed"));
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        var done = new HashSet<String>();
        for (var item : LookFile.book().items().entrySet()) {
            var type = item.getKey();
            var body = item.getValue().body();
            var bodyStyles = body.get(LookLayer.BODY).styles();
            cut(type, body, bodyStyles, done, resources, output);
            cut(type, LookFile.book().face(), bodyStyles, done, resources, output);
        }
    }

    /** @param done the sheets that were already cut, because all items share the faces */
    private static void cut(BodyType type, Map<LookLayer, LookBook.Options> layers, List<String> bodyStyles,
                            Set<String> done, ResourceManager resources, Output output) {
        layers.forEach((layer, options) -> {
            for (var picture : options.pictures(bodyStyles)) {
                var path = LookFile.picturePath(type, layer, picture);
                if (!done.add(path)) continue;
                var frames = new ArrayList<Unstitcher.Region>();
                for (int frame = 0; frame < layer.frames(); frame++) {
                    for (var row : Row.values()) {
                        frames.add(new Unstitcher.Region(frame(path, frame, row), frame, row.ordinal(), 1, 1));
                    }
                }
                new Unstitcher(Tsukumogami.id(path), frames, layer.frames(), Row.values().length).run(resources, output);
            }
        });
    }

    @Override
    public MapCodec<SpiritSheets> codec() {
        return CODEC;
    }
}
