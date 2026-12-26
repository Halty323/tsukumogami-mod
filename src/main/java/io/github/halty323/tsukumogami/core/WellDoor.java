package io.github.halty323.tsukumogami.core;

import java.util.Optional;

/** When a dry well is more than a hole, and what the friendliest spirit says next to it. */
public final class WellDoor {
    private static final long DUSK = 12_000;
    private static final long DUSK_IS_OVER = 14_500;
    private static final long NIGHT_IS_OVER = 23_000;

    private WellDoor() {}

    /** Only at dusk. Those who know the way can go all night, because waiting for the next dusk would be a chore. */
    public static boolean isOpen(long dayTime, boolean hasBeenThere) {
        long time = Math.floorMod(dayTime, Mood.TICKS_PER_DAY);
        return time >= DUSK && time <= (hasBeenThere ? NIGHT_IS_OVER : DUSK_IS_OVER);
    }

    /** @param best the mood of the friendliest spirit */
    public static Optional<LineUse> says(long dayTime, boolean hasBeenThere, MoodLevel best) {
        if (isOpen(dayTime, false)) {
            if (best != MoodLevel.DEVOTED) return Optional.of(LineUse.WELL_NOT_WITH_YOU);
            return hasBeenThere ? Optional.empty() : Optional.of(LineUse.WELL_NOW);
        }
        boolean isDay = !isOpen(dayTime, true);
        return isDay && !hasBeenThere && best == MoodLevel.DEVOTED ? Optional.of(LineUse.WELL_BY_DAY) : Optional.empty();
    }
}
