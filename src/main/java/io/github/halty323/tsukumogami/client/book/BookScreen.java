package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.client.FlyingLight;
import io.github.halty323.tsukumogami.client.NotebookKey;
import io.github.halty323.tsukumogami.core.BookIndex;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.Friendship;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.book.LivingBook;
import io.github.halty323.tsukumogami.game.book.Steps;
import io.github.halty323.tsukumogami.game.net.ChapterRead;
import io.github.halty323.tsukumogami.game.net.ReadsBook;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The open book. The living one looks at the player and has something to say about every page. A silent notebook and
 * other people's books show the same pages without that.
 */
public final class BookScreen extends Screen {
    private static final int SILENT_COVER = 0xFF7A5C3E;
    private static final int LOCKED_TAB = 0xFFB4AEA2;
    private static final int[] TAB_COLORS = {0xFFB5493F, 0xFFD08A3C, 0xFF8C9A4B, 0xFF5B8F72, 0xFF4F8396, 0xFF5C6CA6, 0xFF86619A, 0xFFA8597A};
    private static final int REMARK_X = 50;
    private static final int REMARK_WIDTH = 95;
    private static final int OPENING_TICKS = 10;
    /** Steps tick themselves, and pages change when somebody else finishes a ritual. */
    private static final int TICKS_BETWEEN_WRITING = 5;

    private final boolean isLiving;
    private final List<Tab> tabs = new ArrayList<>();
    private @Nullable BookCover cover;
    /** How long the cover has been turning, or 0 while it's closed. */
    private int opening;
    private ItemStack book;
    private List<BookIndex.Shown> chapters = List.of();
    private int chapter;
    private List<PageLayout.Side> sides = List.of();
    private int spread;
    private int ticks;
    /** Chooses between remarks. */
    private int turned = (int) (System.nanoTime() >>> 20 & 0xFFFF);
    private boolean sentImportant;
    private TurnButton back;
    private TurnButton forward;
    private MachineView view;

    /** @param isLiving whether it's the player's own living book */
    private BookScreen(ItemStack book, boolean isLiving) {
        super(book.getHoverName());
        this.book = book;
        this.isLiving = isLiving;
        var player = player();
        if (isLiving) {
            boolean hasSomethingToSay = BookInbox.scene().isPresent()
                    || player.getData(ModAttachments.BOOK).nextScene(LivingBook.earnedStage(player)).isPresent();
            if (hasSomethingToSay) cover = new BookCover();
            send(true, false);
        }
        chapters = findChapters();
        BookInbox.bookmark().ifPresent(this::openAt);
        write();
    }

    /** @param book the item that the player uses, or any book they carry */
    public static void open(ItemStack book) {
        var minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new BookScreen(book, LivingBook.isCurrent(book, minecraft.player)));
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    // Finding the way

    private static List<BookIndex.Shown> findChapters() {
        return BookInbox.index().visible(player().getData(ModAttachments.BOOK_PROGRESS).done());
    }

    private List<PageLayout.Side> sidesOf(int number) {
        if (chapters.isEmpty()) return PageLayout.of(List.of(), Paper.PAGE_HEIGHT);
        return Pages.write(chapters.get(number), Minecraft.getInstance().font, player(), isLiving ? Paper.SHORT_PAGE_HEIGHT : Paper.PAGE_HEIGHT, isLiving);
    }

    private static Optional<Integer> spreadOf(List<PageLayout.Side> sides, String section) {
        for (int i = 0; i < sides.size(); i++) {
            if (sides.get(i).sections.stream().anyMatch(each -> each.key().equals(section))) return Optional.of(i / 2);
        }
        return Optional.empty();
    }

    private void openAt(BookInbox.Bookmark mark) {
        for (int i = 0; i < chapters.size(); i++) {
            var shown = chapters.get(i);
            if (mark.chapter() != null ? !shown.chapter().id().equals(mark.chapter()) : !isAboutSpirits(shown)) continue;
            chapter = i;
            sides = sidesOf(i);
            spread = mark.section() == null ? 0 : spreadOf(sides, mark.section()).orElse(0) + mark.further();
            return;
        }
    }

    private static boolean isAboutSpirits(BookIndex.Shown shown) {
        return shown.pages().stream().anyMatch(page -> page instanceof BookPage.Live live && live.subject() == BookPage.Subject.SPIRITS);
    }

    private BookInbox.@Nullable Bookmark here() {
        if (chapters.isEmpty()) return null;
        var id = chapters.get(chapter).chapter().id();
        // The first section that begins here, or else the one that goes on here.
        for (int from = spread; from >= 0; from--) {
            for (int side = 2 * from; side < 2 * from + 2; side++) {
                for (var section : sides.get(side).sections) {
                    if (spreadOf(sides, section.key()).orElse(-1) == from) return new BookInbox.Bookmark(id, section.key(), spread - from);
                }
            }
        }
        return new BookInbox.Bookmark(id, null, spread);
    }

    private void turn(int by) {
        int target = spread + by;
        if (target < 0 && chapter == 0 || target >= sides.size() / 2 && chapter >= chapters.size() - 1) return;
        if (target < 0) {
            chapter--;
            sides = sidesOf(chapter);
            spread = sides.size() / 2 - 1;
        } else if (target >= sides.size() / 2) {
            chapter++;
            sides = sidesOf(chapter);
            spread = 0;
        } else {
            spread = target;
        }
        arrive();
    }

    private void goTo(int number) {
        chapter = number;
        sides = sidesOf(number);
        spread = 0;
        arrive();
    }

    private void follow(String section) {
        openAt(new BookInbox.Bookmark(null, section, 0));
        arrive();
    }

    private void arrive() {
        turned++;
        write();
        triggerImmediateNarration(true);
    }

    /** Writes the pages again, and stays where the player is reading. */
    private void write() {
        var mark = sides.isEmpty() ? null : here();
        chapters = findChapters();
        chapter = Math.clamp(chapter, 0, Math.max(0, chapters.size() - 1));
        sides = sidesOf(chapter);
        if (mark != null && mark.section() != null) spread = spreadOf(sides, mark.section()).orElse(0) + mark.further();
        spread = Math.clamp(spread, 0, sides.size() / 2 - 1);
        BookInbox.leaveBookmark(here());
        if (cover == null && !chapters.isEmpty()) markAsRead(chapters.get(chapter));
        if (isLiving) {
            LivingBook.carriedBy(player()).ifPresent(stack -> book = stack);
            boolean important = shownSections().stream().anyMatch(Pages::isAboutRitual);
            if (important != sentImportant) send(true, important);
        }
        if (view != null) arrangeWidgets();
    }

    private static void markAsRead(BookIndex.Shown shown) {
        if (!shown.open() || player().getData(ModAttachments.BOOK_PROGRESS).read().contains(shown.chapter().id())) return;
        ClientPacketDistributor.sendToServer(new ChapterRead(shown.chapter().id()));
    }

    private void send(boolean open, boolean important) {
        sentImportant = important;
        if (Minecraft.getInstance().getConnection() != null) ClientPacketDistributor.sendToServer(new ReadsBook(open, important));
    }

    private LinkedHashSet<PageLayout.Section> shownSections() {
        var shown = new LinkedHashSet<>(sides.get(2 * spread).sections);
        shown.addAll(sides.get(2 * spread + 1).sections);
        return shown;
    }

    // What the book does

    private int left() {
        return (width - Paper.WIDTH) / 2;
    }

    private int top() {
        return Math.max(Paper.TABS, (height - Paper.HEIGHT - Paper.TABS) / 2 + Paper.TABS);
    }

    @Override
    protected void init() {
        tabs.clear();
        for (int i = 0; i < chapters.size(); i++) {
            if (!chapters.get(i).chapter().title().isEmpty()) tabs.add(addRenderableWidget(new Tab(i, tabs.size())));
        }
        back = addRenderableWidget(new TurnButton(left() + Paper.LEFT_PAGE + 3, false));
        forward = addRenderableWidget(new TurnButton(left() + Paper.RIGHT_PAGE + Paper.TEXT_WIDTH - Paper.TURN_WIDTH, true));
        view = addRenderableWidget(new MachineView(0, 0, Paper.TEXT_WIDTH, Paper.TEXT_WIDTH));
        arrangeWidgets();
    }

    private void arrangeWidgets() {
        boolean isOpen = cover == null;
        back.setVisible(isOpen && (chapter > 0 || spread > 0));
        forward.setVisible(isOpen && (chapter < chapters.size() - 1 || spread < sides.size() / 2 - 1));
        for (var tab : tabs) tab.update(isOpen);
        view.setVisible(false);
        for (int side = 0; side < 2; side++) {
            for (var placed : sides.get(2 * spread + side).things) {
                if (!(placed.element() instanceof Pictures.Machine machine)) continue;
                view.setRectangle(Paper.TEXT_WIDTH, machine.height(), pageX(side), top() + Paper.TOP + placed.y());
                machine.shown().accept(view);
                view.setVisible(isOpen);
            }
        }
    }

    private int pageX(int side) {
        return left() + (side == 0 ? Paper.LEFT_PAGE : Paper.RIGHT_PAGE);
    }

    @Override
    public void tick() {
        ticks++;
        if (cover != null) {
            if (opening == 0) cover.tick();
            else if (++opening > OPENING_TICKS || !FlyingLight.hasMovement()) finishOpening();
        }
        if (ticks % TICKS_BETWEEN_WRITING == 0) write();
    }

    private void openCover() {
        if (opening > 0 || !cover.skip()) return;
        opening = 1;
        playTurnSound();
    }

    private void finishOpening() {
        cover = null;
        opening = 0;
        BookInbox.sceneIsOver();
        write();
        triggerImmediateNarration(true);
    }

    private void playTurnSound() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN));
    }

    // Drawing

    private Friendship stage() {
        return LivingBook.stage(player());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int color = isLiving ? BookCover.color(stage()) : SILENT_COVER;
        if (cover == null) {
            Paper.open(graphics, left(), top(), 0, Paper.WIDTH, color);
            return;
        }
        float time = opening == 0 ? 0 : (opening + graphics.deltaTracker().getGameTimeDeltaPartialTick(false)) / OPENING_TICKS;
        float progress = Mth.smoothstep(Math.clamp(time, 0, 1));
        // The closed book lies in the middle. It needs twice the room when it opens.
        int shift = Math.round(-Paper.FOLD / 2F * (1 - progress));
        if (progress > 0) {
            Paper.open(graphics, left() + shift, top(), Paper.FOLD, Paper.WIDTH - Paper.FOLD, color);
            if (progress > 0.5F) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(left() + shift + Paper.FOLD, 0).scale(2 * progress - 1, 1);
                Paper.open(graphics, -Paper.FOLD, top(), 0, Paper.FOLD, color);
                graphics.pose().popMatrix();
            }
        }
        if (progress < 0.5F) {
            cover.draw(graphics, font, book, stage(), left() + shift + Paper.FOLD, top(), 2 * progress);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (cover != null) return;
        for (int side = 0; side < 2; side++) {
            for (var placed : sides.get(2 * spread + side).things) {
                placed.element().draw(graphics, pageX(side), top() + Paper.TOP + placed.y());
            }
        }
        var number = Component.translatable("book.pageIndicator", spread + 1, sides.size() / 2);
        if (sides.size() > 2) {
            graphics.text(font, number, pageX(1) + (Paper.TEXT_WIDTH - font.width(number)) / 2, top() + 182, Paper.PALE_INK, false);
        }
        if (isLiving) drawRemark(graphics);
        under(graphics.mouseX(), graphics.mouseY()).ifPresent(found -> {
            var tooltip = found.element().tooltip(found.x(), found.y());
            if (!tooltip.isEmpty()) graphics.setTooltipForNextFrame(font, tooltip, Optional.empty(), graphics.mouseX(), graphics.mouseY());
        });
    }

    private void drawRemark(GuiGraphicsExtractor graphics) {
        int y = top() + Paper.REMARK_TOP;
        Paper.remarkLine(graphics, pageX(0), y);
        // It would rather look at anything else, but it can't.
        boolean isOnlyPaper = shownSections().stream().anyMatch(section -> section.page() instanceof BookPage.Live live
                && live.subject() == BookPage.Subject.BLANK && section.key().equals("0"));
        BookEye.draw(graphics, book, left() + 14, y + 6, 1, BookCover.color(stage()),
                isOnlyPaper ? pageX(1) + Paper.TEXT_WIDTH / 2 : graphics.mouseX(), isOnlyPaper ? top() + Paper.HEIGHT / 2 : graphics.mouseY());
        remark().ifPresent(text -> {
            var rows = font.split(text, REMARK_WIDTH);
            for (int i = 0; i < rows.size(); i++) {
                graphics.text(font, rows.get(i), left() + REMARK_X, y + 6 + i * (rows.size() > 5 ? Paper.LINE - 1 : Paper.LINE), Paper.PALE_INK, false);
            }
        });
    }

    private Optional<Component> remark() {
        var mood = MoodLevel.of(SpiritItems.spiritOf(book).map(spirit -> spirit.mood()).orElse(0));
        var said = shownSections().stream().map(PageLayout.Section::page).distinct()
                .flatMap(page -> page.remark(mood, stage(), turned).stream()).toList();
        return said.isEmpty() ? Optional.empty()
                : Optional.of(Component.literal(said.get(turned % said.size())).withStyle(ChatFormatting.ITALIC));
    }

    /** @param x where the mouse is on it */
    private record Found(Element element, double x, double y) {}

    private Optional<Found> under(double mouseX, double mouseY) {
        for (int side = 0; side < 2; side++) {
            double x = mouseX - pageX(side);
            if (x < 0 || x >= Paper.TEXT_WIDTH) continue;
            for (var placed : sides.get(2 * spread + side).things) {
                double y = mouseY - top() - Paper.TOP - placed.y();
                if (y >= 0 && y < placed.element().height()) return Optional.of(new Found(placed.element(), x, y));
            }
        }
        return Optional.empty();
    }

    @Override
    public Component getNarrationMessage() {
        var text = Component.empty();
        if (cover != null) {
            return text.append(book.getHoverName()).append(": ").append(BookInbox.scene().orElse(""));
        }
        if (!chapters.isEmpty()) text.append(chapters.get(chapter).chapter().title());
        for (int side = 2 * spread; side < 2 * spread + 2; side++) {
            for (var placed : sides.get(side).things) {
                var spoken = placed.element().spoken();
                if (spoken != null) text.append(". ").append(spoken);
            }
        }
        if (isLiving) remark().ifPresent(remark -> text.append(". ").append(book.getHoverName()).append(": ").append(remark));
        return text;
    }

    // Keys and mouse

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (NotebookKey.matches(event)) {
            onClose();
            return true;
        }
        if (cover != null) {
            if (!event.isLeft() && !event.isRight() && !event.isSelection()) return super.keyPressed(event);
            openCover();
            return true;
        }
        if (event.isLeft() || event.isRight()) {
            turnWithSound(event.isLeft() ? -1 : 1);
            return true;
        }
        return super.keyPressed(event);
    }

    private void turnWithSound(int by) {
        int chapterBefore = chapter;
        int spreadBefore = spread;
        turn(by);
        if (chapter != chapterBefore || spread != spreadBefore) playTurnSound();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (cover != null) {
            openCover();
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        var link = under(event.x(), event.y()).map(found -> found.element().linkAt(found.x(), found.y()));
        if (link.isEmpty()) return false;
        playTurnSound();
        follow(link.get());
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0 || cover != null) return false;
        turnWithSound(scrollY > 0 ? -1 : 1);
        return true;
    }

    @Override
    public void removed() {
        if (isLiving) send(false, false);
    }

    /** A ritual goes on while the player reads about it. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    private final class TurnButton extends AbstractButton {
        private final boolean isForward;

        TurnButton(int x, boolean isForward) {
            super(x, BookScreen.this.top() + 180, Paper.TURN_WIDTH, Paper.TURN_HEIGHT,
                    Component.translatable(isForward ? "book.page_button.next" : "book.page_button.previous"));
            this.isForward = isForward;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            turn(isForward ? 1 : -1);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            Paper.turnArrow(graphics, getX(), getY(), isForward, isHighlighted() ? Paper.INK : Paper.PALE_INK);
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            playTurnSound();
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** A piece of cloth that sticks out of the book above. */
    private final class Tab extends AbstractButton {
        private static final int WIDTH = 24;
        private static final int SPACE = 26;
        private static final int HIDDEN = 2;

        private final int number;
        private final int color;
        private final ItemStack icon;
        private boolean wasOpen = true;

        /** @param place how many bookmarks are left of it */
        Tab(int number, int place) {
            super(left() + 14 + place * Math.min(SPACE, (Paper.WIDTH - 28 - WIDTH) / Math.max(1, chapters.size() - 1)), top() - Paper.TABS,
                    WIDTH, Paper.TABS, Component.literal(chapters.get(number).chapter().title()));
            this.number = number;
            color = TAB_COLORS[place % TAB_COLORS.length];
            icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(chapters.get(number).chapter().icon())));
        }

        private BookIndex.Shown shown() {
            return chapters.get(number);
        }

        void update(boolean isBookOpen) {
            visible = isBookOpen && number < chapters.size();
            if (!visible) return;
            var chapter = shown().chapter();
            wasOpen = shown().open();
            setTooltip(Tooltip.create(wasOpen ? Component.literal(chapter.title())
                    : Pages.unreadable(chapter.title()).copy().append(Component.literal("\n" + chapter.hint())
                            .withStyle(style -> style.withFont(FontDescription.DEFAULT).withColor(ChatFormatting.WHITE)))));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            goTo(number);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            boolean isHere = number == chapter;
            int y = getY() + (isHere ? 0 : isHovered() ? 1 : HIDDEN);
            Paper.tab(graphics, getX(), y, top() + (isHere ? 4 : 1) - y, isHere, wasOpen ? color : LOCKED_TAB);
            graphics.item(icon, getX() + 4, y + 2);
            if (!wasOpen) graphics.fill(getX() + 1, y + 1, getX() + WIDTH - 1, top(), 0xB0887F70);
            boolean isNew = wasOpen && !player().getData(ModAttachments.BOOK_PROGRESS).read().contains(shown().chapter().id());
            if (isNew) Paper.newsDot(graphics, getX() + WIDTH - 5, y - 1);
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            playTurnSound();
        }

        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
