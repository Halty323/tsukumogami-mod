package io.github.halty323.tsukumogami.game.book;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BookIndex;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.Chapter;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.machine.BookMachinesFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/** Loads the chapters of the living book from {@code data/<namespace>/book/*.json}. {@code /reload} loads them again. */
public final class BookLoader extends SimpleJsonResourceReloadListener<BookLoader.ChapterFile> {
    public static final Identifier ID = Tsukumogami.id("book");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile BookIndex index = BookIndex.EMPTY;

    private static final Codec<BookPage.Remark> REMARK = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("text").forGetter(BookPage.Remark::text),
            Codecs.MOOD.listOf().optionalFieldOf("mood", List.of()).forGetter(BookPage.Remark::moods),
            Codecs.FRIENDSHIP.listOf().optionalFieldOf("friendship", List.of()).forGetter(BookPage.Remark::friendship)
    ).apply(i, BookPage.Remark::new));

    private static final MapCodec<List<BookPage.Remark>> REMARKS = REMARK.listOf().optionalFieldOf("remarks", List.of());

    private static final Map<String, MapCodec<? extends BookPage>> PAGES = Map.of(
            "text", RecordCodecBuilder.<BookPage.Text>mapCodec(i -> i.group(
                    Codec.STRING.optionalFieldOf("title").forGetter(BookPage.Text::title),
                    Codec.STRING.fieldOf("text").forGetter(BookPage.Text::text),
                    Codec.STRING.optionalFieldOf("picture").forGetter(BookPage.Text::picture),
                    Codec.STRING.optionalFieldOf("needs").forGetter(BookPage.Text::needs),
                    REMARKS.forGetter(BookPage.Text::remarks)
            ).apply(i, BookPage.Text::new)),
            "recipes", RecordCodecBuilder.<BookPage.Recipes>mapCodec(i -> i.group(
                    Codec.STRING.listOf(1, 3).fieldOf("recipes").forGetter(BookPage.Recipes::recipes),
                    Codec.STRING.optionalFieldOf("text", "").forGetter(BookPage.Recipes::text),
                    REMARKS.forGetter(BookPage.Recipes::remarks)
            ).apply(i, BookPage.Recipes::new)),
            "machine", RecordCodecBuilder.<BookPage.Machine>mapCodec(i -> i.group(
                    Codec.STRING.validate(id -> BookMachinesFile.machines().machines().containsKey(id) ? DataResult.success(id)
                            : DataResult.error(() -> "There is no machine " + id)).fieldOf("machine").forGetter(BookPage.Machine::machine),
                    Codec.STRING.optionalFieldOf("text", "").forGetter(BookPage.Machine::text),
                    REMARKS.forGetter(BookPage.Machine::remarks)
            ).apply(i, BookPage.Machine::new)),
            "live", RecordCodecBuilder.<BookPage.Live>mapCodec(i -> i.group(
                    Codecs.SUBJECT.fieldOf("about").forGetter(BookPage.Live::subject),
                    REMARKS.forGetter(BookPage.Live::remarks)
            ).apply(i, BookPage.Live::new)));

    static final Codec<BookPage> PAGE = Codec.STRING.dispatch("type", page -> switch (page) {
        case BookPage.Text text -> "text";
        case BookPage.Recipes recipes -> "recipes";
        case BookPage.Machine machine -> "machine";
        case BookPage.Live live -> "live";
    }, type -> PAGES.getOrDefault(type, PAGES.get("text")));

    /** For sending them to players. */
    public static final Codec<Chapter> CHAPTER = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Chapter::id),
            Codec.INT.fieldOf("order").forGetter(Chapter::order),
            Codec.STRING.fieldOf("title").forGetter(Chapter::title),
            Codec.STRING.fieldOf("icon").forGetter(Chapter::icon),
            Codec.STRING.optionalFieldOf("unlocked_by").forGetter(Chapter::unlockedBy),
            Codec.STRING.fieldOf("hint").forGetter(Chapter::hint),
            PAGE.listOf().fieldOf("pages").forGetter(Chapter::pages)
    ).apply(i, Chapter::new));

    /** @param pages not read yet, so that one bad page doesn't take the others with it */
    public record ChapterFile(int order, String title, String icon, Optional<String> unlockedBy, String hint, List<Dynamic<?>> pages) {
        public static final Codec<ChapterFile> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("order").forGetter(ChapterFile::order),
                Codec.STRING.optionalFieldOf("title", "").forGetter(ChapterFile::title),
                Codec.STRING.fieldOf("icon").forGetter(ChapterFile::icon),
                Codec.STRING.optionalFieldOf("unlocked_by").forGetter(ChapterFile::unlockedBy),
                Codec.STRING.optionalFieldOf("hint", "").forGetter(ChapterFile::hint),
                Codec.PASSTHROUGH.listOf().fieldOf("pages").forGetter(ChapterFile::pages)
        ).apply(i, ChapterFile::new));

        /** Bad pages are left out and written to the log. */
        public Chapter read(String id) {
            var good = new ArrayList<BookPage>();
            for (int i = 0; i < pages.size(); i++) {
                int number = i + 1;
                PAGE.parse(pages.get(i)).resultOrPartial(error -> LOGGER.error("Page {} of the chapter {} is left out: {}", number, id, error))
                        .ifPresent(good::add);
            }
            return new Chapter(id, order, title, icon, unlockedBy, hint, good);
        }
    }

    public BookLoader() {
        super(ChapterFile.CODEC, FileToIdConverter.json("book"));
    }

    public static BookIndex index() {
        return index;
    }

    @Override
    protected void apply(Map<Identifier, ChapterFile> files, ResourceManager manager, ProfilerFiller profiler) {
        index = new BookIndex(files.entrySet().stream().map(file -> file.getValue().read(file.getKey().toString())).toList());
    }
}
