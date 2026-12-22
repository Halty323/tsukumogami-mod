package io.github.halty323.tsukumogami.game.shrine;

import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.Wishes;
import io.github.halty323.tsukumogami.game.LineLoader;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritTooltip;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Prediction;

/** Food for the spirit on a small shrine. */
final class Offerings {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();

    private Offerings() {}

    static void offer(ServerPlayer player, SmallShrineBlockEntity shrine, InteractionHand hand) {
        var item = shrine.item().copy();
        var before = SpiritItems.spiritOf(item).orElseThrow();
        if (SpiritItems.isAsleep(item)) {
            tell(player, "tsukumogami.offering.asleep", before);
            return;
        }
        var after = Wishes.afterOffering(before, player.level().getGameTime());
        if (after.isEmpty()) {
            tell(player, "tsukumogami.offering.full", before);
            return;
        }
        eat(player, player.getItemInHand(hand));
        SpiritItems.setSpirit(item, after.get());
        shrine.setItem(item);
        react(player, before, after.get());
        var pos = Vec3.atCenterOf(shrine.getBlockPos()).add(0, 0.6, 0);
        player.level().sendParticles(ParticleTypes.HEART, pos.x, pos.y, pos.z, 3, 0.3, 0.2, 0.3, 0);
        player.level().playSound(null, shrine.getBlockPos(), SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 1, 1.4F);
    }

    /** Gives the bowl of a stew back. */
    private static void eat(ServerPlayer player, ItemStack food) {
        var remainder = food.get(DataComponents.USE_REMAINDER);
        food.consume(1, player);
        if (remainder != null && !player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(remainder.convertInto().create(), Prediction.SERVER_ONLY);
        }
    }

    private static void react(ServerPlayer player, Spirit before, Spirit after) {
        int known = after.wishesKnown();
        if (known == before.wishesKnown()) {
            tell(player, "tsukumogami.offering.pleased", after);
            return;
        }
        var wish = Wishes.of(after.id()).inOrder().get(known - 1);
        LineLoader.book(after.kind()).wish(after, wish, RNG).ifPresent(text -> Speech.say(player, after, text));
        player.sendSystemMessage(SpiritTooltip.wish(after, known).withStyle(ChatFormatting.GRAY));
        if (known == Wishes.COUNT) player.sendSystemMessage(SpiritTooltip.hatedMetal(after));
    }

    private static void tell(ServerPlayer player, String key, Spirit spirit) {
        player.sendSystemMessage(Component.translatable(key, Speech.nameOf(spirit)).withStyle(ChatFormatting.GRAY));
    }
}
