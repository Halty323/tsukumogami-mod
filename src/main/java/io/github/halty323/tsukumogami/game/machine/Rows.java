package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.Field.Row;
import io.github.halty323.tsukumogami.core.machine.ItemKey;
import io.github.halty323.tsukumogami.core.machine.Target;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What the items and blocks on a plaque mean. A plaque only takes what can work there. */
public final class Rows {
    /** What an umbrella's rain lets grow. */
    static final TagKey<Block> LIKES_RAIN = TagKey.create(Registries.BLOCK, Tsukumogami.id("likes_rain"));
    /** What an umbrella can harvest, so that it grows again. */
    static final TagKey<Block> HARVESTED = TagKey.create(Registries.BLOCK, Tsukumogami.id("harvested"));
    /** What runs faster with a beat. */
    static final TagKey<Block> KEEPS_THE_BEAT = TagKey.create(Registries.BLOCK, Tsukumogami.id("keeps_the_beat"));

    private Rows() {}

    /** Works on both sides. */
    public static boolean fits(Row row, Item item) {
        return switch (row) {
            case ITEMS, ONE_ITEM -> true;
            case BLOCKS -> item instanceof BlockItem;
            case PLANTS -> isPlacedAs(item, LIKES_RAIN);
            case CROPS -> isPlacedAs(item, HARVESTED);
            case MACHINES -> isPlacedAs(item, KEEPS_THE_BEAT);
        };
    }

    private static boolean isPlacedAs(Item item, TagKey<Block> tag) {
        return item instanceof BlockItem block && block.getBlock().defaultBlockState().is(tag);
    }

    /** The groups that have at least one block. */
    static List<String> blockGroups() {
        return ItemGroups.all().stream().filter(group -> BuiltInRegistries.ITEM.stream()
                .anyMatch(item -> item instanceof BlockItem && ItemGroups.of(item).equals(group))).toList();
    }

    static ItemKey key(Item item) {
        return new ItemKey(BuiltInRegistries.ITEM.getKey(item).toString(), ItemGroups.of(item), 0, 1);
    }

    /** Blocks without an item, such as fire, belong to no group. */
    static boolean matches(Target target, BlockState state) {
        var item = state.getBlock().asItem();
        return target.matches(item instanceof BlockItem ? key(item) : new ItemKey(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), "", 0, 1));
    }
}
