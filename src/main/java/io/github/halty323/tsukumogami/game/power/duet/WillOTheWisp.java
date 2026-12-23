package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.power.Targets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Lantern and sandals: the player runs like a ghost light, leaves soul fire behind, and nothing can hit them. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class WillOTheWisp extends RunningDuet {
    private static final int SECONDS = 12;
    private static final Identifier FAST = Tsukumogami.id("will_o_the_wisp");
    /** Three times as fast. */
    private static final double FASTER = 2;
    private static final int BURNING_TICKS = 100;
    private static final double BURNS_BLOCKS = 1.6;
    private static final float DAMAGE_PER_SECOND = 14;
    private static final int TICKS_BETWEEN_BURNS = 10;
    private static final double STEP = 0.8;

    private record Flame(Vec3 place, int until) {}

    /** The oldest one first. */
    private final Deque<Flame> trail = new ArrayDeque<>();

    WillOTheWisp(ServerPlayer player, Partners partners) {
        super(player, partners, longer(partners, SECONDS));
        change(Attributes.MOVEMENT_SPEED, FASTER, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        change(Attributes.STEP_HEIGHT, 1, AttributeModifier.Operation.ADD_VALUE);
        player.clearFire();
        play(SoundEvents.SOUL_ESCAPE.value(), player.position(), 2, 0.7F);
    }

    private void change(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance != null) instance.addOrUpdateTransientModifier(new AttributeModifier(FAST, amount, operation));
    }

    @Override
    protected boolean act() {
        if (trail.isEmpty() || trail.getLast().place.distanceTo(player.position()) > STEP) trail.add(new Flame(player.position(), ticksLeft - BURNING_TICKS));
        while (!trail.isEmpty() && trail.getFirst().until >= ticksLeft) trail.removeFirst();
        show(ParticleTypes.SOUL_FIRE_FLAME, player.position().add(0, 0.9, 0), 4, 0.35, 0.02);
        for (var flame : trail) {
            if (level().getRandom().nextInt(4) == 0) show(ParticleTypes.SOUL_FIRE_FLAME, flame.place.add(0, 0.15, 0), 1, 0.2, 0.01);
        }
        if (ticksLeft % TICKS_BETWEEN_BURNS == 0) burnTrail();
        return true;
    }

    /** Each monster burns once, no matter how many flames it stands in. */
    private void burnTrail() {
        var burning = new LinkedHashSet<LivingEntity>();
        for (var flame : trail) burning.addAll(near(flame.place, BURNS_BLOCKS));
        burning.stream().limit(Targets.MOST).forEach(one -> burn(one, DAMAGE_PER_SECOND * TICKS_BETWEEN_BURNS / SECOND));
    }

    @Override
    public void end() {
        super.end();
        for (var attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.STEP_HEIGHT)) {
            var instance = player.getAttribute(attribute);
            if (instance != null) instance.removeModifier(FAST);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && of(player, WillOTheWisp.class).isPresent()) event.setCanceled(true);
    }
}
