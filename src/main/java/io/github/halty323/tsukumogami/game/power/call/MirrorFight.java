package io.github.halty323.tsukumogami.game.power.call;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** A mirror lets the player's reflection step out and fight beside them. */
final class MirrorFight extends RunningCall {
    private static final int SECOND = 20;

    private final Reflection reflection;

    MirrorFight(ServerPlayer player, Caller caller) {
        super(player, caller, caller.amount() * SECOND, true);
        reflection = new Reflection(player);
        level().addFreshEntity(reflection);
        shine();
    }

    private void shine() {
        level().sendParticles(ParticleTypes.END_ROD, reflection.getX(), reflection.getY(0.5), reflection.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
        level().playSound(null, reflection.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2, 1.2F);
    }

    @Override
    protected boolean act() {
        if (reflection.isRemoved()) return false;
        reflection.fight();
        return true;
    }

    @Override
    public void end() {
        super.end();
        if (!reflection.isRemoved()) shine();
        reflection.discard();
    }
}
