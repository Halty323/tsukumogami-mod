package io.github.halty323.tsukumogami.core.machine;

/** What one crane does. It happens in one step, when the crane lands. */
public sealed interface Move {
    /** @param toSlot {@link #ANYWHERE}, or the only slot that it goes into */
    record Carry(int from, int fromSlot, int to, int toSlot, int amount) implements Move {}

    record Swap(int a, int slotA, int b, int slotB) implements Move {}

    /** @param lying something on the ground */
    record PickUp(int lying, int to, int amount) implements Move {}

    int ANYWHERE = -1;
}
