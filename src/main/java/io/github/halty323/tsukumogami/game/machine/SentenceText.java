package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.machine.Action.Counted;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.Part;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.github.halty323.tsukumogami.core.machine.Target;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** Says in plain words what stands on a plaque. Every part has its own piece of text, so new parts need no code here. */
public final class SentenceText {
    private static final String KEY = "tsukumogami.sentence.";
    /** More names than this make the sentence hard to read. */
    private static final int MOST_NAMES = 3;

    private SentenceText() {}

    /** Such as "Bring iron ingots here, as long as fewer than 64 are here." */
    public static MutableComponent of(Sentence sentence) {
        var parts = Stream.concat(Stream.of(part("target.", sentence.target())), fields(sentence.action()));
        var text = Component.translatable(KEY + "action." + sentence.action().id(), parts.toArray());
        var when = new ArrayList<Component>();
        for (var condition : sentence.conditions()) {
            if (!(condition instanceof Condition.Always)) when.add(condition(condition, sentence.action().counted()));
        }
        for (int i = 0; i < when.size(); i++) text = Component.translatable(KEY + (i == 0 ? "when" : "and"), text, when.get(i));
        return Component.translatable(KEY + "end", text);
    }

    private static MutableComponent condition(Condition condition, Counted counted) {
        boolean isElsewhere = counted == Counted.IN_THE_CHESTS && !condition.fields().isEmpty();
        return Component.translatable(KEY + "condition." + condition.id() + (isElsewhere ? ".in_the_chests" : ""), fields(condition).toArray());
    }

    private static MutableComponent part(String kind, Part<?> part) {
        return Component.translatable(KEY + kind + part.id(), fields(part).toArray());
    }

    private static Stream<Component> fields(Part<?> part) {
        return part.fields().stream().map(SentenceText::field);
    }

    private static Component field(Field field) {
        return switch (field) {
            case Field.Number number -> Component.literal(String.valueOf(number.number()));
            case Field.Choice choice -> choice(choice.list(), choice.chosen());
            case Field.Items items -> names(items.ids());
        };
    }

    /** The name of something in one of the lists, such as a group of items. */
    public static MutableComponent choice(String list, String chosen) {
        if (list.equals(Target.Creature.MONSTERS) || list.equals(Target.Creature.ANIMALS)) {
            var known = Optional.ofNullable(Identifier.tryParse(chosen)).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
            return known.map(type -> type.getDescription().copy()).orElseGet(() -> Component.translatable(KEY + "nothing"));
        }
        var names = list.equals(Target.Group.BLOCKS) ? Target.Group.ITEMS : list;
        return Component.translatableWithFallback(Tsukumogami.ID + "." + names + "." + chosen, chosen);
    }

    private static Component names(List<String> ids) {
        if (ids.isEmpty()) return Component.translatable(KEY + "nothing");
        MutableComponent text = null;
        int shown = ids.size() > MOST_NAMES ? MOST_NAMES - 1 : ids.size();
        for (int i = 0; i < shown; i++) {
            var name = name(ids.get(i));
            text = text == null ? name : Component.translatable(KEY + (i == ids.size() - 1 ? "last_name" : "next_name"), text, name);
        }
        return shown == ids.size() ? text : Component.translatable(KEY + "more_names", text, ids.size() - shown);
    }

    private static MutableComponent name(String id) {
        var known = Identifier.tryParse(id);
        return known == null || !BuiltInRegistries.ITEM.containsKey(known) ? Component.literal(id)
                : Component.empty().append(BuiltInRegistries.ITEM.getValue(known).getDefaultInstance().getItemName());
    }
}
