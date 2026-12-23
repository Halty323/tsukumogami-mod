package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.ItemValues;
import io.github.halty323.tsukumogami.core.machine.ItemValues.Making;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * What things are worth to the mirror. A few values come from {@code data/<namespace>/item_values/*.json}, for items or tags of items. All
 * others are computed from the recipes of this world, also from those of other mods and packs.
 */
public final class Values extends SimpleJsonResourceReloadListener<Map<ExtraCodecs.TagOrElementLocation, Double>> {
    public static final Identifier ID = Tsukumogami.id("item_values");
    private static final Codec<Map<ExtraCodecs.TagOrElementLocation, Double>> CODEC =
            Codec.unboundedMap(ExtraCodecs.TAG_OR_ELEMENT_ID, Codec.doubleRange(0, 1_000_000)).fieldOf("values").codec();
    private static final double PER_ENCHANTMENT_LEVEL = 512;

    private static volatile Map<ExtraCodecs.TagOrElementLocation, Double> written = Map.of();
    private static volatile ItemValues values;
    /** The recipes that they come from. */
    private static volatile RecipeMap recipes;

    public Values() {
        super(CODEC, FileToIdConverter.json("item_values"));
    }

    @Override
    protected void apply(Map<Identifier, Map<ExtraCodecs.TagOrElementLocation, Double>> files, ResourceManager manager, ProfilerFiller profiler) {
        var all = new HashMap<ExtraCodecs.TagOrElementLocation, Double>();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(file -> all.putAll(file.getValue()));
        written = all;
        forget();
    }

    /** Call when tags have changed. */
    public static void forget() {
        values = null;
    }

    /** One of it, with its enchantments. */
    public static double of(ServerLevel level, ItemStack stack) {
        return known(level).of(id(stack.getItem())).orElse(0) + levels(stack) * PER_ENCHANTMENT_LEVEL;
    }

    /** A worn tool pays only for what is left of it, and a bottle of water only for the bottle. */
    public static double offered(ServerLevel level, ItemStack stack) {
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null && !potion.hasEffects()) return of(level, new ItemStack(stack.is(Items.TIPPED_ARROW) ? Items.ARROW : Items.GLASS_BOTTLE));
        double part = stack.isDamageableItem() ? 1 - stack.getDamageValue() / (double) stack.getMaxDamage() : 1;
        return of(level, stack) * part;
    }

    private static int levels(ItemStack stack) {
        int levels = 0;
        for (var type : List.of(DataComponents.ENCHANTMENTS, DataComponents.STORED_ENCHANTMENTS)) {
            var enchantments = stack.getOrDefault(type, ItemEnchantments.EMPTY);
            for (var one : enchantments.keySet()) levels += enchantments.getLevel(one);
        }
        return levels;
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static ItemValues known(ServerLevel level) {
        var now = level.recipeAccess().recipeMap();
        var known = values;
        if (known == null || recipes != now) {
            known = compute(level);
            values = known;
            recipes = now;
        }
        return known;
    }

    private static ItemValues compute(ServerLevel level) {
        var items = BuiltInRegistries.ITEM.stream().map(Values::id).toList();
        return ItemValues.compute(fromFiles(), items, makings(level), id -> byRarity(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
    }

    /** A value for a single item wins over one for a tag. */
    private static Map<String, Double> fromFiles() {
        var known = new HashMap<String, Double>();
        written.forEach((name, value) -> {
            if (name.tag()) {
                BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, name.id())).ifPresent(tag ->
                        tag.forEach(item -> known.merge(id(item.value()), value, Math::max)));
            }
        });
        written.forEach((name, value) -> {
            if (!name.tag() && BuiltInRegistries.ITEM.containsKey(name.id())) known.put(name.id().toString(), value);
        });
        return known;
    }

    private static double byRarity(Item item) {
        return switch (item.getDefaultInstance().getRarity()) {
            case COMMON -> 64;
            case UNCOMMON -> 1_024;
            case RARE -> 8_192;
            case EPIC -> 32_768;
        };
    }

    /** Everything that can be made here: crafting, smelting, cutting, smithing and pounding. */
    public static List<Making> makings(ServerLevel level) {
        var all = new ArrayList<Making>();
        for (var holder : level.recipeAccess().getRecipes()) making(level, holder.value()).ifPresent(all::add);
        for (var entry : Pounding.all(level)) {
            var result = entry.result().result(1);
            for (var item : entry.items()) all.add(new Making(List.of(List.of(id(item))), id(result.getItem()), result.getCount(), List.of()));
        }
        return all;
    }

    private static Optional<Making> making(ServerLevel level, Recipe<?> recipe) {
        if (recipe.isSpecial() || recipe instanceof SmithingTrimRecipe || recipe.getType() == MachineItems.POUNDING.get()) return Optional.empty();
        var info = recipe.placementInfo();
        var displays = recipe.display();
        if (info.isImpossibleToPlace() || displays.isEmpty()) return Optional.empty();
        var result = displays.getFirst().result().resolveForFirstStack(SlotDisplayContext.fromLevel(level));
        if (result.isEmpty()) return Optional.empty();
        var needs = new ArrayList<List<String>>();
        var returns = new ArrayList<String>();
        for (int index : info.slotsToIngredientIndex()) {
            if (index < 0) continue;
            var fitting = info.ingredients().get(index).items().map(Holder::value).toList();
            if (fitting.isEmpty()) return Optional.empty();
            needs.add(fitting.stream().map(Values::id).toList());
            var left = fitting.size() == 1 && recipe.getType() == RecipeType.CRAFTING ? fitting.getFirst().getCraftingRemainder() : null;
            if (left != null) returns.add(id(left.create().getItem()));
        }
        return needs.isEmpty() ? Optional.empty() : Optional.of(new Making(needs, id(result.getItem()), result.getCount(), returns));
    }
}
