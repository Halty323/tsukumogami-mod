package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ServerConfig;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * What comes out of the pounder. A recipe for it wins. Without one, the common tags say which dust belongs to an ore, a raw metal
 * or an ingot, so the metals of every other mod work, too.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Pounding {
    /** What one item becomes. */
    public record Result(ItemStackTemplate each, Optional<PoundingRecipe.Extra> extra) {
        ItemStack result(int count) {
            var stack = each.create();
            stack.setCount(stack.getCount() * count);
            return stack;
        }

        ItemStack extra(int count, RandomSource random) {
            if (extra.isEmpty()) return ItemStack.EMPTY;
            int lucky = 0;
            for (int i = 0; i < count; i++) {
                if (random.nextFloat() < extra.get().chance()) lucky++;
            }
            if (lucky == 0) return ItemStack.EMPTY;
            var stack = extra.get().item().create();
            stack.setCount(stack.getCount() * lucky);
            return stack;
        }
    }

    /** Things that all become the same. */
    public record Entry(List<Item> items, Result result) {}

    private static final String COMMON = "c";
    private static final String DUSTS = "dusts/";
    /** How much dust there is for each common tag. The name of the metal follows, such as in {@code c:ores/tin}. */
    private static final Map<String, Integer> RULE = Map.of("raw_materials/", 2, "ores/", 2, "storage_blocks/raw_", 18, "ingots/", 1, "gems/", 1);
    /** Twice what the ore drops on average, where that isn't one piece. */
    private static final Map<String, Integer> RICH_ORES = Map.of("ores/copper", 7);

    /** Answers for one side of the game. In single player, both are in the same program. */
    private static final class Known {
        private final Map<Item, Optional<Result>> byRule = new HashMap<>();
        private final Map<Item, List<PoundingRecipe>> recipesOf = new HashMap<>();
        private Collection<RecipeHolder<PoundingRecipe>> recipes = List.of();
        private List<? extends String> preferred = List.of();

        void forget() {
            byRule.clear();
            recipesOf.clear();
        }

        void use(Collection<RecipeHolder<PoundingRecipe>> recipes) {
            if (this.recipes != recipes) {
                this.recipes = recipes;
                forget();
            }
            var preferredNow = ServerConfig.preferredMods().get();
            if (!preferred.equals(preferredNow)) {
                preferred = List.copyOf(preferredNow);
                forget();
            }
        }

        Optional<Result> of(ItemStack stack) {
            var candidates = recipesOf.computeIfAbsent(stack.getItem(), item -> recipes.stream().map(RecipeHolder::value)
                    .filter(recipe -> recipe.ingredient().items().anyMatch(holder -> holder.value() == item)).toList());
            for (var recipe : candidates) {
                if (recipe.ingredient().test(stack)) return Optional.of(new Result(recipe.result(), recipe.extra()));
            }
            return byRule.computeIfAbsent(stack.getItem(), item -> byRule(item, preferred));
        }
    }

    private static final Known SERVER = new Known();
    private static final Known CLIENT = new Known();
    private static Collection<RecipeHolder<PoundingRecipe>> sentRecipes = List.of();

    private Pounding() {}

    public static Optional<Result> of(Level level, ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : known(level).of(stack);
    }

    /** Everything that can be pounded, for the book, for recipe viewers and for tests. */
    public static List<Entry> all(Level level) {
        var known = known(level);
        var entries = new LinkedHashMap<Result, List<Item>>();
        for (var item : BuiltInRegistries.ITEM) {
            known.of(new ItemStack(item)).ifPresent(result -> entries.computeIfAbsent(result, r -> new ArrayList<>()).add(item));
        }
        return entries.entrySet().stream().map(entry -> new Entry(List.copyOf(entry.getValue()), entry.getKey())).toList();
    }

    private static Known known(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            SERVER.use(serverLevel.recipeAccess().recipeMap().byType(MachineItems.POUNDING.get()));
            return SERVER;
        }
        CLIENT.use(sentRecipes);
        return CLIENT;
    }

    private static Optional<Result> byRule(Item item, List<? extends String> preferred) {
        return item.builtInRegistryHolder().tags().map(TagKey::location).filter(tag -> tag.getNamespace().equals(COMMON)).sorted()
                .flatMap(tag -> RULE.entrySet().stream().filter(rule -> tag.getPath().startsWith(rule.getKey())).flatMap(rule ->
                        dust(tag.getPath().substring(rule.getKey().length()), preferred).stream()
                                .map(dust -> new ItemStackTemplate(dust, RICH_ORES.getOrDefault(tag.getPath(), rule.getValue())))))
                .findFirst().map(dust -> new Result(dust, Optional.empty()));
    }

    /** Always the same one: of a preferred mod, or else ours, or else the first by name. */
    private static Optional<Item> dust(String metal, List<? extends String> preferred) {
        var tag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(COMMON, DUSTS + metal));
        var mods = new ArrayList<String>(preferred);
        mods.add(Tsukumogami.ID);
        return BuiltInRegistries.ITEM.get(tag).flatMap(dusts -> dusts.stream()
                .min(Comparator.comparingInt((Holder<Item> dust) -> rank(mods, id(dust).getNamespace())).thenComparing(Pounding::id))
                .map(Holder::value));
    }

    private static int rank(List<String> mods, String mod) {
        int index = mods.indexOf(mod);
        return index < 0 ? mods.size() : index;
    }

    private static Identifier id(Holder<Item> item) {
        return item.unwrapKey().orElseThrow().identifier();
    }

    /** The server has sent its recipes to this player's own game. */
    public static void receive(RecipeMap recipes) {
        sentRecipes = recipes.byType(MachineItems.POUNDING.get());
    }

    @SubscribeEvent
    static void onSync(OnDatapackSyncEvent event) {
        event.sendRecipes(MachineItems.POUNDING.get());
    }

    @SubscribeEvent
    static void onTags(TagsUpdatedEvent event) {
        if (event instanceof TagsUpdatedEvent.ServerDataLoad) SERVER.forget();
        else CLIENT.forget();
    }
}
