package io.github.halty323.tsukumogami.game.machine.copy;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.level.Level;

/**
 * Minecraft's own recipe that makes one thing out of two worn ones. It takes the place of the original, because that one forgets everything about
 * them. Two cursed copies would come out as one that isn't cursed.
 */
public final class RepairRecipe extends CustomRecipe {
    private static final RepairRecipe INSTANCE = new RepairRecipe();
    public static final RecipeSerializer<RepairRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, RepairRecipe>unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input.items().stream().noneMatch(CopyMark::isCursed) && RepairItemRecipe.INSTANCE.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return RepairItemRecipe.INSTANCE.assemble(input);
    }

    @Override
    public RecipeSerializer<RepairRecipe> getSerializer() {
        return SERIALIZER;
    }
}
