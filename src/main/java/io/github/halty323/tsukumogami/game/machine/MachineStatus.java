package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.Codecs;
import net.minecraft.network.chat.Component;

/** Why a machine works, or why it doesn't. */
public enum MachineStatus {
    RUNNING, IDLE, NOT_COMPLETE, SWITCHED_OFF, NO_FUEL, NO_WATER, FULL;

    public Component text() {
        return Component.translatable("tsukumogami.machine.status." + Codecs.lowerCase(this));
    }
}
