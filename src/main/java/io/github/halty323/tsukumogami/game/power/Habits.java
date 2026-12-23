package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Habit;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What the quirks of spirits do for the player, in the gear that they hold or wear. Two spirits with the same one don't add up. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Habits {
    /** Such as gold and gems. */
    private static final TagKey<Item> SHINY = TagKey.create(Registries.ITEM, Tsukumogami.id("shiny"));
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int SECOND = 20;
    private static final int CHICKEN_BLOCKS = 12;
    private static final double CHICKEN_KEEPS_AWAY = 2.5;
    /** Renewed all the time, so it ends just after the player lands. */
    private static final int FEATHER_TICKS = 5;
    private static final double SHINY_PULL = 0.12;
    private static final double SHINY_SPEED = 0.5;
    private static final int FULL = 20;

    private Habits() {}

    private static Stream<Spirit> spirits(Player player) {
        return Stream.concat(Stream.of(player.getMainHandItem()).filter(Habits::isTool), SpiritPower.worn(player))
                .filter(stack -> !SpiritItems.isAsleep(stack)).flatMap(stack -> SpiritItems.spiritOf(stack).stream());
    }

    private static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof GearItem gear && gear.body().isTool();
    }

    /** The quirks that work for the player right now. */
    public static Set<Quirk> of(Player player) {
        return spirits(player).map(Spirit::quirk).collect(Collectors.toSet());
    }

    private static boolean has(LivingEntity entity, Quirk quirk) {
        return entity instanceof Player player && spirits(player).anyMatch(spirit -> spirit.quirk() == quirk);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
        var quirks = of(player);
        if (quirks.contains(Quirk.LOVES_CHICKENS)) {
            fallLikeAFeather(player);
            if (player.tickCount % SECOND == 0) callChickens(player);
        }
        if (quirks.contains(Quirk.HOARDS_SHINY_THINGS)) pullShinyThings(player);
    }

    // Loves chickens

    /** Not while sneaking, so nobody has to wait if they are in a hurry. */
    private static void fallLikeAFeather(ServerPlayer player) {
        var feathers = player.getEffect(MobEffects.SLOW_FALLING);
        boolean ours = feathers != null && feathers.isAmbient() && feathers.getDuration() <= FEATHER_TICKS;
        boolean falls = !player.onGround() && !player.isShiftKeyDown() && !player.isFallFlying() && !player.getAbilities().flying
                && (ours || player.fallDistance > Habit.FEATHER_FALL_BLOCKS);
        if (falls && (feathers == null || ours)) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FEATHER_TICKS, 0, true, false, false));
        }
    }

    static void callChickens(ServerPlayer player) {
        for (var chicken : player.level().getEntitiesOfClass(Chicken.class, player.getBoundingBox().inflate(CHICKEN_BLOCKS))) {
            if (chicken.distanceTo(player) > CHICKEN_KEEPS_AWAY) chicken.getNavigation().moveTo(player, 1.1);
        }
    }

    // Counts everything

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        // Grass and torches would count much too fast.
        if (event.getPlayer() instanceof ServerPlayer player && event.getState().getDestroySpeed(event.getLevel(), event.getPos()) > 0) count(player);
    }

    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        Hits.attacker(event.getSource()).ifPresent(Habits::count);
    }

    private static void count(ServerPlayer player) {
        if (!has(player, Quirk.COUNTS_EVERYTHING)) return;
        int counted = player.getData(ModAttachments.COUNTED) + 1;
        player.setData(ModAttachments.COUNTED, counted % Habit.COUNTS_TO);
        if (!Habit.paysAt(counted)) return;
        player.giveExperiencePoints(Habit.EXPERIENCE_FOR_COUNTING);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    // Hates rain

    @SubscribeEvent
    static void onStrike(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        boolean own = Hits.attacker(source).isPresent() || source.getDirectEntity() instanceof Projectile;
        if (!own || !(source.getEntity() instanceof ServerPlayer player)) return;
        boolean raining = player.level().isRaining();
        double more = of(player).stream().mapToDouble(quirk -> Habit.moreDamage(quirk, raining)).max().orElse(0);
        if (more > 0) event.setAmount((float) (event.getAmount() * (1 + more)));
    }

    // Thinks it's a cat

    /** The same way that they run from real cats. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Creeper creeper)) return;
        creeper.goalSelector.addGoal(2, new AvoidEntityGoal<>(creeper, Player.class, player -> has(player, Quirk.THINKS_ITS_A_CAT),
                Habit.CAT_BLOCKS, 1, 1.2, player -> !player.isSpectator()));
    }

    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if ((event.getEntity() instanceof Creeper || event.getEntity() instanceof Phantom) && event.getNewAboutToBeSetTarget() != null
                && has(event.getNewAboutToBeSetTarget(), Quirk.THINKS_ITS_A_CAT)) event.setCanceled(true);
    }

    // Hoards shiny things

    private static void pullShinyThings(ServerPlayer player) {
        var middle = player.position().add(0, player.getBbHeight() / 2, 0);
        for (var item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(Habit.SHINY_BLOCKS),
                item -> item.getItem().is(SHINY) && !item.hasPickUpDelay() && item.distanceTo(player) <= Habit.SHINY_BLOCKS)) {
            if (!player.getInventory().canPlaceItem(0, item.getItem()) || player.getInventory().getFreeSlot() < 0
                    && player.getInventory().getSlotWithRemainingSpace(item.getItem()) < 0) continue;
            var pull = middle.subtract(item.position()).normalize().scale(SHINY_PULL);
            var speed = item.getDeltaMovement().add(pull);
            item.setDeltaMovement(speed.length() > SHINY_SPEED ? speed.normalize().scale(SHINY_SPEED) : speed);
            item.needsSync = true;
        }
    }

    // Eats everything

    @SubscribeEvent
    static void onMeal(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().has(DataComponents.FOOD)) return;
        spirits(player).filter(spirit -> spirit.quirk() == Quirk.EATS_EVERYTHING).findFirst().ifPresent(spirit -> {
            var food = player.getFoodData();
            food.setFoodLevel(Math.min(FULL, food.getFoodLevel() + Habit.EXTRA_FOOD));
            Speech.sayLine(player, spirit, LineUse.MEAL, RNG);
        });
    }

    // Sleepwalks

    /** At night's end only. Somebody who just gets up again stays hungry. */
    @SubscribeEvent
    static void onWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.wakeImmediately() || !player.isSleepingLongEnough()) return;
        var besideTheBed = player.getSleepingPos().stream().flatMap(bed -> Dreams.gearBeside(player.level(), bed));
        boolean near = Stream.concat(SpiritItems.awakeCarriedBy(player).stream(), besideTheBed)
                .filter(stack -> stack.getItem() instanceof GearItem && !SpiritItems.isAsleep(stack))
                .anyMatch(stack -> SpiritItems.spiritOf(stack).filter(spirit -> spirit.quirk() == Quirk.SLEEPWALKS).isPresent());
        if (near) player.getFoodData().setFoodLevel(FULL);
    }
}
