package io.github.halty323.tsukumogami.core.fall;

import io.github.halty323.tsukumogami.core.fall.FallTimeline.Cue;
import java.util.ArrayList;
import java.util.List;

/**
 * Where everything is on the way down. Heights are in blocks above the player's feet, and everything goes up. A layer is one ring of stones: layer 0
 * is right below the feet when it begins, and higher numbers are deeper.
 */
public final class FallScene {
    public enum Stone { COBBLESTONE, MOSSY, DEEPSLATE, WOOD }

    /**
     * @param sticksOut how far it reaches out of the wall, in blocks. Below 0, there's a hole
     * @param shade     1 is as bright as usual
     */
    public record Place(Stone stone, float sticksOut, float shade) {}

    /** @param depth in whole blocks, so that it fits between the stones */
    public record Passing(Cue.Passes what, int tick, int depth) {}

    /** @param distance from the player, in blocks */
    public record Said(Cue.Whisper what, int tick, float distance) {}

    /** Further away, nobody can see the walls. */
    public static final float SEEN = 24;
    /** What shines can be seen from here. */
    public static final float SHINES = 44;
    public static final int WHISPER_TICKS = 64;
    public static final float GIANT_HEIGHT = 36;

    /** The farm's well is as deep as that. After it, rungs are missing, and then there are none any more. */
    private static final int WELL = 12;
    private static final int LAST_RUNG = 46;
    /** From here on, the stones look as old as they get. */
    private static final float OLDEST = 260;
    private static final int BETWEEN_BEAMS = 11;
    private static final float HOLE = 0.6F;
    private static final float WHISPERS_FROM = -2.6F;
    private static final float WHISPERS_TO = 5.4F;

    private final FallTimeline fall;
    private final long seed;
    private final List<Passing> passings = new ArrayList<>();
    private final List<Said> whispers = new ArrayList<>();

    public FallScene(FallTimeline fall, long seed) {
        this.fall = fall;
        this.seed = seed;
        fall.cues().forEach((tick, cues) -> {
            for (var cue : cues) {
                if (cue instanceof Cue.Passes passes) passings.add(new Passing(passes, tick, Math.round(fall.depth(tick))));
                if (cue instanceof Cue.Whisper whisper) whispers.add(new Said(whisper, tick, 2.2F + 1.7F * random(tick, 1, 1)));
            }
        });
    }

    // The walls

    /** How many stones lie side by side on each of the four sides. */
    public int columns(int layer) {
        return Math.round(2 * fall.wallRadius(fall.tickAt(layer)));
    }

    /** From the middle to the stones. */
    public float radius(int layer) {
        return columns(layer) / 2F;
    }

    /** From the middle to the stones that are as high as the player right now. */
    public float radiusAt(float tick) {
        return radius((int) fall.depth(tick));
    }

    public Place place(int layer, int side, int column) {
        float luck = random(layer, side, column);
        if (hasBeam(layer)) return new Place(Stone.WOOD, 0.3F, 1 - 0.2F * luck);
        float loose = random(layer, side + 10, column);
        if (layer > WELL && loose > 0.975F) return new Place(Stone.DEEPSLATE, -HOLE, 0.45F);
        // Stones of the same kind lie next to each other.
        float patch = 0.62F * random(Math.floorDiv(layer, 3), side + 20, column / 2) + 0.38F * luck;
        float old = Math.clamp(layer / OLDEST, 0, 1);
        var stone = patch < 0.42F - 0.3F * old ? Stone.COBBLESTONE : patch < 0.8F - 0.3F * old ? Stone.MOSSY : Stone.DEEPSLATE;
        float sticksOut = loose < 0.05F ? 0.45F : loose < 0.2F ? 0.12F : 0;
        return new Place(stone, layer < 0 ? 0 : sticksOut, 1 - 0.3F * luck);
    }

    /** Old wood all the way around, that holds the wall. */
    private boolean hasBeam(int layer) {
        int part = Math.floorDiv(layer, BETWEEN_BEAMS);
        return part > 1 && Math.floorMod(layer, BETWEEN_BEAMS) == (int) (random(part, 7, 7) * 0.8F * BETWEEN_BEAMS);
    }

    public boolean hasRung(int layer) {
        return layer < LAST_RUNG && (layer <= WELL || random(layer, 3, 3) > (float) (layer - WELL) / (LAST_RUNG - WELL));
    }

    // What passes by

    public List<Passing> passings() {
        return passings;
    }

    public float height(Passing passing, float tick) {
        return fall.depth(tick) - passing.depth();
    }

    /** The tick in which it comes out of the dark below. */
    public float appears(Passing passing) {
        return fall.tickAt(passing.depth() - SHINES);
    }

    // Whispers

    public List<Said> whispers() {
        return whispers;
    }

    /** They fall, too, only a little slower. */
    public float height(Said said, float tick) {
        float part = (tick - said.tick()) / WHISPER_TICKS;
        return WHISPERS_FROM + (WHISPERS_TO - WHISPERS_FROM) * part;
    }

    /** From 0 to 1. */
    public float strength(Said said, float tick) {
        float part = (tick - said.tick()) / WHISPER_TICKS;
        return smooth(part / 0.25F) * smooth((1 - part) / 0.3F);
    }

    // Somebody large. It falls a little faster than the player, so first there is a hand, and its head comes last.

    /** How much of it can be seen, from 0 to 1. With every groan it's a little more for a moment. */
    public float giant(float tick) {
        if (fall.moment((int) tick) != FallTimeline.Moment.GROANS) return 0;
        float groans = 0;
        for (var entry : fall.cues().entrySet()) {
            if (entry.getValue().stream().noneMatch(Cue.Groan.class::isInstance)) continue;
            float since = groaning(tick) - groaning(entry.getKey());
            if (since > 0) groans = Math.max(groans, smooth(since / 0.06F) * smooth((0.24F - since) / 0.16F));
        }
        return smooth(groaning(tick) / 0.12F) * (0.68F + 0.32F * groans);
    }

    /** How high the lower edge of its robe is. */
    public float robeHeight(float tick) {
        return 22 - 52 * groaning(tick) + 5 * groaning(tick) * groaning(tick);
    }

    /** How high the tips of its fingers are. */
    public float handHeight(float tick) {
        return 13 - 46 * groaning(tick);
    }

    /** How much of that moment is over, from 0 to 1. */
    private float groaning(float tick) {
        float start = fall.startOf(FallTimeline.Moment.GROANS);
        return Math.clamp((tick - start) / (fall.stop() - start), 0, 1);
    }

    /** Always the same for the same place, from 0 to 1. */
    private float random(long a, long b, long c) {
        long hash = seed ^ a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ c * 0x165667B19E3779F9L;
        hash = (hash ^ hash >>> 32) * 0xD6E8FEB86659FD93L;
        hash = (hash ^ hash >>> 32) * 0xD6E8FEB86659FD93L;
        return ((hash ^ hash >>> 32) >>> 40) / (float) (1 << 24);
    }

    private static float smooth(float part) {
        float one = Math.clamp(part, 0, 1);
        return one * one * (3 - 2 * one);
    }
}
