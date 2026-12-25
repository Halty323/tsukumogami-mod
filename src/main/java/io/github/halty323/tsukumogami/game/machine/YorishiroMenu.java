package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.net.ModPayloads;
import io.github.halty323.tsukumogami.game.net.PlaceContents;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import io.github.halty323.tsukumogami.game.machine.copy.ReflectionDuel;

/** What goes on in a place: its plaques in their order, and whether everything is tidy. */
public final class YorishiroMenu extends AbstractContainerMenu {
    public static final int TAKE_SPIRIT = 0;
    public static final int TAKE_ROPE = 1;
    public static final int TIDY_UP = 2;
    /** For what waits behind the glass of a mirror. */
    public static final int FIGHT = 3;
    private static final int FIRST_PLAQUE = 10;
    private static final int TICKS_BETWEEN_NEWS = 10;

    private final YorishiroBlockEntity stand;
    private final Player player;
    private PlaceContents contents = PlaceContents.NOTHING;
    private int ticks;

    YorishiroMenu(int id, Inventory inventory, YorishiroBlockEntity stand) {
        super(MachineItems.YORISHIRO_MENU.get(), id);
        this.stand = stand;
        player = inventory.player;
    }

    YorishiroMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, (YorishiroBlockEntity) inventory.player.level().getBlockEntity(buffer.readBlockPos()));
    }

    public YorishiroBlockEntity stand() {
        return stand;
    }

    public PlaceContents contents() {
        return contents;
    }

    /** News from the server. */
    public void receive(PlaceContents news) {
        contents = news;
    }

    /** The number of the button that moves a plaque. */
    public static int button(int plaque, boolean up) {
        return FIRST_PLAQUE + 2 * plaque + (up ? 0 : 1);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (ticks++ % TICKS_BETWEEN_NEWS != 0 || !(player instanceof ServerPlayer serverPlayer)) return;
        var news = describe();
        if (news.equals(contents)) return;
        contents = news;
        ModPayloads.send(serverPlayer, news);
    }

    private PlaceContents describe() {
        var place = stand.around();
        if (place.isEmpty()) {
            var status = stand.hasTwin() ? withPair(new Status(Component.empty(), true)) : Status.bad("no_rope");
            return new PlaceContents(containerId, status.text(), status.isFine(), false, List.of());
        }
        var rows = place.get().plaques().stream().filter(hung -> hung.plaque().sentence().isPresent()).map(hung -> {
            var plaque = hung.plaque();
            var on = plaque.getLevel().getBlockState(plaque.hangsOn()).getBlock().getName();
            return new PlaceContents.Row(plaque.getBlockPos(), on, plaque.sentence().get(), plaque.problem().map(one -> one.ordinal() + 1).orElse(0));
        }).toList();
        var status = withPair(status(place.get(), rows.isEmpty()));
        return new PlaceContents(containerId, status.text(), status.isFine(), stand.rope().isPresent(), rows);
    }

    private record Status(Component text, boolean isFine) {
        static Status bad(String what, Object... with) {
            return new Status(Component.translatable("tsukumogami.place." + what, with), false);
        }
    }

    /** Where the other sandal is. */
    private Status withPair(Status status) {
        return SandalsWork.describe(stand).map(pair -> new Status(Component.empty().append(pair).append(" ").append(status.text()), status.isFine())).orElse(status);
    }

    private static Status status(Place place, boolean isSilent) {
        int containers = place.containers().size();
        if (!ServerConfig.isPlaceEnabled()) return Status.bad("switched_off");
        if (place.workers().isEmpty()) return Status.bad(place.stands().stream().allMatch(one -> one.item().isEmpty()) ? "nobody" : "asleep");
        if (isSilent) return Status.bad("no_plaques");
        var tooMuch = place.cranes().tooMuchOf();
        if (tooMuch.isPresent()) {
            return Status.bad("full", BuiltInRegistries.ITEM.getValue(Identifier.parse(tooMuch.get())).getDefaultInstance().getItemName());
        }
        if (place.hasTooMany()) return Status.bad("too_many", containers);
        if (place.hasTooManySpirits()) return Status.bad("spirits_too_many", Place.MOST_SPIRITS);
        var what = place.cranes().isWorking() ? "working" : "tidy";
        return new Status(Component.translatable("tsukumogami.place." + what, containers, place.cranes().count()), true);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        var place = stand.around();
        ticks = 0;
        switch (button) {
            case TAKE_SPIRIT -> stand.giveSpiritTo(serverPlayer);
            case TAKE_ROPE -> {
                if (stand.rope().isPresent()) Shimenawa.takeDown(serverPlayer, stand);
            }
            case FIGHT -> ReflectionDuel.offer(serverPlayer, stand, ItemStack.EMPTY);
            case TIDY_UP -> place.ifPresent(Place::tidyUpFromScratch);
            default -> {
                int plaque = (button - FIRST_PLAQUE) / 2;
                if (place.isEmpty() || button < FIRST_PLAQUE || plaque >= contents.plaques().size()) return false;
                // The list that the player sees, which may be a moment old.
                place.get().move(contents.plaques().get(plaque).pos(), (button - FIRST_PLAQUE) % 2 == 0);
                place.get().lookAgain();
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(stand, player);
    }
}
