package io.github.halty323.tsukumogami.core;

import java.util.ArrayList;
import java.util.List;

/** The way that somebody has walked last, with a place for every quarter of a block. */
public final class Trail {
    private static final double SPACING = 0.25;
    /** Fifty blocks. */
    private static final int MOST = 200;
    /** Nobody walks that far in one tick. */
    private static final double TELEPORT = 8;
    /** So close to an earlier place, somebody has come back to it. */
    private static final double SAME_PLACE = 1;

    public record Place(double x, double y, double z) {
        double distance(Place other) {
            return Math.sqrt((x - other.x) * (x - other.x) + (y - other.y) * (y - other.y) + (z - other.z) * (z - other.z));
        }

        /** @param part 0 is here and 1 is there. It can also be beyond */
        Place towards(Place there, double part) {
            return new Place(x + (there.x - x) * part, y + (there.y - y) * part, z + (there.z - z) * part);
        }
    }

    /** The oldest first. */
    private final List<Place> places = new ArrayList<>();

    /** @return how many blocks longer the way behind has become, or shorter, for somebody who walked back */
    public double add(double x, double y, double z) {
        return add(x, y, z, Double.MAX_VALUE);
    }

    /** @param longest a loop with more blocks than this stays, because somebody is still in it */
    double add(double x, double y, double z, double longest) {
        var here = new Place(x, y, z);
        if (places.isEmpty() || places.getLast().distance(here) > TELEPORT) {
            places.clear();
            places.add(here);
            return 0;
        }
        double before = length();
        var last = places.getLast();
        int steps = (int) (last.distance(here) / SPACING + 1E-6);
        if (steps == 0) return 0;
        double part = SPACING / last.distance(here);
        for (int i = 1; i <= steps; i++) places.add(last.towards(here, i * part));
        double change = length() - before - cutLoop(longest);
        if (places.size() > MOST + 1) places.subList(0, places.size() - MOST - 1).clear();
        return change;
    }

    /** @return the length of the loop */
    private double cutLoop(double longest) {
        var here = places.getLast();
        for (int i = 0; i < places.size() - 2; i++) {
            if (!isBackAt(i, here)) continue;
            // The nearest place of that part of the way.
            while (i + 1 < places.size() - 2 && places.get(i + 1).distance(here) < places.get(i).distance(here)) i++;
            int loop = places.size() - 1 - i;
            if (loop * SPACING > longest) continue;
            places.subList(i + 1, places.size()).clear();
            return loop * SPACING;
        }
        return 0;
    }

    /** A corner makes the way longer than it would have to be, but only somebody who comes back makes it twice as long. */
    private boolean isBackAt(int earlier, Place here) {
        double way = (places.size() - 1 - earlier) * SPACING;
        return places.get(earlier).distance(here) < Math.min(SAME_PLACE, way / 2);
    }

    /** In blocks. */
    public double length() {
        return Math.max(0, places.size() - 1) * SPACING;
    }

    /** So many blocks behind. Before its start, the way goes on straight. */
    public Place at(double blocks) {
        if (places.size() < 2) return places.getFirst();
        double back = blocks / SPACING;
        int index = Math.clamp((int) back, 0, places.size() - 2);
        int newer = places.size() - 1 - index;
        return places.get(newer).towards(places.get(newer - 1), back - index);
    }
}
