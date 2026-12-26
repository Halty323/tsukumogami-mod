package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.Expression;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Changes the faces of spirits for a moment. */
public final class Expressions {
    /** Six seconds: long enough to read a line in the chat and then look at the item. */
    static final int CREEPY_TICKS = 120;
    private static final int TICKS_TO_NOTICE = 10;
    private static final int TICKS_TO_CALM_DOWN = 20;

    private Expressions() {}

    /** One spirit does something creepy, and all others the player carries are scared of it. */
    public static void turnCreepy(ServerPlayer player, ItemStack creepy) {
        long now = player.level().getGameTime();
        for (var stack : SpiritItems.awakeCarriedBy(player)) {
            if (stack != creepy) {
                set(stack, new Expression(Expression.Type.SCARED, now + TICKS_TO_NOTICE, CREEPY_TICKS + TICKS_TO_CALM_DOWN));
            }
        }
        set(creepy, new Expression(Expression.Type.UNCANNY, now, CREEPY_TICKS));
    }

    /** Afraid of something that isn't one of them. */
    public static void scare(ItemStack spirit, long now, int ticks) {
        set(spirit, new Expression(Expression.Type.SCARED, now + TICKS_TO_NOTICE, ticks));
    }

    public static void set(ItemStack stack, Expression expression) {
        stack.set(ModComponents.EXPRESSION.get(), expression);
    }
}
