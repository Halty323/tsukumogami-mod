package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.Carrying;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.game.machine.SentenceText;
import io.github.halty323.tsukumogami.game.machine.YorishiroMenu;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import io.github.halty323.tsukumogami.game.net.PlaceContents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** All plaques of a place in their order, what is wrong with them, and how the work is going. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class YorishiroScreen extends AbstractContainerScreen<YorishiroMenu> {
    private static final Identifier PICTURE = Tsukumogami.id("textures/gui/yorishiro.png");
    private static final String KEY = "tsukumogami.place.";
    private static final int WIDTH = 248;
    private static final int HEIGHT = 214;
    private static final int STATUS_X = 8;
    private static final int STATUS_Y = 19;
    private static final int LINE = 9;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 41;
    private static final int LIST_WIDTH = 226;
    private static final int LIST_HEIGHT = 142;
    private static final int ROW = 28;
    private static final int ROWS = 5;
    private static final int ROW_LINE = 8;
    private static final int TEXT_X = 25;
    private static final int TEXT_WIDTH = 186;
    private static final int ORDER_X = 217;
    private static final int ORDER_SIZE = 13;
    private static final int BAR_X = 236;
    private static final int BUTTONS_Y = 189;
    private static final int BUTTON_WIDTH = 75;
    private static final int BUTTON_HEIGHT = 18;
    private static final int LABEL = 0xFF404040;
    private static final int GOOD = 0xFF2E6A2E;
    private static final int BAD = 0xFFA02018;
    private static final int INK = 0xFF3A2A20;
    private static final int LIT = 0x30FFFFFF;
    private static final int DIVIDER = 0x40503018;
    private static final int BAR = 0xFFE8C48A;

    /** A button that is only there, or can only be pressed, at some times. */
    private record Sometimes(Button button, BooleanSupplier isShown, BooleanSupplier isActive) {}

    private final List<Sometimes> buttons = new ArrayList<>();
    /** The first row that can be seen. */
    private int scrolled;

    YorishiroScreen(YorishiroMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @SubscribeEvent
    static void receiveNews(RegisterClientPayloadHandlersEvent event) {
        event.register(PlaceContents.TYPE, (news, context) -> {
            if (context.player().containerMenu instanceof YorishiroMenu open && open.containerId == news.menu()) open.receive(news);
        });
    }

    private List<PlaceContents.Row> plaques() {
        return menu.contents().plaques();
    }

    @Override
    protected void init() {
        super.init();
        buttons.clear();
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            int y = LIST_Y + 1 + i * ROW;
            addOrder(row, y, true);
            addOrder(row, y + ORDER_SIZE, false);
        }
        addButton(0, "tidy_up", YorishiroMenu.TIDY_UP, () -> plaques().stream().anyMatch(plaque -> plaque.sentence().action() == Carrying.SORT));
        addButton(1, "take_spirit", YorishiroMenu.TAKE_SPIRIT, () -> !menu.stand().item().isEmpty() || menu.stand().hasTwin());
        addButton(2, "take_rope", YorishiroMenu.TAKE_ROPE, () -> menu.contents().hasRope());
        var fight = Button.builder(Component.translatable(KEY + "fight"), pressed -> press(YorishiroMenu.FIGHT))
                .bounds(leftPos + WIDTH - LIST_X - BUTTON_WIDTH, topPos + 3, BUTTON_WIDTH, ORDER_SIZE + 1)
                .tooltip(Tooltip.create(Component.translatable(KEY + "fight.explained")));
        buttons.add(new Sometimes(addRenderableWidget(fight.build()), () -> BehindGlass.count(menu.stand().item()) > 0, () -> true));
        updateButtons();
    }

    private void addOrder(int row, int y, boolean up) {
        var button = addRenderableWidget(Button.builder(Component.literal(up ? "▲" : "▼"), pressed -> press(YorishiroMenu.button(scrolled + row, up)))
                .bounds(leftPos + ORDER_X, topPos + y, ORDER_SIZE + 3, ORDER_SIZE)
                .tooltip(Tooltip.create(Component.translatable(KEY + (up ? "up" : "down")))).build());
        buttons.add(new Sometimes(button, () -> scrolled + row < plaques().size(), () -> up ? scrolled + row > 0 : scrolled + row < plaques().size() - 1));
    }

    private void addButton(int column, String what, int id, BooleanSupplier isActive) {
        var button = Button.builder(Component.translatable(KEY + what), pressed -> press(id))
                .bounds(leftPos + LIST_X + column * (BUTTON_WIDTH + 3), topPos + BUTTONS_Y, BUTTON_WIDTH, BUTTON_HEIGHT);
        if (id == YorishiroMenu.TIDY_UP) button.tooltip(Tooltip.create(Component.translatable(KEY + what + ".explained")));
        buttons.add(new Sometimes(addRenderableWidget(button.build()), () -> true, isActive));
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private void updateButtons() {
        scrolled = Math.clamp(scrolled, 0, Math.max(0, plaques().size() - ROWS));
        for (var one : buttons) {
            one.button().setVisible(one.isShown().getAsBoolean());
            one.button().active = one.isActive().getAsBoolean();
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scrolled -= (int) Math.signum(scrollY);
        updateButtons();
        return true;
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, PICTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, BookMachineScreen.PICTURE, BookMachineScreen.PICTURE);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, titleLabelX, titleLabelY, LABEL, false);
        int y = STATUS_Y;
        for (var line : font.split(menu.contents().status(), WIDTH - 2 * STATUS_X).stream().limit(2).toList()) {
            graphics.text(font, line, STATUS_X, y, menu.contents().isFine() ? GOOD : BAD, false);
            y += LINE;
        }
        for (int i = 0; i < ROWS && scrolled + i < plaques().size(); i++) extractRow(graphics, plaques().get(scrolled + i), LIST_Y + 1 + i * ROW);
        if (plaques().size() <= ROWS) return;
        int bar = LIST_HEIGHT * ROWS / plaques().size();
        int at = LIST_Y + (LIST_HEIGHT - bar) * scrolled / (plaques().size() - ROWS);
        graphics.fill(BAR_X, at, BAR_X + 4, at + bar, BAR);
    }

    private void extractRow(GuiGraphicsExtractor graphics, PlaceContents.Row row, int y) {
        boolean isPointed = isHovering(LIST_X, y, ORDER_X - LIST_X - 2, ROW, graphics.mouseX(), graphics.mouseY());
        if (isPointed) graphics.fill(LIST_X, y, LIST_X + LIST_WIDTH, y + ROW - 1, LIT);
        graphics.fill(LIST_X, y + ROW - 1, LIST_X + LIST_WIDTH, y + ROW, DIVIDER);
        graphics.blitSprite(GuiPipeline.TEXTURED, EmaScreen.picture(row.sentence().action()), LIST_X + 2, y + 5, 12, 12);
        var problem = problem(row);
        var text = Component.translatable(KEY + "on", row.on()).append(SentenceText.of(row.sentence()));
        int room = problem.isPresent() ? 2 : 3;
        var lines = font.getSplitter().splitLines(text, TEXT_WIDTH, Style.EMPTY);
        for (int i = 0; i < Math.min(room, lines.size()); i++) {
            var line = i == room - 1 && lines.size() > room ? FormattedText.composite(lines.get(i), FormattedText.of(" …")) : lines.get(i);
            graphics.text(font, Language.getInstance().getVisualOrder(line), TEXT_X, y + 2 + i * ROW_LINE, INK, false);
        }
        problem.ifPresent(reason -> {
            var line = font.width(reason) <= TEXT_WIDTH ? reason
                    : FormattedText.composite(font.substrByWidth(reason, TEXT_WIDTH - font.width("…")), FormattedText.of("…"));
            graphics.text(font, Language.getInstance().getVisualOrder(line), TEXT_X, y + 2 + 2 * ROW_LINE, BAD, false);
        });
        if (!isPointed) return;
        var explained = new ArrayList<>(font.split(text, TEXT_WIDTH));
        problem.ifPresent(reason -> explained.addAll(font.split(reason.copy().withColor(0xFF8070), TEXT_WIDTH)));
        graphics.setTooltipForNextFrame(font, explained, graphics.mouseX(), graphics.mouseY());
    }

    private static Optional<Component> problem(PlaceContents.Row row) {
        int number = row.problem();
        return number <= 0 || number > Problem.values().length ? Optional.empty() : Optional.of(EmaScreen.problem(Problem.values()[number - 1], row.sentence()));
    }
}
