package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.copy.CopyMark;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.references.ItemIds;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.PotDecorations;

/** What a mirror can copy at all, and what it takes for it. */
public final class Copying {
    /** Things that exist only once, that nobody should have, or that would give experience. */
    private static final TagKey<Item> NEVER_COPIED = TagKey.create(Registries.ITEM, Tsukumogami.id("never_copied"));
    /** Something that can be looked at, but also looked into. */
    private static final List<DataComponentType<?>> FULL_OF_SOMETHING = List.of(DataComponents.CONTAINER_LOOT, DataComponents.ENTITY_DATA,
            DataComponents.BUCKET_ENTITY_DATA, DataComponents.BLOCK_ENTITY_DATA, DataComponents.SULFUR_CUBE_CONTENT);

    private Copying() {}

    /** @return what the mirror says about it, or nothing if it can copy this */
    public static Optional<Component> refusal(ItemStack stack) {
        if (SpiritItems.spiritOf(stack).isPresent()) return no("spirit");
        if (CopyMark.isCursed(stack)) return no("cursed");
        if (stack.is(NEVER_COPIED) || stack.getItem() instanceof SpawnEggItem) return no("never");
        if (isFull(stack)) return no("full");
        if (!isOrdinary(stack)) return no("unknown");
        return Optional.empty();
    }

    /** Whether the mirror may take it as a price. Nothing that somebody would miss is ever taken. */
    static boolean mayPay(ItemStack stack) {
        return SpiritItems.spiritOf(stack).isEmpty() && !CopyMark.isCursed(stack) && !isFull(stack) && isOrdinary(stack);
    }

    private static Optional<Component> no(String why) {
        return Optional.of(Component.translatable("tsukumogami.mirror.refuses." + why));
    }

    private static boolean isFull(ItemStack stack) {
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        var bees = stack.get(DataComponents.BEES);
        var arrows = stack.get(DataComponents.CHARGED_PROJECTILES);
        return stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().findAny().isPresent()
                || bundle != null && !bundle.isEmpty() || bees != null && !bees.bees().isEmpty() || arrows != null && !arrows.isEmpty()
                || isMadeOfSherds(stack.getOrDefault(DataComponents.POT_DECORATIONS, PotDecorations.EMPTY)) || FULL_OF_SOMETHING.stream().anyMatch(stack::has);
    }

    /** Whoever breaks a pot gets all of them back. */
    private static boolean isMadeOfSherds(PotDecorations pot) {
        return Stream.of(pot.front(), pot.back(), pot.left(), pot.right()).flatMap(Optional::stream).anyMatch(side -> !side.item().is(ItemIds.BRICK));
    }

    /** Whether there's only data on it that the mirror knows: Minecraft's own. Gear with parts, upgrades or a past isn't ordinary either. */
    private static boolean isOrdinary(ItemStack stack) {
        return stack.getComponentsPatch().keySet().stream().filter(type -> type != ModComponents.COPY.get()).map(BuiltInRegistries.DATA_COMPONENT_TYPE::getKey)
                .allMatch(type -> type != null && type.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) && !type.getPath().equals("custom_data"));
    }
}
