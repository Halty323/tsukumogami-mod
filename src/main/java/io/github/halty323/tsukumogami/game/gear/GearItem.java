package io.github.halty323.tsukumogami.game.gear;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritTooltip;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/** A tool or a piece of armor that is built from parts. A spirit can move in. */
public final class GearItem extends Item implements SpiritBody {
    private final BodyType type;

    GearItem(BodyType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    @Override
    public BodyType body() {
        return type;
    }

    /** Gear from Minecraft's own {@code /give} has no parts yet. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!stack.has(ModComponents.GEAR_PARTS.get())) {
            GearItems.setParts(stack, GearItems.partsOf(stack), RandomGenerator.getDefault());
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("tsukumogami.gear_name",
                GearItems.materialName(GearItems.partsOf(stack).main()), super.getName(stack));
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        SpiritTooltip.add(stack, lines);
        var parts = GearItems.partsOf(stack);
        for (var slot : PartSlot.values()) {
            lines.accept(Component.translatable("tsukumogami.part." + (type.isTool() ? "tool." : "armor.") + Codecs.lowerCase(slot),
                    GearItems.materialName(parts.get(slot))).withStyle(ChatFormatting.DARK_GRAY));
        }
        var stats = GearItems.statsOf(stack);
        lines.accept(Component.translatable("tsukumogami.stat.durability", stats.durability()).withStyle(ChatFormatting.GRAY));
        if (type.isTool() && type != BodyType.SWORD) {
            lines.accept(Component.translatable("tsukumogami.stat.speed", String.format(Locale.ROOT, "%.1f", stats.speed()))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (stats.repairEveryTicks() > 0) {
            lines.accept(Component.translatable("tsukumogami.stat.repairs", stats.repairEveryTicks() / 20)
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
