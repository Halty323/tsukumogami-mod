package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.core.SpiritNames;

/** Reads the names from {@code tsukumogami/spirit_names.json}. */
public final class SpiritNamesFile {
    private static final Codec<SpiritNames> NAMES = Codec.unboundedMap(Codecs.KIND, Codec.STRING.listOf(1, 1_000))
            .xmap(SpiritNames::new, SpiritNames::names).fieldOf("names").codec();

    private static final class Loaded {
        static final SpiritNames VALUE = JsonFile.read("/tsukumogami/spirit_names.json", NAMES);
    }

    private SpiritNamesFile() {}

    public static SpiritNames names() {
        return Loaded.VALUE;
    }
}
