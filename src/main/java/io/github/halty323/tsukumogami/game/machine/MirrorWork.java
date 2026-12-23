package io.github.halty323.tsukumogami.game.machine;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.machine.Curse;
import io.github.halty323.tsukumogami.core.machine.MirrorPrice;
import io.github.halty323.tsukumogami.core.machine.Offerings;
import io.github.halty323.tsukumogami.core.machine.Plaque;
import io.github.halty323.tsukumogami.core.machine.SpiritWork;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ModComponents;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.machine.Place.Task;
import io.github.halty323.tsukumogami.game.machine.copy.BehindGlass;
import io.github.halty323.tsukumogami.game.machine.copy.CopyMark;
import io.github.halty323.tsukumogami.game.machine.copy.Runaway;
import io.github.halty323.tsukumogami.game.net.PaperStep;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.Nullable;

/** The mirror copies what it sees, takes other things for it, and counts who dies in its place. */
@EventBusSubscriber(modid = Tsukumogami.ID)
final class MirrorWork implements Work {
    private static final int TICKS_BETWEEN_GIFTS = 20;
    private static final int[] TICKS_PER_COPY = {200, 200, 140, 100, 60};
    private static final long TICKS_PER_DAY = 24_000;
    /** Paper people who carry gifts don't get mixed up with the others. */
    private static final int GIVER = 300;
    /** It only runs away from somebody. */
    private static final double SEES_IT_RUN = 24;
    private static final TagKey<EntityType<?>> FROM_NETHER = TagKey.create(Registries.ENTITY_TYPE, Tsukumogami.id("from_nether"));
    private static final TagKey<EntityType<?>> FROM_END = TagKey.create(Registries.ENTITY_TYPE, Tsukumogami.id("from_end"));

    private final ServerLevel level;
    private final Place place;
    private long copiedAt;

    MirrorWork(ServerLevel level, Place place) {
        this.level = level;
        this.place = place;
    }

    /**
     * A copy that somebody wants.
     *
     * @param original what the mirror sees, one of it
     */
    record Wish(Task task, ItemStack original, double value, MirrorPrice price) {
        String item() {
            return Values.id(original.getItem());
        }
    }

    @Override
    public void tick(long now) {
        if (now < copiedAt) copiedAt = now;
        int mood = place.mood(SpiritKind.MIRROR);
        if (mood == 0) return;
        var mirror = mirror().orElseThrow();
        if (now % TICKS_BETWEEN_GIFTS == 0) takeGift(mirror);
        if (!ServerConfig.isDuelEnabled() && BehindGlass.isOpen(mirror.item(), now)) letGo(mirror);
        if (now - copiedAt < TICKS_PER_COPY[mood - 1]) return;
        copiedAt = now;
        copy(mirror);
    }

    /** The first one that is awake. */
    private Optional<YorishiroBlockEntity> mirror() {
        return place.workers().stream().filter(one -> SpiritItems.spiritOf(one.item()).orElseThrow().kind() == SpiritKind.MIRROR).findFirst();
    }

    private long today() {
        return level.getGameTime() / TICKS_PER_DAY;
    }

    // What somebody wants

    private List<Wish> wishes(YorishiroBlockEntity mirror) {
        var wishes = new ArrayList<Wish>();
        for (var task : place.tasks(SpiritWork.COPY::equals)) {
            var original = original(task);
            if (original.isEmpty() || Copying.refusal(original).isPresent() || !isWanted(task)) continue;
            wishes.add(wish(mirror, task, original));
        }
        return wishes;
    }

    private Wish wish(YorishiroBlockEntity mirror, Task task, ItemStack original) {
        double value = Values.of(level, original);
        int copies = mirror.memory().copiesOn(today(), Values.id(original.getItem()));
        return new Wish(task, original, value, MirrorPrice.of(value, copies, ServerConfig.mirrorPrice()));
    }

    private boolean isWanted(Task task) {
        if (!task.isCounting()) return true;
        var wanted = Stores.about(task.target());
        var chest = place.container(task.storage());
        int here = chest.isPresent() ? place.stores().count(chest.get(), wanted) : place.stores().count(wanted);
        return task.sentence().countHolds(here + waiting(task));
    }

    /** What is still behind the glass is on its way, too. */
    private int waiting(Task task) {
        if (task.sentence().action() != SpiritWork.COPY) return 0;
        var named = task.target().named();
        return mirror().map(mirror -> named.stream().map(Identifier::tryParse).filter(id -> id != null)
                .mapToInt(id -> BehindGlass.count(mirror.item(), BuiltInRegistries.ITEM.getValue(id))).sum()).orElse(0);
    }

    /** A mirror can only copy what it sees. If there are several, it takes the first one that it can copy. */
    private ItemStack original(Task task) {
        var wanted = Stores.about(task.target());
        var seen = place.stores().see(place.container(task.storage()), item -> wanted.test(item.getItem()));
        return seen.stream().filter(stack -> Copying.refusal(stack).isEmpty()).findFirst().or(() -> seen.stream().findFirst()).orElse(ItemStack.EMPTY);
    }

    // The price

    /** One kind of thing per second, and only what the next copies need. */
    private void takeGift(YorishiroBlockEntity mirror) {
        var gifts = place.tasks(SpiritWork.OFFER::equals);
        if (gifts.isEmpty()) return;
        // Nobody pays with what they want to have.
        Set<String> wanted = new HashSet<>();
        for (var task : place.tasks(SpiritWork.COPY::equals)) wanted.addAll(task.target().named());
        for (var wish : wishes(mirror)) {
            for (var gift : gifts) {
                if (isWanted(gift) && takeGift(mirror, wish.price(), gift, wanted)) return;
            }
        }
    }

    private boolean takeGift(YorishiroBlockEntity mirror, MirrorPrice price, Task gift, Set<String> notThese) {
        var chest = place.container(gift.storage()).orElse(null);
        if (chest == null) return false;
        var offerings = mirror.memory().offerings();
        var about = Stores.about(gift.target());
        var best = place.stores().all(chest).stream().filter(found -> about.test(found.item().getItem()) && !notThese.contains(Values.id(found.item().getItem()))
                        && Copying.mayPay(found.item().toStack())).map(found -> gift(offerings, price, gift, chest, found)).filter(one -> one != null)
                .min(Comparator.comparing(Gift::isTooMuch).thenComparingDouble(one -> one.isTooMuch() ? one.each() : -one.each())).orElse(null);
        if (best == null) return false;
        var taken = place.stores().take(best.found(), best.count());
        if (taken.isEmpty()) return false;
        mirror.remember(mirror.memory().with(offerings.withItem(Values.id(taken.getItem()), best.each() * taken.getCount())));
        var from = Vec3.atCenterOf(mirror.getBlockPos());
        var way = best.found().storage().landing().subtract(from).multiply(1, 0, 1);
        var at = from.add(way.lengthSqr() < 0.01 ? new Vec3(0.8, 0, 0) : way.normalize().scale(0.8)).add(0, -0.5, 0);
        PaperStep.show(level, new PaperStep(mirror.getBlockPos(), GIVER, PaperStep.Kind.PERSON, at, from, taken, 12));
        return true;
    }

    /** @param isTooMuch whether already one of it is worth more than what is missing */
    private record Gift(Stores.Found found, int count, double each, boolean isTooMuch) {}

    private @Nullable Gift gift(Offerings offerings, MirrorPrice price, Task task, Storage chest, Stores.Found found) {
        var stack = found.item().toStack();
        double wanted = offerings.wanted(price, Values.id(stack.getItem()));
        double each = Values.offered(level, stack);
        if (wanted <= 0 || each <= 0) return null;
        int most = found.count();
        if (task.sentence().moreThan() >= 0) {
            most = Math.min(most, place.stores().count(chest, Stores.about(task.target())) - task.sentence().moreThan());
        }
        return new Gift(found, Math.min(most, (int) Math.ceil(wanted / each - 1e-6)), each, each > wanted);
    }

    /** However they die. Pets, villagers and everybody with a name don't count. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob creature) || !(creature.level() instanceof ServerLevel level) || Creatures.isDear(creature)
                || creature.hasData(ModAttachments.IS_REFLECTION)) return;
        Place.at(level, creature.blockPosition()).flatMap(place -> place.mirrorWork().mirror()).ifPresent(mirror -> {
            var memory = mirror.memory();
            var offerings = memory.offerings().withCreature(Creatures.id(creature.getType()));
            if (offerings.equals(memory.offerings())) return;
            mirror.remember(memory.with(offerings));
            var at = creature.position().add(0, creature.getBbHeight() / 2, 0);
            level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.04);
        });
    }

    /** Which dimension a creature comes from. */
    static String home(String creature) {
        var type = Optional.ofNullable(Identifier.tryParse(creature)).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional).orElse(null);
        if (type == null) return "";
        return type.builtInRegistryHolder().is(FROM_NETHER) ? "nether" : type.builtInRegistryHolder().is(FROM_END) ? "end" : "overworld";
    }

    // The copy

    /** Nobody fights for them here. */
    private void letGo(YorishiroBlockEntity mirror) {
        var pos = mirror.getBlockPos();
        for (var thing : mirror.emptyGlass()) {
            var rest = place.stores().put(thing);
            if (!rest.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY() + 1, pos.getZ(), rest);
        }
        mirror.sparkle();
    }

    private void copy(YorishiroBlockEntity mirror) {
        for (var wish : wishes(mirror)) {
            var memory = mirror.memory();
            if (!memory.offerings().missing(wish.price(), MirrorWork::home).isNothing()) continue;
            if (!comesOut(mirror, wish, memory.offerings().chosen(wish.price(), MirrorWork::home))) continue;
            // From here on nothing can go wrong, so there's never a copy without its price, or a price without its copy.
            mirror.remember(memory.with(memory.offerings().pay(wish.price(), MirrorWork::home)).withCopy(today(), wish.item()));
            var at = Vec3.atCenterOf(mirror.getBlockPos()).add(0, 0.6, 0);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 14, 0.15, 0.25, 0.15, 0.05);
            level.playSound(null, mirror.getBlockPos(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 0.6F);
            return;
        }
    }

    /** @return whether there was room for it */
    private boolean comesOut(YorishiroBlockEntity mirror, Wish wish, List<String> creatures) {
        var copy = wish.original().copyWithCount(1);
        copy.remove(ModComponents.COPY.get());
        // A block forgets what it was once somebody puts it down, so it waits behind the glass like things that stack.
        boolean isSingle = copy.getMaxStackSize() == 1 && !(copy.getItem() instanceof BlockItem);
        var curse = Curse.of(wish.value(), isSingle, level.getRandom().nextDouble());
        if (curse == Curse.BEHIND_THE_GLASS) {
            if (BehindGlass.count(mirror.item()) >= BehindGlass.MOST) return false;
            BehindGlass.add(mirror.item(), copy, creatures, level.getGameTime());
            mirror.spiritChanged();
            return true;
        }
        if (isSingle) {
            copy.set(ModComponents.COPY.get(), new CopyMark(curse == Curse.CURSED ? CopyMark.State.CURSED : CopyMark.State.PLAIN, mirror.owner(), creatures, level.getGameTime()));
        }
        if (curse == Curse.RUNS_AWAY && hasRoomFor(wish, copy) && isSomebodyThere(mirror)) {
            Runaway.jumpOut(level, Vec3.atCenterOf(mirror.getBlockPos()).add(0, 0.6, 0), copy, place.box());
            return true;
        }
        return goesIntoTheChest(wish, copy);
    }

    private boolean isSomebodyThere(YorishiroBlockEntity mirror) {
        return level.hasNearbyAlivePlayer(mirror.getBlockPos().getX(), mirror.getBlockPos().getY(), mirror.getBlockPos().getZ(), SEES_IT_RUN);
    }

    private boolean hasRoomFor(Wish wish, ItemStack copy) {
        return place.container(wish.task().storage()).map(chest -> place.stores().hasRoomFor(chest, copy)).orElseGet(() -> place.stores().hasRoomFor(copy));
    }

    private boolean goesIntoTheChest(Wish wish, ItemStack copy) {
        var chest = place.container(wish.task().storage());
        if (chest.isPresent()) return place.stores().put(chest.get(), copy).isEmpty();
        return place.stores().hasRoomFor(copy) && place.stores().put(copy).isEmpty();
    }

    // What the plaque says

    /** The whole price, and what is still missing. Nobody has to guess. */
    List<Component> describe(EmaBlockEntity plaque) {
        var mirror = mirror().orElse(null);
        var sentence = plaque.sentence().orElse(null);
        var hung = place.plaques().stream().filter(one -> one.plaque() == plaque).findFirst().orElse(null);
        if (mirror == null || sentence == null || hung == null || sentence.target().isEmpty()) return List.of();
        if (sentence.action() == SpiritWork.OFFER) return List.of(Component.translatable("tsukumogami.mirror.takes_only_what_it_needs"));
        var task = new Task(plaque, hung.storage(), sentence);
        var original = original(task);
        if (original.isEmpty()) {
            return List.of(Component.translatable(hung.storage() == Plaque.ON_THE_STAND ? "tsukumogami.mirror.no_original" : "tsukumogami.mirror.no_original_here"));
        }
        var refusal = Copying.refusal(original);
        if (refusal.isPresent()) return List.of(refusal.get());
        var wish = wish(mirror, task, original);
        var offerings = mirror.memory().offerings();
        var missing = offerings.missing(wish.price(), MirrorWork::home);
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("tsukumogami.mirror.worth", original.getHoverName(), number(wish.value())));
        lines.add(Component.translatable("tsukumogami.mirror.items", number(wish.price().items() - missing.items()), number(wish.price().items())));
        lines.add(Component.translatable("tsukumogami.mirror.half"));
        if (wish.price().kinds() > 0) lines.add(creatures(wish.price(), offerings, missing));
        if (missing.dimensions() > 0) lines.add(Component.translatable("tsukumogami.mirror.dimensions"));
        int copies = mirror.memory().copiesOn(today(), wish.item());
        if (copies > 0) lines.add(Component.translatable("tsukumogami.mirror.copies_today", copies));
        int waiting = BehindGlass.count(mirror.item());
        if (waiting >= BehindGlass.MOST) lines.add(Component.translatable("tsukumogami.mirror.glass_is_full", waiting));
        else if (missing.isNothing()) lines.add(Component.translatable(isWanted(task) ? "tsukumogami.mirror.ready" : "tsukumogami.mirror.enough"));
        return lines;
    }

    private static Component creatures(MirrorPrice price, Offerings offerings, Offerings.Missing missing) {
        var names = offerings.chosen(price, MirrorWork::home).stream().map(Identifier::tryParse).filter(id -> id != null)
                .map(id -> BuiltInRegistries.ENTITY_TYPE.getValue(id).getDescription()).toList();
        int there = price.kinds() - missing.kinds();
        return names.isEmpty() ? Component.translatable("tsukumogami.mirror.creatures", there, price.kinds())
                : Component.translatable("tsukumogami.mirror.creatures_so_far", there, price.kinds(), ComponentUtils.formatList(names, Component.literal(", ")));
    }

    private static String number(double value) {
        return value < 10 && value != Math.rint(value) ? String.format(Locale.ROOT, "%.1f", value) : String.format(Locale.ROOT, "%,d", Math.round(value));
    }
}
