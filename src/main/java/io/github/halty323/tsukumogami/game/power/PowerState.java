package io.github.halty323.tsukumogami.game.power;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** What a player's spirits are in the middle of. Not saved. */
public final class PowerState {
    // Style

    /** Monsters killed and ores mined since something hurt the player. */
    int streak;
    /** Game time, by the ids of the spirits. */
    final Map<UUID, Long> lastUse = new HashMap<>();
    long nextSillySound;
    long nextRemark;

    // Hits

    /** The first one that the player hit in this tick. The others were only swept along. */
    @Nullable LivingEntity hitNow;
    /** Hits since a broom has swept. */
    int hits;
    /** How much stronger the next hit is. */
    float parried;
    /** Who the player strikes from afar right now. */
    @Nullable LivingEntity farTarget;
    final List<SoulFire> fires = new ArrayList<>();
    final List<Echo> echoes = new ArrayList<>();
    final List<Charmed> charmed = new ArrayList<>();

    // Tools

    boolean sweepingVein;
    /** Game time when the current vein was started. */
    long veinStarted = -1;
    int veinBlocksLeft;
    @Nullable FlyingTool flyingTool;
}
