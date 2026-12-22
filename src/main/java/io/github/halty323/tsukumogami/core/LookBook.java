package io.github.halty323.tsukumogami.core;

import static io.github.halty323.tsukumogami.core.LookLayer.BODY;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** Every style and colour there is, for each item and for the faces they share. */
public record LookBook(Map<BodyType, Item> items, Map<LookLayer, Options> face) {
    /** This style has no picture. */
    public static final String NONE = "none";

    /** @param offsets how far each face layer moves from where it is drawn, to fit this item */
    public record Item(Map<LookLayer, Options> body, Map<LookLayer, Offset> offsets) {}

    /** One picture to draw. */
    public record Picture(LookLayer layer, String name, int color) {}

    /** In pixels, right and down. */
    public record Offset(int x, int y) {
        public static final Offset ZERO = new Offset(0, 0);
    }

    /** @param perBody whether each style has one picture for each body style, because it has to fit the shape */
    public record Options(List<String> styles, List<Integer> colors, boolean perBody) {
        public Options {
            if (styles.isEmpty() || colors.isEmpty()) {
                throw new IllegalArgumentException("A layer needs at least one style and one color");
            }
        }

        /** The names of all pictures, without folder. */
        public List<String> pictures(List<String> bodyStyles) {
            return styles.stream()
                    .filter(style -> !style.equals(NONE))
                    .flatMap(style -> perBody
                            ? bodyStyles.stream().map(body -> picture(style, body))
                            : List.of(style).stream())
                    .toList();
        }

        public String picture(String style, String bodyStyle) {
            return perBody ? style + "_" + bodyStyle : style;
        }

        private Look.Part known(Look.Part chosen) {
            if (chosen == null) return new Look.Part(styles.getFirst(), colors.getFirst());
            return styles.contains(chosen.style()) ? chosen : new Look.Part(styles.getFirst(), chosen.color());
        }

        private Look.Part random(RandomGenerator rng) {
            return new Look.Part(styles.get(rng.nextInt(styles.size())), colors.get(rng.nextInt(colors.size())));
        }
    }

    public LookBook {
        items.forEach((type, item) -> item.body().keySet().forEach(layer -> requireOwner(layer, false)));
        face.keySet().forEach(layer -> requireOwner(layer, true));
    }

    public Look randomBody(BodyType type, RandomGenerator rng) {
        return random(items.get(type).body(), rng);
    }

    public String randomStyle(BodyType type, LookLayer layer, RandomGenerator rng) {
        return items.get(type).body().get(layer).random(rng).style();
    }

    public Look randomFace(RandomGenerator rng) {
        return random(face, rng);
    }

    /**
     * What to draw, from back to front. Item layers without a choice show their first style, spirit layers without
     * one stay empty. A style that no longer exists becomes the first one.
     */
    public List<Picture> pictures(BodyType type, Look bodyLook, Look faceLook) {
        var pictures = new ArrayList<Picture>();
        var bodyLayers = items.get(type).body();
        var bodyStyle = bodyLayers.containsKey(BODY) ? bodyLayers.get(BODY).known(bodyLook.parts().get(BODY)).style() : NONE;
        for (var layer : LookLayer.values()) {
            var options = (layer.bySpirit() ? face : bodyLayers).get(layer);
            var chosen = (layer.bySpirit() ? faceLook : bodyLook).parts().get(layer);
            if (options == null || layer.bySpirit() && chosen == null) continue;
            var part = options.known(chosen);
            if (part.style().equals(NONE)) continue;
            pictures.add(new Picture(layer, options.picture(part.style(), bodyStyle), part.color()));
        }
        return pictures;
    }

    private static Look random(Map<LookLayer, Options> layers, RandomGenerator rng) {
        var parts = new EnumMap<LookLayer, Look.Part>(LookLayer.class);
        for (var layer : LookLayer.values()) {
            if (layers.containsKey(layer)) parts.put(layer, layers.get(layer).random(rng));
        }
        return new Look(parts);
    }

    private static void requireOwner(LookLayer layer, boolean bySpirit) {
        if (layer.bySpirit() != bySpirit) {
            throw new IllegalArgumentException(layer + " belongs to the " + (bySpirit ? "item" : "spirit"));
        }
    }
}
