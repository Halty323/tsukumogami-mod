package io.github.halty323.tsukumogami.game.power.call;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

/** Only looks and sounds like lightning: no fire, no witches, no charged creepers, and copper stays green. */
public final class HarmlessBolt extends LightningBolt {
    private static final int LASTS_TICKS = 10;

    private HarmlessBolt(ServerLevel level, Vec3 place) {
        super(EntityTypes.LIGHTNING_BOLT, level);
        setVisualOnly(true);
        setPos(place);
    }

    public static void strike(ServerLevel level, Vec3 place) {
        level.addFreshEntity(new HarmlessBolt(level, place));
    }

    @Override
    public void tick() {
        if (tickCount >= LASTS_TICKS) discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
