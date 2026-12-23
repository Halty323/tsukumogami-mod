package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Action;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.Part;
import io.github.halty323.tsukumogami.core.machine.Parts;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.machine.EmaMenu;
import io.github.halty323.tsukumogami.game.machine.Rows;
import io.github.halty323.tsukumogami.game.machine.SentenceText;
import io.github.halty323.tsukumogami.game.net.PlaqueNews;
import io.github.halty323.tsukumogami.game.net.SaveSentence;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Three dropdowns: do what, with what, and when. They are filled from {@link Parts}, so that a new part needs no change here. Below them
 * stands the whole sentence in plain words. Every change is saved at once.
 */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
public final class EmaScreen extends AbstractContainerScreen<EmaMenu> {
    private static final Identifier PICTURE = Tsukumogami.id("textures/gui/ema.png");
    private static final String KEY = "tsukumogami.plaque.";
    private static final int WIDTH = 222;
    private static final int HEIGHT = 234;
    private static final int LABEL_X = 8;
    private static final int FIELD_X = 44;
    private static final int FIELD_WIDTH = 170;
    private static final int ROW = 15;
    private static final int DO_Y = 17;
    private static final int WITH_Y = DO_Y + ROW;
    private static final int ITEMS_Y = WITH_Y + ROW;
    private static final int WHEN_Y = ITEMS_Y + 19;
    /** Right of a condition: a number, and a button that removes it. */
    private static final int NUMBER_WIDTH = 34;
    /** Right of an action, such as how far it reaches. */
    private static final int EXTRA_WIDTH = 48;
    private static final int REMOVE_WIDTH = 12;
    private static final int GAP = 3;
    private static final int SLOT = 18;
    private static final int TEXT_X = 11;
    private static final int TEXT_Y = 114;
    private static final int TEXT_WIDTH = 200;
    private static final int LINE = 8;
    private static final int MOST_LINES = 4;
    private static final int LABEL = 0xFF404040;
    private static final int INK = 0xFF3A2A20;
    private static final int RED = 0xFFA02018;
    private static final int NUMBER_COLOR = 0xFFFFFFFF;
    private static final int WRONG_NUMBER_COLOR = 0xFFFF6050;
    private static final int SLOT_COLOR = 0xFF8B8B8B;
    private static final int LIT_SLOT_COLOR = 0xFFB0A898;
    private static final int TICKS_BEFORE_LISTENING = 20;
    /** The paper beside the plaque, which only hangs there when there is something to say. */
    private static final int PAPER_WIDTH = 124;
    private static final int LEAST_PAPER_WIDTH = 72;
    private static final int PAPER_EDGE = 5;
    private static final int PAPER_LINE = 9;
    private static final int PAPER = 0xFFF2E8D0;
    private static final int PAPER_BORDER = 0xFF8A7458;

    private Sentence sentence;
    private final List<Dropdown<?>> dropdowns = new ArrayList<>();
    /** So that what somebody else writes doesn't overwrite what this player has just chosen. */
    private int ticksSinceChange = TICKS_BEFORE_LISTENING;

    EmaScreen(EmaMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        sentence = menu.plaque().sentence().or(() -> Sentence.usual(menu.about().where())).orElseGet(() ->
                new Sentence(Parts.actions().getFirst(), Target.EVERYTHING, List.of(new Condition.Always())));
    }

    @SubscribeEvent
    static void receiveNews(RegisterClientPayloadHandlersEvent event) {
        event.register(PlaqueNews.TYPE, (news, context) -> {
            if (context.player().containerMenu instanceof EmaMenu open && open.containerId == news.menu()) open.receive(news.lines());
        });
    }

    // Changing

    private void change(Sentence changed) {
        write(changed);
        rebuildWidgets();
    }

    /** Without building everything anew, so that the player can go on typing. */
    private void write(Sentence changed) {
        sentence = changed;
        ticksSinceChange = 0;
        ClientPacketDistributor.sendToServer(new SaveSentence(menu.containerId, sentence));
    }

    private void change(Action action) {
        var targets = Parts.targetsFor(action);
        var target = targets.stream().anyMatch(one -> one.id().equals(sentence.target().id())) ? sentence.target() : targets.getFirst();
        change(new Sentence(withKnownWords(action), withKnownWords(target), sentence.conditions()));
    }

    /** A new part can name something that isn't on the list of this player, such as a monster that they have never met. */
    private <P extends Part<P>> P withKnownWords(P part) {
        return part.with(part.fields().stream().map(field -> {
            if (!(field instanceof Field.Choice choice)) return field;
            var words = menu.about().lists().getOrDefault(choice.list(), List.of());
            return words.isEmpty() || words.contains(choice.chosen()) ? choice : new Field.Choice(choice.list(), words.getFirst());
        }).toList());
    }

    /** The items stay when only the word before them changes. */
    private void change(Target target) {
        boolean sameFields = target.fields().size() == sentence.target().fields().size() && IntStream.range(0, target.fields().size())
                .allMatch(i -> isSameKind(target.fields().get(i), sentence.target().fields().get(i)));
        change(new Sentence(sentence.action(), sameFields ? target.with(sentence.target().fields()) : withKnownWords(target), sentence.conditions()));
    }

    private static boolean isSameKind(Field one, Field other) {
        return switch (one) {
            case Field.Number number -> other instanceof Field.Number;
            case Field.Choice choice -> other instanceof Field.Choice another && choice.list().equals(another.list());
            case Field.Items items -> other instanceof Field.Items others && items.row() == others.row();
        };
    }

    private void change(List<Condition> conditions) {
        change(new Sentence(sentence.action(), sentence.target(), List.copyOf(conditions)));
    }

    private List<Condition> with(int index, @Nullable Condition condition) {
        var conditions = new ArrayList<>(sentence.conditions());
        if (condition == null) conditions.remove(index);
        else if (index == conditions.size()) conditions.add(condition);
        else conditions.set(index, condition);
        return conditions;
    }

    private static <P extends Part<P>> P with(P part, int index, Field field) {
        var fields = new ArrayList<>(part.fields());
        fields.set(index, field);
        return part.with(List.copyOf(fields));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (++ticksSinceChange < TICKS_BEFORE_LISTENING || dropdowns.stream().anyMatch(Dropdown::isOpen)) return;
        menu.plaque().sentence().filter(written -> !written.equals(sentence)).ifPresent(written -> {
            sentence = written;
            rebuildWidgets();
        });
    }

    // The fields

    @Override
    protected void init() {
        super.init();
        dropdowns.clear();
        var where = menu.about().where();
        var actions = Parts.actions().stream().filter(action -> action.fits(where) || action.id().equals(sentence.action().id()))
                .sorted(Comparator.comparing(action -> missing(action).isPresent())).toList();
        var extras = sentence.action().fields();
        int doWidth = FIELD_WIDTH - extras.size() * (EXTRA_WIDTH + GAP);
        for (int i = 0; i < extras.size(); i++) {
            int index = i;
            addField(extras.get(i), FIELD_X + doWidth + GAP + i * (EXTRA_WIDTH + GAP), DO_Y, EXTRA_WIDTH, field ->
                    new Sentence(with(sentence.action(), index, field), sentence.target(), sentence.conditions()));
        }
        add(FIELD_X, DO_Y, doWidth, "do", actions.stream().map(action -> new Dropdown.Option<>(action, name("action", action),
                Optional.of(explanation("action", action)), missing(action), Optional.of(picture(action)))).toList(), indexOf(actions, sentence.action()),
                this::change);
        var targets = Parts.targetsFor(sentence.action());
        add(FIELD_X, WITH_Y, FIELD_WIDTH, "with", options("target", targets), indexOf(targets, sentence.target()), this::change);
        var fields = sentence.target().fields();
        for (int i = 0; i < fields.size(); i++) {
            int index = i;
            int width = FIELD_WIDTH / fields.size();
            addField(fields.get(i), FIELD_X + i * width, ITEMS_Y, width, field ->
                    new Sentence(sentence.action(), with(sentence.target(), index, field), sentence.conditions()));
        }
        for (int i = 0; i < sentence.conditions().size(); i++) addCondition(i);
        int count = sentence.conditions().size();
        if (count < Sentence.MOST_CONDITIONS) {
            addRenderableWidget(Button.builder(Component.translatable(KEY + "add_condition"), button -> change(with(count, Parts.conditions().get(1))))
                    .bounds(leftPos + FIELD_X, topPos + WHEN_Y + count * ROW, 50, Dropdown.HEIGHT).build());
        }
    }

    private void addCondition(int index) {
        var condition = sentence.conditions().get(index);
        int y = WHEN_Y + index * ROW;
        boolean canBeRemoved = sentence.conditions().size() > 1;
        int numbers = condition.fields().size() * (NUMBER_WIDTH + GAP);
        int width = FIELD_WIDTH - numbers - (canBeRemoved ? REMOVE_WIDTH + GAP : 0);
        this.<Condition>add(FIELD_X, y, width, "when", options("condition", Parts.conditions()), indexOf(Parts.conditions(), condition),
                chosen -> change(with(index, chosen)));
        for (int i = 0; i < condition.fields().size(); i++) {
            int field = i;
            addField(condition.fields().get(i), FIELD_X + width + GAP + i * (NUMBER_WIDTH + GAP), y, NUMBER_WIDTH, changed ->
                    new Sentence(sentence.action(), sentence.target(), with(index, with(sentence.conditions().get(index), field, changed))));
        }
        if (!canBeRemoved) return;
        addRenderableWidget(Button.builder(Component.literal("×"), button -> change(with(index, null)))
                .bounds(leftPos + FIELD_X + FIELD_WIDTH - REMOVE_WIDTH, topPos + y, REMOVE_WIDTH, Dropdown.HEIGHT)
                .tooltip(Tooltip.create(Component.translatable(KEY + "remove_condition"))).build());
    }

    private interface Change {
        Sentence to(Field field);
    }

    /** Items have their own place, see {@link #extractItems}. */
    private void addField(Field field, int x, int y, int width, Change change) {
        switch (field) {
            case Field.Items items -> {}
            case Field.Choice choice -> {
                var words = menu.about().lists().getOrDefault(choice.list(), List.of(choice.chosen()));
                var options = words.stream().map(word -> new Dropdown.Option<>(word, word(choice.list(), word))).toList();
                add(x, y, width, "with", options, Math.max(0, words.indexOf(choice.chosen())),
                        word -> change(change.to(new Field.Choice(choice.list(), word))));
            }
            case Field.Number number -> {
                var box = new EditBox(font, leftPos + x, topPos + y, width, Dropdown.HEIGHT, Component.translatable(KEY + "number"));
                box.setMaxLength(String.valueOf(Field.Number.MOST).length());
                box.setValue(String.valueOf(number.number()));
                box.setResponder(text -> {
                    var typed = numberIn(text);
                    box.setTextColor(typed.isPresent() ? NUMBER_COLOR : WRONG_NUMBER_COLOR);
                    typed.map(change::to).filter(changed -> !changed.equals(sentence)).ifPresent(this::write);
                });
                addRenderableWidget(box);
            }
        }
    }

    /** Some words have a shorter name for the list. */
    private static Component word(String list, String word) {
        var shortName = KEY + list + "." + word;
        return Language.getInstance().has(shortName) ? Component.translatable(shortName) : capitalized(SentenceText.choice(list, word));
    }

    private static Optional<Field> numberIn(String text) {
        if (text.isEmpty() || !text.chars().allMatch(letter -> letter >= '0' && letter <= '9')) return Optional.empty();
        return Optional.<Field>of(new Field.Number(Integer.parseInt(text))).filter(Field::isAllowed);
    }

    private <T> void add(int x, int y, int width, String label, List<Dropdown.Option<T>> options, int chosen, Consumer<T> choose) {
        dropdowns.add(addRenderableWidget(new Dropdown<>(font, leftPos + x, topPos + y, width, Component.translatable(KEY + label), options, chosen, choose)));
    }

    private static <P extends Part<?>> List<Dropdown.Option<P>> options(String list, List<P> parts) {
        return parts.stream().map(part -> new Dropdown.Option<>(part, name(list, part), Optional.of(explanation(list, part)), Optional.empty(),
                Optional.empty())).toList();
    }

    private static int indexOf(List<? extends Part<?>> parts, Part<?> part) {
        return IntStream.range(0, parts.size()).filter(i -> parts.get(i).id().equals(part.id())).findFirst().orElse(0);
    }

    private static Component name(String list, Part<?> part) {
        return Component.translatable(KEY + list + "." + part.id());
    }

    private static Component explanation(String list, Part<?> part) {
        return Component.translatable(KEY + list + "." + part.id() + ".explained");
    }

    /** The picture of an action, here and on the plaque itself. */
    static Identifier picture(Action action) {
        return Tsukumogami.id("plaque/" + action.id());
    }

    private static Component capitalized(Component word) {
        var text = word.getString();
        return text.isEmpty() ? word : Component.literal(text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1));
    }

    /** The spirit that this action needs, if it isn't here. */
    private Optional<Component> missing(Action action) {
        return action.needs().filter(kind -> !menu.about().spirits().contains(kind)).map(EmaScreen::needs);
    }

    static Component needs(SpiritKind kind) {
        return Component.translatable(KEY + "needs." + Codecs.lowerCase(kind));
    }

    static Component problem(Problem problem, Sentence sentence) {
        return problem == Problem.WRONG_SPIRIT && sentence.action().needs().isPresent() ? needs(sentence.action().needs().get())
                : Component.translatable("tsukumogami.problem." + problem.id());
    }

    // The items

    /** The row of items, if this sentence has one. */
    private Optional<Field.Items> items() {
        return sentence.target().fields().stream().filter(Field.Items.class::isInstance).map(Field.Items.class::cast).findFirst();
    }

    private void changeItems(List<String> ids) {
        var fields = sentence.target().fields().stream()
                .<Field>map(field -> field instanceof Field.Items items ? new Field.Items(items.row(), ids) : field).toList();
        change(new Sentence(sentence.action(), sentence.target().with(fields), sentence.conditions()));
    }

    /** @return whether it belongs here and there was room for it, or it was there already */
    public boolean addItem(ItemStack stack) {
        var items = items();
        if (items.isEmpty() || stack.isEmpty() || !Rows.fits(items.get().row(), stack.getItem())) return false;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        var ids = items.get().ids();
        if (ids.contains(id)) return true;
        int most = items.get().row().most();
        if (ids.size() >= most && most > 1) return false;
        changeItems(most == 1 ? List.of(id) : Stream.concat(ids.stream(), Stream.of(id)).toList());
        return true;
    }

    /** Where things can be dropped from the outside, such as from a list of recipes. Empty if this sentence has no items. */
    public Optional<Rect2i> itemsArea() {
        return items().map(items -> new Rect2i(leftPos + FIELD_X, topPos + ITEMS_Y, items.row().most() * SLOT, SLOT));
    }

    private int itemAt(double x, double y) {
        double column = (x - leftPos - FIELD_X) / SLOT;
        int slots = items().map(items -> items.row().most()).orElse(0);
        boolean isInside = y >= topPos + ITEMS_Y && y < topPos + ITEMS_Y + SLOT && column >= 0 && column < slots;
        return isInside ? (int) column : -1;
    }

    private void clickItem(int slot) {
        if (!menu.getCarried().isEmpty()) {
            addItem(menu.getCarried());
            return;
        }
        var ids = new ArrayList<>(items().orElseThrow().ids());
        if (slot >= ids.size()) return;
        ids.remove(slot);
        changeItems(ids);
    }

    private static Item item(String id) {
        return Optional.ofNullable(Identifier.tryParse(id)).map(BuiltInRegistries.ITEM::getValue).orElseThrow();
    }

    // Clicks and keys

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (var dropdown : dropdowns) {
            if (!dropdown.isOpen()) continue;
            dropdown.clickList(event);
            return true;
        }
        int slot = itemAt(event.x(), event.y());
        if (slot >= 0) {
            clickItem(slot);
            return true;
        }
        if (getFocused() instanceof EditBox box && !box.isMouseOver(event.x(), event.y())) setFocused(null);
        return super.mouseClicked(event, doubleClick);
    }

    /** Shift and a click writes an item down instead of moving it. */
    @Override
    protected void slotClicked(@Nullable SlotWidget widget, int slot, int button, ContainerInput input) {
        if (input == ContainerInput.QUICK_MOVE && widget != null && items().isPresent() && addItem(widget.slot().getItem())) return;
        super.slotClicked(widget, slot, button, input);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        for (var dropdown : dropdowns) {
            if (!dropdown.isOpen()) continue;
            dropdown.scrollList(scrollY);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (var dropdown : dropdowns) {
            if (dropdown.isOpen()) return dropdown.pressInList(event) || super.keyPressed(event);
        }
        // Otherwise a key that types something would close the menu.
        if (getFocused() instanceof EditBox box && !event.isEscape()) return box.keyPressed(event) || box.canConsumeInput() || super.keyPressed(event);
        return super.keyPressed(event);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, PICTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, BookMachineScreen.PICTURE, BookMachineScreen.PICTURE);
        paper().ifPresent(paper -> extractPaper(graphics, paper));
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, titleLabelX, titleLabelY, LABEL, false);
        label(graphics, "do", DO_Y);
        label(graphics, "with", WITH_Y);
        label(graphics, "when", WHEN_Y);
        items().ifPresent(items -> extractItems(graphics, items));
        extractSentence(graphics);
    }

    private void label(GuiGraphicsExtractor graphics, String label, int y) {
        graphics.text(font, Component.translatable(KEY + label), LABEL_X, y + 3, LABEL, false);
    }

    private void extractItems(GuiGraphicsExtractor graphics, Field.Items items) {
        var ids = items.ids();
        int pointed = dropdowns.stream().anyMatch(Dropdown::isOpen) ? -1 : itemAt(graphics.mouseX(), graphics.mouseY());
        for (int i = 0; i < items.row().most(); i++) {
            int x = FIELD_X + i * SLOT;
            graphics.fill(x, ITEMS_Y, x + SLOT, ITEMS_Y + SLOT, 0xFF373737);
            graphics.fill(x + 1, ITEMS_Y + 1, x + SLOT, ITEMS_Y + SLOT, 0xFFFFFFFF);
            graphics.fill(x + 1, ITEMS_Y + 1, x + SLOT - 1, ITEMS_Y + SLOT - 1, i == pointed ? LIT_SLOT_COLOR : SLOT_COLOR);
            if (i < ids.size()) graphics.fakeItem(item(ids.get(i)).getDefaultInstance(), x + 1, ITEMS_Y + 1);
        }
        if (pointed < 0) return;
        var lines = new ArrayList<Component>();
        if (pointed < ids.size()) {
            lines.add(item(ids.get(pointed)).getDefaultInstance().getHoverName());
            lines.add(Component.translatable(KEY + "items.remove").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable(KEY + "items." + items.row().name().toLowerCase(Locale.ROOT)));
        }
        graphics.setTooltipForNextFrame(font, lines.stream().flatMap(line -> font.split(line, 180).stream()).toList(), graphics.mouseX(), graphics.mouseY());
    }

    /** In red, together with the reason, when it can't work like this. */
    private void extractSentence(GuiGraphicsExtractor graphics) {
        var problem = menu.problem().map(one -> problem(one, sentence));
        var text = SentenceText.of(sentence);
        var lines = font.getSplitter().splitLines(text, TEXT_WIDTH, Style.EMPTY);
        var reason = problem.map(one -> font.getSplitter().splitLines(one, TEXT_WIDTH, Style.EMPTY)).orElse(List.of());
        int room = Math.max(1, MOST_LINES - reason.size());
        boolean isCut = lines.size() > room;
        int y = TEXT_Y;
        for (int i = 0; i < Math.min(room, lines.size()); i++) {
            FormattedText line = isCut && i == room - 1 ? FormattedText.composite(lines.get(i), FormattedText.of(" …")) : lines.get(i);
            graphics.text(font, Language.getInstance().getVisualOrder(line), TEXT_X, y, problem.isPresent() ? RED : INK, false);
            y += LINE;
        }
        for (var line : reason) {
            graphics.text(font, Language.getInstance().getVisualOrder(line), TEXT_X, y, INK, false);
            y += LINE;
        }
        var more = new ArrayList<Component>();
        if (isCut) more.add(text);
        if (paper().isEmpty()) more.addAll(menu.news());
        if (!more.isEmpty() && isHovering(TEXT_X, TEXT_Y, TEXT_WIDTH, MOST_LINES * LINE, graphics.mouseX(), graphics.mouseY())) {
            graphics.setTooltipForNextFrame(font, more.stream().flatMap(line -> font.split(line, TEXT_WIDTH).stream()).toList(), graphics.mouseX(), graphics.mouseY());
        }
    }

    // The paper beside it

    private int paperWidth() {
        return Math.min(PAPER_WIDTH, leftPos - 6);
    }

    private List<FormattedCharSequence> paperLines() {
        return menu.news().stream().flatMap(line -> font.split(line, paperWidth() - 2 * PAPER_EDGE).stream()).toList();
    }

    /** Where the paper hangs, if there is one. In small windows, the text of the sentence shows it instead. */
    public Optional<Rect2i> paper() {
        if (menu.news().isEmpty() || paperWidth() < LEAST_PAPER_WIDTH) return Optional.empty();
        int height = paperLines().size() * PAPER_LINE + 2 * PAPER_EDGE;
        return Optional.of(new Rect2i(leftPos - 3 - paperWidth(), Math.clamp(topPos + 14, 0, Math.max(0, this.height - height)), paperWidth(), height));
    }

    private void extractPaper(GuiGraphicsExtractor graphics, Rect2i paper) {
        int right = paper.getX() + paper.getWidth();
        int bottom = paper.getY() + paper.getHeight();
        graphics.fill(paper.getX(), paper.getY(), right, bottom, PAPER_BORDER);
        graphics.fill(paper.getX() + 1, paper.getY() + 1, right - 1, bottom - 1, PAPER);
        int y = paper.getY() + PAPER_EDGE;
        for (var line : paperLines()) {
            graphics.text(font, line, paper.getX() + PAPER_EDGE, y, INK, false);
            y += PAPER_LINE;
        }
    }

    /** The open list lies above everything else, also above the inventory. */
    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        super.extractContents(graphics);
        dropdowns.stream().filter(Dropdown::isOpen).findFirst().ifPresent(dropdown -> dropdown.extractList(graphics));
    }
}
