package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** What one item becomes under the hammer. Data packs can add more. */
public record PoundingRecipe(Ingredient ingredient, ItemStackTemplate result, Optional<Extra> extra) implements Recipe<SingleRecipeInput> {
    /** Something that also comes out now and then. */
    public record Extra(ItemStackTemplate item, float chance) {
        static final Codec<Extra> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(Extra::item),
                Codec.floatRange(0, 1).fieldOf("chance").forGetter(Extra::chance)
        ).apply(i, Extra::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Extra> STREAM_CODEC = StreamCodec.composite(
                ItemStackTemplate.STREAM_CODEC, Extra::item, ByteBufCodecs.FLOAT, Extra::chance, Extra::new);
    }

    static final RecipeSerializer<PoundingRecipe> SERIALIZER = new RecipeSerializer<>(
            RecordCodecBuilder.<PoundingRecipe>mapCodec(i -> i.group(
                    Ingredient.CODEC.fieldOf("ingredient").forGetter(PoundingRecipe::ingredient),
                    ItemStackTemplate.CODEC.fieldOf("result").forGetter(PoundingRecipe::result),
                    Extra.CODEC.optionalFieldOf("extra").forGetter(PoundingRecipe::extra)
            ).apply(i, PoundingRecipe::new)),
            StreamCodec.composite(
                    Ingredient.CONTENTS_STREAM_CODEC, PoundingRecipe::ingredient,
                    ItemStackTemplate.STREAM_CODEC, PoundingRecipe::result,
                    ByteBufCodecs.optional(Extra.STREAM_CODEC), PoundingRecipe::extra,
                    PoundingRecipe::new));

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input) {
        return result.create();
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public RecipeSerializer<PoundingRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<PoundingRecipe> getType() {
        return MachineItems.POUNDING.get();
    }

    /** Only the mortar uses it, and it takes whatever a player puts in. So no recipe book has to know it. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.STONECUTTER;
    }
}
