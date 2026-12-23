package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.core.machine.Offerings;
import java.util.Map;
import java.util.TreeMap;

/**
 * What a mirror has got so far, and what it has copied today.
 *
 * @param day    the Minecraft day of the last copy
 * @param copies how many of each item on that day
 */
public record MirrorMemory(Offerings offerings, long day, Map<String, Integer> copies) {
    public static final MirrorMemory NONE = new MirrorMemory(Offerings.NONE, 0, Map.of());

    static final Codec<MirrorMemory> CODEC = RecordCodecBuilder.create(it -> it.group(
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("items", Map.of()).forGetter(memory -> memory.offerings.items()),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("creatures", Map.of()).forGetter(memory -> memory.offerings.creatures()),
            Codec.LONG.optionalFieldOf("day", 0L).forGetter(MirrorMemory::day),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("copies", Map.of()).forGetter(MirrorMemory::copies)
    ).apply(it, (items, creatures, day, copies) -> new MirrorMemory(new Offerings(items, creatures), day, copies)));

    public MirrorMemory with(Offerings newOfferings) {
        return new MirrorMemory(newOfferings, day, copies);
    }

    int copiesOn(long today, String item) {
        return today == day ? copies.getOrDefault(item, 0) : 0;
    }

    MirrorMemory withCopy(long today, String item) {
        var more = new TreeMap<>(today == day ? copies : Map.of());
        more.merge(item, 1, Integer::sum);
        return new MirrorMemory(offerings, today, more);
    }
}
