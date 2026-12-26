package io.github.halty323.tsukumogami.game.power.call;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.gear.GearItem;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import java.util.List;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The player presses a key, and a spirit comes to help. */
@EventBusSubscriber(modid = Tsukumogami.ID)
public final class Calls {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int SECOND = 20;

    private Calls() {}

    /** Says plainly why nobody comes, if so. */
    public static void call(ServerPlayer player) {
        call(player, false);
    }

    /**
     * @param atOnce even when the spirit still rests
     * @return whether a spirit does something now
     */
    public static boolean call(ServerPlayer player, boolean atOnce) {
        if (!player.isAlive() || player.isSpectator() || Falling.isHelpless(player)) return false;
        if (!ServerConfig.isEnabled(ServerConfig.Power.CALLS)) return tell(player, "switched_off");
        var held = player.getMainHandItem();
        if (!(held.getItem() instanceof GearItem) && SpiritItems.spiritOf(held).filter(spirit -> Call.of(spirit.kind()).isPresent()).isPresent()) {
            return tell(player, "needs_a_body", Speech.nameOf(SpiritItems.spiritOf(held).get()));
        }
        var found = Caller.of(player);
        if (found.isEmpty()) return tell(player, "nobody");
        var caller = found.get();
        long resting = player.getData(ModAttachments.POWER_TIMES).ticksUntil(caller.call(), player.level().getGameTime());
        // Sandals may always go back, or mark another place.
        boolean isFree = caller.call() == Call.JOURNEY && Journeys.isFree(player);
        if (resting > 0 && !atOnce && !isFree) {
            return tell(player, "resting", Speech.nameOf(caller.spirit()), Mth.positiveCeilDiv((int) resting, SECOND));
        }
        end(player, running -> running.isBy(caller));
        if (!start(player, caller)) return false;
        if (!isFree) {
            Speech.sayLine(player, caller.spirit(), LineUse.CALL, RNG);
            rest(player, caller.call());
        }
        Steps.did(player, Step.CALL);
        return true;
    }

    private static void rest(ServerPlayer player, Call call) {
        long readyAt = player.level().getGameTime() + Call.COOLDOWN_TICKS;
        player.setData(ModAttachments.POWER_TIMES, player.getData(ModAttachments.POWER_TIMES).with(call, readyAt));
    }

    /** @return false when it can't help right now. Then it's not tired, either */
    private static boolean start(ServerPlayer player, Caller caller) {
        if (caller.call() == Call.JOURNEY) return Journeys.call(player, caller);
        var problem = switch (caller.call()) {
            case SOUL_FLAMES -> SoulFlames.isNeeded(player) ? null : "no_monsters";
            case STORM -> Storm.isNeeded(player) ? null : "no_monsters";
            case DANCE -> Dance.isNeeded(player) ? null : "no_monsters";
            case BROOM_RIDE -> BroomFlight.hasRoom(player) ? null : "no_room";
            case REFLECTION, JOURNEY -> null;
        };
        if (problem != null) return tell(player, problem, Speech.nameOf(caller.spirit()));
        player.getData(ModAttachments.RUNNING_CALLS).add(switch (caller.call()) {
            case SOUL_FLAMES -> new SoulFlames(player, caller);
            case STORM -> new Storm(player, caller);
            case DANCE -> new Dance(player, caller);
            case BROOM_RIDE -> new BroomFlight(player, caller);
            case REFLECTION -> new MirrorFight(player, caller);
            case JOURNEY -> throw new IllegalStateException();
        });
        return true;
    }

    public static boolean tell(ServerPlayer player, String key, Object... parts) {
        player.sendOverlayMessage(Component.translatable("tsukumogami.call." + key, parts));
        return false;
    }

    public static void end(ServerPlayer player, Predicate<RunningCall> which) {
        var all = player.getData(ModAttachments.RUNNING_CALLS);
        for (var running : List.copyOf(all)) {
            if (!all.contains(running) || !which.test(running)) continue;
            // The player may have died in the middle of it. Then it's no longer here, but it may have gone on, so it has to tidy up again.
            all.remove(running);
            running.end();
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player, running -> !running.tick());
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player, running -> true);
    }

    /** Before the player is saved, so that nobody comes back on a broom. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player, running -> true);
    }
}
