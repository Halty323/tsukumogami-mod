package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.Hanging;
import io.github.halty323.tsukumogami.core.machine.PaperWork;
import io.github.halty323.tsukumogami.core.machine.Problem;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.core.machine.Target;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.net.PlaqueNews;
import io.netty.buffer.ByteBuf;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Writing on a plaque. The screen sends every change at once, and the server checks it and says what is wrong with it. */
public final class EmaMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 30;
    public static final int INVENTORY_Y = 152;
    private static final int INVENTORY_SLOTS = 27;
    private static final int TICKS_BETWEEN_NEWS = 10;

    /**
     * What the player's own game can't know.
     *
     * @param spirits which kinds are awake in this place
     * @param lists   what there is to choose from, by the name of the list
     */
    public record About(BlockPos pos, Hanging where, Set<SpiritKind> spirits, Map<String, List<String>> lists) {
        private static final StreamCodec<ByteBuf, Map<String, List<String>>> LISTS =
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()));

        static About read(RegistryFriendlyByteBuf buffer) {
            return new About(buffer.readBlockPos(), buffer.readEnum(Hanging.class), buffer.readEnumSet(SpiritKind.class),
                    LISTS.decode(buffer));
        }

        void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeBlockPos(pos).writeEnum(where).writeEnumSet(spirits.isEmpty() ? EnumSet.noneOf(SpiritKind.class) : EnumSet.copyOf(spirits),
                    SpiritKind.class);
            LISTS.encode(buffer, lists);
        }
    }

    private final EmaBlockEntity plaque;
    private final About about;
    private final ContainerData problem;
    private final Player player;
    private List<Component> news = List.of();
    private int ticks;

    EmaMenu(int id, Inventory inventory, EmaBlockEntity plaque) {
        this(id, inventory, plaque, new About(plaque.getBlockPos(), plaque.where(), plaque.place().map(Place::kinds).orElse(Set.of()),
                lists((ServerPlayer) inventory.player)), new ContainerData() {
            @Override
            public int get(int index) {
                return plaque.problem().map(one -> one.ordinal() + 1).orElse(0);
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 1;
            }
        });
        plaque.startWriting();
    }

    private static Map<String, List<String>> lists(ServerPlayer player) {
        return Map.of(Target.Group.ITEMS, ItemGroups.all(), Target.Group.BLOCKS, Rows.blockGroups(), PaperWork.REACH, PaperWork.REACHES,
                Target.Creature.MONSTERS, Creatures.toChooseFrom(player), Target.Creature.ANIMALS, Creatures.raised());
    }

    EmaMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, About.read(buffer));
    }

    private EmaMenu(int id, Inventory inventory, About about) {
        this(id, inventory, (EmaBlockEntity) inventory.player.level().getBlockEntity(about.pos()), about, new SimpleContainerData(1));
    }

    private EmaMenu(int id, Inventory inventory, EmaBlockEntity plaque, About about, ContainerData problem) {
        super(MachineItems.EMA_MENU.get(), id);
        this.plaque = plaque;
        this.about = about;
        this.problem = problem;
        player = inventory.player;
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(problem);
    }

    public EmaBlockEntity plaque() {
        return plaque;
    }

    public About about() {
        return about;
    }

    /** What else there is to know, such as a price. */
    public List<Component> news() {
        return news;
    }

    /** From the server. */
    public void receive(List<Component> newNews) {
        news = newNews;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (ticks++ % TICKS_BETWEEN_NEWS != 0 || !(player instanceof ServerPlayer serverPlayer)) return;
        var now = plaque.place().map(place -> place.news(plaque)).orElse(List.of());
        if (now.equals(news)) return;
        news = now;
        ModPayloads.send(serverPlayer, new PlaqueNews(containerId, news));
    }

    public Optional<Problem> problem() {
        int number = problem.get(0);
        return number <= 0 || number > Problem.values().length ? Optional.empty() : Optional.of(Problem.values()[number - 1]);
    }

    /** @return false for a sentence that the screen would never offer */
    public boolean write(Player player, Sentence sentence) {
        if (!stillValid(player) || !sentence.isAllowed() || !sentence.fits(about.where())) return false;
        var fields = Stream.concat(Stream.concat(sentence.action().fields().stream(), sentence.target().fields().stream()),
                sentence.conditions().stream().flatMap(condition -> condition.fields().stream()));
        if (!fields.allMatch(this::isKnown)) return false;
        plaque.write(sentence);
        ticks = 0;
        return true;
    }

    private boolean isKnown(Field field) {
        return switch (field) {
            case Field.Number number -> true;
            // Somebody else may have written down a monster that this player has never met.
            case Field.Choice choice -> about.lists().getOrDefault(choice.list(), List.of()).contains(choice.chosen())
                    || plaque.sentence().filter(written -> written.target().fields().contains(choice)).isPresent();
            case Field.Items items -> items.ids().stream().allMatch(id ->
                    Optional.ofNullable(Identifier.tryParse(id)).flatMap(BuiltInRegistries.ITEM::getOptional).filter(item -> Rows.fits(items.row(), item))
                            .isPresent());
        };
    }

    /** From the inventory to the hotbar and back. The screen catches shift clicks when they mean something else. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        boolean moved = index < INVENTORY_SLOTS ? moveItemStackTo(stack, INVENTORY_SLOTS, slots.size(), false)
                : moveItemStackTo(stack, 0, INVENTORY_SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(plaque, player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) plaque.stopWriting();
    }
}
