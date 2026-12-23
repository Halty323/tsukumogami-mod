package io.github.halty323.tsukumogami.compat;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Expression;
import io.github.halty323.tsukumogami.core.GearParts;
import io.github.halty323.tsukumogami.core.Growth;
import io.github.halty323.tsukumogami.core.Installed;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.SpiritFactory;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.game.LookFile;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.SpiritNamesFile;
import io.github.halty323.tsukumogami.game.SpiritPotato;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Makes items that look the same in every run, because all random choices come from the seed in the words:
 * {@code <seed> <body> [main,second,binding] <spirit|none> [mood] [<rarity>] [+<upgrade>,<upgrade>...] [uncanny|scared|asleep]},
 * or {@code minecraft:<item> [count]}.
 */
final class SceneItem {
    private static final int FOREVER = 1_000_000_000;

    private SceneItem() {}

    static ItemStack read(List<String> words) {
        if (words.getFirst().contains(":")) {
            return new ItemStack(item(words.getFirst()), words.size() > 1 ? Integer.parseInt(words.get(1)) : 1);
        }
        var rng = new Random(Long.parseLong(words.getFirst()));
        var name = words.get(1);
        if (name.equals("potato")) {
            return expressed(SpiritPotato.with(SpiritFactory.create(SpiritKind.LANTERN, SpiritNamesFile.names(), 0, rng)
                    .withFace(LookFile.book().randomFace(rng)).withMood(mood(words, 3)), rng), words);
        }
        var type = BodyType.valueOf(name.toUpperCase(Locale.ROOT));
        ItemStack stack;
        int next = 2;
        if (Arrays.stream(SpiritKind.values()).anyMatch(kind -> BodyType.of(kind) == type)) {
            stack = new ItemStack(item("tsukumogami:old_" + name));
            stack.set(ModComponents.BODY_LOOK.get(), LookFile.book().randomBody(type, rng));
        } else {
            var parts = words.get(next++).split(",");
            stack = GearItems.create(type, new GearParts(parts[0], parts[1], parts[2]), rng);
        }
        var spirit = words.get(next);
        if (!spirit.equals("none")) {
            SpiritItems.setSpirit(stack, SpiritFactory.create(SpiritKind.valueOf(spirit.toUpperCase(Locale.ROOT)), SpiritNamesFile.names(), 0, rng)
                    .withFace(LookFile.book().randomFace(rng)).withMood(mood(words, next + 1)).withWishesKnown(3));
        }
        for (var rarity : Rarity.values()) {
            if (words.contains(rarity.name().toLowerCase(Locale.ROOT))) stack.set(ModComponents.GROWTH.get(), new Growth(rarity, 0));
        }
        for (var word : words) {
            if (word.startsWith("+")) stack.set(ModComponents.UPGRADES.get(), new Installed(Arrays.stream(word.substring(1).split(","))
                    .map(upgrade -> Upgrade.valueOf(upgrade.toUpperCase(Locale.ROOT))).toList()));
        }
        return expressed(stack, words);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    private static int mood(List<String> words, int index) {
        return words.size() > index && words.get(index).matches("-?\\d+") ? Integer.parseInt(words.get(index)) : 0;
    }

    private static ItemStack expressed(ItemStack stack, List<String> words) {
        switch (words.getLast()) {
            case "uncanny" -> stack.set(ModComponents.EXPRESSION.get(), new Expression(Expression.Type.UNCANNY, 0, FOREVER));
            case "scared" -> stack.set(ModComponents.EXPRESSION.get(), new Expression(Expression.Type.SCARED, 0, FOREVER));
            case "asleep" -> stack.set(ModComponents.ASLEEP.get(), Unit.INSTANCE);
            default -> {}
        }
        return stack;
    }
}
