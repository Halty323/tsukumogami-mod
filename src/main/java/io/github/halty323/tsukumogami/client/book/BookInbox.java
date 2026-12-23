package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.FlyingLight;
import io.github.halty323.tsukumogami.core.BookIndex;
import io.github.halty323.tsukumogami.core.Writings;
import io.github.halty323.tsukumogami.game.book.BookContents;
import io.github.halty323.tsukumogami.game.net.BookScene;
import io.github.halty323.tsukumogami.game.net.ChaptersLearned;
import io.github.halty323.tsukumogami.game.net.ShutBook;
import io.github.halty323.tsukumogami.game.net.WritingFound;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/** What the server has sent for the book, and where the player opens it next. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class BookInbox {
    private static final int NEW_CHAPTER_COLOR = 0xF2C14E;
    private static final int PAPER_COLOR = 0xE8DAB2;
    private static final int LIGHTS = 24;

    /**
     * A place in the book.
     *
     * @param chapter null when only the section is known
     * @param section null for the beginning of the chapter
     * @param further how many times the page is turned after the section begins
     */
    record Bookmark(@Nullable String chapter, @Nullable String section, int further) {}

    private static BookIndex index = BookIndex.EMPTY;
    private static Map<String, RecipeDisplay> recipes = Map.of();
    private static Writings writings = Writings.NONE;
    private static @Nullable Bookmark bookmark;
    private static @Nullable String scene;

    private BookInbox() {}

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(BookContents.TYPE, (contents, context) -> {
            index = new BookIndex(contents.chapters());
            recipes = contents.recipes();
            writings = new Writings(contents.writings());
        });
        event.register(ChaptersLearned.TYPE, (learned, context) -> learn(new Bookmark(learned.chapter(), null, 0), NEW_CHAPTER_COLOR));
        event.register(WritingFound.TYPE, (found, context) -> learn(new Bookmark(Pages.FOUND_WRITINGS, Pages.WRITING + found.writing(), 0), PAPER_COLOR));
        event.register(BookScene.TYPE, (started, context) -> scene = started.text());
        event.register(ShutBook.TYPE, (shut, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof BookScreen book) book.onClose();
        });
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        index = BookIndex.EMPTY;
        recipes = Map.of();
        writings = Writings.NONE;
        bookmark = null;
        scene = null;
    }

    private static void learn(Bookmark at, int color) {
        var minecraft = Minecraft.getInstance();
        // Those who are reading see the new bookmark by themselves.
        if (minecraft.gui.screen() instanceof BookScreen) return;
        bookmark = at;
        var window = minecraft.getWindow();
        var random = RandomSource.create();
        var from = new ArrayList<Vector2f>();
        for (int i = 0; i < LIGHTS; i++) {
            from.add(new Vector2f(window.getGuiScaledWidth() / 2F + Mth.nextFloat(random, -40, 40),
                    window.getGuiScaledHeight() / 3F + Mth.nextFloat(random, -12, 12)));
        }
        FlyingLight.start(from, color);
    }

    /** At what the player has just learned about the gear of this spirit. */
    public static void openNextAt(UUID spirit, boolean machine) {
        bookmark = new Bookmark(null, (machine ? Pages.MACHINE : Pages.RITUAL) + spirit, 0);
    }

    static BookIndex index() {
        return index;
    }

    static Writings writings() {
        return writings;
    }

    static Optional<RecipeDisplay> recipe(String id) {
        return Optional.ofNullable(recipes.get(id));
    }

    /** What the player has learned last, or where they closed the book since then. */
    static Optional<Bookmark> bookmark() {
        return Optional.ofNullable(bookmark);
    }

    static void leaveBookmark(Bookmark here) {
        bookmark = here;
    }

    /** What the book wants to say before it lets anybody read. It waits until somebody has heard all of it. */
    static Optional<String> scene() {
        return Optional.ofNullable(scene);
    }

    static void sceneIsOver() {
        scene = null;
    }
}
