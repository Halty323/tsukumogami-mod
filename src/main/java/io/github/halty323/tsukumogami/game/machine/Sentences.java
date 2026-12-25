package io.github.halty323.tsukumogami.game.machine;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.machine.Condition;
import io.github.halty323.tsukumogami.core.machine.Field;
import io.github.halty323.tsukumogami.core.machine.Part;
import io.github.halty323.tsukumogami.core.machine.Parts;
import io.github.halty323.tsukumogami.core.machine.Sentence;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Saves and sends what stands on plaques. A sentence with a part that nobody knows is refused, and so are numbers that make no sense. */
public final class Sentences {
    /** What a player has filled in: a number, a word, or a list of words. */
    private static final Codec<Field> FIELD = Codec.either(Codec.INT, Codec.either(Codec.STRING, Codec.STRING.listOf())).xmap(
            saved -> saved.map(Field.Number::new, words -> words.map(word -> new Field.Choice("", word), Field.Items::new)),
            field -> switch (field) {
                case Field.Number number -> Either.left(number.number());
                case Field.Choice choice -> Either.right(Either.left(choice.chosen()));
                case Field.Items items -> Either.right(Either.right(items.ids()));
            });

    private record Written(String id, List<Field> fields) {
        static final Codec<Written> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Written::id),
                FIELD.listOf().optionalFieldOf("fields", List.of()).forGetter(Written::fields)
        ).apply(i, Written::new));

        static Written of(Part<?> part) {
            return new Written(part.id(), part.fields());
        }

        <P extends Part<P>> DataResult<P> read(Optional<P> known) {
            if (known.isEmpty()) return DataResult.error(() -> "Unknown part of a sentence: " + id);
            var wanted = known.get().fields();
            if (wanted.size() != fields.size()) return DataResult.error(() -> "Wrong number of fields for " + id);
            var filled = new ArrayList<Field>();
            for (int i = 0; i < wanted.size(); i++) {
                var field = fields.get(i);
                if (!isNamed(field)) return DataResult.error(() -> "Nothing can have that name: " + field);
                if (wanted.get(i).getClass() != field.getClass()) return DataResult.error(() -> "Wrong kind of field for " + id);
                filled.add(switch (field) {
                    case Field.Number number -> number;
                    case Field.Choice choice -> new Field.Choice(((Field.Choice) wanted.get(i)).list(), choice.chosen());
                    case Field.Items items -> new Field.Items(((Field.Items) wanted.get(i)).row(), items.ids());
                });
            }
            return DataResult.success(known.get().with(filled));
        }
    }

    /** Every word on a plaque is the name of something, or could be. */
    private static boolean isNamed(Field field) {
        return switch (field) {
            case Field.Number _ -> true;
            case Field.Choice choice -> Identifier.tryParse(choice.chosen()) != null;
            case Field.Items items -> items.ids().stream().allMatch(id -> Identifier.tryParse(id) != null);
        };
    }

    private record WrittenSentence(Written action, Written target, List<Written> conditions) {
        static final Codec<WrittenSentence> CODEC = RecordCodecBuilder.create(i -> i.group(
                Written.CODEC.fieldOf("action").forGetter(WrittenSentence::action),
                Written.CODEC.fieldOf("target").forGetter(WrittenSentence::target),
                Written.CODEC.listOf().fieldOf("conditions").forGetter(WrittenSentence::conditions)
        ).apply(i, WrittenSentence::new));

        static WrittenSentence of(Sentence sentence) {
            return new WrittenSentence(Written.of(sentence.action()), Written.of(sentence.target()),
                    sentence.conditions().stream().map(Written::of).toList());
        }

        DataResult<Sentence> read() {
            DataResult<List<Condition>> when = DataResult.success(List.of());
            for (var condition : conditions) {
                when = when.apply2((all, one) -> {
                    var more = new ArrayList<>(all);
                    more.add(one);
                    return more;
                }, condition.read(Parts.condition(condition.id())));
            }
            var allConditions = when;
            return action.read(Parts.action(action.id())).flatMap(what -> target.read(Parts.target(what, target.id()))
                    .flatMap(with -> allConditions.flatMap(all -> check(new Sentence(what, with, all)))));
        }

        private static DataResult<Sentence> check(Sentence sentence) {
            return sentence.isAllowed() ? DataResult.success(sentence) : DataResult.error(() -> "That is no sentence for a plaque: " + sentence);
        }
    }

    public static final Codec<Sentence> CODEC = WrittenSentence.CODEC.comapFlatMap(WrittenSentence::read, WrittenSentence::of);
    public static final StreamCodec<ByteBuf, Sentence> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC, NbtAccounter::defaultQuota);

    private Sentences() {}
}
