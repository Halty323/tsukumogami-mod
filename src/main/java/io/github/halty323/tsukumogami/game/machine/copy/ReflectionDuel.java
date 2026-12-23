package io.github.halty323.tsukumogami.game.machine.copy;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.FightLevel;
import io.github.halty323.tsukumogami.game.Expressions;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.Praise;
import io.github.halty323.tsukumogami.game.machine.Values;
import io.github.halty323.tsukumogami.game.machine.YorishiroBlockEntity;
import io.github.halty323.tsukumogami.game.net.DuelAnswer;
import io.github.halty323.tsukumogami.game.net.DuelOffer;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.power.SafePlace;
import io.github.halty323.tsukumogami.game.power.call.Caller;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

/**
 * A player fights their own reflection for something that isn't quite out of the mirror. Nobody dies in it. Every way out goes through
 * {@link #end}, and it isn't saved.
 */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class ReflectionDuel {
    public enum State { SCENE, FIRST_HALF, SECOND_HALF, OVER }

    public enum Result {
        WON,
        LOST,
        /** One of them isn't there anymore, or the mirror isn't. */
        GONE
    }

    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Tsukumogami.id("reflection"));
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final Map<UUID, ReflectionDuel> FIGHTERS = new HashMap<>();
    /** Smaller rooms have no space for a fight. */
    private static final int SMALLEST = 5;
    private static final int LOWEST = 3;
    /** Whoever is this far away has been brought there by something, and isn't pulled back. */
    private static final double FAR_AWAY = 24;
    private static final double REACH = 4;
    private static final int DARKNESS_TICKS = 45;
    private static final int TICKS_BETWEEN_LOOKS = 10;
    private static final int[] TICKS_BETWEEN_BLOWS = {34, 34, 40};
    private static final int[] EXPERIENCE = {50, 150, 400};
    private static final float LEFT_AFTER_A_DEADLY_HIT = 1;
    /** Glass is hard. So a better weapon needs fewer hits, until {@link FightLevel#fewestHits} is reached. */
    private static final float GETS_THROUGH = 0.5F;
    private static final float HEALTH_AFTER_LOSING = 2;
    private static final int SAFE_TICKS_AFTERWARDS = 60;
    private static final int FAKES = 2;
    private static final int TICKS_BETWEEN_SWAPS = 150;
    private static final int TICKS_UNTIL_A_FAKE_IS_BACK = 80;
    private static final int TICKS_UNTIL_FIRST_CALL = 120;
    private static final int TICKS_BETWEEN_CALLS = 190;

    private final ServerLevel level;
    private final YorishiroBlockEntity stand;
    private final ServerPlayer challenger;
    private final BoundingBox room;
    private final FightLevel fightLevel;
    private final boolean isForGlass;
    private final CursedReflection reflection;
    private final ServerBossEvent bar;
    private final float healthOfOne;
    private final int sceneTicks;
    /** Where each fighter was inside the rope the last time. */
    private final Map<ServerPlayer, Vec3> fighters = new HashMap<>();
    /** Everybody who has made it stronger, even if they are no longer here. */
    private final Set<UUID> counted = new HashSet<>();
    private final Set<ServerPlayer> fallen = new HashSet<>();
    private final List<CursedReflection> fakes = new ArrayList<>();
    private State state = State.SCENE;
    private int ticks;
    private boolean hasSpoken;
    private boolean isBeaten;
    private boolean isHalfBeaten;
    private long lastHitAt = Long.MIN_VALUE / 2;
    private float hitSoFar;
    private int ticksUntilCall = TICKS_UNTIL_FIRST_CALL;
    private int ticksUntilSwap;
    private int ticksUntilFake;
    /** Whom it looks like and goes after. */
    private ServerPlayer enemy;

    private ReflectionDuel(ServerPlayer challenger, YorishiroBlockEntity stand, BoundingBox room, FightLevel fightLevel, boolean isForGlass,
                           List<String> creatures) {
        level = challenger.level();
        this.stand = stand;
        this.challenger = challenger;
        this.room = room;
        this.fightLevel = fightLevel;
        this.isForGlass = isForGlass;
        enemy = challenger;
        healthOfOne = challenger.getMaxHealth() * fightLevel.health() * ServerConfig.duelStrength();
        boolean hasScene = ServerConfig.hasDuelScene();
        sceneTicks = hasScene ? DuelPicture.SCENE_TICKS : DuelPicture.SHORT_TICKS;
        var place = inFrontOfTheMirror();
        var way = challenger.position().subtract(place);
        var picture = new DuelPicture(DuelPicture.Phase.SCENE, level.getGameTime(), challenger.getUUID(), stand.getBlockPos(), room,
                hasScene ? creatures : List.of(), hasScene ? whatItSays() : "", fightLevel.oddities(), !hasScene || challenger.getData(ModAttachments.KNOWS_REFLECTION));
        reflection = CursedReflection.appear(this, challenger, place, (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90, picture, healthOfOne, false);
        bar = new ServerBossEvent(UUID.randomUUID(), reflection.getDisplayName(), BossEvent.BossBarColor.WHITE,
                fightLevel.hasSecondHalf() ? BossEvent.BossBarOverlay.NOTCHED_10 : BossEvent.BossBarOverlay.PROGRESS);
        bar.setVisible(false);
        counted.add(challenger.getUUID());
        join(challenger);
    }

    // The beginning

    /** @param thing what the player wants to win back, or nothing for all that waits behind the glass */
    public static Optional<Component> problem(ServerPlayer player, YorishiroBlockEntity stand, ItemStack thing) {
        if (!ServerConfig.isDuelEnabled()) return no("switched_off");
        if (SpiritItems.spiritOf(stand.item()).filter(spirit -> spirit.kind() == SpiritKind.MIRROR).isEmpty()) return no("no_mirror");
        if (SpiritItems.isAsleep(stand.item())) return no("asleep");
        var place = stand.around();
        if (place.isEmpty()) return no("no_rope");
        var room = place.get().box();
        if (room.getXSpan() < SMALLEST || room.getZSpan() < SMALLEST || room.getYSpan() < LOWEST) return no("too_small");
        if (!room.isInside(player.blockPosition())) return no("outside");
        if (place.get().isInDuel() || FIGHTERS.containsKey(player.getUUID())) return no("busy");
        if (thing.isEmpty() ? BehindGlass.count(stand.item()) == 0 : !CopyMark.isCursed(thing)) return no("nothing");
        return Optional.empty();
    }

    private static Optional<Component> no(String why) {
        return Optional.of(Component.translatable("tsukumogami.duel.no." + why));
    }

    public static FightLevel levelOf(ServerLevel level, YorishiroBlockEntity stand, ItemStack thing) {
        var things = thing.isEmpty() ? BehindGlass.of(stand.item()).map(BehindGlass::things).orElse(List.of()).stream().map(ItemStackTemplate::create)
                : Stream.of(thing);
        return things.map(one -> FightLevel.of(Values.of(level, one), rarityOf(one))).max(Comparator.naturalOrder()).orElse(FightLevel.FINE);
    }

    /** Without what enchantments change, because they count in the value already. */
    private static FightLevel.ItemRarity rarityOf(ItemStack stack) {
        return FightLevel.ItemRarity.values()[stack.getOrDefault(DataComponents.RARITY, Rarity.COMMON).ordinal()];
    }

    /**
     * @param thing what the player holds and wants to win back, or nothing for all that waits behind the glass. The mirror keeps it meanwhile
     * @return empty if there is a {@link #problem}
     */
    public static Optional<ReflectionDuel> start(ServerPlayer player, YorishiroBlockEntity stand, ItemStack thing) {
        if (problem(player, stand, thing).isPresent()) return Optional.empty();
        var fightLevel = levelOf(player.level(), stand, thing);
        boolean isForGlass = thing.isEmpty();
        var creatures = isForGlass ? BehindGlass.of(stand.item()).map(BehindGlass::creatures) : CopyMark.of(thing).map(CopyMark::creatures);
        player.closeContainer();
        player.stopRiding();
        if (!isForGlass) stand.keep(thing.split(thing.getCount()));
        var duel = new ReflectionDuel(player, stand, stand.around().orElseThrow().box(), fightLevel, isForGlass, creatures.orElse(List.of()));
        stand.setDuel(duel);
        return Optional.of(duel);
    }

    /** Says how hard it will be, and asks once more. Without a screen, for example when something is in the way, it only says why. */
    public static void offer(ServerPlayer player, YorishiroBlockEntity stand, ItemStack thing) {
        var problem = problem(player, stand, thing);
        if (problem.isPresent()) {
            player.closeContainer();
            player.sendOverlayMessage(problem.get());
            return;
        }
        ModPayloads.send(player, new DuelOffer(stand.getBlockPos(), thing.isEmpty(), levelOf(player.level(), stand, thing), thing.getHoverName()));
    }

    /** The player has said yes. */
    public static void accept(ServerPlayer player, DuelAnswer answer) {
        if (!player.isWithinBlockInteractionRange(answer.stand(), REACH) || !(player.level().getBlockEntity(answer.stand()) instanceof YorishiroBlockEntity stand)) return;
        var thing = answer.isForGlass() ? ItemStack.EMPTY
                : CopyMark.isCursed(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
        if (!answer.isForGlass() && thing.isEmpty()) return;
        problem(player, stand, thing).ifPresentOrElse(player::sendOverlayMessage, () -> start(player, stand, thing));
    }

    public static Optional<ReflectionDuel> of(Player player) {
        return Optional.ofNullable(FIGHTERS.get(player.getUUID()));
    }

    /** Between the mirror and the player, where it can stand. */
    private Vec3 inFrontOfTheMirror() {
        var mirror = Vec3.atBottomCenterOf(stand.getBlockPos());
        var way = challenger.position().subtract(mirror).horizontal();
        var wanted = mirror.add(way.lengthSqr() < 0.01 ? new Vec3(0, 0, 1.3) : way.normalize().scale(1.3));
        return CursedReflection.freePlace(level, BlockPos.containing(wanted), room, challenger.blockPosition()).map(Vec3::atBottomCenterOf).orElse(wanted);
    }

    /** Something that the player's own spirits have said. */
    private String whatItSays() {
        var heard = challenger.getData(ModAttachments.HEARD);
        if (!heard.isEmpty()) return heard.get(RNG.nextInt(heard.size()));
        var mirror = SpiritItems.spiritOf(stand.item()).orElseThrow();
        return Speech.linesFor(challenger, mirror.kind()).pick(LineUse.CHATTER, mirror, RNG).orElse("");
    }

    // What the others need to know

    public State state() {
        return state;
    }

    public CursedReflection reflection() {
        return reflection;
    }

    public List<CursedReflection> fakes() {
        return List.copyOf(fakes);
    }

    public FightLevel fightLevel() {
        return fightLevel;
    }

    boolean isFighting() {
        return state == State.FIRST_HALF || state == State.SECOND_HALF;
    }

    public boolean isOver() {
        return state == State.OVER;
    }

    /** What one hit takes, after armor. */
    float blow(ServerPlayer player) {
        return player.getMaxHealth() * fightLevel.share() * ServerConfig.duelStrength();
    }

    /** @return who has done this, if they or their animals take part */
    @Nullable ServerPlayer fighterBehind(DamageSource source) {
        var by = source.getEntity() instanceof OwnableEntity pet ? pet.getOwner() : source.getEntity();
        return by instanceof ServerPlayer player && fighters.containsKey(player) ? player : null;
    }

    // Every tick

    /** The stand leads it. */
    public void tick() {
        if (isOver()) return;
        ticks++;
        if (challenger.isRemoved() || !challenger.isAlive() || challenger.isSpectator() || challenger.level() != level || reflection.isRemoved() || !hasMirror()) {
            end(Result.GONE);
            return;
        }
        if (isBeaten) {
            end(Result.WON);
            return;
        }
        for (var one : List.copyOf(fallen)) throwOut(one);
        if (isOver()) return;
        keepInside();
        if (isOver()) return;
        if (ticks % TICKS_BETWEEN_LOOKS == 1) lookAround();
        if (state == State.SCENE) {
            if (ticks >= sceneTicks) startFight();
            else playScene();
        } else {
            fight();
        }
    }

    private boolean hasMirror() {
        return !stand.isRemoved() && SpiritItems.spiritOf(stand.item()).filter(spirit -> spirit.kind() == SpiritKind.MIRROR).isPresent();
    }

    private void join(ServerPlayer player) {
        fighters.put(player, player.position());
        FIGHTERS.put(player.getUUID(), this);
        bar.addPlayer(player);
        if (counted.add(player.getUUID())) {
            float health = reflection.getHealth();
            float more = healthOfOne * FightLevel.PER_FRIEND;
            reflection.beHealthy(reflection.getMaxHealth() + more);
            reflection.setHealth(health + more);
        }
        for (var stack : SpiritItems.awakeCarriedBy(player)) Expressions.scare(stack, level.getGameTime(), sceneTicks + 60);
    }

    /** Whoever comes in takes part, if they can be hurt at all. */
    private void lookAround() {
        for (var player : level.players()) {
            if (!room.isInside(player.blockPosition()) || player.isSpectator()) continue;
            if (!fighters.containsKey(player) && player.isAlive() && !player.getAbilities().invulnerable && !FIGHTERS.containsKey(player.getUUID())) join(player);
            if (isDark()) player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0, true, false, false));
        }
    }

    private boolean isDark() {
        return state == State.SECOND_HALF || state == State.SCENE && sceneTicks == DuelPicture.SCENE_TICKS && ticks >= DuelPicture.LIGHTS_OUT_AT
                && ticks < DuelPicture.SPEAKS_AT - DARKNESS_TICKS / 2;
    }

    /** Nobody gets away, but whatever brings them far away wins. */
    private void keepInside() {
        for (var player : List.copyOf(fighters.keySet())) {
            boolean isGone = player.isRemoved() || !player.isAlive() || player.level() != level || player.isSpectator();
            if (!isGone && room.isInside(player.blockPosition())) {
                fighters.put(player, player.position());
            } else if (isGone || distanceTo(player.position()) > FAR_AWAY) {
                leave(player);
                if (isOver()) return;
            } else {
                var back = fighters.get(player);
                player.stopRiding();
                player.teleportTo(level, back.x, back.y, back.z, Set.of(), player.getYRot(), player.getXRot(), false);
                player.setDeltaMovement(Vec3.ZERO);
                player.resetFallDistance();
                level.playSound(null, player.blockPosition(), CursedReflection.KNOCK, SoundSource.HOSTILE, 1, 0.7F);
            }
        }
    }

    private double distanceTo(Vec3 pos) {
        double x = Math.max(0, Math.max(room.minX() - pos.x, pos.x - room.maxX() - 1));
        double y = Math.max(0, Math.max(room.minY() - pos.y, pos.y - room.maxY() - 1));
        double z = Math.max(0, Math.max(room.minZ() - pos.z, pos.z - room.maxZ() - 1));
        return Math.sqrt(x * x + y * y + z * z);
    }

    // The scene

    private void playScene() {
        if (hasSpoken || ticks < DuelPicture.SPEAKS_AT) return;
        speak();
    }

    private void speak() {
        hasSpoken = true;
        var line = reflection.picture().line();
        if (line.isEmpty()) return;
        for (var player : fighters.keySet()) player.sendSystemMessage(Component.literal("<").append(reflection.getName()).append("> " + line));
    }

    /** Only the one who has started it, and only after they have seen it once. */
    public void skipScene(ServerPlayer player) {
        if (player == challenger && state == State.SCENE && reflection.picture().isKnown()) startFight();
    }

    private void startFight() {
        if (!hasSpoken) speak();
        state = State.FIRST_HALF;
        ticks = 0;
        reflection.show(DuelPicture.Phase.FIGHT);
        if (sceneTicks == DuelPicture.SCENE_TICKS) challenger.setData(ModAttachments.KNOWS_REFLECTION, true);
        bar.setVisible(true);
        letThereBeLight();
        // They can't tell which one of you is theirs.
        SpiritItems.awakeCarriedBy(challenger).stream().flatMap(stack -> SpiritItems.spiritOf(stack).stream()).filter(spirit -> spirit.kind() != SpiritKind.BOOK)
                .findFirst().ifPresent(spirit -> Speech.linesFor(challenger, spirit.kind()).pick(LineUse.TWO_OF_YOU, spirit, RNG)
                        .ifPresent(line -> Speech.sayLater(challenger, spirit, line, 60)));
    }

    private void letThereBeLight() {
        for (var player : fighters.keySet()) player.removeEffect(MobEffects.DARKNESS);
    }

    // The fight

    private void fight() {
        if (!fighters.containsKey(enemy)) turnAgainst(challenger);
        if (isHalfBeaten && state == State.FIRST_HALF) startSecondHalf();
        int pause = TICKS_BETWEEN_BLOWS[fightLevel.ordinal()];
        reflection.fight(enemy, room, pause);
        if (fightLevel.callsSpirits() && --ticksUntilCall <= 0) callTheirSpirit();
        if (state == State.SECOND_HALF) leadTheFakes(pause);
        bar.setProgress(Math.clamp(reflection.getHealth() / reflection.getMaxHealth(), 0, 1));
    }

    private void turnAgainst(ServerPlayer player) {
        if (enemy == player) return;
        enemy = player;
        reflection.become(player);
    }

    void isHitBy(ServerPlayer hitter) {
        turnAgainst(hitter);
    }

    void isBeaten() {
        isBeaten = true;
    }

    private void startSecondHalf() {
        state = State.SECOND_HALF;
        reflection.show(DuelPicture.Phase.DARK);
        bar.setDarkenScreen(true);
        bar.setCreateWorldFog(true);
        level.playSound(null, reflection.blockPosition(), SoundEvents.WARDEN_NEARBY_CLOSEST, SoundSource.HOSTILE, 3, 0.7F);
        for (int i = 0; i < FAKES; i++) addFake();
        swap();
    }

    private void addFake() {
        var fake = CursedReflection.appear(this, enemy, reflection.position(), reflection.getYRot(), reflection.picture(), healthOfOne, true);
        fakes.add(fake);
        fake.appearNear(enemy, room);
    }

    /** All of them change places, so that nobody can simply keep an eye on the real one. */
    private void swap() {
        ticksUntilSwap = TICKS_BETWEEN_SWAPS;
        var all = new ArrayList<>(fakes);
        all.add(RNG.nextInt(all.size() + 1), reflection);
        float yaw = enemy.getYRot() + (RNG.nextFloat() - 0.5F) * 40;
        for (int i = 0; i < all.size(); i++) all.get(i).appearAround(enemy, room, yaw + (i - (all.size() - 1) / 2F) * 65);
    }

    private void leadTheFakes(int pause) {
        fakes.removeIf(fake -> fake.isRemoved() || fake.picture().phase() == DuelPicture.Phase.SHATTERS);
        for (var fake : fakes) fake.fight(enemy, room, pause);
        if (fakes.size() < FAKES && --ticksUntilFake <= 0) {
            ticksUntilFake = TICKS_UNTIL_A_FAKE_IS_BACK;
            addFake();
        }
        if (--ticksUntilSwap <= 0) swap();
    }

    void fakeIsHit(CursedReflection fake) {
        ticksUntilFake = TICKS_UNTIL_A_FAKE_IS_BACK;
        fake.shatter(0);
        fakes.remove(fake);
        ticksUntilSwap = Math.min(ticksUntilSwap, 10);
    }

    /** It has your spirit, too. */
    private void callTheirSpirit() {
        ticksUntilCall = TICKS_BETWEEN_CALLS;
        var caller = Caller.of(enemy);
        if (caller.isEmpty()) return;
        var spirit = caller.get().spirit();
        StolenCall.by(spirit.kind(), reflection, enemy, room);
        for (var player : fighters.keySet()) {
            player.sendOverlayMessage(Component.translatable("tsukumogami.duel.calls", CopyVoice.mirrored(spirit.name())));
        }
    }

    // Who is hurt

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof CursedReflection) {
            // Fast hits and those of friends count too. What they can do altogether is limited below.
            event.getContainer().setPostAttackInvulnerabilityTicks(0);
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        of(player).filter(duel -> duel.state == State.SCENE || duel.fallen.contains(player)).ifPresent(duel -> event.setCanceled(true));
    }

    /** The very last word on how much it hurts. Nobody dies here, so no totem is used and nothing is lost. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (event.getEntity() instanceof CursedReflection hurt) {
            FIGHTERS.values().stream().filter(duel -> duel.reflection == hurt).findFirst()
                    .ifPresent(duel -> event.setNewDamage(duel.limited(hurt, event.getNewDamage())));
        } else if (event.getEntity() instanceof ServerPlayer player) {
            of(player).ifPresent(duel -> event.setNewDamage(duel.survived(player, event.getNewDamage())));
        }
    }

    private float survived(ServerPlayer player, float damage) {
        float rest = player.getHealth() + player.getAbsorptionAmount();
        if (damage < rest) return damage;
        fallen.add(player);
        return Math.max(0, rest - LEFT_AFTER_A_DEADLY_HIT);
    }

    /** However hard somebody hits, it takes some time. */
    private float limited(CursedReflection hurt, float damage) {
        long now = level.getGameTime();
        if (now - lastHitAt >= FightLevel.TICKS_PER_HIT || now < lastHitAt) {
            lastHitAt = now;
            hitSoFar = 0;
        }
        float most = hurt.getMaxHealth() / fightLevel.fewestHits();
        float allowed = Math.clamp(damage * GETS_THROUGH, 0, Math.max(0, most - hitSoFar));
        hitSoFar += allowed;
        float left = hurt.getHealth() - allowed;
        float half = hurt.getMaxHealth() / 2;
        if (fightLevel.hasSecondHalf() && state == State.FIRST_HALF && left <= half) {
            isHalfBeaten = true;
            return Math.max(0, hurt.getHealth() - half);
        }
        if (left > 0.01F) return allowed;
        isBeaten = true;
        return Math.max(0, hurt.getHealth() - 0.1F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) of(player).ifPresent(duel -> duel.leave(player));
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) of(player).ifPresent(duel -> duel.leave(player));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FIGHTERS.clear();
    }

    // The end

    private void leave(ServerPlayer player) {
        if (player == challenger) {
            end(Result.GONE);
            return;
        }
        fighters.remove(player);
        fallen.remove(player);
        FIGHTERS.remove(player.getUUID(), this);
        bar.removePlayer(player);
        player.removeEffect(MobEffects.DARKNESS);
    }

    private void throwOut(ServerPlayer player) {
        if (player == challenger) {
            end(Result.LOST);
            return;
        }
        leave(player);
        putOutside(player);
    }

    /** With one heart, beside the rope. */
    private void putOutside(ServerPlayer player) {
        player.setHealth(HEALTH_AFTER_LOSING);
        player.clearFire();
        player.setTicksFrozen(0);
        player.setAirSupply(player.getMaxAirSupply());
        for (var effect : List.copyOf(player.getActiveEffects())) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) player.removeEffect(effect.getEffect());
        }
        player.setInvulnerableTime(SAFE_TICKS_AFTERWARDS);
        var place = placeOutside(player.position());
        if (place.isEmpty()) return;
        var at = Vec3.atBottomCenterOf(place.get());
        player.stopRiding();
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    private Optional<BlockPos> placeOutside(Vec3 from) {
        int x = Mth.floor(from.x);
        int y = Mth.floor(from.y);
        int z = Mth.floor(from.z);
        for (int away = 2; away <= 8; away += 2) {
            var sides = Stream.of(new BlockPos(room.minX() - away, y, z), new BlockPos(room.maxX() + away, y, z), new BlockPos(x, y, room.minZ() - away),
                    new BlockPos(x, y, room.maxZ() + away)).sorted(Comparator.comparingDouble(side -> side.distToCenterSqr(from))).toList();
            for (var side : sides) {
                for (var pos : BlockPos.withinManhattan(side, 3)) {
                    if (!room.isInside(pos) && SafePlace.isSafe(level, pos)) return Optional.of(pos.immutable());
                }
            }
        }
        return Optional.empty();
    }

    /** The only way out. It gives back light, control and the thing. */
    public void end(Result result) {
        if (isOver()) return;
        state = State.OVER;
        letThereBeLight();
        for (var player : fighters.keySet()) FIGHTERS.remove(player.getUUID(), this);
        bar.removeAllPlayers();
        for (var fake : fakes) fake.shatter(0);
        if (!reflection.isRemoved()) {
            if (result == Result.WON) reflection.shatter(EXPERIENCE[fightLevel.ordinal()]);
            else reflection.leave();
        }
        // Not when the world is just being closed. Then the stand keeps it.
        if (!stand.isRemoved() || result != Result.GONE) giveBack(result == Result.WON);
        stand.setDuel(null);
        if (result == Result.LOST) putOutside(challenger);
        if (result == Result.GONE) return;
        if (result == Result.WON) Praise.everybodyAround(level, stand.getBlockPos(), "won_back");
        challenger.sendOverlayMessage(Component.translatable("tsukumogami.duel." + (result == Result.WON ? "won" : "lost")));
        var spirits = SpiritItems.awakeCarriedBy(challenger).stream().map(stack -> SpiritItems.spiritOf(stack).orElseThrow())
                .filter(spirit -> spirit.kind() != SpiritKind.BOOK).toList();
        if (spirits.isEmpty()) return;
        var spirit = spirits.get(RNG.nextInt(spirits.size()));
        Speech.linesFor(challenger, spirit.kind()).pick(result == Result.WON ? LineUse.DUEL_WON : LineUse.DUEL_LOST, spirit, RNG)
                .ifPresent(line -> Speech.sayLater(challenger, spirit, line, 50));
    }

    private void giveBack(boolean isWon) {
        var things = new ArrayList<ItemStack>();
        var kept = stand.giveBackKept();
        if (!kept.isEmpty()) things.add(kept);
        if (isWon) {
            if (isForGlass) things.addAll(stand.emptyGlass());
            things.forEach(CopyMark::winBack);
        }
        for (var thing : things) challenger.getInventory().placeItemBackInInventory(thing, Prediction.SERVER_ONLY);
    }
}
