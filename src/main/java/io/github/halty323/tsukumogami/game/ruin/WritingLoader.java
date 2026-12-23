package io.github.halty323.tsukumogami.game.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Writing;
import io.github.halty323.tsukumogami.core.Writings;
import io.github.halty323.tsukumogami.game.Codecs;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Loads the found writings from {@code data/<namespace>/writings/*.json}. {@code /reload} loads them again. */
public final class WritingLoader extends SimpleJsonResourceReloadListener<WritingLoader.WritingFile> {
    public static final Identifier ID = Tsukumogami.id("writings");
    private static volatile Writings writings = Writings.NONE;

    /** For sending them to players. */
    public static final Codec<Writing> WRITING = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Writing::id),
            WritingFile.CODEC.fieldOf("file").forGetter(WritingFile::of)
    ).apply(i, (id, file) -> file.read(id)));

    public record WritingFile(int order, Writing.Kind kind, String title, String text, Optional<String> picture) {
        public static final Codec<WritingFile> CODEC = RecordCodecBuilder.<WritingFile>create(i -> i.group(
                Codec.INT.fieldOf("order").forGetter(WritingFile::order),
                Codecs.WRITING_KIND.fieldOf("kind").forGetter(WritingFile::kind),
                Codec.STRING.fieldOf("title").forGetter(WritingFile::title),
                Codec.STRING.optionalFieldOf("text", "").forGetter(WritingFile::text),
                Codec.STRING.optionalFieldOf("picture").forGetter(WritingFile::picture)
        ).apply(i, WritingFile::new)).validate(file -> file.text().isEmpty() && file.picture().isEmpty()
                ? DataResult.error(() -> "A writing needs a text or a picture") : DataResult.success(file));

        static WritingFile of(Writing writing) {
            return new WritingFile(writing.order(), writing.kind(), writing.title(), writing.text(), writing.picture());
        }

        Writing read(String id) {
            return new Writing(id, order, kind, title, text, picture);
        }
    }

    public WritingLoader() {
        super(WritingFile.CODEC, FileToIdConverter.json("writings"));
    }

    public static Writings writings() {
        return writings;
    }

    @Override
    protected void apply(Map<Identifier, WritingFile> files, ResourceManager manager, ProfilerFiller profiler) {
        writings = new Writings(files.entrySet().stream().map(file -> file.getValue().read(file.getKey().toString())).toList());
    }
}
