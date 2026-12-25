package io.github.halty323.tsukumogami.client.jei;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Pounding;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The page about the pounder: one thing in, its dust out, and sometimes something more. */
final class PoundingCategory extends AbstractRecipeCategory<Pounding.Entry> {
    static final IRecipeType<Pounding.Entry> TYPE = IRecipeType.create(Tsukumogami.id("pounding"), Pounding.Entry.class);
    private static final int WIDTH = 104;
    private static final int HEIGHT = 26;
    private static final int SLOT_Y = 5;
    private static final int ARROW_X = 25;
    private static final int RESULT_X = 58;
    private static final int EXTRA_X = 84;

    PoundingCategory(IGuiHelper helper) {
        super(TYPE, Component.translatable("tsukumogami.pounding"), helper.createDrawableItemLike(MachineItems.MORTAR.get()), WIDTH, HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Pounding.Entry entry, IFocusGroup focuses) {
        builder.addInputSlot(1, SLOT_Y).setStandardSlotBackground().addItemStacks(entry.items().stream().map(ItemStack::new).toList());
        builder.addOutputSlot(RESULT_X, SLOT_Y).setStandardSlotBackground().add(entry.result().each());
        entry.result().extra().ifPresent(extra -> builder.addOutputSlot(EXTRA_X, SLOT_Y).setStandardSlotBackground().add(extra.item())
                .addRichTooltipCallback((slot, tooltip) ->
                        tooltip.add(Component.translatable("tsukumogami.pounding.chance", Math.round(extra.chance() * 100)))));
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Pounding.Entry entry, IFocusGroup focuses) {
        builder.addRecipeArrowWidget().setPosition(ARROW_X, SLOT_Y - 1);
    }
}
