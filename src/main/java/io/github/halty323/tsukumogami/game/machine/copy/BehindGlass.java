package io.github.halty323.tsukumogami.game.machine.copy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.game.ModComponents;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Copies that aren't out yet. The mirror carries them itself, so they go wherever it goes.
 *
 * @param creatures who died for them
 * @param since     game time at which the last one came
 */
public record BehindGlass(List<ItemStackTemplate> things, List<String> creatures, long since) {
    public static final int MOST = 64;
    private static final int MOST_CREATURES = 8;

    public static final Codec<BehindGlass> CODEC = RecordCodecBuilder.create(it -> it.group(
            ItemStackTemplate.CODEC.listOf().fieldOf("things").forGetter(BehindGlass::things),
            Codec.STRING.listOf().optionalFieldOf("creatures", List.of()).forGetter(BehindGlass::creatures),
            Codec.LONG.optionalFieldOf("since", 0L).forGetter(BehindGlass::since)
    ).apply(it, BehindGlass::new));

    public static Optional<BehindGlass> of(ItemStack mirror) {
        return Optional.ofNullable(mirror.get(ModComponents.BEHIND_GLASS.get()));
    }

    public static int count(ItemStack mirror) {
        return of(mirror).map(glass -> glass.things().stream().mapToInt(ItemStackTemplate::count).sum()).orElse(0);
    }

    public static int count(ItemStack mirror, Item item) {
        return of(mirror).map(glass -> glass.things().stream().filter(thing -> thing.is(item)).mapToInt(ItemStackTemplate::count).sum()).orElse(0);
    }

    /** One more of it. Look first whether there's room. */
    public static void add(ItemStack mirror, ItemStack thing, List<String> newCreatures, long now) {
        var before = of(mirror).orElse(new BehindGlass(List.of(), List.of(), now));
        var things = new ArrayList<ItemStackTemplate>();
        boolean isThere = false;
        for (var one : before.things()) {
            var stack = one.create();
            if (!isThere && stack.getCount() < stack.getMaxStackSize() && ItemStack.isSameItemSameComponents(stack, thing)) {
                stack.grow(1);
                isThere = true;
            }
            things.add(ItemStackTemplate.fromNonEmptyStack(stack));
        }
        if (!isThere) things.add(ItemStackTemplate.fromNonEmptyStack(thing.copyWithCount(1)));
        var creatures = new LinkedHashSet<>(newCreatures);
        creatures.addAll(before.creatures());
        mirror.set(ModComponents.BEHIND_GLASS.get(), new BehindGlass(List.copyOf(things), creatures.stream().limit(MOST_CREATURES).toList(), now));
    }

    /** Where nobody has to fight, they come out by themselves. */
    public static boolean isOpen(ItemStack mirror, long now) {
        return of(mirror).filter(glass -> CopyMark.isOver(glass.since(), now)).isPresent();
    }

    /** Sets all of them free. */
    public static List<ItemStack> empty(ItemStack mirror) {
        var things = of(mirror).map(glass -> glass.things().stream().map(ItemStackTemplate::create).toList()).orElse(List.of());
        mirror.remove(ModComponents.BEHIND_GLASS.get());
        return things;
    }
}
