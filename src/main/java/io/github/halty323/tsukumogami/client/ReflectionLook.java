package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.game.machine.copy.CursedReflection;
import io.github.halty323.tsukumogami.game.machine.copy.DuelPicture;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.util.Mth;

/** What the reflection looks like at each moment: how it climbs out, what is wrong with it, how it breaks and how it leaves. */
final class ReflectionLook extends ReflectionModel.Body {
    /** Nearly right. The more expensive the thing, the more of these. */
    enum Oddity { EYES_APART, LONG_ARMS, WIDE_SMILE, BLINKS_ONE_BY_ONE, HEAD_STAYS, LATE_STEPS }

    enum Skin { WHOLE, SILVER, GROWING, IN_PIECES }

    private static final List<Oddity> SEEN_AT_ONCE = List.of(Oddity.EYES_APART, Oddity.LONG_ARMS, Oddity.WIDE_SMILE);
    private static final float LONG_ARM = 1.28F;
    private static final int TICKS_PER_CREATURE = 9;
    private static final int GROWS_AT = DuelPicture.CHANGES_AT + 3 * TICKS_PER_CREATURE;
    private static final int STANDS_AT = DuelPicture.CHANGES_AT + 4;
    private static final int BLINK_TICKS = 5;
    private static final int TICKS_BETWEEN_BLINKS = 64;
    /** Behind it, when it has come out completely. */
    static final float GLASS_BEHIND = 0.42F;
    static final float GLASS_Y = 1.24F;
    private static final float FLAT = 0.05F;
    /** As long as it's only a picture. */
    private static final float IN_GLASS = 0.3F;

    Set<Oddity> oddities = EnumSet.noneOf(Oddity.class);
    Skin made = Skin.WHOLE;
    /** How much of it has skin already, from the feet up. */
    float grown;
    float cracked;
    /** For how many ticks it has been in pieces. */
    float inPieces;
    float smile;
    float fright;
    float blinksRight;
    float blinksLeft;
    float glow;
    /** When it's dark, only its eyes shine. */
    float eyes;
    /** Seen from its own feet. It lies on its stomach when this is 90. */
    float pitch;
    float lift;
    /** 0 is still in the glass, 1 is out of it. */
    float out;
    float depth;
    float stretch;
    boolean isThere;
    /** Which creature it looks like now, or -1. */
    int creature;
    float shakes;

    // The glass

    float glass;
    /** 0 is the small mirror on its stand, 1 is the tall one. */
    float glassAway;
    float glassGlow;
    final List<MirrorPane.Touch> touches = new ArrayList<>();
    /** How much light there is on the other side. */
    float insideLight;

    void reset() {
        beLikeAPlayer();
        made = Skin.WHOLE;
        grown = 1;
        cracked = 0;
        inPieces = 0;
        smile = 0;
        fright = 0;
        blinksRight = 0;
        blinksLeft = 0;
        glow = 0;
        eyes = 0;
        pitch = 0;
        lift = 0;
        out = 1;
        depth = 1;
        stretch = 1;
        isThere = true;
        creature = -1;
        shakes = 0;
        glass = 0;
        glassAway = 1;
        glassGlow = 0;
        touches.clear();
        insideLight = 1;
    }

    /** Always the same for one reflection. */
    static Set<Oddity> odditiesOf(CursedReflection reflection) {
        var random = new Random(reflection.getUUID().getLeastSignificantBits());
        var all = new ArrayList<>(List.of(Oddity.values()));
        Collections.shuffle(all, random);
        var first = SEEN_AT_ONCE.get(random.nextInt(SEEN_AT_ONCE.size()));
        all.remove(first);
        all.addFirst(first);
        var some = EnumSet.noneOf(Oddity.class);
        some.addAll(all.subList(0, Math.clamp(reflection.picture().oddities(), 0, all.size())));
        return some;
    }

    /** Runs from 0 to 1 between two moments, slower at both ends. */
    static float ease(float time, float from, float to) {
        float part = Math.clamp((time - from) / (to - from), 0, 1);
        return part * part * (3 - 2 * part);
    }

    /** Like {@link #ease}, but it goes a bit too far first. */
    private static float spring(float time, float from, float to) {
        float part = Math.clamp((time - from) / (to - from), 0, 1) - 1;
        return 1 + 2.4F * part * part * part + 1.4F * part * part;
    }

    void scene(float time, int creatures) {
        glass = spring(time, 2, 28) * (1 - ease(time, 212, 230));
        glassAway = ease(time, 0, 26);
        glassGlow = 0.9F * ease(time, DuelPicture.LIGHTS_OUT_AT, 86);
        smile = ease(time, DuelPicture.SMILES_AT, DuelPicture.SMILES_AT + 14);
        touch(-0.31F, 0.07F, time - DuelPicture.HAND_AT);
        touch(0.31F, 0.07F, time - DuelPicture.HAND_AT - 9);
        touch(0, 0, time - DuelPicture.CLIMBS_OUT_AT);
        if (time < DuelPicture.HAND_AT) {
            out = 0;
            depth = IN_GLASS;
            insideLight = 1 - ease(time, DuelPicture.LIGHTS_OUT_AT, 80);
            isThere = time < 82;
        } else if (time < DuelPicture.CLIMBS_OUT_AT) {
            presses(time - DuelPicture.HAND_AT);
        } else if (time < GROWS_AT) {
            climbs(time, creatures);
        } else {
            becomesYou(time);
        }
    }

    private void touch(float x, float y, float since) {
        if (since > 0) touches.add(new MirrorPane.Touch(x, y, since));
    }

    /** First one hand, then the other. Then both push. */
    private void presses(float time) {
        made = Skin.SILVER;
        glow = 0.75F;
        isOnlyArms = true;
        reaches = 1;
        out = 0;
        rightArmIsThere = true;
        leftArmIsThere = time >= 9;
        depth = FLAT + 0.55F * ease(time, 13, 24) + 0.02F * Mth.sin(time * 1.3F);
    }

    boolean rightArmIsThere = true;
    boolean leftArmIsThere = true;

    private void climbs(float time, int creatures) {
        made = Skin.SILVER;
        glow = 0.6F;
        float start = DuelPicture.CLIMBS_OUT_AT;
        out = ease(time, start, start + 20);
        depth = FLAT + (1 - FLAT) * ease(time, start - 3, start + 13);
        float stands = ease(time, start + 14, STANDS_AT + 4);
        pitch = 78 * (1 - stands);
        lift = 0.45F * (1 - ease(time, start + 6, start + 17));
        reaches = 1 - stands;
        kneels = 1 - ease(time, start + 19, STANDS_AT + 8);
        armLength = 1.45F;
        headSize = 0.8F;
        legLength = 0.7F;
        shakes = 0.5F;
        if (creatures == 0 || time < DuelPicture.CHANGES_AT) return;
        float since = time - DuelPicture.CHANGES_AT;
        creature = (int) (since / TICKS_PER_CREATURE) % creatures;
        // It melts and rises again in the next shape.
        float part = since % TICKS_PER_CREATURE / TICKS_PER_CREATURE;
        stretch = part < 0.45F ? 0.25F + 0.75F * spring(part, 0, 0.45F) : 1 - 0.75F * ease(part, 0.78F, 1);
    }

    private void becomesYou(float time) {
        float changed = ease(time, GROWS_AT, DuelPicture.IS_YOU_AT);
        made = time < DuelPicture.IS_YOU_AT + 3 ? Skin.GROWING : Skin.WHOLE;
        grown = Math.clamp((time - GROWS_AT - 5) / (DuelPicture.IS_YOU_AT - GROWS_AT - 5), 0, 1.1F);
        glow = 0.45F * (1 - ease(time, 180, 200));
        stretch = 0.25F + 0.75F * spring(time, GROWS_AT, GROWS_AT + 7);
        legLength = Mth.lerp(changed, 0.45F, 1);
        headSize = Mth.lerp(changed, 1.35F, 1);
        width = Mth.lerp(changed, 1.35F, 1);
        armLength = Mth.lerp(changed, 1.6F, 1);
        shakes = 0.6F * (1 - changed);
        smile = 0;
        beNearlyRight(time, ease(time, DuelPicture.IS_YOU_AT - 6, DuelPicture.IS_YOU_AT));
        // It wants to know who you are.
        headRoll = 0.42F * ease(time, DuelPicture.SPEAKS_AT - 2, DuelPicture.SPEAKS_AT + 8) * (1 - ease(time, 236, 244));
        smile = Math.max(smile, 0.45F * ease(time, DuelPicture.SPEAKS_AT + 2, DuelPicture.SPEAKS_AT + 12));
    }

    /** @param skipped whether it had to hurry, because nobody has watched it climb out */
    void fight(float time, boolean skipped, CursedReflection reflection, float partialTicks) {
        beNearlyRight(time, 1);
        switch (reflection.move()) {
            case RAISES_ITS_ARM -> raised = ease(reflection.progressOfMove(partialTicks), 0, 0.7F);
            case BLOCKS -> guards = ease(reflection.progressOfMove(partialTicks), 0, 0.5F);
            case NOTHING -> {}
        }
        if (reflection.picture().phase() == DuelPicture.Phase.DARK) eyes = ease(time, 4, 16);
        // Now and then it tilts its head, as if it was thinking about something.
        headRoll = 0.4F * ease(time % 230, 150, 158) * (1 - ease(time % 230, 186, 192));
        if (!skipped || time > 22) return;
        made = Skin.GROWING;
        grown = 1.1F * ease(time, 2, 20);
        glow = 0.4F * (1 - ease(time, 12, 22));
        glass = 1 - ease(time, 6, 18);
        touch(0, 0, time + 4);
    }

    void shatters(float time) {
        beNearlyRight(0, 1);
        smile = 0;
        fright = 1;
        cracked = Math.clamp(time / (DuelPicture.SHATTER_TICKS - 4), 0, 1);
        shakes = 0.3F + 0.9F * cracked;
        headRoll = 0.15F * Mth.sin(time * 0.5F);
        guards = 0.75F * ease(time, 4, 18);
        if (time < DuelPicture.SHATTER_TICKS) return;
        made = Skin.IN_PIECES;
        inPieces = time - DuelPicture.SHATTER_TICKS;
        shakes = 0;
    }

    void leaves(float time) {
        beNearlyRight(time, 1);
        bows = ease(time, 3, 14) * (1 - ease(time, 24, 32));
        glass = spring(time, 8, 26) * (1 - ease(time, 52, 66));
        glassAway = 1 - ease(time, 54, 68);
        out = 1 - ease(time, 32, 44);
        depth = Mth.lerp(out, FLAT, 1);
        touch(0, 0, time - 36);
        if (time > 34) {
            made = Skin.GROWING;
            grown = 1.1F * (1 - ease(time, 34, 48));
        }
        insideLight = 1 - ease(time, 42, 54);
        isThere = time < 54;
    }

    private void beNearlyRight(float time, float part) {
        if (oddities.contains(Oddity.LONG_ARMS)) armLength = Mth.lerp(part, armLength, LONG_ARM);
        if (oddities.contains(Oddity.WIDE_SMILE)) smile = part;
        float late = oddities.contains(Oddity.BLINKS_ONE_BY_ONE) ? 11 : 0;
        blinksRight = blinks(time);
        blinksLeft = blinks(time - late);
    }

    private static float blinks(float time) {
        float since = Mth.positiveModulo(time - 30, TICKS_BETWEEN_BLINKS);
        return since < BLINK_TICKS ? 1 : 0;
    }

    /** The feet stay where they are for too long, and then they hurry. */
    static float late(float walked) {
        float step = Mth.PI / 0.6662F / 2;
        float steps = walked / step;
        float part = Mth.frac(steps);
        return (Mth.floor(steps) + (float) Math.pow(part, 4)) * step;
    }
}
