package io.github.halty323.tsukumogami.client.fall;

import java.util.List;
import net.minecraft.util.ARGB;

/**
 * Something that shines on the stones around it.
 *
 * @param x     where it is, from the player's feet, and {@code y} and {@code z}, too
 * @param reach so far away, about a third of its light is left
 */
record Lamp(float x, float y, float z, float reach, float strength, int tint) {
    static final int PAPER = 0xFFD09A;
    static final int RED_PAPER = 0xFF9A6E;

    float at(float px, float py, float pz) {
        float dx = px - x;
        float dy = py - y;
        float dz = pz - z;
        return strength * (float) Math.exp(-(dx * dx + dy * dy + dz * dz) / (reach * reach));
    }

    static float all(List<Lamp> lamps, float x, float y, float z) {
        float light = 0;
        for (var lamp : lamps) light += lamp.at(x, y, z);
        return light;
    }

    /** The color of a place that has this much light from somewhere else. */
    static int tint(List<Lamp> lamps, float x, float y, float z, float otherLight) {
        float red = otherLight;
        float green = otherLight;
        float blue = otherLight;
        float all = otherLight + 0.0001F;
        for (var lamp : lamps) {
            float light = lamp.at(x, y, z);
            all += light;
            red += light * ARGB.redFloat(lamp.tint);
            green += light * ARGB.greenFloat(lamp.tint);
            blue += light * ARGB.blueFloat(lamp.tint);
        }
        return ARGB.colorFromFloat(1, Math.min(1, red / all), Math.min(1, green / all), Math.min(1, blue / all));
    }
}
