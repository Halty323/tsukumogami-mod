package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.core.BookPage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Spreads the sections of a chapter over the pages of the book. Two pages lie side by side, and the first is on the left. */
final class PageLayout {
    /** Around the ornament between two sections. */
    private static final int BREATH = 5;

    enum Start {
        /** Below the last section, if all of this one fits there. */
        ANYWHERE,
        ON_A_NEW_PAGE,
        /** For things that need two pages side by side. */
        ON_THE_LEFT
    }

    /** @param page where the book finds its remarks about this section */
    record Section(String key, BookPage page, Start start, List<Element> elements) {}

    record Placed(Element element, int y) {}

    /** One side of a leaf. */
    static final class Side {
        final List<Placed> things = new ArrayList<>();
        final List<Section> sections = new ArrayList<>();
        private int used;
    }

    private final int leftHeight;
    private final List<Side> sides = new ArrayList<>();

    private PageLayout(int leftHeight) {
        this.leftHeight = leftHeight;
    }

    /** @param leftHeight how much room a left page has. Right ones are always {@link Paper#PAGE_HEIGHT} high. */
    static List<Side> of(List<Section> sections, int leftHeight) {
        var layout = new PageLayout(leftHeight);
        for (var section : sections) layout.place(section);
        if (layout.sides.size() % 2 != 0 || layout.sides.isEmpty()) layout.sides.add(new Side());
        if (layout.sides.size() % 2 != 0) layout.sides.add(new Side());
        return layout.sides;
    }

    private int room() {
        return sides.isEmpty() ? 0 : heightOf(sides.size() - 1) - sides.getLast().used;
    }

    private int heightOf(int side) {
        return side % 2 == 0 ? leftHeight : Paper.PAGE_HEIGHT;
    }

    private void turn(Section section) {
        sides.add(new Side());
        sides.getLast().sections.add(section);
    }

    private void place(Section section) {
        int needed = section.elements().stream().mapToInt(Element::height).sum();
        var ornament = new Ornament();
        if (section.start() == Start.ANYWHERE && needed + ornament.height() <= room()) {
            sides.getLast().sections.add(section);
            add(ornament);
        } else {
            if (section.start() == Start.ON_THE_LEFT && sides.size() % 2 != 0) sides.add(new Side());
            turn(section);
        }
        var elements = section.elements();
        for (int i = 0; i < elements.size(); i++) {
            var element = elements.get(i);
            int together = heightWithNext(elements, i);
            boolean isEmpty = sides.getLast().things.isEmpty();
            if (together > room() && !isEmpty && !element.isOnlySpace()) {
                turn(section);
                isEmpty = true;
            }
            if (!element.isOnlySpace() || !isEmpty && element.height() <= room()) add(element);
        }
    }

    /** The height of everything that mustn't be torn apart, from this element on. */
    private static int heightWithNext(List<Element> elements, int from) {
        int last = from;
        while (last + 1 < elements.size() && (elements.get(last).staysWithNext() || last > from && elements.get(last).isOnlySpace())) last++;
        int together = elements.subList(from, last + 1).stream().mapToInt(Element::height).sum();
        return together <= Paper.PAGE_HEIGHT ? together : elements.get(from).height();
    }

    private void add(Element element) {
        var side = sides.getLast();
        side.things.add(new Placed(element, side.used));
        side.used += element.height();
    }

    private record Ornament() implements Element {
        @Override
        public int height() {
            return 7 + 2 * BREATH;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            Paper.ornament(graphics, x + (Paper.TEXT_WIDTH - 48) / 2, y + BREATH);
        }
    }
}
