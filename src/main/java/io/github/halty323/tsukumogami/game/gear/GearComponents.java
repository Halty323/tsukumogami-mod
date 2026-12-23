package io.github.halty323.tsukumogami.game.gear;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.GearMaterial;
import io.github.halty323.tsukumogami.core.GearStats;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Turns the numbers of a piece of gear into the components that Minecraft reads. */
final class GearComponents {
    /** One for all materials, because the parts decide what each piece looks like. */
    static final ResourceKey<EquipmentAsset> WORN_LOOK = ResourceKey.create(EquipmentAssets.ROOT_ID, Tsukumogami.id("spirit_armor"));

    private GearComponents() {}

    /** Gear that sleeps works like an empty hand. */
    static void write(ItemStack stack, BodyType type, GearStats stats, GearMaterial main, boolean asleep) {
        var numbers = main.main().orElseThrow();
        stack.set(DataComponents.MAX_DAMAGE, stats.durability());
        stack.set(DataComponents.REPAIRABLE, new Repairable(items(main.item())));
        stack.set(DataComponents.ENCHANTABLE, new Enchantable(
                type.isTool() ? numbers.tool().enchantability() : numbers.armor().enchantability()));
        if (type.isTool()) {
            if (asleep) stack.remove(DataComponents.TOOL);
            else stack.set(DataComponents.TOOL, tool(type, stats, numbers));
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, asleep ? ItemAttributeModifiers.EMPTY : toolAttributes(type, stats, numbers));
        } else {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, asleep ? ItemAttributeModifiers.EMPTY : armorAttributes(type, stats));
            stack.set(DataComponents.EQUIPPABLE, Equippable.builder(slot(type))
                    .setEquipSound(BuiltInRegistries.SOUND_EVENT.get(
                            Identifier.withDefaultNamespace("item.armor.equip_" + numbers.likeMinecrafts())).orElseThrow())
                    .setAsset(WORN_LOOK)
                    .build());
        }
    }

    /** Lets axes strip logs and shovels make paths. Gear from versions before 0.7.0 couldn't. */
    static void keepTransformer(ItemStack stack, BodyType type, ServerLevel level) {
        if (type != BodyType.AXE && type != BodyType.SHOVEL) return;
        boolean works = stack.has(DataComponents.TOOL);
        if (works == stack.has(DataComponents.BLOCK_TRANSFORMER)) return;
        if (!works) stack.remove(DataComponents.BLOCK_TRANSFORMER);
        else stack.set(DataComponents.BLOCK_TRANSFORMER, level.registryAccess().lookupOrThrow(Registries.BLOCK_TRANSFORMER)
                .getOrThrow(type == BodyType.AXE ? BlockTransformers.AXE : BlockTransformers.SHOVEL));
    }

    static EquipmentSlot slot(BodyType armor) {
        return switch (armor) {
            case HELMET -> EquipmentSlot.HEAD;
            case CHESTPLATE -> EquipmentSlot.CHEST;
            case LEGGINGS -> EquipmentSlot.LEGS;
            case BOOTS -> EquipmentSlot.FEET;
            default -> throw new IllegalArgumentException(armor + " is not armor");
        };
    }

    /** @param name an item, or a tag that starts with # */
    static HolderSet<Item> items(String name) {
        return name.startsWith("#")
                ? BuiltInRegistries.ITEM.getOrThrow(TagKey.create(Registries.ITEM, Identifier.parse(name.substring(1))))
                : HolderSet.direct(BuiltInRegistries.ITEM.get(Identifier.parse(name)).orElseThrow());
    }

    /** The same rules as in Minecraft's ToolMaterial. */
    private static Tool tool(BodyType type, GearStats stats, GearMaterial.Main main) {
        if (type == BodyType.SWORD) {
            return new Tool(List.of(
                    Tool.Rule.minesAndDrops(HolderSet.direct(BuiltInRegistries.BLOCK.wrapAsHolder(Blocks.COBWEB)), 15),
                    Tool.Rule.overrideSpeed(blocks(BlockTags.SWORD_INSTANTLY_MINES), Float.MAX_VALUE),
                    Tool.Rule.overrideSpeed(blocks(BlockTags.SWORD_EFFICIENT), 1.5F)), 1, 2, false);
        }
        var tooHard = TagKey.create(Registries.BLOCK,
                Identifier.withDefaultNamespace("incorrect_for_" + main.likeMinecrafts() + "_tool"));
        var mines = switch (type) {
            case PICKAXE -> BlockTags.MINEABLE_WITH_PICKAXE;
            case AXE -> BlockTags.MINEABLE_WITH_AXE;
            case SHOVEL -> BlockTags.MINEABLE_WITH_SHOVEL;
            default -> throw new IllegalArgumentException(type + " is not a tool");
        };
        return new Tool(List.of(
                Tool.Rule.deniesDrops(blocks(tooHard)),
                Tool.Rule.minesAndDrops(blocks(mines), stats.speed())), 1, 1, true);
    }

    private static HolderSet<Block> blocks(TagKey<Block> tag) {
        return BuiltInRegistries.BLOCK.getOrThrow(tag);
    }

    private static ItemAttributeModifiers toolAttributes(BodyType type, GearStats stats, GearMaterial.Main main) {
        float damage = switch (type) {
            case PICKAXE -> 1;
            case AXE -> main.tool().axeDamage();
            case SHOVEL -> 1.5F;
            case SWORD -> 3;
            default -> throw new IllegalArgumentException(type + " is not a tool");
        };
        float speed = switch (type) {
            case PICKAXE -> -2.8F;
            case AXE -> main.tool().axeSpeed();
            case SHOVEL -> -3;
            default -> -2.4F;
        };
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage + stats.damage(),
                        Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed,
                        Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    private static ItemAttributeModifiers armorAttributes(BodyType type, GearStats stats) {
        var id = Tsukumogami.id("armor." + slot(type).getName());
        var group = EquipmentSlotGroup.bySlot(slot(type));
        var modifiers = ItemAttributeModifiers.builder();
        add(modifiers, Attributes.ARMOR, id, stats.armor(), Operation.ADD_VALUE, group);
        add(modifiers, Attributes.ARMOR_TOUGHNESS, id, stats.toughness(), Operation.ADD_VALUE, group);
        add(modifiers, Attributes.KNOCKBACK_RESISTANCE, id, stats.knockbackResistance(), Operation.ADD_VALUE, group);
        add(modifiers, Attributes.FALL_DAMAGE_MULTIPLIER, id, stats.fallDamage(), Operation.ADD_MULTIPLIED_BASE, group);
        add(modifiers, Attributes.MOVEMENT_SPEED, id, stats.moveSpeed(), Operation.ADD_MULTIPLIED_BASE, group);
        return modifiers.build();
    }

    private static void add(ItemAttributeModifiers.Builder modifiers, Holder<Attribute> attribute, Identifier id, float amount,
                            Operation operation, EquipmentSlotGroup group) {
        if (amount != 0) modifiers.add(attribute, new AttributeModifier(id, amount, operation), group);
    }
}
