package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Powers;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.ServerConfig.Power;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** A lantern spirit works with fire. Only the player's own client draws what it shows, so nobody else sees it. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class LanternPower {
    private LanternPower() {}

    // What it shows

    /** @return 0 when no ores glow */
    public static int oreRadius(Player player) {
        var tool = player.getMainHandItem();
        int level = SpiritPower.level(tool, SpiritKind.LANTERN);
        boolean works = level > 0 && SpiritPower.isTool(tool) && !SpiritPower.isSword(tool) && ServerConfig.isEnabled(Power.ORE_GLOW);
        return works ? Powers.oreRadius(level) : 0;
    }

    /** @return how long a monster stays visible after a hit, or 0 */
    public static int markTicks(Player player) {
        var sword = player.getMainHandItem();
        int level = SpiritPower.level(sword, SpiritKind.LANTERN);
        return level > 0 && SpiritPower.isSword(sword) && ServerConfig.isEnabled(Power.MONSTER_GLOW) ? Powers.markTicks(level) : 0;
    }

    /** @return 0 when no monsters in the dark are visible */
    public static int monsterRadius(Player player) {
        if (!ServerConfig.isEnabled(Power.MONSTER_GLOW)) return 0;
        var levels = SpiritPower.armorLevels(player, SpiritKind.LANTERN);
        return Powers.monsterRadius(levels.stream().mapToInt(level -> level).max().orElse(0), levels.size());
    }

    // Tools

    // After the memory of the first diamond, and before the broom collects everything.
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onOreDrops(BlockDropsEvent event) {
        OreDrops.with(Talent.SMELTING, event).ifPresent(ore -> {
            boolean any = false;
            for (var drop : event.getDrops()) any |= smelt(event, drop, ore);
            if (any) ore.power().used();
        });
    }

    /** What a furnace can't smelt, such as a diamond, stays as it is. */
    private static boolean smelt(BlockDropsEvent event, ItemEntity drop, OreDrops ore) {
        var level = event.getLevel();
        var raw = drop.getItem();
        var input = new SingleRecipeInput(raw);
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
        if (recipe.isEmpty()) return false;
        var smelted = recipe.get().value().assemble(input);
        if (smelted.isEmpty()) return false;
        int more = 0;
        for (int i = 0; ore.natural() && i < raw.getCount(); i++) {
            if (ore.power().isLucky(TalentNumbers.secondIngotChance(ore.power().level()))) more++;
            if (ore.power().isLucky(TalentNumbers.thirdIngotChance(ore.power().level()))) more++;
        }
        float experience = recipe.get().value().experience() * raw.getCount();
        int whole = (int) experience + (level.getRandom().nextFloat() < experience % 1 ? 1 : 0);
        event.setDroppedExperience(event.getDroppedExperience() + whole);
        drop.setItem(smelted.copyWithCount(smelted.getCount() * (raw.getCount() + more)));
        level.sendParticles(ParticleTypes.FLAME, drop.getX(), drop.getY(), drop.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, event.getPos(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.2F, 1.6F);
        return true;
    }

    // Swords

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        Hits.with(Talent.SOUL_FIRE, event).ifPresent(power -> {
            SoulFire.light((ServerPlayer) event.getSource().getEntity(), event.getEntity(),
                    power.scaled(TalentNumbers.soulFireDamage(power.level())), TalentNumbers.soulFireJumps(power.level()));
            power.used();
        });
    }

    // Armor

    static float lessFireDamage(ServerPlayer player) {
        return PowerContext.together(player, Talent.FIREPROOF, TalentNumbers::lessFireDamage);
    }

    /** Before anything that wears off with a hit. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onBurn(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypeTags.IS_FIRE)) return;
        float less = lessFireDamage(player);
        if (less >= TalentNumbers.FIREPROOF) {
            event.setCanceled(true);
            player.clearFire();
        } else if (less > 0) {
            event.setAmount(event.getAmount() * (1 - less));
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != player && !SpiritDamage.is(event.getSource()) && Targets.isFairGame(player, attacker)
                && !PowerContext.ofArmor(player, Talent.FIREPROOF).isEmpty()) {
            attacker.igniteForSeconds(TalentNumbers.ATTACKERS_BURN_SECONDS);
        }
    }

    /** Whether lava is just warm water to this player. Their own game knows it too, because it moves them. */
    public static boolean swimsInLava(Player player) {
        return player.getData(ModAttachments.SWIMS_IN_LAVA);
    }
}
