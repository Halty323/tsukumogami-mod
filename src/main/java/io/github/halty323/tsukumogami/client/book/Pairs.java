package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.Bond;
import io.github.halty323.tsukumogami.core.BondStage;
import io.github.halty323.tsukumogami.core.Duet;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The pages about two spirits at a time: who likes whom, and what they do together. */
final class Pairs {
    private static final int ITEM = 16;
    /** Whoever collects a lot of spirits only wants to see the best friends. */
    private static final int MOST = 20;

    private Pairs() {}

    /** Two spirits side by side, and what they are to each other. */
    private static final class Couple implements Element {
        private static final int PORTRAIT = 24;
        private static final int BESIDE = 2 * PORTRAIT + 4;

        private final Font font;
        private final ItemStack one;
        private final ItemStack other;
        private final List<FormattedCharSequence> rows = new ArrayList<>();
        private final int nameRows;
        private final Component spoken;

        Couple(Font font, Spirit one, Spirit other, Component stage) {
            this.font = font;
            this.one = Portraits.itemOf(one);
            this.other = Portraits.itemOf(other);
            var names = Component.translatable("tsukumogami.book.pair", one.name(), other.name());
            rows.addAll(font.split(names.copy().withStyle(ChatFormatting.BOLD), Paper.TEXT_WIDTH - BESIDE));
            nameRows = rows.size();
            rows.addAll(font.split(stage, Paper.TEXT_WIDTH - BESIDE));
            spoken = names.append(": ").append(stage);
        }

        @Override
        public int height() {
            return Math.max(PORTRAIT, rows.size() * Paper.LINE) + 2 * Writer.GAP;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            Pictures.bigItem(graphics, one, x, y, (float) PORTRAIT / ITEM);
            Pictures.bigItem(graphics, other, x + PORTRAIT, y, (float) PORTRAIT / ITEM);
            for (int i = 0; i < rows.size(); i++) {
                graphics.text(font, rows.get(i), x + BESIDE, y + 1 + i * Paper.LINE, i < nameRows ? Paper.INK : Paper.PALE_INK, false);
            }
        }

        @Override
        public Component spoken() {
            return spoken;
        }
    }

    /** Everybody who isn't a stranger to somebody else, the best friends first. */
    static void addPairs(Writer writer, LocalPlayer player) {
        var known = player.getData(ModAttachments.ALBUM).portraits().stream().map(Album.Portrait::spirit)
                .collect(Collectors.toMap(Spirit::id, spirit -> spirit, (one, other) -> one));
        var bonds = player.getData(ModAttachments.BONDS);
        var pairs = bonds.all().stream().filter(bond -> known.containsKey(bond.first()) && known.containsKey(bond.second()))
                .filter(bond -> bonds.stage(bond.first(), bond.second()) != BondStage.STRANGERS)
                .sorted(Comparator.comparingInt(Bond::minutes).reversed()).limit(MOST).toList();
        writer.title(Component.translatable("tsukumogami.book.pairs"));
        if (pairs.isEmpty()) writer.text(Component.translatable("tsukumogami.book.pairs.none"), Paper.INK);
        for (var bond : pairs) writer.add(new Couple(writer.font, known.get(bond.first()), known.get(bond.second()), stage(bond)));
    }

    /** What they are, and how long until they are more. */
    private static Component stage(Bond bond) {
        var stage = BondStage.of(bond.minutes(), bond.rivals());
        int next = stage == BondStage.ACQUAINTED ? BondStage.FRIENDS_MINUTES : BondStage.INSEPARABLE_MINUTES;
        return Component.translatable("tsukumogami.book.pair." + Codecs.lowerCase(stage), next - bond.minutes());
    }

    /** The two who do a duet, and its name. Until the player has seen it, there are only two shadows. */
    private record Title(Font font, Duet duet, boolean isSeen) implements Element {
        private static final int BESIDE = 2 * ITEM + 4;
        private static final int SHADOW = 0xFF4A3B2C;
        private static final int SHEET_HEIGHT = 32;
        private static final int ROW = 9;

        private Component name() {
            var name = Component.translatable("tsukumogami.duet." + duet.id());
            return isSeen ? name.withStyle(ChatFormatting.BOLD) : Component.translatable("tsukumogami.book.duet.unseen");
        }

        @Override
        public int height() {
            return ITEM + (isSeen ? 2 : Writer.GAP);
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            for (int i = 0; i < 2; i++) {
                var kind = duet.kinds().get(i);
                if (isSeen) {
                    graphics.item(new ItemStack(ModItems.of(kind).get()), x + i * ITEM, y);
                } else {
                    graphics.blit(GuiPipeline.TEXTURED, shape(kind), x + i * ITEM, y, 0, 0, ITEM, ITEM, ITEM, SHEET_HEIGHT, SHADOW);
                }
            }
            var rows = font.split(name(), Paper.TEXT_WIDTH - BESIDE);
            for (int i = 0; i < rows.size(); i++) {
                int middle = y + (ITEM - rows.size() * ROW) / 2 + i * ROW;
                graphics.text(font, rows.get(i), x + BESIDE, middle + 1, isSeen ? Paper.INK : Paper.PALE_INK, false);
            }
        }

        private static Identifier shape(SpiritKind kind) {
            var body = switch (kind) {
                case LANTERN, BROOM, MIRROR -> "round";
                case UMBRELLA -> "wide";
                case LUTE -> "pear";
                default -> "pointed";
            };
            return Tsukumogami.id("textures/spirit/" + Codecs.lowerCase(kind) + "/body/" + body + ".png");
        }

        @Override
        public Component spoken() {
            var kinds = duet.kinds().stream().<Component>map(kind -> new ItemStack(ModItems.of(kind).get()).getHoverName()).toList();
            return Component.empty().append(kinds.get(0)).append(", ").append(kinds.get(1)).append(": ").append(name());
        }

        @Override
        public List<Component> tooltip(double x, double y) {
            if (x < 0 || y < 0 || y >= ITEM || x >= 2 * ITEM) return List.of();
            return List.of(new ItemStack(ModItems.of(duet.kinds().get((int) (x / ITEM))).get()).getHoverName());
        }

        @Override
        public boolean staysWithNext() {
            return isSeen;
        }
    }

    static void addDuets(Writer writer, LocalPlayer player) {
        var seen = player.getData(ModAttachments.DUETS_SEEN);
        writer.title(Component.translatable("tsukumogami.book.duets", seen.size(), Duet.values().length));
        for (var duet : Duet.values()) {
            writer.add(new Title(writer.font, duet, seen.contains(duet)));
            if (seen.contains(duet)) writer.text(Component.translatable("tsukumogami.duet." + duet.id() + ".does"), Paper.INK);
        }
    }
}
