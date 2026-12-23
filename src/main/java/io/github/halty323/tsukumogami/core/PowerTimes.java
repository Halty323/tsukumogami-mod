package io.github.halty323.tsukumogami.core;

import java.util.EnumMap;
import java.util.Map;

/**
 * When the talents in a player's armor and their calls are ready again, in game time. All spirits of a kind share one timer, and
 * neither rejoining nor dying makes anything ready early.
 *
 * @param duet when the next duet is possible, for all duets together
 */
public record PowerTimes(Map<Talent, Long> talents, Map<Call, Long> calls, long duet) {
    public static final PowerTimes ALL_READY = new PowerTimes(Map.of(), Map.of(), 0);

    public PowerTimes {
        talents = Map.copyOf(talents);
        calls = Map.copyOf(calls);
    }

    public boolean isReady(Talent talent, long now) {
        return now >= talents.getOrDefault(talent, 0L);
    }

    public PowerTimes with(Talent talent, long readyAt) {
        return new PowerTimes(changed(talents, Talent.class, talent, readyAt), calls, duet);
    }

    /** @return 0 when it's ready */
    public long ticksUntil(Call call, long now) {
        return Math.max(0, calls.getOrDefault(call, 0L) - now);
    }

    public PowerTimes with(Call call, long readyAt) {
        return new PowerTimes(talents, changed(calls, Call.class, call, readyAt), duet);
    }

    /** @return 0 when it's ready */
    public long ticksUntilDuet(long now) {
        return Math.max(0, duet - now);
    }

    public PowerTimes withDuet(long readyAt) {
        return new PowerTimes(talents, calls, readyAt);
    }

    private static <K extends Enum<K>> Map<K, Long> changed(Map<K, Long> times, Class<K> type, K key, long readyAt) {
        var changed = new EnumMap<K, Long>(type);
        changed.putAll(times);
        changed.put(key, readyAt);
        return changed;
    }
}
