package io.github.halty323.tsukumogami.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;

/** A field that shows one of several things, and opens a list with all of them. The screen draws the open list last, above everything else. */
final class Dropdown<T> extends AbstractButton {
    /**
     * @param explained one short line about it
     * @param warning   what is still missing for it. Such options are grey, but they still can be chosen
     */
    record Option<T>(T value, Component name, Optional<Component> explained, Optional<Component> warning, Optional<Identifier> picture) {
        Option(T value, Component name) {
            this(value, name, Optional.empty(), Optional.empty(), Optional.empty());
        }

        private int height() {
            return explained.isPresent() || warning.isPresent() ? 2 * LINE + 2 : LINE + 3;
        }
    }

    static final int HEIGHT = 14;
    private static final int LINE = 9;
    private static final int ICON = 12;
    private static final int MARGIN = 3;
    private static final int ARROW = 9;
    private static final int WIDEST = 230;
    private static final int TALLEST = 170;
    private static final int FIELD = 0xFF2B2320;
    private static final int LIST = 0xF8241D1A;
    private static final int EDGE = 0xFF8A6A44;
    private static final int LIT = 0xFFE8C48A;
    private static final int CHOSEN = 0xFF4A3828;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int GREY = 0xFFA89C90;
    private static final int DARK = 0xFF7E746A;
    private static final int WARNING = 0xFFE09060;

    private final Font font;
    private final List<Option<T>> options;
    private final int chosen;
    private final Consumer<T> choose;
    private boolean isOpen;
    private int marked;
    private int scrolled;
    // Where the list is while it's open.
    private int listX;
    private int listY;
    private int listWidth;
    private int listHeight;

    Dropdown(Font font, int x, int y, int width, Component label, List<Option<T>> options, int chosen, Consumer<T> choose) {
        super(x, y, width, HEIGHT, Component.empty().append(label).append(": ").append(options.get(chosen).name()));
        this.font = font;
        this.options = options;
        this.chosen = chosen;
        this.choose = choose;
    }

    boolean isOpen() {
        return isOpen;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        isOpen = !isOpen;
        marked = chosen;
        scrolled = 0;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        graphics.fill(getX(), getY(), getRight(), getBottom(), isHighlighted() || isOpen ? LIT : EDGE);
        graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, FIELD);
        extractOption(graphics, options.get(chosen), getX() + 1, getY() + 1, getWidth() - ARROW - MARGIN, false);
        for (int i = 0; i < 3; i++) {
            graphics.fill(getRight() - ARROW + i, getY() + 5 + i, getRight() - ARROW + 5 - i, getY() + 6 + i, isOpen ? LIT : GREY);
        }
    }

    private void extractOption(GuiGraphicsExtractor graphics, Option<T> option, int x, int y, int width, boolean inList) {
        int left = x + MARGIN + (option.picture().isPresent() ? ICON : 0);
        option.picture().ifPresent(picture -> graphics.blitSprite(GuiPipeline.TEXTURED, picture, x + 1, y, ICON, ICON));
        int room = x + width - left;
        boolean isGrey = inList && option.warning().isPresent();
        graphics.text(font, Language.getInstance().getVisualOrder(shorten(option.name(), room)), left, y + 2, isGrey ? GREY : TEXT, false);
        if (!inList) return;
        var below = option.warning().or(option::explained);
        int color = isGrey ? WARNING : DARK;
        below.ifPresent(text -> graphics.text(font, Language.getInstance().getVisualOrder(shorten(text, x + width - left)), left, y + 2 + LINE, color, false));
    }

    private FormattedText shorten(Component text, int width) {
        return font.width(text) <= width ? text
                : FormattedText.composite(font.substrByWidth(text, width - font.width("…")), FormattedText.of("…"));
    }

    // The open list

    private int fullHeight() {
        return options.stream().mapToInt(Option::height).sum();
    }

    private void measure(int screenWidth, int screenHeight) {
        int widest = options.stream().mapToInt(option -> Math.max(font.width(option.name()),
                Math.max(option.explained().map(font::width).orElse(0), option.warning().map(font::width).orElse(0)))
                + (option.picture().isPresent() ? ICON : 0)).max().orElse(0) + 3 * MARGIN;
        listWidth = Math.min(screenWidth - 4, Math.clamp(widest, getWidth(), WIDEST));
        listHeight = Math.min(Math.min(fullHeight(), TALLEST), screenHeight - 4);
        listX = Math.min(getX(), screenWidth - listWidth - 2);
        listY = Math.max(2, Math.min(getBottom(), screenHeight - listHeight - 2));
        scrolled = Math.clamp(scrolled, 0, fullHeight() - listHeight);
    }

    void extractList(GuiGraphicsExtractor graphics) {
        measure(graphics.guiWidth(), graphics.guiHeight());
        graphics.nextStratum();
        graphics.fill(listX - 1, listY - 1, listX + listWidth + 1, listY + listHeight + 1, EDGE);
        graphics.fill(listX, listY, listX + listWidth, listY + listHeight, LIST);
        int pointed = optionAt(graphics.mouseX(), graphics.mouseY());
        if (pointed >= 0) marked = pointed;
        graphics.enableScissor(listX, listY, listX + listWidth, listY + listHeight);
        int y = listY - scrolled;
        for (int i = 0; i < options.size(); i++) {
            var option = options.get(i);
            if (i == chosen) graphics.fill(listX, y, listX + listWidth, y + option.height(), CHOSEN);
            if (i == marked) graphics.outline(listX, y, listWidth, option.height(), LIT);
            extractOption(graphics, option, listX + 1, y + 1, listWidth - 2, true);
            y += option.height();
        }
        graphics.disableScissor();
        if (fullHeight() > listHeight) {
            int bar = Math.max(8, listHeight * listHeight / fullHeight());
            int at = listY + (listHeight - bar) * scrolled / (fullHeight() - listHeight);
            graphics.fill(listX + listWidth - 2, at, listX + listWidth, at + bar, LIT);
        }
    }

    private int optionAt(double x, double y) {
        if (x < listX || x >= listX + listWidth || y < listY || y >= listY + listHeight) return -1;
        double left = y - listY + scrolled;
        for (int i = 0; i < options.size(); i++) {
            left -= options.get(i).height();
            if (left < 0) return i;
        }
        return -1;
    }

    /** While the list is open, every click is for it. */
    void clickList(MouseButtonEvent event) {
        int option = optionAt(event.x(), event.y());
        isOpen = false;
        if (option >= 0) choose(option);
    }

    private void choose(int option) {
        isOpen = false;
        playDownSound(Minecraft.getInstance().getSoundManager());
        if (option != chosen) choose.accept(options.get(option).value());
    }

    void scrollList(double lines) {
        scrolled = Math.clamp(scrolled - (int) Math.round(lines * 2 * LINE), 0, Math.max(0, fullHeight() - listHeight));
    }

    /** @return whether the list knows this key */
    boolean pressInList(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> isOpen = false;
            case InputConstants.KEY_UP -> mark(marked - 1);
            case InputConstants.KEY_DOWN -> mark(marked + 1);
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> choose(marked);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void mark(int option) {
        marked = Math.floorMod(option, options.size());
        int above = options.stream().limit(marked).mapToInt(Option::height).sum();
        int height = options.get(marked).height();
        scrolled = Math.clamp(scrolled, above + height - listHeight, above);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
