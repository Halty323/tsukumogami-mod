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
import java.util.List;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What a spirit item looks like at one moment, in the inventory and when it's worn. */
record Appearance(Look body, Look face, MoodLevel mood, long ownTiming, boolean asleep, @Nullable Expression expression, long time) {
    private static final float DARK = 0.5F;

    static Appearance of(ItemStack stack, long time) {
        var spirit = SpiritItems.spiritOf(stack);
        var expression = stack.get(ModComponents.EXPRESSION.get());
        return new Appearance(
                stack.getOrDefault(ModComponents.BODY_LOOK.get(), Look.EMPTY),
                spirit.map(Spirit::face).orElse(Look.EMPTY),
                MoodLevel.of(spirit.map(Spirit::mood).orElse(0)),
                spirit.map(s -> s.id().hashCode()).orElse(0),
                SpiritItems.isAsleep(stack),
                expression != null && expression.lastsAt(time) ? expression : null,
                time);
    }

    List<LookBook.Picture> pictures(BodyType type) {
        return LookFile.book().pictures(type, body, face);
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

    /** The item goes dark around the uncanny face. */
    int light(LookLayer layer, int color) {
        return ARGB.scaleRGB(ARGB.opaque(color), isUncanny() && !layer.bySpirit() ? DARK : 1);
    }
}
