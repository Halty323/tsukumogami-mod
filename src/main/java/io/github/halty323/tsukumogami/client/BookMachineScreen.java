package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.machine.BookMachineMenu;
import io.github.halty323.tsukumogami.game.machine.MachineStatus;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/** The menus of the machines from the living book: a picture, some slots, and a word about why it doesn't work. */
abstract class BookMachineScreen<M extends BookMachineMenu<?>> extends AbstractContainerScreen<M> {
    static final int TEXT_COLOR = 0xFF404040;
    private static final int PROBLEM_COLOR = 0xFFA03020;
    private static final int WIDTH = 176;
    /** From the first row of the inventory to the lower edge. */
    private static final int INVENTORY_HEIGHT = 82;
    private static final int LABEL_HEIGHT = 11;
    static final int PICTURE = 256;

    final Identifier picture;

    BookMachineScreen(M menu, Inventory inventory, Component title, String picture, int inventoryY) {
        super(menu, inventory, title, WIDTH, inventoryY + INVENTORY_HEIGHT);
        this.picture = Tsukumogami.id("textures/gui/" + picture + ".png");
        inventoryLabelY = inventoryY - LABEL_HEIGHT;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        draw(graphics, 0, 0, 0, 0, imageWidth, imageHeight);
        extractMachine(graphics);
    }

    /** What moves in the picture. */
    abstract void extractMachine(GuiGraphicsExtractor graphics);

    /** Draws a part of the picture at a place on the menu. */
    void draw(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
        if (width > 0 && height > 0) {
            graphics.blit(GuiPipeline.TEXTURED, picture, leftPos + x, topPos + y, u, v, width, height, PICTURE, PICTURE);
        }
    }

    void extractStatus(GuiGraphicsExtractor graphics, int right, int y) {
        var status = menu.status();
        var text = status.text();
        boolean problem = status != MachineStatus.RUNNING && status != MachineStatus.IDLE;
        graphics.text(font, text, right - font.width(text), y, problem ? PROBLEM_COLOR : TEXT_COLOR, false);
    }

    /** @param explained the lines, while the mouse is inside of this part of the menu */
    void explain(GuiGraphicsExtractor graphics, int x, int y, int width, int height, Component... explained) {
        if (!isHovering(x, y, width, height, graphics.mouseX(), graphics.mouseY())) return;
        graphics.setTooltipForNextFrame(font, List.of(explained).stream().map(Component::getVisualOrderText).toList(), graphics.mouseX(), graphics.mouseY());
    }
}
