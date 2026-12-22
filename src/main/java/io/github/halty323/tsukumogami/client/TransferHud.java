package io.github.halty323.tsukumogami.client;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.Surroundings;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritTooltip;
import io.github.halty323.tsukumogami.game.shrine.SurroundingsScan;
import io.github.halty323.tsukumogami.game.shrine.TransferSeats;
import io.github.halty323.tsukumogami.game.shrine.TransferShrine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;

/** Shows which of the spirit's known wishes are fulfilled while the player looks at a transfer shrine. */
@EventBusSubscriber(modid = Tsukumogami.ID, value = Dist.CLIENT)
final class TransferHud {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int LINE_HEIGHT = 11;

    /** Written once per tick, because looking around the shrine is too slow for every picture. */
    private static List<Component> lines = List.of();

    private TransferHud() {}

    @SubscribeEvent
    static void register(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CROSSHAIR, Tsukumogami.id("transfer_shrine"), TransferHud::draw);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        lines = minecraft.level != null && minecraft.hitResult instanceof BlockHitResult hit
                && minecraft.level.getBlockState(hit.getBlockPos()).getBlock() instanceof TransferShrine
                ? describe(minecraft.level, hit.getBlockPos()) : List.of();
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        var font = Minecraft.getInstance().font;
        int x = graphics.guiWidth() / 2 + 12;
        int y = graphics.guiHeight() / 2 + 8;
        for (var line : lines) {
            for (var row : font.split(line, graphics.guiWidth() - x - 8)) {
                graphics.text(font, row, x, y, WHITE);
                y += LINE_HEIGHT;
            }
        }
    }

    private static List<Component> describe(Level level, BlockPos core) {
        if (level.getBlockState(core).getValue(TransferShrine.LIT)) return List.of(text("running"));
        var seats = TransferSeats.around(level, core);
        var text = new ArrayList<Component>();
        if (seats.from() != null) {
            var spirit = SpiritItems.spiritOf(seats.from().item()).orElseThrow();
            text.add(Speech.nameOf(spirit));
            addWishes(text, spirit, SurroundingsScan.around(level, core));
        }
        text.add(text(Codecs.lowerCase(seats.state())));
        return text;
    }

    private static void addWishes(List<Component> text, Spirit spirit, Surroundings surroundings) {
        var wishes = Wishes.of(spirit.id());
        for (int number = 1; number <= Wishes.COUNT; number++) {
            if (number > spirit.wishesKnown()) {
                text.add(Component.translatable("tsukumogami.wish.unknown", number, Wishes.COUNT).withStyle(ChatFormatting.GRAY));
            } else {
                boolean fulfilled = surroundings.fulfil(wishes.inOrder().get(number - 1));
                text.add(Component.literal(fulfilled ? "\u2714 " : "\u2718 ").append(SpiritTooltip.wish(spirit, number))
                        .withStyle(fulfilled ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
        }
        if (spirit.wishesKnown() == Wishes.COUNT && surroundings.fulfil(wishes.hates())) {
            text.add(Component.translatable("tsukumogami.wish.hated_is_near", Component.translatable(
                    "tsukumogami.material." + Codecs.name(wishes.hates()))).withStyle(ChatFormatting.RED));
        }
    }

    private static Component text(String key) {
        return Component.translatable("tsukumogami.transfer." + key).withStyle(ChatFormatting.GRAY);
    }
}
