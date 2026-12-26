package io.github.halty323.tsukumogami.game.power.duet;

import io.github.halty323.tsukumogami.core.Actor;
import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.kakuriyo.Falling;
import io.github.halty323.tsukumogami.game.power.Targets;
import io.github.halty323.tsukumogami.game.power.call.Calls;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Two befriended spirits come together when the player holds the key. */
public final class Duets {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private Duets() {}

    /** Says plainly why nobody comes, if so. */
    public static void start(ServerPlayer player) {
        start(player, false);
    }

    /**
     * @param atOnce even when they still rest
     * @return whether two spirits do something now
     */
    public static boolean start(ServerPlayer player, boolean atOnce) {
        if (!player.isAlive() || player.isSpectator() || Falling.isHelpless(player)) return false;
        if (!ServerConfig.isEnabled(ServerConfig.Power.DUETS)) return Calls.tell(player, "switched_off");
        var found = Partners.of(player);
        if (found.isEmpty()) return Calls.tell(player, "no_friends");
        var partners = found.get();
        long now = player.level().getGameTime();
        long resting = player.getData(ModAttachments.POWER_TIMES).ticksUntilDuet(now);
        if (resting > 0 && !atOnce) return Calls.tell(player, "duet_resting", Mth.positiveCeilDiv((int) resting, RunningDuet.SECOND));
        var problem = problem(player, partners.duet());
        if (problem != null) return Calls.tell(player, problem, Speech.nameOf(partners.first().spirit()));

        Calls.end(player, running -> running instanceof RunningDuet);
        player.getData(ModAttachments.RUNNING_CALLS).add(perform(player, partners));
        player.setData(ModAttachments.POWER_TIMES, player.getData(ModAttachments.POWER_TIMES).withDuet(now + Duet.COOLDOWN_TICKS));
        announce(player, partners);
        return true;
    }

    /** @return why it can't start here, or null. Then nobody gets tired, either */
    private static @Nullable String problem(ServerPlayer player, Duet duet) {
        double blocks = switch (duet) {
            case FIRESTORM -> Firestorm.SEES_BLOCKS;
            case HALL_OF_FLAMES -> HallOfFlames.BLOCKS;
            case SUMMER_FESTIVAL -> SummerFestival.BLOCKS;
            case TYPHOON -> Typhoon.BLOCKS;
            case BIG_CLEANING -> BigCleaning.BLOCKS;
            case CHOIR -> Choir.BLOCKS;
            case EVERYWHERE_AT_ONCE -> EverywhereAtOnce.BLOCKS;
            default -> 0;
        };
        if (blocks > 0) return Targets.near(player, player.position(), blocks, 1).isEmpty() ? "no_monsters" : null;
        return switch (duet) {
            case FLYING_SQUAD -> FlyingSquad.hasRoom(player) ? null : "no_room";
            case FALLING_STAR -> FallingStar.hasRoom(player) ? null : "no_room";
            case EXPRESS_DELIVERY -> ExpressDelivery.way(player).isPresent() ? null : "no_way";
            case MARCHING_BAND -> MarchingBand.marchers(player).isEmpty() ? "no_monsters" : null;
            default -> null;
        };
    }

    private static RunningDuet perform(ServerPlayer player, Partners partners) {
        return switch (partners.duet()) {
            case FIRESTORM -> new Firestorm(player, partners);
            case FOX_WEDDING -> new FoxWedding(player, partners);
            case HALL_OF_FLAMES -> new HallOfFlames(player, partners);
            case SUMMER_FESTIVAL -> new SummerFestival(player, partners);
            case WILL_O_THE_WISP -> new WillOTheWisp(player, partners);
            case TYPHOON -> new Typhoon(player, partners);
            case FLYING_SQUAD -> new FlyingSquad(player, partners);
            case BIG_CLEANING -> new BigCleaning(player, partners);
            case EXPRESS_DELIVERY -> new ExpressDelivery(player, partners);
            case HOUSE_OF_MIRRORS -> new HouseOfMirrors(player, partners);
            case THUNDER_DRUMS -> new ThunderDrums(player, partners);
            case FALLING_STAR -> new FallingStar(player, partners);
            case CHOIR -> new Choir(player, partners);
            case EVERYWHERE_AT_ONCE -> new EverywhereAtOnce(player, partners);
            case MARCHING_BAND -> new MarchingBand(player, partners);
        };
    }

    /** Its name where everybody looks, what the two say, and a page in the book when it's new. */
    private static void announce(ServerPlayer player, Partners partners) {
        var duet = partners.duet();
        player.sendOverlayMessage(Component.translatable("tsukumogami.duet." + duet.id()).withStyle(ChatFormatting.GOLD));
        var actors = partners.both().stream().map(one -> new Actor(one.spirit(), BodyType.SWORD, false)).toList();
        Speech.linesFor(player, partners.first().spirit().kind()).duet(duet, actors, player.getData(ModAttachments.BONDS), RNG)
                .ifPresent(cast -> Speech.converse(player, cast));
        var seen = player.getData(ModAttachments.DUETS_SEEN);
        if (!seen.contains(duet)) player.setData(ModAttachments.DUETS_SEEN, Stream.concat(seen.stream(), Stream.of(duet)).toList());
    }
}
