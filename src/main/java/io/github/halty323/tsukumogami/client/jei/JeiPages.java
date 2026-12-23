package io.github.halty323.tsukumogami.client.jei;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.machine.MachineItems;
import io.github.halty323.tsukumogami.game.machine.Pounding;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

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
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(PoundingCategory.TYPE, MachineItems.MORTAR.get());
        registration.addCraftingStation(RecipeTypes.SMELTING, MachineItems.TATARA.get());
    }
}
