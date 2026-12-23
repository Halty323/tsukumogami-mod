package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTooltip;
import io.github.halty323.tsukumogami.game.notes.Checklist;
import io.github.halty323.tsukumogami.game.notes.Whereabouts;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** One page about growing gear, and one for each item the player has learned something about. The steps tick themselves. */
final class NotebookScreen extends Screen {
    private static final Identifier PAPER = Tsukumogami.id("textures/gui/notebook.png");
    private static final int PAPER_FILE_SIZE = 256;
    private static final int WIDTH = 248;
    private static final int HEIGHT = 200;
    private static final int MARGIN = 16;
    private static final int LINE_HEIGHT = 10;
    private static final int GAP = 4;
    private static final int BOX = 7;
    private static final int BOX_SPACE = 13;
    private static final int ICON = 32;
    private static final int INK = 0xFF3A2C20;
    private static final int PALE_INK = 0xFF8A7658;
    private static final int DONE = 0xFF4C7A3A;

    /** @param box whether it starts with a box, and whether that is ticked */
    private record Row(FormattedCharSequence text, int x, int y, int color, Optional<Boolean> box) {}

    private final List<Row> rows = new ArrayList<>();
    private ItemStack icon = ItemStack.EMPTY;
    /** 0 is the page about growing gear. */
    private int number;
    private int nextY;
    private PageButton back;
    private PageButton forward;

    NotebookScreen() {
        super(Component.translatable("item.tsukumogami.notebook"));
    }

    @Override
    protected void init() {
        if (rows.isEmpty() && !pages().isEmpty()) number = 1;
        back = addRenderableWidget(new PageButton(left() + MARGIN, top() + HEIGHT - 20, false, button -> turn(-1), true));
        forward = addRenderableWidget(new PageButton(left() + WIDTH - MARGIN - 23, top() + HEIGHT - 20, true, button -> turn(1), true));
        write();
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return Math.max(2, (height - HEIGHT) / 2);
    }

    private List<Page> pages() {
        return minecraft.player.getData(ModAttachments.NOTES).pages();
    }

    private void turn(int by) {
        number = Math.clamp(number + by, 0, pages().size());
        write();
    }

    @Override
    public void tick() {
        write();
    }

    private void write() {
        rows.clear();
        icon = ItemStack.EMPTY;
        number = Math.min(number, pages().size());
        back.setVisible(number > 0);
        forward.setVisible(number < pages().size());
        nextY = top() + MARGIN;
        if (number == 0) writeIntroduction();
        else writePage(pages().get(number - 1));
    }

    private void writeIntroduction() {
        add(Component.translatable("tsukumogami.notes.title"), INK);
        nextY += 2 * GAP;
        for (int i = 1; i <= 5; i++) add(Component.translatable("tsukumogami.notes.intro." + i), INK);
    }

    private void writePage(Page page) {
        icon = Whereabouts.find(minecraft.player, page.spirit()).map(Whereabouts::gear)
                .orElseGet(() -> new ItemStack(GearItems.of(page.body())));
        int indent = ICON + 8;
        nextY += 5;
        add(Component.translatable("tsukumogami.notes.gear", page.spiritName(),
                Component.translatable(GearItems.of(page.body()).getDescriptionId())), INK, indent);
        add(page.ritual().map(ritual -> Component.translatable("tsukumogami.notes.next_ritual",
                Component.translatable("tsukumogami.rarity." + nameOfNextRarity(ritual))))
                .orElseGet(() -> Component.translatable("tsukumogami.notes.until_next_ritual")), PALE_INK, indent);
        nextY = Math.max(nextY, top() + MARGIN + ICON + 2 * GAP);
        for (var step : Checklist.of(minecraft.player, page)) {
            add(step.text(), step.done() ? DONE : INK, BOX_SPACE, Optional.of(step.done()));
        }
    }

    private static String nameOfNextRarity(Ritual ritual) {
        return switch (ritual) {
            case Ritual.Thanks thanks -> "uncommon";
            case Ritual.Waterfall waterfall -> "rare";
            case Ritual.Remembered remembered -> "epic";
            case Ritual.Tales tales -> "legendary";
        };
    }

    private void add(Component text, int color) {
        add(text, color, 0);
    }

    private void add(Component text, int color, int indent) {
        add(text, color, indent, Optional.empty());
    }

    private void add(Component text, int color, int indent, Optional<Boolean> box) {
        for (var row : font.split(text, WIDTH - 2 * MARGIN - indent)) {
            rows.add(new Row(row, left() + MARGIN + indent, nextY, color, box));
            box = Optional.empty();
            nextY += LINE_HEIGHT;
        }
        nextY += GAP;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, PAPER, left(), top(), 0, 0, WIDTH, HEIGHT, PAPER_FILE_SIZE, PAPER_FILE_SIZE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (!icon.isEmpty()) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(left() + MARGIN, top() + MARGIN).scale(ICON / 16F, ICON / 16F);
            graphics.item(icon, 0, 0);
            graphics.pose().popMatrix();
        }
        for (var row : rows) {
            graphics.text(font, row.text(), row.x(), row.y(), row.color(), false);
            row.box().ifPresent(ticked -> drawBox(graphics, row.x() - BOX_SPACE, row.y(), ticked));
        }
    }

    private void drawBox(GuiGraphicsExtractor graphics, int x, int y, boolean ticked) {
        graphics.outline(x, y, BOX, BOX, ticked ? DONE : INK);
        if (ticked) graphics.text(font, "\u2714", x, y - 1, DONE, false);
    }

    @Override
    public Component getNarrationMessage() {
        if (number == 0) return Component.translatable("tsukumogami.notes.title");
        return Component.translatable("tsukumogami.notes.gear", pages().get(number - 1).spiritName(),
                Component.translatable(GearItems.of(pages().get(number - 1).body()).getDescriptionId()));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isLeft() || event.isRight()) {
            turn(event.isLeft() ? -1 : 1);
            return true;
        }
        if (NotebookKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0) return false;
        turn(scrollY > 0 ? -1 : 1);
        return true;
    }

    /** A ritual goes on while the player reads about it. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }
}
