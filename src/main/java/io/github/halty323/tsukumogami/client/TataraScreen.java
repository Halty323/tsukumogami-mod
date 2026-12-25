package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.core.Heat;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.MachineStatus;
import io.github.halty323.tsukumogami.game.machine.TataraBlockEntity;
import io.github.halty323.tsukumogami.game.machine.TataraMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** What a tatara smelts, how hot it is, and how much air it still has. */
final class TataraScreen extends BookMachineScreen<TataraMenu> {
    private static final int BARS_Y = 43;
    private static final int BAR_WIDTH = 6;
    private static final int BAR_HEIGHT = 30;
    private static final int HEAT_X = 80;
    private static final int AIR_X = 94;
    private static final int FLAME_X = 75;
    private static final int FLAME_Y = 83;
    private static final int FLAME_SIZE = 14;
    private static final int ARROW_X = 78;
    private static final int ARROW_Y = 22;
    /** Where the things that change are in the picture. */
    private static final int EXTRA_X = 178;
    private static final int SLOT = 18;
    private static final int SLOT_SIZE = 16;
    private static final int PROGRESS = 0xFFF0901E;
    private static final int PROGRESS_BACK = 0xFF2A2A2A;
    /** 8 items, 100 ticks each. */
    private static final int ITEMS_PER_MINUTE = 96;

    TataraScreen(TataraMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "tatara", TataraMenu.INVENTORY_Y);
    }

    @Override
    protected void init() {
        super.init();
        if (menu.showsSteel(minecraft.player)) addRenderableWidget(new SteelButton());
    }

    /** An ingot in the corner, for those who know how to make it. It fills up while the steel is in the fire. */
    private final class SteelButton extends AbstractButton {
        private static final int SIZE = 18;
        private static final int EDGE = 4;
        private static final int FILLED = 0x60F0901E;
        private static final int NOT_NOW = 0x90C6C6C6;

        private final ItemStack icon = new ItemStack(MachineItems.JEWEL_STEEL_INGOT.get());

        SteelButton() {
            super(TataraScreen.this.leftPos + TataraScreen.this.imageWidth - SIZE - EDGE, TataraScreen.this.topPos - SIZE - 1, SIZE, SIZE,
                    Component.translatable("tsukumogami.tatara.steel"));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (menu.canStartSteel()) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TataraMenu.STEEL_BUTTON);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            active = menu.canStartSteel();
            extractDefaultSprite(graphics);
            graphics.item(icon, getX() + 1, getY() + 1);
            float done = menu.steel();
            if (done > 0) graphics.fill(getX() + 1, getY() + 1 + Math.round((1 - done) * (SIZE - 2)), getX() + SIZE - 1, getY() + SIZE - 1, FILLED);
            else if (!active) graphics.fill(getX() + 1, getY() + 1, getX() + SIZE - 1, getY() + SIZE - 1, NOT_NOW);
            if (!isMouseOver(graphics.mouseX(), graphics.mouseY()) && !isHovered()) return;
            var explained = done > 0 ? Component.translatable("tsukumogami.tatara.steel.running", Math.round(done * 100))
                    : Component.translatable("tsukumogami.tatara.steel.needs");
            graphics.setTooltipForNextFrame(font, List.of(getMessage().getVisualOrderText(),
                    explained.withStyle(ChatFormatting.GRAY).getVisualOrderText()), graphics.mouseX(), graphics.mouseY());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private float air() {
        return (float) menu.airTicks() / Heat.MOST_AIR;
    }

    @Override
    void extractMachine(GuiGraphicsExtractor graphics) {
        if (menu.status() == MachineStatus.RUNNING) draw(graphics, ARROW_X, ARROW_Y, EXTRA_X, 0, 24, 16);
        int flame = Mth.ceil(menu.fuel() * FLAME_SIZE);
        draw(graphics, FLAME_X, FLAME_Y + FLAME_SIZE - flame, EXTRA_X, SLOT + FLAME_SIZE - flame, FLAME_SIZE, flame);
        bar(graphics, HEAT_X, EXTRA_X, menu.warmth());
        bar(graphics, AIR_X, EXTRA_X + 8, air());
    }

    private void bar(GuiGraphicsExtractor graphics, int x, int u, float share) {
        int height = Mth.ceil(share * BAR_HEIGHT);
        draw(graphics, x, BARS_Y + BAR_HEIGHT - height, u, 34 + BAR_HEIGHT - height, BAR_WIDTH, height);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        extractStatus(graphics, imageWidth - 15, FLAME_Y + 3);
        for (int slot = 0; slot < TataraBlockEntity.INPUTS; slot++) {
            float progress = menu.progress(slot);
            if (progress <= 0) continue;
            int x = TataraMenu.INPUT_X + slot % 3 * SLOT;
            int y = TataraMenu.SLOTS_Y + slot / 3 * SLOT + SLOT_SIZE - 1;
            graphics.fill(x, y, x + SLOT_SIZE, y + 1, PROGRESS_BACK);
            graphics.fill(x, y, x + Mth.ceil(progress * SLOT_SIZE), y + 1, PROGRESS);
        }
        var speed = new Heat(menu.warmth() * Heat.FULL_WARMTH, menu.airTicks()).speed();
        explain(graphics, HEAT_X - 2, BARS_Y - 2, BAR_WIDTH + 4, BAR_HEIGHT + 4,
                Component.translatable("tsukumogami.tatara.heat", Math.round(menu.warmth() * 100)),
                Component.translatable("tsukumogami.tatara.speed", Math.round(ITEMS_PER_MINUTE * speed)).withStyle(ChatFormatting.GOLD),
                Component.translatable("tsukumogami.tatara.heat.explained").withStyle(ChatFormatting.GRAY));
        explain(graphics, AIR_X - 2, BARS_Y - 2, BAR_WIDTH + 4, BAR_HEIGHT + 4,
                Component.translatable("tsukumogami.tatara.air", Mth.ceil(menu.airTicks() / 20F)),
                Component.translatable("tsukumogami.tatara.speed", Math.round(ITEMS_PER_MINUTE * speed)).withStyle(ChatFormatting.GOLD),
                Component.translatable("tsukumogami.tatara.air.explained").withStyle(ChatFormatting.GRAY));
    }
}
