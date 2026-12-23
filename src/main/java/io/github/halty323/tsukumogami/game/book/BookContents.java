package io.github.halty323.tsukumogami.game.book;

import com.mojang.logging.LogUtils;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.Chapter;
import io.github.halty323.tsukumogami.core.Writing;
import io.github.halty323.tsukumogami.core.Writings;
import io.github.halty323.tsukumogami.game.ruin.WritingLoader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import org.slf4j.Logger;

/**
 * Everything that's written in living books. Players' games can't read data packs, so the server sends it to them.
 *
 * @param recipes by their ids
 */
public record BookContents(List<Chapter> chapters, Map<String, RecipeDisplay> recipes, List<Writing> writings) implements CustomPacketPayload {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final Type<BookContents> TYPE = new Type<>(Tsukumogami.id("book_contents"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BookContents> CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodecTrusted(BookLoader.CHAPTER.listOf()), BookContents::chapters,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, RecipeDisplay.STREAM_CODEC), BookContents::recipes,
            ByteBufCodecs.fromCodecTrusted(WritingLoader.WRITING.listOf()), BookContents::writings,
            BookContents::new);

    @Override
    public Type<BookContents> type() {
        return TYPE;
    }

    /** Leaves out recipes that a data pack has removed. A page without any of its recipes is left out too. */
    public static BookContents of(List<Chapter> chapters, RecipeManager manager, Writings writings) {
        var recipes = new HashMap<String, RecipeDisplay>();
        var complete = new ArrayList<Chapter>();
        for (var chapter : chapters) {
            var pages = new ArrayList<BookPage>();
            for (var page : chapter.pages()) {
                if (page instanceof BookPage.Recipes about) {
                    for (var id : about.recipes()) find(id, manager, recipes, chapter);
                    if (about.recipes().stream().noneMatch(recipes::containsKey)) continue;
                }
                pages.add(page);
            }
            complete.add(new Chapter(chapter.id(), chapter.order(), chapter.title(), chapter.icon(), chapter.unlockedBy(), chapter.hint(), pages));
        }
        return new BookContents(complete, recipes, writings.all());
    }

    private static void find(String id, RecipeManager manager, Map<String, RecipeDisplay> recipes, Chapter chapter) {
        var display = manager.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse(id)))
                .flatMap(recipe -> recipe.value().display().stream().findFirst());
        display.ifPresentOrElse(found -> recipes.put(id, found),
                () -> LOGGER.error("The chapter {} shows the recipe {}, which doesn't exist", chapter.id(), id));
    }
}
