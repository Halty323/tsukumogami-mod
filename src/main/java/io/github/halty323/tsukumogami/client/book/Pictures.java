package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.game.notes.MachineList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

/** Everything on a page that isn't text. */
final class Pictures {
    static final int SLOT = 18;

    private Pictures() {}

    static void slot(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x, y, x + SLOT, y + SLOT, Paper.SLOT_COLOR);
        graphics.outline(x, y, SLOT, SLOT, color);
    }

    static void bigItem(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y).scale(scale, scale);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    /** How something is crafted. Where several things fit, they take turns. */
    static final class Recipe implements Element {
        private static final int TURN_MILLIS = 1_200;
        private static final int GRID = 3;
        /** The borders of two slots share a line, so that three recipes fit on a page. */
        private static final int PITCH = SLOT - 1;
        private static final int BELOW = 2;
        private static final int ROOM_FOR_ARROW = 21;
        private static final int ROOM_FOR_NAME = 5;
        /** Below the result. */
        private static final int NAME_Y = SLOT + 3;

        private record Slot(List<ItemStack> choices, int x, int y) {
            ItemStack now() {
                return choices.isEmpty() ? ItemStack.EMPTY : choices.get((int) (Util.getMillis() / TURN_MILLIS % choices.size()));
            }

            boolean contains(double mouseX, double mouseY) {
                return mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT;
            }
        }

        private final Font font;
        private final List<Slot> slots = new ArrayList<>();
        private final Slot result;
        private final List<FormattedCharSequence> name;
        private final int rows;
        private final boolean isLast;

        private Recipe(Font font, List<SlotDisplay> ingredients, int columns, SlotDisplay result, ContextMap context, boolean isLast) {
            this.font = font;
            this.isLast = isLast;
            rows = Math.max(1, Mth.positiveCeilDiv(ingredients.size(), columns));
            for (int i = 0; i < ingredients.size(); i++) {
                slots.add(new Slot(ingredients.get(i).resolveForStacks(context), i % columns * PITCH, i / columns * PITCH));
            }
            int resultX = columns * PITCH + ROOM_FOR_ARROW;
            this.result = new Slot(result.resolveForStacks(context), resultX, columns < GRID ? (rows - 1) * PITCH / 2 : 0);
            name = font.split(this.result.now().getHoverName(), Paper.TEXT_WIDTH - columns * PITCH - ROOM_FOR_NAME);
        }

        /**
         * Nothing for recipes that don't belong on a crafting table.
         *
         * @param isLast whether nothing more belongs to it
         */
        static @Nullable Recipe of(Font font, RecipeDisplay display, boolean isLast) {
            var context = SlotDisplayContext.fromLevel(Minecraft.getInstance().level);
            return switch (display) {
                case ShapedCraftingRecipeDisplay shaped -> new Recipe(font, shaped.ingredients(), shaped.width(), shaped.result(), context, isLast);
                case ShapelessCraftingRecipeDisplay shapeless ->
                        new Recipe(font, shapeless.ingredients(), shapeless.ingredients().size() > 4 ? GRID : 2, shapeless.result(), context, isLast);
                default -> null;
            };
        }

        @Override
        public int height() {
            return Math.max(rows * PITCH + 1, result.y() + NAME_Y + name.size() * Paper.LINE) + BELOW;
        }

        @Override
        public boolean staysWithNext() {
            return !isLast;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            for (var slot : slots) {
                slot(graphics, x + slot.x(), y + slot.y(), Paper.PALE_INK);
                graphics.item(slot.now(), x + slot.x() + 1, y + slot.y() + 1);
            }
            Paper.arrow(graphics, x + result.x() - 16, y + result.y() + 5);
            slot(graphics, x + result.x(), y + result.y(), Paper.INK);
            graphics.item(result.now(), x + result.x() + 1, y + result.y() + 1);
            graphics.itemDecorations(font, result.now(), x + result.x() + 1, y + result.y() + 1);
            for (int i = 0; i < name.size(); i++) {
                graphics.text(font, name.get(i), x + result.x() - ROOM_FOR_ARROW + ROOM_FOR_NAME, y + result.y() + NAME_Y + i * Paper.LINE, Paper.PALE_INK, false);
            }
        }

        @Override
        public Component spoken() {
            var text = Component.empty().append(result.now().getHoverName()).append(":");
            for (var slot : slots) if (!slot.now().isEmpty()) text.append(" ").append(slot.now().getHoverName()).append(",");
            return text;
        }

        @Override
        public List<Component> tooltip(double x, double y) {
            if (result.contains(x, y) && !result.now().isEmpty()) return itemTooltip(result.now());
            return slots.stream().filter(slot -> slot.contains(x, y) && !slot.now().isEmpty()).findFirst()
                    .map(slot -> itemTooltip(slot.now())).orElse(List.of());
        }

        private static List<Component> itemTooltip(ItemStack stack) {
            return Screen.getTooltipFromItem(Minecraft.getInstance(), stack);
        }
    }

    /** Only keeps the room free, because the turning machine is a widget. {@code shown} tells the widget which machine it is. */
    record Machine(Consumer<MachineView> shown, int height) implements Element {
        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {}
    }

    /** The blocks of a machine. What the player has enough of has a green frame. */
    record Blocks(Font font, List<MachineList.Entry> entries) implements Element {
        private static final int COLUMNS = 5;
        private static final int SPACE = 25;

        @Override
        public int height() {
            return Mth.positiveCeilDiv(entries.size(), COLUMNS) * SPACE;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            for (int i = 0; i < entries.size(); i++) {
                var entry = entries.get(i);
                var item = new ItemStack(entry.block());
                int left = x + i % COLUMNS * SPACE;
                int top = y + i / COLUMNS * SPACE;
                slot(graphics, left, top, entry.done() ? Paper.DONE : Paper.PALE_INK);
                graphics.item(item, left + 1, top + 1);
                graphics.itemDecorations(font, item, left + 1, top + 1, String.valueOf(entry.count()));
            }
        }

        @Override
        public Component spoken() {
            var text = Component.empty();
            for (var entry : entries) text.append(name(entry)).append(", ");
            return text;
        }

        private static Component name(MachineList.Entry entry) {
            return Component.translatable("tsukumogami.machine.blocks", entry.count(), new ItemStack(entry.block()).getHoverName());
        }

        @Override
        public List<Component> tooltip(double x, double y) {
            if (x < 0 || y < 0 || x % SPACE >= SLOT || y % SPACE >= SLOT) return List.of();
            int column = (int) (x / SPACE);
            int number = (int) (y / SPACE) * COLUMNS + column;
            if (column >= COLUMNS || number >= entries.size()) return List.of();
            var entry = entries.get(number);
            return List.of(name(entry), Component.translatable("tsukumogami.notes.machine." + (entry.done() ? "enough" : "not_enough")));
        }
    }

    /** Somebody counts. In Japan, five strokes make the sign for "right", and every stroke is one more time. */
    record Tally(int count) implements Element {
        /** Each stroke: from where to where, in the order in which it's written. */
        private static final int[][] STROKES = {{1, 0, 8, 0}, {5, 0, 5, 8}, {5, 4, 8, 4}, {2, 4, 2, 8}, {0, 8, 9, 8}};
        private static final int CELL = 14;
        private static final int PER_ROW = Paper.TEXT_WIDTH / CELL;
        private static final int MOST = 3 * PER_ROW * STROKES.length;
        private static final int DRY_RED = 0xFF5C2420;

        private int signs() {
            return Mth.positiveCeilDiv(Math.min(count, MOST), STROKES.length);
        }

        @Override
        public int height() {
            return Mth.positiveCeilDiv(signs(), PER_ROW) * CELL;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            int left = x + (Paper.TEXT_WIDTH - Math.min(signs(), PER_ROW) * CELL) / 2;
            for (int i = 0; i < Math.min(count, MOST); i++) {
                int sign = i / STROKES.length;
                var stroke = STROKES[i % STROKES.length];
                // The hand isn't steady, but it always writes the same.
                int shakeX = (i * 7 + sign * 3) % 3 - 1;
                int shakeY = (i * 5 + sign) % 2;
                int fromX = left + sign % PER_ROW * CELL + stroke[0] + (stroke[1] == stroke[3] ? shakeX : 0);
                int fromY = y + sign / PER_ROW * CELL + stroke[1] + (stroke[0] == stroke[2] ? shakeY : 0);
                boolean isFlat = stroke[1] == stroke[3];
                graphics.fill(fromX, fromY, fromX + (isFlat ? stroke[2] - stroke[0] + 1 : 1), fromY + (isFlat ? 1 : stroke[3] - stroke[1] + 1), DRY_RED);
            }
        }

        @Override
        public Component spoken() {
            return Component.translatable("tsukumogami.book.tally", count);
        }
    }

    /** On a scrap of paper that somebody has put between the pages. */
    record Drawing(Identifier texture, String title) implements Element {
        static final int WIDTH = 120;
        private static final int HEIGHT = 80;
        private static final int BELOW = 6;

        @Override
        public int height() {
            return HEIGHT + BELOW;
        }

        @Override
        public boolean staysWithNext() {
            return true;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            graphics.blit(GuiPipeline.TEXTURED, texture, x + (Paper.TEXT_WIDTH - WIDTH) / 2, y, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        }

        @Override
        public Component spoken() {
            return Component.translatable("tsukumogami.writing.picture", title);
        }
    }

    /** @param degrees where the needle points, 0 is up, or nothing while the book doesn't know a way */
    record Compass(@Nullable Float degrees) implements Element {
        @Override
        public int height() {
            return Paper.COMPASS + 4;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            int left = x + (Paper.TEXT_WIDTH - Paper.COMPASS) / 2;
            Paper.compass(graphics, left, y);
            if (degrees == null) return;
            graphics.pose().pushMatrix();
            graphics.pose().translate(left + Paper.COMPASS / 2F, y + Paper.COMPASS / 2F).rotate(degrees * Mth.DEG_TO_RAD);
            Paper.needle(graphics, -Paper.COMPASS / 2, -Paper.COMPASS / 2);
            graphics.pose().popMatrix();
        }
    }
}
