package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.Look;
import io.github.halty323.tsukumogami.core.LookAnimation;
import io.github.halty323.tsukumogami.core.LookBook;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import java.util.List;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What a spirit item looks like at one moment, in the inventory and when it's worn. */
record Appearance(Look body, Look face, MoodLevel mood, long ownTiming, boolean asleep, boolean wentOut, boolean readyToGrow,
                  @Nullable Expression expression, long time) {
    private static final float DARK = 0.5F;
    /** How much white is mixed into each frame of the flame when the item is ready for its next ritual. */
    private static final float[] READY_GLOW = {0.45F, 0.65F, 0.85F, 0.65F};

    static Appearance of(ItemStack stack, long time) {
        var spirit = SpiritItems.spiritOf(stack);
        var expression = stack.get(ModComponents.EXPRESSION.get());
        return new Appearance(
                stack.getOrDefault(ModComponents.BODY_LOOK.get(), Look.EMPTY),
                spirit.map(Spirit::face).orElse(Look.EMPTY),
                MoodLevel.of(spirit.map(Spirit::mood).orElse(0)),
                spirit.map(s -> s.id().hashCode()).orElse(0),
                SpiritItems.isAsleep(stack),
                stack.has(ModComponents.WENT_OUT.get()),
                GrowthTracker.isReady(stack),
                expression != null && expression.lastsAt(time) ? expression : null,
                time);
    }

    List<LookBook.Picture> pictures(BodyType type) {
        var all = LookFile.book().pictures(type, body, face);
        return wentOut ? all.stream().filter(picture -> picture.layer() != LookLayer.WISP).toList() : all;
    }

    int frame(LookLayer layer) {
        if (asleep) return LookAnimation.sleepingFrame(layer);
        return expression == null
                ? LookAnimation.frame(layer, mood, time, ownTiming)
                : LookAnimation.frame(layer, expression, time);
    }

    boolean isUncanny() {
        return expression != null && expression.isUncannyAt(time);
    }

    /** The item goes dark around the uncanny face, and the flame of a spirit shines brighter when it's ready to grow. */
    int light(LookLayer layer, int color) {
        if (readyToGrow && expression == null && layer == LookLayer.WISP) {
            return ARGB.srgbLerp(READY_GLOW[frame(layer) % READY_GLOW.length], ARGB.opaque(color), 0xFFFFFFFF);
        }
        return ARGB.scaleRGB(ARGB.opaque(color), isUncanny() && !layer.bySpirit() ? DARK : 1);
    }
}
