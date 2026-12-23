package io.github.halty323.tsukumogami.game.notes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.Codecs;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** The riddles on fortune strips, from {@code data/<namespace>/fortunes/*.json}. {@code /reload} loads them again. */
public final class Fortunes extends SimpleJsonResourceReloadListener<Fortunes.Riddles> {
    public static final Identifier ID = Tsukumogami.id("fortunes");
    private static volatile List<Riddles> riddles = List.of();

    /** @param ritual the kind of ritual that all of these are about, such as "waterfall" */
    record Riddles(String ritual, List<String> texts) {
        static final Codec<Riddles> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("ritual").forGetter(Riddles::ritual),
                Codec.STRING.listOf().fieldOf("texts").forGetter(Riddles::texts)
        ).apply(i, Riddles::new));
    }

    public Fortunes() {
        super(Riddles.CODEC, FileToIdConverter.json("fortunes"));
    }

    public static List<String> about(Ritual ritual) {
        return riddles.stream().filter(file -> file.ritual().equals(Codecs.name(ritual))).flatMap(file -> file.texts().stream()).toList();
    }

    /** The same spirit always draws the same strip. */
    static String of(Spirit spirit, Ritual ritual) {
        var texts = about(ritual);
        return texts.isEmpty() ? "" : texts.get(Math.floorMod(spirit.id().hashCode(), texts.size()));
    }

    @Override
    protected void apply(Map<Identifier, Riddles> files, ResourceManager manager, ProfilerFiller profiler) {
        riddles = List.copyOf(files.values());
    }
}
