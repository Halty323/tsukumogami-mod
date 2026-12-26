package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.Tsukumogami;
import io.github.halty323.tsukumogami.core.BookMachines;
import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.SpiritKind;
import io.github.halty323.tsukumogami.core.Timing;
import io.github.halty323.tsukumogami.core.Timings;
import io.github.halty323.tsukumogami.core.Upgrade;
import io.github.halty323.tsukumogami.core.machine.Parts;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.dedicated.Settings;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings for server owners, in {@code config/tsukumogami-synced.toml}. */
public final class ServerConfig {
    /** What spirits do for the player. */
    public enum Power {
        ORE_GLOW("A lantern in a tool makes ores glow through stone"),
        MONSTER_GLOW("A lantern in a sword or in armor makes monsters visible through walls"),
        COLLECT_DROPS("A broom in a tool puts drops into the inventory"),
        SWEEP_ARROWS("A broom in armor sweeps some arrows aside"),
        LANTERN("Lanterns smelt ores, set monsters on fire and protect from fire"),
        BROOM("Brooms sweep up whole veins, sweep monsters away and make the player faster"),
        UMBRELLA("Umbrellas hold back lava and gravel, block hits and let the player glide"),
        MIRROR("Mirrors copy ores, repeat hits and throw back damage"),
        LUTE("Lutes give more experience, charm monsters and make them sleepy"),
        SANDALS("Sandals let tools fly ahead, strike from afar and rescue the player from death"),
        CALLS("Players can call their spirits with a key"),
        DUETS("Two spirits that are friends do a duet when the player holds that key");

        private final String comment;

        Power(String comment) {
            this.comment = comment;
        }

        /** The talents of this kind of spirit. */
        public static Power of(SpiritKind kind) {
            return switch (kind) {
                case LANTERN -> LANTERN;
                case BROOM -> BROOM;
                case UMBRELLA -> UMBRELLA;
                case MIRROR -> MIRROR;
                case LUTE -> LUTE;
                case SANDALS -> SANDALS;
                case BOOK -> throw new IllegalArgumentException("The living book has no talents");
            };
        }
    }

    private static final long TICKS_PER_MINUTE = 1_200;
    private static final Map<MischiefKind, ModConfigSpec.BooleanValue> ENABLED = new EnumMap<>(MischiefKind.class);
    private static final Map<Power, ModConfigSpec.BooleanValue> POWERS = new EnumMap<>(Power.class);
    private static final ModConfigSpec.DoubleValue STRENGTH;
    private static final Map<Upgrade, ModConfigSpec.BooleanValue> UPGRADES = new EnumMap<>(Upgrade.class);
    private static final Map<String, ModConfigSpec.BooleanValue> MACHINES = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> MACHINE_SPEEDS = new HashMap<>();
    private static final ModConfigSpec.ConfigValue<List<? extends String>> PREFERRED_MODS;
    private static final ModConfigSpec.BooleanValue PLACES;
    private static final ModConfigSpec.IntValue WIDEST_PLACE;
    private static final ModConfigSpec.IntValue MOST_CRANES;
    private static final ModConfigSpec.BooleanValue PLACE_PRANKS;
    private static final ModConfigSpec.DoubleValue MIRROR_PRICE;
    private static final Map<String, ModConfigSpec.BooleanValue> WORK = new HashMap<>();
    private static final ModConfigSpec.BooleanValue DUEL;
    private static final ModConfigSpec.BooleanValue DUEL_SCENE;
    private static final ModConfigSpec.DoubleValue DUEL_STRENGTH;
    private static final ModConfigSpec.IntValue MIN_MINUTES;
    private static final ModConfigSpec.IntValue MAX_MINUTES;
    private static final ModConfigSpec.BooleanValue TERROR;
    private static final ModConfigSpec.IntValue TERROR_HOURS;
    private static final ModConfigSpec.BooleanValue FOLLOWER;
    private static final ModConfigSpec.BooleanValue KAKURIYO;
    private static final ModConfigSpec.IntValue FIRST_FALL_SECONDS;
    private static final ModConfigSpec.IntValue TAKEN_AWAY;
    public static final ModConfigSpec SPEC;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.comment("Which kinds of mischief can happen").push("mischief");
        for (var kind : MischiefKind.values()) {
            ENABLED.put(kind, builder.define(Codecs.lowerCase(kind), true));
        }
        builder.pop();
        builder.comment("Real minutes between two pranks, shared by all of a player's spirits").push("prank_minutes");
        MIN_MINUTES = builder.defineInRange("min", 30, 1, 10_000);
        MAX_MINUTES = builder.comment("If this is lower than min, min is used instead").defineInRange("max", 60, 1, 10_000);
        builder.pop();
        builder.comment("Truly terrifying events. They never hurt anyone or take anything").push("terror");
        TERROR = builder.define("enabled", true);
        TERROR_HOURS = builder.comment("Real hours between two events on average. It's pure chance, so it can also be much sooner or later")
                .defineInRange("average_hours", 30, 1, 10_000);
        FOLLOWER = builder.comment("Whether one of them can be the one on a dark way with lights. Without it, only the others happen").define("follower", true);
        builder.pop();
        builder.comment("Something that players should find out by themselves. The README says more, in the part with the spoilers").push("kakuriyo");
        KAKURIYO = builder.comment("When this is off, nobody gets there anymore. Whoever is there already still finds the way home").define("enabled", true);
        FIRST_FALL_SECONDS = builder.comment("How long the first time takes. Nothing is left out when it's shorter").defineInRange("first_fall_seconds", 90, 10, 120);
        TAKEN_AWAY = builder.comment("One in so many nights ends somewhere else, once per player. 0 is never").defineInRange("taken_away", 25, 0, 10_000);
        builder.pop();
        builder.comment("What spirits in tools and armor do for the player").push("powers");
        for (var power : Power.values()) {
            POWERS.put(power, builder.comment(power.comment).define(Codecs.lowerCase(power), true));
        }
        STRENGTH = builder.comment("How strong the talents and calls are. 1 is what the tooltips say, 0.5 is half as much")
                .defineInRange("strength", 1, 0.25, 2);
        builder.pop();
        builder.comment("Which upgrades work. One that is switched off stays in the gear, but does nothing").push("upgrades");
        for (var upgrade : Upgrade.values()) {
            UPGRADES.put(upgrade, builder.define(Codecs.lowerCase(upgrade), true));
        }
        builder.pop();
        builder.comment("The machines from the living book. One that is switched off keeps what is in it").push("machines");
        for (var machine : List.of(BookMachines.TATARA, BookMachines.POUNDER)) {
            builder.push(machine);
            MACHINES.put(machine, builder.define("enabled", true));
            MACHINE_SPEEDS.put(machine, builder.comment("2 is twice as fast").defineInRange("speed", 1, 0.25, 4));
            builder.pop();
        }
        PREFERRED_MODS = builder.comment("Whose dust comes out of the pounder, when more than one mod has it. The first one here that has it wins")
                .defineListAllowEmpty("preferred_mods", List.of(), () -> Tsukumogami.ID, mod -> mod instanceof String);
        builder.comment("Spirits on a yorishiro, with a rope around the room that they look after").push("places");
        PLACES = builder.comment("When this is off, spirits only sit there").define("enabled", true);
        WIDEST_PLACE = builder.comment("How many blocks a new rope can go in each direction. Ropes that hang already stay as they are")
                .defineInRange("widest", 48, 8, 48);
        MOST_CRANES = builder.comment("How many paper cranes fly in one place, when the spirit there is as happy as it can be")
                .defineInRange("most_cranes", 8, 1, 8);
        PLACE_PRANKS = builder.comment("Whether spirits on a yorishiro play pranks, too. They never touch your things, and there are never more pranks because of them")
                .define("pranks", true);
        MIRROR_PRICE = builder.comment("How much a mirror wants for a copy. 1 is twice what the thing is worth. Below 0.6, copying starts to pay for itself")
                .defineInRange("mirror_price", 1, 0.1, 100);
        builder.comment("What spirits and their paper people can do. A sentence on an ema that is switched off does nothing").push("work");
        for (var action : Parts.actions()) WORK.put(action.id(), builder.define(action.id(), true));
        builder.pop();
        builder.comment("Dear copies are cursed until their owner has beaten their own reflection").push("duel");
        DUEL = builder.comment("When this is off, the curse goes away by itself after one day in Minecraft").define("fight", true);
        DUEL_SCENE = builder.comment("Whether the reflection takes its time to climb out of the mirror").define("scene", true);
        DUEL_STRENGTH = builder.comment("How strong the reflection is. 0.5 means half the health and half the damage").defineInRange("strength", 1, 0.25, 4);
        builder.pop();
        builder.pop();
        builder.pop();
        SPEC = builder.build();
    }

    private ServerConfig() {}

    public static boolean isEnabled(MischiefKind kind) {
        return ENABLED.get(kind).get();
    }

    public static boolean isEnabled(Power power) {
        return POWERS.get(power).get();
    }

    public static ModConfigSpec.BooleanValue switchFor(Power power) {
        return POWERS.get(power);
    }

    public static boolean isDuelEnabled() {
        return DUEL.get();
    }

    public static ModConfigSpec.BooleanValue duelSetting() {
        return DUEL;
    }

    public static boolean hasDuelScene() {
        return DUEL_SCENE.get();
    }

    public static float duelStrength() {
        return DUEL_STRENGTH.get().floatValue();
    }

    /** Every number of a talent or call is multiplied by this. */
    public static float strength() {
        return STRENGTH.get().floatValue();
    }

    public static ModConfigSpec.DoubleValue strengthSetting() {
        return STRENGTH;
    }

    public static boolean isEnabled(Upgrade upgrade) {
        return UPGRADES.get(upgrade).get();
    }

    public static ModConfigSpec.BooleanValue switchFor(Upgrade upgrade) {
        return UPGRADES.get(upgrade);
    }

    public static boolean isMachineEnabled(String machine) {
        return MACHINES.get(machine).get();
    }

    public static ModConfigSpec.BooleanValue switchForMachine(String machine) {
        return MACHINES.get(machine);
    }

    public static float machineSpeed(String machine) {
        return MACHINE_SPEEDS.get(machine).get().floatValue();
    }

    public static ModConfigSpec.ConfigValue<List<? extends String>> preferredMods() {
        return PREFERRED_MODS;
    }

    public static boolean isPlaceEnabled() {
        return PLACES.get();
    }

    public static ModConfigSpec.BooleanValue placeSwitch() {
        return PLACES;
    }

    /** @param action such as {@code copy} */
    public static boolean canWork(String action) {
        var setting = WORK.get(action);
        return setting == null || setting.get();
    }

    /** 1 is the usual price. */
    public static double mirrorPrice() {
        return MIRROR_PRICE.get();
    }

    public static ModConfigSpec.DoubleValue mirrorPriceSetting() {
        return MIRROR_PRICE;
    }

    /** In blocks. */
    public static int widestPlace() {
        return WIDEST_PLACE.get();
    }

    public static int mostCranes() {
        return MOST_CRANES.get();
    }

    public static ModConfigSpec.IntValue mostCranesSetting() {
        return MOST_CRANES;
    }

    static boolean arePlacePranksEnabled() {
        return PLACE_PRANKS.get();
    }

    public static ModConfigSpec.BooleanValue placePrankSwitch() {
        return PLACE_PRANKS;
    }

    public static ModConfigSpec.BooleanValue terrorSwitch() {
        return TERROR;
    }

    public static boolean isTerrorEnabled() {
        return TERROR.get();
    }

    public static ModConfigSpec.BooleanValue followerSwitch() {
        return FOLLOWER;
    }

    public static boolean isFollowerEnabled() {
        return FOLLOWER.get();
    }

    public static boolean isKakuriyoEnabled() {
        return KAKURIYO.get();
    }

    public static ModConfigSpec.BooleanValue kakuriyoSwitch() {
        return KAKURIYO;
    }

    public static int firstFallSeconds() {
        return FIRST_FALL_SECONDS.get();
    }

    public static ModConfigSpec.IntValue firstFallSetting() {
        return FIRST_FALL_SECONDS;
    }

    /** One in so many nights, or 0 for never. */
    public static int nightsUntilTaken() {
        return TAKEN_AWAY.get();
    }

    public static ModConfigSpec.IntValue takenAwaySetting() {
        return TAKEN_AWAY;
    }

    public static long ticksBetweenTerror() {
        return TERROR_HOURS.get() * 60 * TICKS_PER_MINUTE;
    }

    public static Timings timings() {
        long min = MIN_MINUTES.get();
        long max = Math.max(min, MAX_MINUTES.get());
        return Timings.DEFAULT.withPrank(new Timing(min * TICKS_PER_MINUTE, max * TICKS_PER_MINUTE));
    }
}
