package io.github.halty323.tsukumogami.game.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.halty323.tsukumogami.Tsukumogami;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

/**
 * Which things are alike, for sorting and for plaques. Loaded from {@code data/<namespace>/item_group/*.json}. Each item belongs to the first
 * group that has it.
 */
public final class ItemGroups extends SimpleJsonResourceReloadListener<ItemGroups.Group> {
    public static final Identifier ID = Tsukumogami.id("item_group");
    /** Whatever no file mentions. */
    public static final String OTHER = "other";

    /**
     * @param order  the lowest one comes first
     * @param values items and tags of items
     * @param blocks whether every block that is in no other group belongs here
     */
    public record Group(int order, List<ExtraCodecs.TagOrElementLocation> values, boolean blocks) {
        public static final Codec<Group> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("order").forGetter(Group::order),
                ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("values", List.of()).forGetter(Group::values),
                Codec.BOOL.optionalFieldOf("other_blocks", false).forGetter(Group::blocks)
        ).apply(i, Group::new));

        boolean has(Item item, Identifier id) {
            var holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
            return blocks && item instanceof BlockItem || values.stream().anyMatch(value ->
                    value.tag() ? holder.is(TagKey.create(Registries.ITEM, value.id())) : value.id().equals(id));
        }
    }

    private record Named(String id, Group group) {}

    private static volatile List<Named> groups = List.of();
    private static final Map<Item, String> KNOWN = new ConcurrentHashMap<>();

    public ItemGroups() {
        super(Group.CODEC, FileToIdConverter.json("item_group"));
    }

    @Override
    protected void apply(Map<Identifier, Group> files, ResourceManager manager, ProfilerFiller profiler) {
        groups = files.entrySet().stream().map(file -> new Named(nameOf(file.getKey()), file.getValue()))
                .sorted(Comparator.comparingInt((Named named) -> named.group().order()).thenComparing(Named::id)).toList();
        forget();
    }

    /** Call when tags have changed. */
    public static void forget() {
        KNOWN.clear();
    }

    private static String nameOf(Identifier file) {
        return file.getNamespace().equals(Tsukumogami.ID) ? file.getPath() : file.toString();
    }

    /** In the order of the dropdown. */
    public static List<String> all() {
        return Stream.concat(groups.stream().map(Named::id), Stream.of(OTHER)).toList();
    }

    public static String of(Item item) {
        return KNOWN.computeIfAbsent(item, one -> {
            var id = BuiltInRegistries.ITEM.getKey(one);
            return groups.stream().filter(named -> named.group().has(one, id)).findFirst().map(Named::id).orElse(OTHER);
        });
    }

    /** @param item such as "minecraft:diamond" */
    static String of(String item) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(item)).map(ItemGroups::of).orElse(OTHER);
    }
}
