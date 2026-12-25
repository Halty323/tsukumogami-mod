package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.BookMachines;
import io.github.halty323.tsukumogami.game.JsonFile;
import java.util.List;
import java.util.Map;

/** Reads the machines of the living book from {@code tsukumogami/book_machines.json}. */
public final class BookMachinesFile {
    private record Drawing(String core, Map<String, String> blocks, List<List<String>> layers) {
        static final Codec<Drawing> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("core").forGetter(Drawing::core),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("blocks").forGetter(Drawing::blocks),
                Codec.STRING.listOf(1, 16).listOf(1, 8).fieldOf("layers").forGetter(Drawing::layers)
        ).apply(i, Drawing::new));
    }

    private static final Codec<BookMachines.Machine> MACHINE = Drawing.CODEC.comapFlatMap(drawing -> {
        try {
            return DataResult.success(BookMachines.Machine.parse(drawing.core(), drawing.blocks(), drawing.layers()));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, machine -> {
        throw new UnsupportedOperationException("Machines are only read");
    });

    private static final class Loaded {
        static final BookMachines MACHINES = JsonFile.read("/tsukumogami/book_machines.json",
                Codec.unboundedMap(Codec.STRING, MACHINE).xmap(BookMachines::new, BookMachines::machines));
    }

    private BookMachinesFile() {}

    public static BookMachines machines() {
        return Loaded.MACHINES;
    }
}
