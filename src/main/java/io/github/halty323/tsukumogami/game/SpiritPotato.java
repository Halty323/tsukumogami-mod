package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Spirit;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A potato with an insulted spirit in it. It talks and pranks like any other, but nobody can eat it. */
public final class SpiritPotato extends Item implements SpiritBody {
    SpiritPotato(Properties properties) {
        super(properties);
    }

    public static ItemStack with(Spirit spirit, RandomGenerator rng) {
        var potato = new ItemStack(ModItems.POTATO.get());
        potato.set(ModComponents.BODY_LOOK.get(), LookFile.book().randomBody(BodyType.POTATO, rng));
        SpiritItems.setSpirit(potato, spirit);
        return potato;
    }

    @Override
    public BodyType body() {
        return BodyType.POTATO;
    }

    @Override
    @SuppressWarnings("deprecation") // Minecraft's own items still use it for tooltips.
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        SpiritTooltip.add(stack, lines);
    }
}
