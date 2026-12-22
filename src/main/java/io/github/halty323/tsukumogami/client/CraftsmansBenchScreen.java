package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.gear.CraftsmansBenchMenu;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.gear.GearMaterials;
import java.util.ArrayList;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.inventory.IconRadioButton;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Eight buttons that say what to build, and slots for gear, three materials and the result. */
final class CraftsmansBenchScreen extends ItemCombinerScreen<CraftsmansBenchMenu> {
    private static final WidgetSprites BUTTON = new WidgetSprites(
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted"));
    private static final int BUTTON_WIDTH = 16;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTONS_X = 24;
    private static final int BUTTONS_Y = 20;
    private static final int TEXT_COLOR = 0xFF404040;

    CraftsmansBenchScreen(CraftsmansBenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, Tsukumogami.id("textures/gui/craftsmans_bench.png"));
    }

    @Override
    protected void subInit() {
        for (int i = 0; i < CraftsmansBenchMenu.TYPES.size(); i++) {
            int id = i;
            var icon = new ItemStack(GearItems.of(CraftsmansBenchMenu.TYPES.get(i)));
            var name = Component.translatable(icon.getItem().getDescriptionId());
            var button = new IconRadioButton(BUTTON_WIDTH, BUTTON_HEIGHT, name, BUTTON, new IconRadioButton.ItemIcon(icon),
                    SoundEvents.UI_STONECUTTER_SELECT_RECIPE,
                    pressed -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id),
                    narration -> narration.get(),
                    () -> Tooltip.create(name),
                    () -> menu.type() == CraftsmansBenchMenu.TYPES.get(id));
            button.setPosition(leftPos + BUTTONS_X + i * BUTTON_WIDTH, topPos + BUTTONS_Y);
            addRenderableWidget(button);
        }
    }

    @Override
    protected void updateSlotWidgets() {
        var widgets = new ArrayList<SlotWidget>();
        for (var slot : menu.slots) {
            widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos,
                    SlotWidget.defaultTooltipWithCustomEmpty(minecraft, this::explainEmpty)));
        }
        setSlotWidgets(widgets);
    }

    private @Nullable Tooltip explainEmpty(Slot slot) {
        if (slot.index == CraftsmansBenchMenu.GEAR) return Tooltip.create(Component.translatable("tsukumogami.bench.gear"));
        var part = CraftsmansBenchMenu.part(slot.index);
        if (part == null) return null;
        var type = menu.type();
        var materials = GearMaterials.all().entrySet().stream()
                .filter(entry -> entry.getValue().fits(part, type))
                .map(Map.Entry::getKey).map(GearItems::materialName).toList();
        return Tooltip.create(Component.translatable(
                "tsukumogami.bench." + (type.isTool() ? "tool." : "armor.") + Codecs.lowerCase(part),
                part.amount(type), ComponentUtils.formatList(materials, Component.literal(", "))));
    }

    /** How many items each part needs, under its slot. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        for (var part : PartSlot.values()) {
            var slot = menu.getSlot(CraftsmansBenchMenu.MAIN + part.ordinal());
            var amount = "×" + part.amount(menu.type());
            graphics.text(font, amount, slot.x + 8 - font.width(amount) / 2, slot.y - 9, TEXT_COLOR, false);
        }
    }

    @Override
    protected void extractErrorIcon(GuiGraphicsExtractor graphics, int left, int top) {}
}
