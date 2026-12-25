package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.game.machine.MachineStatus;
import io.github.halty323.tsukumogami.game.machine.MortarMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** What a pounder pounds. The hammer in the menu falls together with the big one. */
final class PounderScreen extends BookMachineScreen<MortarMenu> {
    private static final int HAMMER_X = 83;
    /** Its lower edge touches the bottom of the bowl. */
    private static final int HAMMER_Y = 34;
    private static final int HAMMER_WIDTH = 12;
    private static final int HAMMER_HEIGHT = 32;
    private static final int LIFTED = 12;
    /** The hammer rises for this share of the time, and then it falls. */
    private static final float RISING = 0.84F;
    private static final int EXTRA_X = 179;
    private static final int STATUS_Y = 79;

    PounderScreen(MortarMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "pounder", MortarMenu.INVENTORY_Y);
    }

    @Override
    void extractMachine(GuiGraphicsExtractor graphics) {
        float swing = menu.swing();
        float lift = swing < RISING ? swing / RISING : 1 - (swing - RISING) / (1 - RISING);
        draw(graphics, HAMMER_X, HAMMER_Y - Math.round(lift * LIFTED), EXTRA_X, 0, HAMMER_WIDTH, HAMMER_HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        extractStatus(graphics, imageWidth - 15, STATUS_Y);
        if (menu.status() == MachineStatus.NO_WATER) {
            explain(graphics, imageWidth - 90, STATUS_Y - 2, 78, 12, Component.translatable("tsukumogami.pounder.water"));
        }
    }
}
