package io.github.halty323.tsukumogami.game.upgrade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.MachineLooks;
import io.github.halty323.tsukumogami.core.MachinePart;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.JsonFile;
import java.util.List;
import java.util.Map;

/** Reads what machines can look like from {@code tsukumogami/machine_looks.json}. */
public final class MachineLooksFile {
    private static final Codec<Map<MachinePart, List<String>>> THEME =
            Codec.unboundedMap(Codecs.MACHINE_PART, Codec.STRING.listOf(1, 1_000)).validate(theme -> {
                for (var part : MachinePart.values()) {
                    if (!theme.containsKey(part)) return DataResult.error(() -> "Missing " + Codecs.lowerCase(part));
                }
                return DataResult.success(theme);
            });

    private static final Codec<MachineLooks.Shape> SHAPE = Codec.STRING.listOf().listOf(1, 4).comapFlatMap(layers -> {
        try {
            return DataResult.success(MachineLooks.Shape.parse(layers));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, shape -> {
        throw new UnsupportedOperationException("Shapes are only read");
    });

    private static final Codec<MachineLooks> LOOKS = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, THEME).fieldOf("themes").forGetter(MachineLooks::themes),
            Codec.unboundedMap(Codec.STRING, SHAPE).fieldOf("shapes").forGetter(MachineLooks::shapes)
    ).apply(i, MachineLooks::new));

    private MachineLooksFile() {}

    /** Some of the blocks may not exist, if a name is misspelled. */
    public static MachineLooks looks() {
        return JsonFile.read("/tsukumogami/machine_looks.json", LOOKS);
    }
}
