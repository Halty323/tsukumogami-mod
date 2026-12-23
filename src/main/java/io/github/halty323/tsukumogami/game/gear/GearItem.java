package io.github.halty323.tsukumogami.game.gear;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritTooltip;
import io.github.halty323.tsukumogami.game.growth.GrowthTooltip;
import io.github.halty323.tsukumogami.game.power.PowerTooltip;
import io.github.halty323.tsukumogami.game.power.SandalsPower;
import io.github.halty323.tsukumogami.game.power.UmbrellaPower;
import io.github.halty323.tsukumogami.game.upgrade.Sockets;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeItems;
import io.github.halty323.tsukumogami.game.upgrade.UpgradeTooltip;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A tool or a piece of armor that is built from parts. A spirit can move in. */
public final class GearItem extends Item implements SpiritBody {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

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
            GearItems.setParts(stack, GearItems.partsOf(stack), RNG);
        }
        if (type == BodyType.SWORD) UmbrellaPower.keepShield(stack, level);
        GearComponents.keepTransformer(stack, type, level);
        if (owner instanceof ServerPlayer player) GearRepair.tick(stack, player);
    }

    /** Sneaking throws a tool with a sandals spirit, unless the tool has something to do there, such as stripping a log. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND && player.isSecondaryUseActive() && SandalsPower.canThrow(stack)) {
            if (player instanceof ServerPlayer thrower) SandalsPower.throwTool(thrower, stack);
            return InteractionResult.SUCCESS;
        }
        if (stack.has(DataComponents.BLOCKS_ATTACKS) && hand == InteractionHand.MAIN_HAND && UmbrellaPower.otherHandComesFirst(player)) {
            return InteractionResult.PASS;
        }
        return super.use(level, player, hand);
    }

    /** One point is always left, so nothing can break it. */
    @Override
    public void setDamage(ItemStack stack, int damage) {
        super.setDamage(stack, Math.min(damage, stack.getMaxDamage() - 1));
    }

    /** An oil can saves some of the wear. */
    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T owner, Consumer<ItemStack> onBroken) {
        int savedPercent = UpgradeItems.activeAmount(stack, Upgrade.OIL_CAN);
        if (savedPercent == 0) return amount;
        int wear = 0;
        for (int i = 0; i < Math.min(amount, stack.getMaxDamage()); i++) {
            if (RNG.nextInt(100) >= savedPercent) wear++;
        }
        return wear;
    }

    /** Two pieces would become one, and the second spirit would be gone. */
    @Override
    public boolean isCombineRepairable(ItemStack stack) {
        return false;
    }

    @Override
    public int getEnchantmentLevel(ItemInstance stack, Holder<Enchantment> enchantment) {
        return stack.has(ModComponents.ASLEEP.get()) && !worksWhileAsleep(enchantment) ? 0 : super.getEnchantmentLevel(stack, enchantment);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        var all = super.getAllEnchantments(stack, lookup);
        if (!SpiritItems.isAsleep(stack)) return all;
        var working = new ItemEnchantments.Mutable(all);
        working.removeIf(enchantment -> !worksWhileAsleep(enchantment));
        return working.toImmutable();
    }

    /** Mending has to, or it could never wake the gear up. */
    private static boolean worksWhileAsleep(Holder<Enchantment> enchantment) {
        return enchantment.value().effects().has(EnchantmentEffectComponents.REPAIR_WITH_XP);
    }

    @Override
    public Component getName(ItemStack stack) {
        return GrowthTooltip.inItsColor(stack, Component.translatable("tsukumogami.gear_name",
                GearItems.materialName(GearItems.partsOf(stack).main()), super.getName(stack)));
    }

    /** Names from an anvil get the colour too. */
    @Override
    public Component getHighlightTip(ItemStack stack, Component displayName) {
        return GrowthTooltip.inItsColor(stack, displayName);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Sockets.picture(stack);
    }

    /** With a spirit, all of it at once would be taller than the screen. */
    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        boolean hasSpirit = SpiritItems.spiritOf(stack).isPresent();
        if (!hasSpirit || !flag.hasShiftDown()) {
            GrowthTooltip.add(stack, lines);
            UpgradeTooltip.add(stack, lines);
            SpiritTooltip.addSpirit(stack, lines);
            PowerTooltip.addTalent(stack, lines);
            if (SpiritItems.isAsleep(stack)) {
                lines.accept(Component.translatable("tsukumogami.asleep.tooltip").withStyle(ChatFormatting.RED));
            }
        }
        if (!hasSpirit || flag.hasShiftDown()) {
            PowerTooltip.addTheRest(stack, lines);
            SpiritTooltip.addWishes(stack, lines);
            addPartsAndStats(stack, lines);
        } else {
            lines.accept(Component.translatable("tsukumogami.tooltip.shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private void addPartsAndStats(ItemStack stack, Consumer<Component> lines) {
        var parts = GearItems.partsOf(stack);
        lines.accept(Component.translatable("tsukumogami.made_of", GearItems.materialName(parts.main()),
                GearItems.materialName(parts.second()), GearItems.materialName(parts.binding())).withStyle(ChatFormatting.DARK_GRAY));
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
