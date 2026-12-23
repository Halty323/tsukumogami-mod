package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Habit;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import java.util.Collection;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Numbers of the player that depend on spirits and their mood. They are never saved or written into an item. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class PowerAttributes {
    private static final int TICKS_BETWEEN_LOOKS = 20;
    /** With the usual 0.6 blocks, that's a bit more than a full one. */
    private static final double STEP_HIGHER = 0.5;
    static final Identifier BROOM = Tsukumogami.id("broom");
    static final Identifier SANDALS = Tsukumogami.id("sandals");
    private static final Identifier HABIT = Tsukumogami.id("habit");

    private PowerAttributes() {}

    /** Minecraft sends each change to the client, so nothing happens while the number stays the same. */
    public static void set(LivingEntity owner, Holder<Attribute> attribute, Identifier id, double number, Operation operation) {
        var value = owner.getAttribute(attribute);
        if (value == null) return;
        var before = value.getModifier(id);
        if (number == (before == null ? 0 : before.amount())) return;
        value.removeModifier(id);
        if (number != 0) value.addTransientModifier(new AttributeModifier(id, number, operation));
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS_BETWEEN_LOOKS == 0) refresh(player);
    }

    /** At once, so nobody keeps a bonus that they have taken off. */
    @SubscribeEvent
    static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) refresh(player);
    }

    static void refresh(ServerPlayer player) {
        set(player, Attributes.MOVEMENT_SPEED, BROOM, PowerContext.together(player, Talent.SWEPT_AWAY, TalentNumbers::walkFaster),
                Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.STEP_HEIGHT, BROOM,
                PowerContext.has(player.getItemBySlot(EquipmentSlot.FEET), Talent.SWEPT_AWAY) ? STEP_HIGHER : 0, Operation.ADD_VALUE);
        set(player, Attributes.ENTITY_INTERACTION_RANGE, SANDALS, SandalsPower.moreReach(player), Operation.ADD_VALUE);
        player.setData(ModAttachments.SWIMS_IN_LAVA, LanternPower.lessFireDamage(player) >= TalentNumbers.FIREPROOF);

        var quirks = Habits.of(player);
        int light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
        double workFaster = most(quirks, quirk -> Habit.workFaster(quirk, light));
        set(player, Attributes.BLOCK_BREAK_SPEED, HABIT, workFaster, Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.ATTACK_SPEED, HABIT, workFaster, Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.MOVEMENT_SPEED, HABIT, most(quirks, quirk -> Habit.walkFaster(quirk, player.level().isDarkOutside())),
                Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.LUCK, HABIT, most(quirks, Habit::luck), Operation.ADD_VALUE);
    }

    private static double most(Collection<Quirk> quirks, ToDoubleFunction<Quirk> bonus) {
        return quirks.stream().mapToDouble(bonus).max().orElse(0);
    }
}
