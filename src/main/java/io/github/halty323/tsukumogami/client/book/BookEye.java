package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.LookAnimation;
import io.github.halty323.tsukumogami.core.LookLayer;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** The one big eye of the living book. It follows the mouse, unless something is wrong. */
final class BookEye {
    static final int WIDTH = 32;
    static final int HEIGHT = 30;
    /** The middle of the eyeball. There's a brow above it. */
    private static final float MIDDLE_X = 16;
    private static final float MIDDLE_Y = 18.5F;
    private static final float FURTHEST_X = 7.5F;
    private static final float FURTHEST_Y = 3.5F;
    /** At this distance the eye looks halfway to the side. */
    private static final float HALFWAY = 45;
    private static final int CLOSED = MoodLevel.values().length;
    private static final Identifier SHEET = Tsukumogami.id("textures/gui/book_eye.png");
    private static final int SHEET_WIDTH = 256;
    private static final int SHEET_HEIGHT = 128;

    private BookEye() {}

    static void draw(GuiGraphicsExtractor graphics, ItemStack book, float x, float y, float scale, int cover) {
        draw(graphics, book, x, y, scale, cover, graphics.mouseX(), graphics.mouseY());
    }

    /**
     * @param cover the colour around the eye
     * @param atX   what it looks at, together with {@code atY}
     */
    static void draw(GuiGraphicsExtractor graphics, ItemStack book, float x, float y, float scale, int cover, int atX, int atY) {
        var spirit = SpiritItems.spiritOf(book);
        var level = Minecraft.getInstance().level;
        if (spirit.isEmpty() || level == null) return;
        long time = level.getGameTime();
        var expression = book.get(ModComponents.EXPRESSION.get());
        boolean changed = expression != null && expression.lastsAt(time);
        boolean uncanny = changed && expression.isUncannyAt(time);
        int lids = changed ? CLOSED - 1 : LookAnimation.frame(LookLayer.EYES, MoodLevel.of(spirit.get().mood()), time, spirit.get().id().hashCode());
        if (changed && LookAnimation.frame(LookLayer.EYES, expression, time) == CLOSED) lids = CLOSED;

        float lookX = 0;
        float lookY = 0;
        if (changed && expression.type() == Expression.Type.SCARED) {
            lookX = (time / 2 % 2 == 0 ? 1 : -1) * 2;
        } else if (!uncanny) {
            lookX = towards((atX - x) / scale - MIDDLE_X, FURTHEST_X);
            lookY = towards((atY - y) / scale - MIDDLE_Y, FURTHEST_Y);
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y).scale(scale, scale);
        cell(graphics, 0, 2, -1);
        graphics.pose().pushMatrix();
        graphics.pose().translate(lookX, lookY);
        cell(graphics, uncanny ? 2 : 1, 2, -1);
        graphics.pose().popMatrix();
        cell(graphics, lids, 0, cover);
        cell(graphics, lids, 1, -1);
        graphics.pose().popMatrix();
    }

    private static float towards(float distance, float furthest) {
        return furthest * distance / (HALFWAY + Mth.abs(distance));
    }

    private static void cell(GuiGraphicsExtractor graphics, int column, int row, int color) {
        graphics.blit(GuiPipeline.TEXTURED, SHEET, 0, 0, column * WIDTH, row * HEIGHT, WIDTH, HEIGHT, SHEET_WIDTH, SHEET_HEIGHT, color);
    }
}
