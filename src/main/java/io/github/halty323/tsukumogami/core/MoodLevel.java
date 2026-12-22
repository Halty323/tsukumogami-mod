package io.github.halty323.tsukumogami.core;

/** Mood in words. The eye pictures have one frame for each, in this order. */
public enum MoodLevel {
    FURIOUS, UPSET, CALM, HAPPY, DEVOTED;

    public static MoodLevel of(int mood) {
        if (mood < -60) return FURIOUS;
        if (mood < -20) return UPSET;
        if (mood <= 20) return CALM;
        return mood <= 60 ? HAPPY : DEVOTED;
    }
}
