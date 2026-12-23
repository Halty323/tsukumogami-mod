package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.book.BookInbox;
import io.github.halty323.tsukumogami.game.net.FortuneDrawn;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/** A paper strip with a riddle. After a while its words light up and fly into the notebook. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class FortuneStrip {
    private static final int TEXT_WIDTH = 92;
    private static final int BORDER = 12;
    private static final int LINE_HEIGHT = 10;
    private static final int SEAL = 9;
    private static final int PAPER = 0xF4ECD6;
    private static final int PAPER_EDGE = 0xC9B88F;
    private static final int RED = 0xB03A2E;
    private static final int INK = 0x3A2C20;

    private static final int APPEAR_TICKS = 8;
    private static final int SHORTEST_READING = 45;
    private static final int LONGEST_READING = 140;
    private static final int GLOW_TICKS = 12;
    private static final int FADE_TICKS = 12;

    private static @Nullable FortuneDrawn strip;
    private static int ticks;

    private FortuneStrip() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAboveAll(Tsukumogami.id("fortune_strip"), FortuneStrip::draw);
    }

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(FortuneDrawn.TYPE, (drawn, context) -> {
            strip = drawn;
            ticks = 0;
            BookInbox.openNextAt(drawn.spirit(), false);
        });
    }

    /** When the words start to glow. */
    private static int readUntil(FortuneDrawn shown) {
        return APPEAR_TICKS + Math.clamp(shown.text().length() * 3 / 2, SHORTEST_READING, LONGEST_READING);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) strip = null;
        if (strip == null || minecraft.isPaused()) return;
        ticks++;
        int flies = readUntil(strip) + GLOW_TICKS;
        if (ticks == flies) FlyingLight.start(fromTheWords(minecraft), strip.color());
        if (ticks > flies + FADE_TICKS) strip = null;
    }

    private static List<FormattedCharSequence> rows(Font font) {
        return font.split(Component.literal(strip.text()), TEXT_WIDTH);
    }

    private static int height(int rows) {
        return 2 * BORDER + SEAL + 5 + rows * LINE_HEIGHT;
    }

    private static int top(int screenHeight, int rows) {
        return Math.max(4, screenHeight * 2 / 5 - height(rows) / 2);
    }

    private static List<Vector2f> fromTheWords(Minecraft minecraft) {
        var random = RandomSource.create();
        var window = minecraft.getWindow();
        var rows = rows(minecraft.font);
        int y = top(window.getGuiScaledHeight(), rows.size()) + BORDER + SEAL + 5;
        var found = new ArrayList<Vector2f>();
        for (int i = 0; i < 40 && !rows.isEmpty(); i++) {
            int row = i % rows.size();
            float half = minecraft.font.width(rows.get(row)) / 2F;
            found.add(new Vector2f(window.getGuiScaledWidth() / 2F + Mth.nextFloat(random, -half, half),
                    y + row * LINE_HEIGHT + 4));
        }
        return found;
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (strip == null) return;
        var font = Minecraft.getInstance().font;
        var rows = rows(font);
        float time = ticks + graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        float appeared = Math.clamp(time / APPEAR_TICKS, 0, 1);
        float glowing = Math.clamp((time - readUntil(strip)) / GLOW_TICKS, 0, 1);
        float strength = Math.min(appeared, 1 - Math.clamp((time - readUntil(strip) - GLOW_TICKS) / FADE_TICKS, 0, 1));
        // Minecraft draws text that is almost invisible as solid text.
        if (strength < 0.05F) return;

        int width = TEXT_WIDTH + 2 * BORDER;
        int left = (graphics.guiWidth() - width) / 2;
        int top = top(graphics.guiHeight(), rows.size());
        int bottom = top + height(rows.size());
        graphics.pose().pushMatrix();
        if (FlyingLight.hasMovement()) graphics.pose().translate(0, 14 * (1 - appeared) * (1 - appeared));
        graphics.fill(left - 1, top - 1, left + width + 1, bottom + 1, ARGB.color(strength, PAPER_EDGE));
        graphics.fill(left, top, left + width, bottom, ARGB.color(strength, PAPER));
        graphics.fill(left + 4, top + 4, left + width - 4, top + 5, ARGB.color(strength, RED));
        graphics.fill(left + 4, bottom - 5, left + width - 4, bottom - 4, ARGB.color(strength, RED));
        int middle = graphics.guiWidth() / 2;
        graphics.fill(middle - SEAL / 2, top + BORDER - 2, middle + SEAL / 2 + 1, top + BORDER - 2 + SEAL, ARGB.color(strength, RED));
        graphics.fill(middle - 2, top + BORDER, middle + 3, top + BORDER - 4 + SEAL, ARGB.color(strength, PAPER));

        int y = top + BORDER + SEAL + 5;
        int ink = ARGB.color(strength, ARGB.srgbLerp(glowing, INK, strip.color()));
        for (var row : rows) {
            int half = font.width(row) / 2;
            if (glowing > 0) {
                for (int x = -half; x <= half; x += 9) {
                    FlyingLight.glow(graphics, new Vector2f(middle + x, y + 4), 1.2F, strip.color(), 0.55F * glowing * strength);
                }
            }
            graphics.text(font, row, middle - half, y, ink, false);
            y += LINE_HEIGHT;
        }
        graphics.pose().popMatrix();
    }
}
