package io.github.halty323.tsukumogami.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Conversation;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.Line;
import io.github.halty323.tsukumogami.core.LineBook;
import io.github.halty323.tsukumogami.core.SpiritKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Loads all lines from {@code data/<namespace>/spirit_lines/*.json}. {@code /reload} loads them again. */
public final class LineLoader extends SimpleJsonResourceReloadListener<LineLoader.LineFile> {
    static final Identifier ID = Tsukumogami.id("spirit_lines");
    private static volatile Map<SpiritKind, LineBook> books = Map.of();

    /** One file: lines for one spirit, conversations between several, or both. */
    record LineFile(Optional<SpiritKind> spirit, List<Line> lines, List<Conversation> conversations) {
        static final Codec<LineFile> CODEC = RecordCodecBuilder.<LineFile>create(i -> i.group(
                Codecs.KIND.optionalFieldOf("spirit").forGetter(LineFile::spirit),
                Codecs.LINE.listOf().optionalFieldOf("lines", List.of()).forGetter(LineFile::lines),
                Codecs.CONVERSATION.listOf().optionalFieldOf("conversations", List.of()).forGetter(LineFile::conversations)
        ).apply(i, LineFile::new)).validate(file -> file.spirit().isEmpty() && !file.lines().isEmpty()
                ? DataResult.error(() -> "A file with \"lines\" must name its \"spirit\"")
                : DataResult.success(file));
    }

    LineLoader() {
        super(LineFile.CODEC, FileToIdConverter.json("spirit_lines"));
    }

    /** @param stage between the player who listens and their living book */
    public static LineBook book(SpiritKind kind, Friendship stage) {
        return books.getOrDefault(kind, new LineBook(List.of(), List.of())).at(stage);
    }

    @Override
    protected void apply(Map<Identifier, LineFile> files, ResourceManager manager, ProfilerFiller profiler) {
        var conversations = files.values().stream().flatMap(file -> file.conversations().stream()).toList();
        var loaded = new EnumMap<SpiritKind, LineBook>(SpiritKind.class);
        for (var kind : SpiritKind.values()) {
            var lines = new ArrayList<Line>();
            for (var file : files.values()) {
                if (file.spirit().equals(Optional.of(kind))) lines.addAll(file.lines());
            }
            loaded.put(kind, new LineBook(lines, conversations));
        }
        books = loaded;
    }
}
