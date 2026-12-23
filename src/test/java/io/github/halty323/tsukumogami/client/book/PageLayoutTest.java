package io.github.halty323.tsukumogami.client.book;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.halty323.tsukumogami.client.book.PageLayout.Section;
import io.github.halty323.tsukumogami.client.book.PageLayout.Side;
import io.github.halty323.tsukumogami.client.book.PageLayout.Start;
import io.github.halty323.tsukumogami.core.BookPage;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.junit.jupiter.api.Test;

class PageLayoutTest {
    private static final int SHORT = Paper.SHORT_PAGE_HEIGHT;
    private static final BookPage PAGE = new BookPage.Live(BookPage.Subject.BLANK, List.of());

    private record Thing(int height, boolean staysWithNext) implements Element {
        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {}
    }

    private static Section section(String key, Start start, Element... elements) {
        return new Section(key, PAGE, start, List.of(elements));
    }

    private static Element[] rows(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Thing(Paper.LINE, false)).toArray(Element[]::new);
    }

    private static int bottom(Side side) {
        return side.things.stream().mapToInt(placed -> placed.y() + placed.element().height()).max().orElse(0);
    }

    private static List<String> keys(Side side) {
        return side.sections.stream().map(Section::key).toList();
    }

    @Test void nothingLeavesThePage() {
        var sections = new ArrayList<Section>();
        for (int i = 1; i < 40; i++) sections.add(section(String.valueOf(i), Start.values()[i % 3], rows(i)));
        var sides = PageLayout.of(sections, SHORT);
        assertEquals(0, sides.size() % 2, "there's half a leaf");
        for (int i = 0; i < sides.size(); i++) {
            assertTrue(bottom(sides.get(i)) <= (i % 2 == 0 ? SHORT : Paper.PAGE_HEIGHT), "side " + i + " is too full");
        }
        assertEquals(39 * 40 / 2, sides.stream().flatMap(side -> side.things.stream()).filter(placed -> placed.element() instanceof Thing).count());
    }

    @Test void shortSectionsShareAPage() {
        var sides = PageLayout.of(List.of(section("a", Start.ANYWHERE, rows(3)), section("b", Start.ANYWHERE, rows(3)),
                section("c", Start.ON_A_NEW_PAGE, rows(3)), section("d", Start.ON_THE_LEFT, rows(3))), SHORT);
        assertEquals(List.of(List.of("a", "b"), List.of("c"), List.of("d"), List.of()), sides.stream().map(PageLayoutTest::keys).toList());
    }

    @Test void titlesStayWithTheirText() {
        var sides = PageLayout.of(List.of(section("a", Start.ANYWHERE, new Thing(SHORT - 15, false),
                new Thing(10, true), new Element.Space(3), new Thing(10, false))), SHORT);
        assertEquals(1, sides.getFirst().things.size());
        assertEquals(3, sides.get(1).things.size());
    }

    @Test void whatIsTooLargeForAPageStillAppears() {
        var sides = PageLayout.of(List.of(section("a", Start.ANYWHERE, new Thing(500, true), new Thing(10, false))), SHORT);
        assertEquals(2, sides.stream().mapToInt(side -> side.things.size()).sum());
    }

    @Test void emptyBookHasTwoPages() {
        assertEquals(2, PageLayout.of(List.of(), SHORT).size());
    }
}
