package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.notes.Checklist;
import io.github.halty323.tsukumogami.game.notes.MachineList;
import io.github.halty323.tsukumogami.game.notes.Whereabouts;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Two leaves about growing and upgrading gear, and two for each item the player has learned something about: its next
 * ritual, and its machine. The steps tick themselves.
 */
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
    private static final int VIEW_WIDTH = 134;
    private static final int VIEW_HEIGHT = 104;
    private static final int SLOT = 18;
    private static final int SLOT_SPACE = 24;
    private static final int COLUMNS = 3;
    private static final int INK = 0xFF3A2C20;
    private static final int PALE_INK = 0xFF8A7658;
    private static final int DONE = 0xFF4C7A3A;
    private static final int SLOT_COLOR = 0x303A2C20;

    private enum Side { GROWING, UPGRADING, RITUAL, MACHINE }

    /** @param spirit null for the leaves about gear in general */
    private record Bookmark(Side side, @Nullable UUID spirit) {}

    /** @param page null for the leaves about gear in general */
    private record Leaf(Side side, @Nullable Page page) {
        Bookmark bookmark() {
            return new Bookmark(side, page == null ? null : page.spirit());
        }
    }

    /** @param box whether it starts with a box, and whether that is ticked */
    private record Row(FormattedCharSequence text, int x, int y, int color, Optional<Boolean> box) {}

    private record Slot(MachineList.Entry entry, int x, int y) {}

    /** What the player has learned last, or where they closed the notebook since then. */
    private static @Nullable Bookmark bookmark;

    private final List<Row> rows = new ArrayList<>();
    private final List<Slot> slots = new ArrayList<>();
    private List<Leaf> leaves = List.of();
    private Leaf open = new Leaf(Side.GROWING, null);
    private ItemStack icon = ItemStack.EMPTY;
    private int nextY;
    private PageButton back;
    private PageButton forward;
    private MachineView view;

    NotebookScreen() {
        super(Component.translatable("item.tsukumogami.notebook"));
    }

    static void openNextAt(UUID spirit, boolean machine) {
        bookmark = new Bookmark(machine ? Side.MACHINE : Side.RITUAL, spirit);
    }

    @Override
    protected void init() {
        back = addRenderableWidget(new PageButton(left() + MARGIN, top() + HEIGHT - 20, false, button -> turn(-1), true));
        forward = addRenderableWidget(new PageButton(left() + WIDTH - MARGIN - 23, top() + HEIGHT - 20, true, button -> turn(1), true));
        view = addRenderableWidget(new MachineView(left() + MARGIN - 4, top() + MARGIN + ICON + 2, VIEW_WIDTH, VIEW_HEIGHT));
        write();
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return Math.max(2, (height - HEIGHT) / 2);
    }

    private void turn(int by) {
        bookmark = leaves.get(Math.clamp(leaves.indexOf(open) + by, 0, leaves.size() - 1)).bookmark();
        write();
    }

    @Override
    public void tick() {
        write();
    }

    /** Pages change while the player reads them, because somebody else may finish a ritual. */
    private void findLeaves() {
        var found = new ArrayList<Leaf>();
        found.add(new Leaf(Side.GROWING, null));
        found.add(new Leaf(Side.UPGRADING, null));
        for (var page : minecraft.player.getData(ModAttachments.NOTES).pages()) {
            found.add(new Leaf(Side.RITUAL, page));
            found.add(new Leaf(Side.MACHINE, page));
        }
        leaves = found;
        open = found.stream().filter(leaf -> leaf.bookmark().equals(bookmark)).findFirst().orElseGet(found::getFirst);
    }

    private void write() {
        findLeaves();
        rows.clear();
        slots.clear();
        icon = ItemStack.EMPTY;
        nextY = top() + MARGIN;
        view.setVisible(false);
        back.setVisible(open != leaves.getFirst());
        forward.setVisible(open != leaves.getLast());
        switch (open.side()) {
            case GROWING -> writeIntroduction("tsukumogami.notes.title", "tsukumogami.notes.intro.");
            case UPGRADING -> writeIntroduction("tsukumogami.notes.upgrading", "tsukumogami.notes.upgrading.");
            case RITUAL -> writeRitual(open.page());
            case MACHINE -> writeMachine(open.page());
        }
    }

    private void writeIntroduction(String title, String paragraphs) {
        add(Component.translatable(title), INK);
        nextY += 2 * GAP;
        for (int i = 1; i <= 5; i++) {
            add(Component.translatable(paragraphs + i, Dreams.DISTANCE, Component.keybind("key.use")), INK);
        }
    }

    private void writeRitual(Page page) {
        writeHeader(page, page.ritual().map(ritual -> Component.translatable("tsukumogami.notes.next_ritual",
                        Component.translatable("tsukumogami.rarity." + nameOfNextRarity(ritual))))
                .orElseGet(() -> Component.translatable("tsukumogami.notes.until_next_ritual")));
        writeSteps(Checklist.of(minecraft.player, page));
    }

    private void writeMachine(Page page) {
        writeHeader(page, Component.translatable("tsukumogami.notes.machine"));
        if (!page.machineKnown()) {
            writeSteps(Checklist.ofDream(minecraft.player, page));
            return;
        }
        view.show(page.spirit());
        view.setVisible(true);
        int x = left() + WIDTH - MARGIN - COLUMNS * SLOT_SPACE + SLOT_SPACE - SLOT;
        for (var entry : MachineList.of(minecraft.player, page.spirit())) {
            slots.add(new Slot(entry, x + slots.size() % COLUMNS * SLOT_SPACE, nextY + slots.size() / COLUMNS * SLOT_SPACE));
        }
        nextY = view.getBottom() + GAP;
        add(Component.translatable("tsukumogami.notes.machine.build"), INK);
    }

    private void writeHeader(Page page, Component about) {
        icon = Whereabouts.find(minecraft.player, page.spirit()).map(Whereabouts::gear)
                .orElseGet(() -> new ItemStack(GearItems.of(page.body())));
        int indent = ICON + 8;
        nextY += 5;
        add(Component.translatable("tsukumogami.notes.gear", page.spiritName(),
                Component.translatable(GearItems.of(page.body()).getDescriptionId())), INK, indent);
        add(about, PALE_INK, indent);
        nextY = Math.max(nextY, top() + MARGIN + ICON + 2 * GAP);
    }

    private static String nameOfNextRarity(Ritual ritual) {
        return switch (ritual) {
            case Ritual.Thanks thanks -> "uncommon";
            case Ritual.Waterfall waterfall -> "rare";
            case Ritual.Remembered remembered -> "epic";
            case Ritual.Tales tales -> "legendary";
        };
    }

    private void writeSteps(List<Checklist.Step> steps) {
        for (var step : steps) add(step.text(), step.done() ? DONE : INK, BOX_SPACE, Optional.of(step.done()));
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
        for (var slot : slots) drawSlot(graphics, slot);
    }

    private void drawBox(GuiGraphicsExtractor graphics, int x, int y, boolean ticked) {
        graphics.outline(x, y, BOX, BOX, ticked ? DONE : INK);
        if (ticked) graphics.text(font, "\u2714", x, y - 1, DONE, false);
    }

    /** What's done has a green frame. The name shows up under the mouse, as in every inventory. */
    private void drawSlot(GuiGraphicsExtractor graphics, Slot slot) {
        var item = new ItemStack(slot.entry().block());
        graphics.fill(slot.x(), slot.y(), slot.x() + SLOT, slot.y() + SLOT, SLOT_COLOR);
        graphics.outline(slot.x(), slot.y(), SLOT, SLOT, slot.entry().done() ? DONE : PALE_INK);
        graphics.item(item, slot.x() + 1, slot.y() + 1);
        graphics.itemDecorations(font, item, slot.x() + 1, slot.y() + 1, String.valueOf(slot.entry().count()));
        if (graphics.mouseX() < slot.x() || graphics.mouseX() >= slot.x() + SLOT
                || graphics.mouseY() < slot.y() || graphics.mouseY() >= slot.y() + SLOT) return;
        var enough = Component.translatable("tsukumogami.notes.machine." + (slot.entry().done() ? "enough" : "not_enough"));
        graphics.setTooltipForNextFrame(font, List.of(
                Component.translatable("tsukumogami.machine.blocks", slot.entry().count(), item.getHoverName()), enough),
                Optional.empty(), graphics.mouseX(), graphics.mouseY());
    }

    @Override
    public Component getNarrationMessage() {
        var page = open.page();
        if (page == null) return Component.translatable("tsukumogami.notes." + (open.side() == Side.GROWING ? "title" : "upgrading"));
        return Component.translatable("tsukumogami.notes.gear", page.spiritName(), Component.translatable(GearItems.of(page.body()).getDescriptionId()));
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
