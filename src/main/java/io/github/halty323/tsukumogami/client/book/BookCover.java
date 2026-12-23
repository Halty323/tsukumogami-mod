package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Friendship;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.item.ItemStack;

/** The closed book looks at the player and says something, once for each step of the friendship. */
final class BookCover {
    static final int WIDTH = 150;
    private static final Identifier SHEET = Tsukumogami.id("textures/gui/book_covers.png");
    private static final int SHEET_WIDTH = 768;
    private static final int SHEET_HEIGHT = 256;
    private static final int[] COLORS = {0xFF4C535F, 0xFF3E4E6C, 0xFF2F4576, 0xFF2C3F86, 0xFF2F3896};

    private static final float EYE_SCALE = 2;
    private static final int EYE_X = 36;
    private static final int EYE_Y = 10;
    private static final int PAPER = 0xFFEEE2C4;
    private static final int PAPER_EDGE = 0xFFBCA87E;
    /** The slip with its words is wider than the book itself. */
    private static final int PAPER_LEFT = -24;
    private static final int PAPER_RIGHT = WIDTH + 24;
    private static final int PAPER_BOTTOM = Paper.HEIGHT - 10;
    private static final int BORDER = 6;
    private static final int LETTERS_PER_TICK = 2;
    /** When the server doesn't answer, there's nothing to wait for. */
    private static final int LONGEST_WAIT = 60;

    private int waited;
    private int letters;

    static int color(Friendship stage) {
        return COLORS[stage.ordinal()];
    }

    void tick() {
        if (BookInbox.scene().isPresent()) letters += LETTERS_PER_TICK;
        else waited++;
    }

    /** @return whether everything has been said, so that the book can open */
    boolean skip() {
        var text = BookInbox.scene();
        if (text.isEmpty()) return waited > LONGEST_WAIT;
        if (letters >= text.get().length()) return true;
        letters = text.get().length();
        return false;
    }

    /** @param open from 0 when it's closed to 1 when only its edge can be seen */
    void draw(GuiGraphicsExtractor graphics, Font font, ItemStack book, Friendship stage, int left, int top, float open) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(left, top).scale(1 - open, 1);
        graphics.blit(GuiPipeline.TEXTURED, SHEET, 0, 0, stage.ordinal() * WIDTH, 0, WIDTH, Paper.HEIGHT, SHEET_WIDTH, SHEET_HEIGHT);
        graphics.pose().popMatrix();
        if (open > 0) return;
        BookEye.draw(graphics, book, left + EYE_X, top + EYE_Y, EYE_SCALE, color(stage));
        BookInbox.scene().ifPresent(text -> drawText(graphics, font, book, text, left, top));
    }

    /** The paper is as large as the whole text from the beginning, so that nothing jumps. */
    private void drawText(GuiGraphicsExtractor graphics, Font font, ItemStack book, String text, int left, int top) {
        List<FormattedCharSequence> all = font.split(Component.literal(text), PAPER_RIGHT - PAPER_LEFT - 2 * BORDER);
        int height = (all.size() + 1) * Paper.LINE + 2 * BORDER + 2;
        int bottom = top + PAPER_BOTTOM;
        graphics.fill(left + PAPER_LEFT - 1, bottom - height - 1, left + PAPER_RIGHT + 1, bottom + 1, PAPER_EDGE);
        graphics.fill(left + PAPER_LEFT, bottom - height, left + PAPER_RIGHT, bottom, PAPER);
        int x = left + PAPER_LEFT + BORDER;
        int y = bottom - height + BORDER;
        graphics.text(font, book.getHoverName(), x, y, Paper.PALE_INK, false);
        // Splits the whole text, because a word that is still being written mustn't jump to the next line.
        int lettersLeft = Math.min(letters, text.length());
        for (var row : all) {
            y += Paper.LINE;
            var shown = new FirstLetters(row, lettersLeft);
            graphics.text(font, shown, x, y, Paper.INK, false);
            lettersLeft -= shown.length() + 1;
            if (lettersLeft <= 0) break;
        }
    }

    private record FirstLetters(FormattedCharSequence all, int count) implements FormattedCharSequence {
        @Override
        public boolean accept(FormattedCharSink output) {
            int[] seen = {0};
            all.accept((position, style, letter) -> seen[0]++ < count && output.accept(position, style, letter));
            return true;
        }

        int length() {
            int[] seen = {0};
            all.accept((position, style, letter) -> seen[0]++ >= 0);
            return seen[0];
        }
    }
}
