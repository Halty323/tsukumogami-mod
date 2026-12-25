package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;

/** The small talk of those who work in a place. Rivals count who has carried more, and whoever loses wants to start again. */
public final class WorkTalk {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final int LEAST_TICKS_BETWEEN = 7_200;
    private static final int MOST_TICKS_BETWEEN = 16_800;
    private static final int TICKS_UNTIL_ANSWER = 60;
    /** Less than that is nothing to be proud of. */
    private static final int WORTH_TELLING = 32;
    private static final double ABOUT_A_FRIEND = 0.5;

    private final Place place;
    /** What each of two rivals has carried since one of them has won. */
    private final Map<UUID, Integer> carried = new HashMap<>();
    private long talksAt = Long.MIN_VALUE;

    WorkTalk(Place place) {
        this.place = place;
    }

    /** The cranes belong to everybody here, so both have the same luck. */
    public void carried(int items) {
        place.rivals().ifPresent(pair -> carried.merge(spiritOf(RNG.nextBoolean() ? pair.one() : pair.other()).id(), items, Integer::sum));
    }

    void tick(long now) {
        // The clock can run backwards.
        boolean isDue = now >= talksAt || talksAt - now > MOST_TICKS_BETWEEN;
        if (!isDue) return;
        boolean isNew = talksAt == Long.MIN_VALUE;
        talksAt = now + RNG.nextInt(LEAST_TICKS_BETWEEN, MOST_TICKS_BETWEEN + 1);
        if (!isNew && !place.sentences().isEmpty()) talk();
    }

    /** @return false when nobody has said anything */
    public boolean talk() {
        if (count()) return true;
        if (RNG.nextDouble() < ABOUT_A_FRIEND && praiseFriend()) return true;
        var workers = place.workers().stream().filter(one -> one.ownerNearby().isPresent()).toList();
        if (workers.isEmpty()) return false;
        var worker = workers.get(RNG.nextInt(workers.size()));
        return Speech.sayLine(worker.ownerNearby().orElseThrow(), spiritOf(worker), LineUse.AT_WORK, RNG);
    }

    private boolean count() {
        var rivals = place.rivals().orElse(null);
        if (rivals == null) return false;
        var one = spiritOf(rivals.one());
        var other = spiritOf(rivals.other());
        int ofOne = carried.getOrDefault(one.id(), 0);
        int ofOther = carried.getOrDefault(other.id(), 0);
        var owner = rivals.one().ownerNearby();
        if (owner.isEmpty() || ofOne == ofOther || Math.max(ofOne, ofOther) < WORTH_TELLING) return false;
        carried.clear();
        if (ofOne > ofOther) boast(owner.get(), one, other, ofOne, ofOther);
        else boast(owner.get(), other, one, ofOther, ofOne);
        return true;
    }

    private static void boast(ServerPlayer owner, Spirit winner, Spirit loser, int more, int less) {
        Speech.sayLine(owner, winner, LineUse.WITH_RIVAL, RNG, text -> text.replace("{name}", loser.name()).replace("{score}", more + " to " + less));
        Speech.linesFor(owner, loser.kind()).pick(LineUse.REMATCH, loser, RNG)
                .ifPresent(text -> Speech.sayLater(owner, loser, text.replace("{name}", winner.name()), TICKS_UNTIL_ANSWER));
    }

    private boolean praiseFriend() {
        var friends = place.pair(BondStage::isFriendly).orElse(null);
        if (friends == null) return false;
        boolean isFirst = RNG.nextBoolean();
        var speaker = isFirst ? friends.one() : friends.other();
        var friend = spiritOf(isFirst ? friends.other() : friends.one());
        return speaker.ownerNearby().filter(owner -> Speech.sayLine(owner, spiritOf(speaker), LineUse.WITH_FRIEND, RNG,
                text -> text.replace("{name}", friend.name()))).isPresent();
    }

    private static Spirit spiritOf(YorishiroBlockEntity seat) {
        return SpiritItems.spiritOf(seat.item()).orElseThrow();
    }
}
