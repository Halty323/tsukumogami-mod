package io.github.halty323.tsukumogami.client.jei;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.EmaScreen;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Pounding;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** What Just Enough Items shows of our machines. Only JEI itself loads this class, so nothing happens without it. */
@JeiPlugin
public final class JeiPages implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Tsukumogami.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new PoundingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level != null) registration.addRecipes(PoundingCategory.TYPE, Pounding.all(level));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(EmaScreen.class, new PaperBeside());
        registration.addGhostIngredientHandler(EmaScreen.class, new ItemsForPlaque());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(PoundingCategory.TYPE, MachineItems.MORTAR.get());
        registration.addCraftingStation(RecipeTypes.SMELTING, MachineItems.TATARA.get());
    }

    /** So that the list of items makes room for the paper beside an ema. */
    private static final class PaperBeside implements IGuiContainerHandler<EmaScreen> {
        @Override
        public List<Rect2i> getGuiExtraAreas(EmaScreen screen) {
            return screen.paper().stream().toList();
        }
    }

    /** Items can be dragged from the list right into a sentence. */
    private static final class ItemsForPlaque implements IGhostIngredientHandler<EmaScreen> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(EmaScreen screen, ITypedIngredient<I> dragged, boolean isStart) {
            if (dragged.getItemStack().isEmpty()) return List.of();
            return screen.itemsArea().<Target<I>>map(area -> new ItemRow<>(screen, area)).stream().toList();
        }

        @Override
        public void onComplete() {}
    }

    private record ItemRow<I>(EmaScreen screen, Rect2i area) implements IGhostIngredientHandler.Target<I> {
        @Override
        public Rect2i getArea() {
            return area;
        }

        @Override
        public void accept(I item) {
            if (item instanceof ItemStack stack) screen.addItem(stack);
        }
    }
}
