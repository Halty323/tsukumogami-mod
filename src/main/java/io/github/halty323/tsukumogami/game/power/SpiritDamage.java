package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.game.upgrade.Clockwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Damage that spirits do by themselves. It never starts another power, and the player's next hit counts as usual. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class SpiritDamage {
    /** Blows and lightning. */
    public static final ResourceKey<DamageType> BLOW = type("spirit");
    /** Burns even monsters that Minecraft's fire doesn't hurt. */
    public static final ResourceKey<DamageType> SOUL_FIRE = type("soul_fire");

    private SpiritDamage() {}

    private static ResourceKey<DamageType> type(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Tsukumogami.id(name));
    }

    public static boolean is(DamageSource source) {
        return source.is(BLOW) || source.is(SOUL_FIRE);
    }

    /** @param player gets the blame and the experience */
    public static void hurt(ServerPlayer player, LivingEntity target, ResourceKey<DamageType> type, float damage) {
        var level = player.level();
        Clockwork.quietly(player, () -> target.hurtServer(level, level.damageSources().source(type, player), damage));
    }

    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (is(event.getSource())) event.getContainer().setPostAttackInvulnerabilityTicks(event.getEntity().damageCooldownTime);
    }
}
