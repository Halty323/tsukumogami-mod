package io.github.halty323.tsukumogami.core.machine;

import java.util.List;

/**
 * What the cranes see of a chest, or of one side of a machine.
 *
 * @param slots   empty if nobody knows what is inside, because it's too far away
 * @param blocked whether nobody may touch it right now, for example because it's open
 */
public record ChestView(int id, boolean isMachine, List<Slot> slots, boolean blocked, Door door) {
    /** What goes in and out. */
    public interface Door {
        Door OPEN = new Door() {
            @Override
            public boolean takes(int slot, ItemKey item) {
                return true;
            }

            @Override
            public boolean gives(int slot) {
                return true;
            }
        };

        boolean takes(int slot, ItemKey item);

        boolean gives(int slot);
    }

    public static ChestView chest(int id, List<Slot> slots) {
        return new ChestView(id, false, slots, false, Door.OPEN);
    }

    public boolean isFarAway() {
        return slots.isEmpty();
    }
}
