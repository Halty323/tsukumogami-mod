package io.github.halty323.tsukumogami.core;

/**
 * What stands behind players who turn around: they see themselves from behind. After a moment it begins to turn its head, and before its face can be
 * seen, it's black. All angles are as in Minecraft: 0 looks along z, and 90 against x.
 */
public final class OwnBack {
    public static final int STILL_TICKS = 10;
    private static final int TURNING_TICKS = 20;
    /** Until it's black. */
    public static final int SEEN_TICKS = STILL_TICKS + TURNING_TICKS;
    public static final int BLACK_TICKS = 30;
    private static final float FARTHEST = 60;
    /** From here on, a little more would show the face. */
    private static final double PROFILE = 95;
    private static final double INSIDE = 0.8;

    private final float bodyYaw;
    private int side = 1;

    public OwnBack(float bodyYaw) {
        this.bodyYaw = bodyYaw;
    }

    /**
     * Decides on which side it looks over its shoulder. That's where the player is, or else where they look.
     *
     * @param dx from it to the player, like dz
     */
    public void turnTowards(double dx, double dz, float viewYaw) {
        double toIt = Follower.yaw(-dx, -dz);
        double stands = difference(bodyYaw, toIt);
        double looks = difference(viewYaw, toIt);
        side = Math.abs(stands) > 3 ? (int) Math.signum(stands) : looks < 0 ? -1 : 1;
    }

    /** @param ticks since the player has seen it */
    public float headYaw(float ticks) {
        return bodyYaw + side * FARTHEST * Math.clamp((ticks - STILL_TICKS) / TURNING_TICKS, 0, 1);
    }

    /**
     * @param ticks since the player has seen it
     * @param dx    from it to the player's camera, like dz
     */
    public boolean hidesItsFace(float ticks, double dx, double dz) {
        return Math.hypot(dx, dz) > INSIDE && Math.abs(difference(headYaw(ticks), Follower.yaw(dx, dz))) > PROFILE;
    }

    /** @return between -180 and 180 */
    private static double difference(double yaw, double other) {
        double turn = (yaw - other) % 360;
        return turn > 180 ? turn - 360 : turn < -180 ? turn + 360 : turn;
    }
}
