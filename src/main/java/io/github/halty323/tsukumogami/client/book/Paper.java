package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** Where everything is in the pictures that {@code tools/textures/draw_book.py} draws, and the inks. */
final class Paper {
    static final int INK = 0xFF3A2C20;
    static final int PALE_INK = 0xFF8A7658;
    static final int DONE = 0xFF4C7A3A;
    static final int SLOT_COLOR = 0x303A2C20;

    /** The open book without its bookmarks. */
    static final int WIDTH = 310;
    static final int HEIGHT = 200;
    static final int FOLD = WIDTH / 2;
    /** How far the bookmarks stick out above. */
    static final int TABS = 20;
    static final int TEXT_WIDTH = 126;
    static final int LEFT_PAGE = 17;
    static final int RIGHT_PAGE = 168;
    static final int TOP = 13;
    static final int LINE = 10;
    /** How much of a page can be written on. The book's own words are at the foot of the left one. */
    static final int PAGE_HEIGHT = 164;
    static final int REMARK_TOP = 139;
    static final int SHORT_PAGE_HEIGHT = REMARK_TOP - TOP - 3;

    static final int TURN_WIDTH = 20;
    static final int TURN_HEIGHT = 11;
    static final int FRAME = 40;
    static final int COMPASS = 64;

    private static final Identifier SHEET = Tsukumogami.id("textures/gui/book.png");
    private static final Identifier PAGES = Tsukumogami.id("textures/gui/book_pages.png");
    private static final int SHEET_WIDTH = 512;
    private static final int SHEET_HEIGHT = 256;
    private static final int TAB = 24;

    private Paper() {}

    /** @param from the first column of the book that is drawn, @param width how many columns */
    static void open(GuiGraphicsExtractor graphics, int left, int top, int from, int width, int cover) {
        graphics.blit(GuiPipeline.TEXTURED, SHEET, left + from, top, from, 0, width, HEIGHT, SHEET_WIDTH, SHEET_HEIGHT, cover);
        graphics.blit(GuiPipeline.TEXTURED, PAGES, left + from, top, from, 0, width, HEIGHT, WIDTH, HEIGHT);
    }

    static void tab(GuiGraphicsExtractor graphics, int x, int y, int height, boolean open, int color) {
        picture(graphics, x, y, open ? 320 : 352, 0, TAB, height, color);
    }

    static void newsDot(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 384, 0, 6, 6, -1);
    }

    static void frame(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 400, 0, FRAME, FRAME, -1);
    }

    static void compass(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 320, 32, COMPASS, COMPASS, -1);
    }

    /** Points up. */
    static void needle(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 392, 32, COMPASS, COMPASS, -1);
    }

    static void ornament(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 320, 104, 48, 7, -1);
    }

    static void remarkLine(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 320, 116, TEXT_WIDTH, 3, -1);
    }

    static void arrow(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 320, 124, 12, 9, -1);
    }

    /** Turns the page. */
    static void turnArrow(GuiGraphicsExtractor graphics, int x, int y, boolean forward, int color) {
        picture(graphics, x, y, forward ? 320 : 344, 144, TURN_WIDTH, TURN_HEIGHT, color);
    }

    static void moustache(GuiGraphicsExtractor graphics, int x, int y) {
        picture(graphics, x, y, 340, 124, 16, 16, -1);
    }

    private static void picture(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height, int color) {
        graphics.blit(GuiPipeline.TEXTURED, SHEET, x, y, u, v, width, height, SHEET_WIDTH, SHEET_HEIGHT, color);
    }
}
