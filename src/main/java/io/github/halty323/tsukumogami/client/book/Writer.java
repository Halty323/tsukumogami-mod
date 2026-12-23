package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.game.notes.Checklist;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** Puts text into lines that fit on a page. */
final class Writer {
    static final int GAP = 4;
    private static final int NUMBER_WIDTH = 12;
    private static final int BOX = 7;
    private static final int BOX_WIDTH = 13;
    private static final int LINK_HEIGHT = 9;
    private static final Pattern NUMBERED = Pattern.compile("(\\d+\\.) (.*)");
    /** A word or a few with a colon behind, such as "Grumpy: ". */
    private static final Pattern TERM = Pattern.compile("([^:.,]{2,26}): (.+)");
    private static final Pattern KEY = Pattern.compile("\\{(key\\.[a-z_.]+)}");

    final Font font;
    private final List<Element> elements = new ArrayList<>();

    Writer(Font font) {
        this.font = font;
    }

    List<Element> elements() {
        return List.copyOf(elements);
    }

    void add(Element element) {
        elements.add(element);
    }

    void space(int height) {
        add(new Element.Space(height));
    }

    void title(Component text) {
        var rows = font.split(text.copy().withStyle(ChatFormatting.BOLD), Paper.TEXT_WIDTH);
        for (int i = 0; i < rows.size(); i++) add(new Row(font, rows.get(i), 0, Paper.INK, null, i == 0 ? text : null, true));
        space(GAP);
    }

    void text(Component text, int color) {
        text(text, color, 0, null);
    }

    void step(Checklist.Step step) {
        text(step.text(), step.done() ? Paper.DONE : Paper.INK, BOX_WIDTH, new Box(font, step.done()));
    }

    /** What's written in a data pack. A line of it is a paragraph, and can be a step or explain a word. */
    void paragraphs(String text) {
        for (var line : text.split("\n")) {
            var known = withKeys(line);
            var numbered = NUMBERED.matcher(known);
            if (numbered.matches()) {
                text(emphasized(numbered.group(2)), Paper.INK, NUMBER_WIDTH, new Number(font, numbered.group(1)));
            } else {
                text(emphasized(known), Paper.INK);
            }
        }
    }

    /** {@code {key.use}} becomes the key that the player uses for that. */
    static String withKeys(String text) {
        return KEY.matcher(text).replaceAll(found -> Matcher.quoteReplacement(
                "[" + Component.keybind(found.group(1)).getString() + "]"));
    }

    private static MutableComponent emphasized(String text) {
        var term = TERM.matcher(text);
        if (!term.matches()) return Component.literal(text);
        return Component.literal(term.group(1) + ":").withStyle(ChatFormatting.BOLD)
                .append(Component.literal(" " + term.group(2)).withStyle(style -> style.withBold(false)));
    }

    /** @param mark in front of the first line */
    private void text(Component text, int color, int indent, @Nullable Mark mark) {
        for (var row : font.split(text, Paper.TEXT_WIDTH - indent)) {
            boolean isFirst = mark != null || elements.isEmpty() || elements.getLast().isOnlySpace();
            add(new Row(font, row, indent, color, mark, isFirst ? text : null, false));
            mark = null;
        }
        space(GAP);
    }

    /** Leads to another section of the book. */
    void link(Component text, String section) {
        var row = font.split(text, Paper.TEXT_WIDTH - 16);
        add(new Link(font, row.isEmpty() ? FormattedCharSequence.EMPTY : row.getFirst(), text, section));
        space(GAP);
    }

    interface Mark {
        void draw(GuiGraphicsExtractor graphics, int x, int y, int color);
    }

    private record Box(Font font, boolean ticked) implements Mark {
        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int color) {
            graphics.outline(x, y, BOX, BOX, color);
            if (ticked) graphics.text(font, "\u2714", x, y - 1, color, false);
        }
    }

    private record Number(Font font, String number) implements Mark {
        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y, int color) {
            graphics.text(font, number, x, y, Paper.PALE_INK, false);
        }
    }

    record Row(Font font, FormattedCharSequence text, int indent, int color, @Nullable Mark mark, @Nullable Component spoken,
               boolean staysWithNext) implements Element {
        @Override
        public int height() {
            return Paper.LINE;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            if (mark != null) mark.draw(graphics, x, y, color);
            graphics.text(font, text, x + indent, y, color, false);
        }
    }

    private record Link(Font font, FormattedCharSequence text, Component spoken, String section) implements Element {
        @Override
        public int height() {
            return LINK_HEIGHT;
        }

        private Optional<String> target(double x, double y) {
            return x >= 0 && y >= 0 && x < 16 + font.width(text) && y < LINK_HEIGHT ? Optional.of(section) : Optional.empty();
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            Paper.arrow(graphics, x, y);
            int right = x + 16 + font.width(text);
            boolean isUnderMouse = target(graphics.mouseX() - x, graphics.mouseY() - y).isPresent();
            graphics.text(font, text, x + 16, y, isUnderMouse ? 0xFFB03A2E : Paper.INK, false);
            graphics.fill(x + 16, y + 9, right, y + 10, isUnderMouse ? 0xFFB03A2E : Paper.PALE_INK);
        }

        @Override
        public String linkAt(double x, double y) {
            return target(x, y).orElse(null);
        }
    }
}
