package io.github.halty323.tsukumogami.client.book;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** One thing on a page, such as a line of text or a recipe. */
interface Element {
    int height();

    /** @param x the left end of the text on the page */
    void draw(GuiGraphicsExtractor graphics, int x, int y);

    /** What the narrator says about it. */
    default @Nullable Component spoken() {
        return null;
    }

    /** What shows up under the mouse. The position is measured from the upper left corner of this element. */
    default List<Component> tooltip(double x, double y) {
        return List.of();
    }

    /** The section where a click leads. */
    default @Nullable String linkAt(double x, double y) {
        return null;
    }

    /** Whether it mustn't be the last thing on a page, like a title. */
    default boolean staysWithNext() {
        return false;
    }

    /** Whether it's pointless as the first thing on a page. */
    default boolean isOnlySpace() {
        return false;
    }

    record Space(int height) implements Element {
        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {}

        @Override
        public boolean isOnlySpace() {
            return true;
        }
    }
}
