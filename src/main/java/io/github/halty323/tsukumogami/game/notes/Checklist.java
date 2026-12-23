package io.github.halty323.tsukumogami.game.notes;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.Page;
import io.github.halty323.tsukumogami.core.PartSlot;
import io.github.halty323.tsukumogami.core.Place;
import io.github.halty323.tsukumogami.core.Rarity;
import io.github.halty323.tsukumogami.core.Ritual;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.Memories;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.gear.GearItems;
import io.github.halty323.tsukumogami.game.growth.GrowthTooltip;
import io.github.halty323.tsukumogami.game.growth.GrowthTracker;
import io.github.halty323.tsukumogami.game.growth.PlaceRitual;
import io.github.halty323.tsukumogami.game.growth.Rituals;
import io.github.halty323.tsukumogami.game.growth.TalesRitual;
import io.github.halty323.tsukumogami.game.growth.ThanksRitual;
import io.github.halty323.tsukumogami.game.growth.TofuBlockEntity;
import io.github.halty323.tsukumogami.game.growth.WaterfallRitual;
import io.github.halty323.tsukumogami.game.upgrade.Dreams;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Says plainly what to do next with some gear, and what is done already. Works on both sides, so it can tick itself. */
public final class Checklist {
    public record Step(Component text, boolean done) {}

    private static final String[] DIRECTIONS =
            {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};

    private final Player player;
    private final BodyType body;
    private final Optional<Whereabouts> found;
    private final int progress;
    private final List<Step> steps = new ArrayList<>();

    private Checklist(Player player, Page page) {
        this.player = player;
        body = page.body();
        found = Whereabouts.find(player, page.spirit());
        progress = player.getData(ModAttachments.RITUAL_PROGRESS).getOrDefault(page.spirit(), 0);
    }

    public static List<Step> of(Player player, Page page) {
        var list = new Checklist(player, page);
        // Somebody else may have finished the ritual in the meantime.
        var ritual = list.found.isEmpty() ? page.ritual()
                : page.ritual().filter(known -> GrowthTracker.growthOf(list.found.get().gear()).ritual().equals(page.ritual()));
        ritual.ifPresentOrElse(list::addRitual, list::addGrowing);
        return list.steps;
    }

    /** How to find out what the machine looks like. */
    public static List<Step> ofDream(Player player, Page page) {
        var list = new Checklist(player, page);
        if (list.found.filter(where -> SpiritItems.isAsleep(where.gear())).isPresent()) list.add(false, "dream.worn_out");
        list.add(list.shrine() != null && Dreams.hasBedNear(player.level(), list.shrine()), "dream.shrine", Dreams.DISTANCE);
        list.add(false, "dream.sleep");
        return list.steps;
    }

    private void add(boolean done, String key, Object... args) {
        steps.add(new Step(Component.translatable("tsukumogami.notes." + key, args), done));
    }

    private BlockPos shrine() {
        return found.map(Whereabouts::shrine).orElse(null);
    }

    private void addGrowing() {
        if (found.isEmpty()) {
            add(false, "grow.far_away");
            return;
        }
        var gear = found.get().gear();
        var growth = GrowthTracker.growthOf(gear);
        if (growth.rarity() == Rarity.LEGENDARY) {
            add(true, "grow.legendary");
            return;
        }
        steps.add(new Step(GrowthTooltip.minutes(gear), growth.isUsedEnough()));
        addMood(gear, growth.rarity(), true);
        add(shrine() != null, "on_shrine");
        add(false, "grow.paper");
    }

    /** @param always also when the mood is fine */
    private void addMood(ItemStack gear, Rarity rarity, boolean always) {
        boolean fine = SpiritItems.spiritOf(gear).filter(spirit -> MoodLevel.of(spirit.mood()).compareTo(rarity.moodNeeded()) >= 0).isPresent();
        if (always || !fine) add(fine, "mood." + Codecs.lowerCase(rarity.moodNeeded()));
    }

    private void addRitual(Ritual ritual) {
        found.ifPresent(where -> addMood(where.gear(), GrowthTracker.growthOf(where.gear()).rarity(), false));
        switch (ritual) {
            case Ritual.Thanks thanks -> addThanks(thanks);
            case Ritual.Waterfall waterfall -> addWaterfall(waterfall);
            case Ritual.Remembered remembered -> addRemembered(remembered);
            case Ritual.Tales tales -> addTales(tales);
        }
    }

    private void addThanks(Ritual.Thanks ritual) {
        TofuBlockEntity tofu = null;
        if (shrine() != null) {
            for (var side : Direction.Plane.HORIZONTAL) {
                if (player.level().getBlockEntity(shrine().relative(side)) instanceof TofuBlockEntity beside) tofu = beside;
            }
        }
        int laid = tofu == null ? 0 : ThanksRitual.laid(found.orElseThrow().gear(), ritual, tofu.items());
        add(shrine() != null, "on_shrine");
        add(tofu != null, "thanks.tofu");
        for (int i = 0; i < ritual.order().size(); i++) {
            add(i < laid, "thanks.part_" + (i + 1), part(ritual.order().get(i)));
        }
    }

    private Component part(PartSlot slot) {
        return found.map(where -> GearItems.wanted(where.gear(), slot)).orElseGet(() ->
                Component.translatable("tsukumogami.notes.thanks.unknown_part", GearItems.shortName(body, slot)));
    }

    private void addWaterfall(Ritual.Waterfall ritual) {
        add(found.filter(Whereabouts::inUse).isPresent(), "waterfall.hold");
        add(WaterfallRitual.isUnder(player, ritual), "waterfall.stand", ritual.height());
        add(Rituals.isNow(ritual.time(), player.level()), "waterfall.time", WaterfallRitual.timeName(ritual.time()));
        add(false, "waterfall.stay", progress, WaterfallRitual.SECONDS);
    }

    private void addRemembered(Ritual.Remembered ritual) {
        var place = ritual.place();
        var here = Memories.placeOf(player.level(), player.blockPosition());
        var what = Component.translatable("tsukumogami.notes.memory."
                + ritual.memory().map(memory -> Codecs.lowerCase(memory.type())).orElse("none"));
        add(place.isWithin(PlaceRitual.NEAR_ENOUGH, here), "remembered.go", what, place.x(), place.z(),
                dimensionName(place.dimension()), wayTo(place, here));
        boolean shrineIsThere = shrine() != null
                && place.isWithin(PlaceRitual.NEAR_ENOUGH, Memories.placeOf(player.level(), shrine()));
        add(shrineIsThere, "remembered.shrine", PlaceRitual.NEAR_ENOUGH);
        add(false, "remembered.listen", progress, PlaceRitual.SECONDS);
    }

    public static Component dimensionName(String dimension) {
        return Component.translatableWithFallback("dimension." + dimension.replace(':', '.'), dimension);
    }

    private static Component wayTo(Place place, Place here) {
        if (!place.dimension().equals(here.dimension())) return Component.translatable("tsukumogami.way.other_dimension");
        double x = place.x() - here.x();
        double z = place.z() - here.z();
        long blocks = Math.round(Math.hypot(x, z));
        if (blocks <= PlaceRitual.NEAR_ENOUGH) return Component.translatable("tsukumogami.way.here");
        int direction = Math.floorMod(Math.round(Math.atan2(-x, z) / (Math.PI / 4)), DIRECTIONS.length);
        return Component.translatable("tsukumogami.way." + DIRECTIONS[direction], blocks);
    }

    private void addTales(Ritual.Tales ritual) {
        int burning = shrine() == null ? 0 : TalesRitual.burningCandles(player.level(), shrine()).size();
        add(shrine() != null, "on_shrine");
        add(burning + progress >= ritual.candles(), "tales.candles", ritual.candles(), TalesRitual.CANDLE_DISTANCE, burning);
        add(Rituals.isNow(Ritual.TimeOfDay.NIGHT, player.level()), "tales.night");
        add(false, "tales.tell", progress, ritual.candles());
    }
}
