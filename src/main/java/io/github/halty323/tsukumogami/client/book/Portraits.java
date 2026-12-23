package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.Memory;
import io.github.halty323.tsukumogami.core.MemoryType;
import io.github.halty323.tsukumogami.core.OwnBook;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Step;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModItems;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritTooltip;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.growth.GrowthItems;
import io.github.halty323.tsukumogami.game.notes.Checklist;
import io.github.halty323.tsukumogami.game.notes.Whereabouts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The family album: who the player knows, and how well. */
final class Portraits {
    private Portraits() {}

    /**
     * One portrait.
     *
     * @param item an old thing with the face of the spirit, whatever it lives in now
     */
    record Face(Album.Portrait portrait, ItemStack item, boolean isHere, boolean hasMoustache) {
        Face(Album.Portrait portrait, LocalPlayer player, boolean hasMoustache) {
            this(portrait, itemOf(portrait.spirit()), Whereabouts.find(player, portrait.spirit().id()).isPresent(), hasMoustache);
        }

        void draw(GuiGraphicsExtractor graphics, int x, int y) {
            Pictures.bigItem(graphics, item, x, y, 2);
            if (!hasMoustache) return;
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y).scale(2, 2);
            Paper.moustache(graphics, 0, 0);
            graphics.pose().popMatrix();
        }
    }

    /** An old thing with its face, whatever it lives in now. */
    static ItemStack itemOf(Spirit spirit) {
        var stack = new ItemStack(ModItems.of(spirit.kind()).get());
        SpiritItems.setSpirit(stack, spirit);
        return stack;
    }

    /** Some small portraits side by side. Each one leads to its own page. */
    record Row(List<Face> faces) implements Element {
        static final int COLUMNS = 3;
        private static final int SPACE = 43;

        @Override
        public int height() {
            return SPACE;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            for (int i = 0; i < faces.size(); i++) {
                Paper.frame(graphics, x + i * SPACE, y);
                faces.get(i).draw(graphics, x + i * SPACE + 4, y + 4);
            }
        }

        private int under(double x, double y) {
            if (x < 0 || y < 0 || y >= Paper.FRAME || x % SPACE >= Paper.FRAME) return faces.size();
            return (int) (x / SPACE);
        }

        @Override
        public List<Component> tooltip(double x, double y) {
            int number = under(x, y);
            return number >= faces.size() ? List.of() : List.of(Component.literal(faces.get(number).portrait().spirit().name()));
        }

        @Override
        public String linkAt(double x, double y) {
            int number = under(x, y);
            return number >= faces.size() ? null : Pages.SPIRIT + faces.get(number).portrait().spirit().id();
        }
    }

    /** A portrait with the most important things beside it. */
    private static final class Header implements Element {
        private static final int BESIDE = Paper.FRAME + 6;

        private final Font font;
        private final Picture picture;
        private final List<FormattedCharSequence> rows = new ArrayList<>();
        private final int nameRows;
        private final Component spoken;

        interface Picture {
            void draw(GuiGraphicsExtractor graphics, int x, int y);
        }

        Header(Font font, Picture picture, String name, List<Component> lines) {
            this.font = font;
            this.picture = picture;
            rows.addAll(font.split(Component.literal(name).withStyle(ChatFormatting.BOLD), Paper.TEXT_WIDTH - BESIDE));
            nameRows = rows.size();
            var all = Component.literal(name);
            for (var line : lines) {
                rows.addAll(font.split(line, Paper.TEXT_WIDTH - BESIDE));
                all.append(", ").append(line);
            }
            spoken = all;
        }

        @Override
        public int height() {
            return Math.max(Paper.FRAME, rows.size() * Paper.LINE) + Writer.GAP + 2;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            Paper.frame(graphics, x, y);
            picture.draw(graphics, x + 4, y + 4);
            for (int i = 0; i < rows.size(); i++) {
                graphics.text(font, rows.get(i), x + BESIDE, y + 1 + i * Paper.LINE, i < nameRows ? Paper.INK : Paper.PALE_INK, false);
            }
        }

        @Override
        public Component spoken() {
            return spoken;
        }
    }

    static void add(Writer writer, Face face) {
        var spirit = face.portrait().spirit();
        writer.add(new Header(writer.font, face::draw, spirit.name(), List.of(
                Component.translatable("tsukumogami.temperament." + Codecs.lowerCase(spirit.temperament())),
                plain(SpiritTooltip.mood(spirit)),
                Component.translatable("tsukumogami.book.lives_in." + (face.isHere() ? "here" : "away"),
                        Component.translatable("tsukumogami.book.body." + Codecs.lowerCase(face.portrait().body()))))));
        writer.text(Component.translatable("tsukumogami.habit." + Codecs.lowerCase(spirit.quirk())), Paper.INK);
        for (int number = 1; number <= spirit.wishesKnown(); number++) writer.text(SpiritTooltip.wish(spirit, number), Paper.INK);
        if (spirit.wishesKnown() == Wishes.COUNT) {
            writer.text(plain(SpiritTooltip.hatedMetal(spirit)), Paper.INK);
        } else {
            writer.text(Component.translatable("tsukumogami.wish.unknown", spirit.wishesKnown() + 1, Wishes.COUNT), Paper.PALE_INK);
        }
        for (var memory : spirit.memories()) writer.text(memory(memory), Paper.INK);
    }

    /** Tooltips are gray, and that's hard to read on paper. */
    private static Component plain(Component text) {
        return MutableComponent.create(text.getContents());
    }

    private static Component memory(Memory memory) {
        var key = "tsukumogami.book.memory." + Codecs.lowerCase(memory.type());
        boolean once = memory.type() == MemoryType.NEGLECTED && memory.detail().equals("1");
        return Component.translatable(once ? key + ".one" : key, memory.detail());
    }

    /** The book itself, and how far the friendship with it has grown. */
    static void addBook(Writer writer, LocalPlayer player) {
        if (!player.hasData(ModAttachments.BOOK)) return;
        var book = player.getData(ModAttachments.BOOK);
        var stage = LivingBook.stage(player);
        var item = LivingBook.carriedBy(player).orElseGet(() -> {
            var stack = new ItemStack(GrowthItems.NOTEBOOK.get());
            SpiritItems.setSpirit(stack, book.spirit());
            return stack;
        });
        writer.add(new Header(writer.font, (graphics, x, y) -> Pictures.bigItem(graphics, item, x, y, 2), nameOf(book),
                List.of(Component.translatable("tsukumogami.temperament." + Codecs.lowerCase(book.spirit().temperament())),
                        plain(SpiritTooltip.mood(book.spirit())))));
        for (var each : Friendship.values()) {
            // Nobody knows yet what comes last.
            var name = each == Friendship.FAMILY && stage != each ? Component.literal(" ")
                    : Component.translatable("tsukumogami.book.friendship." + Codecs.lowerCase(each));
            writer.step(new Checklist.Step(name, stage.isAtLeast(each)));
        }
        int points = Step.count(player.getData(ModAttachments.BOOK_PROGRESS).done()) + player.getData(ModAttachments.WRITINGS).size();
        var next = stage.next();
        if (next != Friendship.FAMILY && points < next.points()) {
            writer.text(Component.translatable("tsukumogami.book.friendship.more", next.points() - points), Paper.PALE_INK);
        }
        writer.space(6);
    }

    private static String nameOf(OwnBook book) {
        return book.spirit().kind() == SpiritKind.BOOK ? book.spirit().name() : OwnBook.NAME;
    }
}
