package io.github.halty323.tsukumogami.client.book;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.client.MachinePicture;
import io.github.halty323.tsukumogami.core.Album;
import io.github.halty323.tsukumogami.core.BookIndex;
import io.github.halty323.tsukumogami.core.BookPage;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.core.RuinWay;
import io.github.halty323.tsukumogami.core.Writing;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.notes.Checklist;
import io.github.halty323.tsukumogami.game.notes.MachineList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

/** Writes the sections of one chapter, as this player sees them right now. */
final class Pages {
    static final String SPIRIT = "spirit/";
    static final String RITUAL = "ritual/";
    static final String MACHINE = "machine/";
    static final String WRITING = "writing/";
    /** The chapter to which pages from the ruins fly. */
    static final String FOUND_WRITINGS = "tsukumogami:found_writings";
    private static final FontDescription UNREADABLE = new FontDescription.Resource(Identifier.withDefaultNamespace("alt"));
    /** Machines need some room above the text of a short page. */
    private static final int HEADER = 30;

    private final Font font;
    private final LocalPlayer player;
    private final int leftHeight;
    private final boolean isLiving;
    private final List<PageLayout.Section> sections = new ArrayList<>();

    private Pages(Font font, LocalPlayer player, int leftHeight, boolean isLiving) {
        this.font = font;
        this.player = player;
        this.leftHeight = leftHeight;
        this.isLiving = isLiving;
    }

    static List<PageLayout.Side> write(BookIndex.Shown shown, Font font, LocalPlayer player, int leftHeight, boolean isLiving) {
        var pages = new Pages(font, player, leftHeight, isLiving);
        if (!shown.open()) pages.addLocked(shown);
        for (int i = 0; i < shown.pages().size(); i++) pages.add(String.valueOf(i), shown.pages().get(i));
        return PageLayout.of(pages.sections, leftHeight);
    }

    /** Whether this section says what to do for a ritual. */
    static boolean isAboutRitual(PageLayout.Section section) {
        return section.key().startsWith(RITUAL);
    }

    private void section(String key, BookPage page, PageLayout.Start start, Writer writer) {
        sections.add(new PageLayout.Section(key, page, start, writer.elements()));
    }

    private void addLocked(BookIndex.Shown shown) {
        var writer = new Writer(font);
        writer.space(30);
        writer.title(Component.literal(shown.chapter().title()).withStyle(style -> style.withFont(UNREADABLE)));
        writer.space(6);
        writer.text(Component.translatable("tsukumogami.book.locked"), Paper.PALE_INK);
        writer.paragraphs(shown.chapter().hint());
        section("locked", new BookPage.Live(BookPage.Subject.BLANK, List.of()), PageLayout.Start.ON_THE_LEFT, writer);
    }

    private void add(String key, BookPage page) {
        var writer = new Writer(font);
        switch (page) {
            case BookPage.Text text -> {
                if (text.needs().filter(needed -> !player.getData(ModAttachments.KNOWLEDGE).contains(needed)).isPresent()) return;
                text.title().ifPresent(title -> writer.title(Component.literal(title)));
                writer.paragraphs(text.text());
                text.picture().ifPresent(picture -> writer.add(new Pictures.Drawing(Tsukumogami.id("textures/gui/book/" + picture + ".png"),
                        text.title().orElse(picture))));
            }
            case BookPage.Recipes about -> {
                writer.paragraphs(about.text());
                for (var id : about.recipes()) {
                    BookInbox.recipe(id).map(display -> Pictures.Recipe.of(font, display, id.equals(about.recipes().getLast()))).ifPresent(writer::add);
                }
                if (about.recipes().size() > 1) {
                    section(key, page, PageLayout.Start.ON_THE_LEFT, writer);
                    return;
                }
            }
            case BookPage.Machine machine -> {
                writer.title(MachinePicture.nameOf(machine.machine()));
                addMachine(writer, new Pictures.Machine(view -> view.show(machine.machine()), leftHeight - HEADER), MachineList.of(player, machine.machine()));
                writer.paragraphs(machine.text());
                section(key, page, PageLayout.Start.ON_THE_LEFT, writer);
                return;
            }
            case BookPage.Live live -> {
                if (addLive(key, live, writer)) return;
            }
        }
        section(key, page, PageLayout.Start.ANYWHERE, writer);
    }

    /** @return whether it has added all sections itself */
    private boolean addLive(String key, BookPage.Live page, Writer writer) {
        switch (page.subject()) {
            case COMPASS -> {
                writer.title(Component.translatable("tsukumogami.book.compass"));
                addWay(writer);
            }
            case SPIRITS -> {
                addSpirits(key, page, writer);
                return true;
            }
            case PAIRS -> Pairs.addPairs(writer, player);
            case DUETS -> Pairs.addDuets(writer, player);
            case RITUALS -> addLinks(writer, "tsukumogami.book.rituals", RITUAL);
            case MACHINES -> addLinks(writer, "tsukumogami.book.machines", MACHINE);
            case WRITINGS -> {
                var known = BookInbox.writings().known(player.getData(ModAttachments.WRITINGS));
                for (var writing : known) addWriting(writing, page);
                if (!known.isEmpty()) return true;
                writer.text(Component.translatable("tsukumogami.book.writings.none"), Paper.INK);
            }
            case BLANK -> {
                int visits = player.getData(ModAttachments.KAKURIYO).count();
                if (visits == 0) return false;
                writer.add(new Pictures.Drawing(Tsukumogami.id("textures/gui/book/the_gate.png"), Component.translatable("tsukumogami.book.gate").getString()));
                writer.add(new Pictures.Tally(visits));
            }
        }
        return false;
    }

    /** Only the player's own game knows where they stand right now, so the page is always up to date. */
    private void addWay(Writer writer) {
        boolean underTheSky = player.level().dimension() == Level.OVERWORLD;
        var way = player.getData(ModAttachments.RUIN_WAY).ruin().filter(ruin -> underTheSky)
                .map(ruin -> RuinWay.Direction.of(player.getX(), player.getZ(), ruin));
        // Only a living book smells farms.
        var noWay = !underTheSky ? "elsewhere" : isLiving ? "none" : "silent";
        writer.add(new Pictures.Compass(way.map(RuinWay.Direction::degrees).orElse(null)));
        writer.text(way.<Component>map(direction -> direction.isNear() ? Component.translatable("tsukumogami.book.compass.near")
                        : Component.translatable("tsukumogami.book.compass.way",
                                Component.translatable("tsukumogami.book.compass." + direction.name()), direction.roundedBlocks()))
                .orElseGet(() -> Component.translatable("tsukumogami.book.compass." + noWay)), Paper.INK);
    }

    private void addWriting(Writing writing, BookPage.Live page) {
        var writer = new Writer(font);
        writer.text(Component.translatable("tsukumogami.writing." + writing.kind().name().toLowerCase(Locale.ROOT)), Paper.PALE_INK);
        writer.title(Component.literal(writing.title()));
        writing.picture().ifPresent(picture -> writer.add(new Pictures.Drawing(Tsukumogami.id("textures/gui/writing/" + picture + ".png"), writing.title())));
        writer.paragraphs(writing.text());
        section(WRITING + writing.id(), page, PageLayout.Start.ON_A_NEW_PAGE, writer);
    }

    private List<Page> notes() {
        return player.getData(ModAttachments.NOTES).pages();
    }

    private void addLinks(Writer writer, String title, String kind) {
        writer.title(Component.translatable(title));
        if (notes().isEmpty()) writer.text(Component.translatable(title + ".none"), Paper.INK);
        for (var page : notes()) {
            writer.link(nameOf(page), kind + page.spirit());
            if (kind.equals(RITUAL)) {
                var steps = Checklist.of(player, page);
                writer.text(Component.translatable("tsukumogami.book.steps", aboutGrowth(page),
                        steps.stream().filter(Checklist.Step::done).count(), steps.size()), Paper.PALE_INK);
            } else {
                writer.text(Component.translatable(title + (page.machineKnown() ? ".known" : ".unknown")), Paper.PALE_INK);
            }
        }
    }

    private void addSpirits(String key, BookPage.Live page, Writer family) {
        var album = player.getData(ModAttachments.ALBUM);
        Portraits.addBook(family, player);
        family.title(Component.translatable("tsukumogami.book.family"));
        if (album.portraits().isEmpty()) family.text(Component.translatable("tsukumogami.book.family.none"), Paper.INK);
        for (int i = 0; i < album.portraits().size(); i += Portraits.Row.COLUMNS) {
            var row = album.portraits().subList(i, Math.min(i + Portraits.Row.COLUMNS, album.portraits().size()));
            family.add(new Portraits.Row(row.stream().map(portrait -> new Portraits.Face(portrait, player, isImproved(album, portrait))).toList()));
        }
        section(key, page, PageLayout.Start.ON_THE_LEFT, family);

        var written = new HashSet<UUID>();
        for (var portrait : album.portraits()) {
            var spirit = portrait.spirit();
            var writer = new Writer(font);
            Portraits.add(writer, new Portraits.Face(portrait, player, isImproved(album, portrait)));
            section(SPIRIT + spirit.id(), page, PageLayout.Start.ON_A_NEW_PAGE, writer);
            notes().stream().filter(note -> note.spirit().equals(spirit.id())).forEach(note -> addGear(note, page));
            written.add(spirit.id());
        }
        notes().stream().filter(note -> !written.contains(note.spirit())).forEach(note -> addGear(note, page));
    }

    private static boolean isImproved(Album album, Album.Portrait portrait) {
        return album.moustache().filter(portrait.spirit().id()::equals).isPresent();
    }

    /** What the gear of a spirit asks for next, and its machine. */
    private void addGear(Page note, BookPage.Live page) {
        var ritual = new Writer(font);
        ritual.title(nameOf(note));
        ritual.text(aboutGrowth(note), Paper.PALE_INK);
        for (var step : Checklist.of(player, note)) ritual.step(step);
        section(RITUAL + note.spirit(), page, PageLayout.Start.ON_A_NEW_PAGE, ritual);

        var machine = new Writer(font);
        machine.title(nameOf(note));
        machine.text(Component.translatable("tsukumogami.notes.machine"), Paper.PALE_INK);
        if (note.machineKnown()) {
            addMachine(machine, new Pictures.Machine(view -> view.show(note.spirit()), leftHeight - HEADER), MachineList.of(player, note.spirit()));
            machine.text(Component.translatable("tsukumogami.notes.machine.build"), Paper.INK);
        } else {
            for (var step : Checklist.ofDream(player, note)) machine.step(step);
        }
        section(MACHINE + note.spirit(), page, note.machineKnown() ? PageLayout.Start.ON_THE_LEFT : PageLayout.Start.ON_A_NEW_PAGE, machine);
    }

    private void addMachine(Writer writer, Pictures.Machine picture, List<MachineList.Entry> blocks) {
        writer.add(picture);
        writer.title(Component.translatable("tsukumogami.book.machine.blocks"));
        writer.add(new Pictures.Blocks(font, blocks));
        writer.space(Writer.GAP);
    }

    static Component nameOf(Page page) {
        return Component.translatable("tsukumogami.notes.gear", page.spiritName(),
                Component.translatable(GearItems.of(page.body()).getDescriptionId()));
    }

    private static Component aboutGrowth(Page page) {
        return page.ritual().<Component>map(ritual -> Component.translatable("tsukumogami.notes.next_ritual",
                        Component.translatable("tsukumogami.rarity." + switch (ritual) {
                            case Ritual.Thanks thanks -> "uncommon";
                            case Ritual.Waterfall waterfall -> "rare";
                            case Ritual.Remembered remembered -> "epic";
                            case Ritual.Tales tales -> "legendary";
                        })))
                .orElseGet(() -> Component.translatable("tsukumogami.notes.growth"));
    }

    /** What stands on a bookmark that can't be opened yet. */
    static Component unreadable(String title) {
        return Component.literal(title).withStyle(style -> style.withFont(UNREADABLE).applyFormat(ChatFormatting.GRAY));
    }
}
