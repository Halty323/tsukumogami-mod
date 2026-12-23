package io.github.halty323.tsukumogami.game;

import io.github.halty323.tsukumogami.core.MischiefKind;
import io.github.halty323.tsukumogami.core.Timing;
import io.github.halty323.tsukumogami.core.Timings;
import io.github.halty323.tsukumogami.core.Upgrade;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings for server owners, in {@code config/tsukumogami-synced.toml}. */
public final class ServerConfig {
    /** What spirits do for the player. */
    public enum Power {
        ORE_GLOW("A lantern in a tool makes ores glow through stone"),
        MONSTER_GLOW("A lantern in a sword or in armor makes monsters visible through walls"),
        COLLECT_DROPS("A broom in a tool puts drops into the inventory"),
        SWEEP_ARROWS("A broom in armor sweeps some arrows aside");

        private final String comment;

        Power(String comment) {
            this.comment = comment;
        }
    }

    private static final long TICKS_PER_MINUTE = 1_200;
    private static final Map<MischiefKind, ModConfigSpec.BooleanValue> ENABLED = new EnumMap<>(MischiefKind.class);
    private static final Map<Power, ModConfigSpec.BooleanValue> POWERS = new EnumMap<>(Power.class);
    private static final Map<Upgrade, ModConfigSpec.BooleanValue> UPGRADES = new EnumMap<>(Upgrade.class);
    private static final ModConfigSpec.IntValue MIN_MINUTES;
    private static final ModConfigSpec.IntValue MAX_MINUTES;
    private static final ModConfigSpec.BooleanValue TERROR;
    private static final ModConfigSpec.IntValue TERROR_HOURS;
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
        builder.pop();
        builder.comment("What spirits in tools and armor do for the player").push("powers");
        for (var power : Power.values()) {
            POWERS.put(power, builder.comment(power.comment).define(Codecs.lowerCase(power), true));
        }
        builder.pop();
        builder.comment("Which upgrades work. One that is switched off stays in the gear, but does nothing").push("upgrades");
        for (var upgrade : Upgrade.values()) {
            UPGRADES.put(upgrade, builder.define(Codecs.lowerCase(upgrade), true));
        }
        builder.pop();
        SPEC = builder.build();
    }

    private ServerConfig() {}

    static boolean isEnabled(MischiefKind kind) {
        return ENABLED.get(kind).get();
    }

    public static boolean isEnabled(Power power) {
        return POWERS.get(power).get();
    }

    public static ModConfigSpec.BooleanValue switchFor(Power power) {
        return POWERS.get(power);
    }

    public static boolean isEnabled(Upgrade upgrade) {
        return UPGRADES.get(upgrade).get();
    }

    public static ModConfigSpec.BooleanValue switchFor(Upgrade upgrade) {
        return UPGRADES.get(upgrade);
    }

    public static ModConfigSpec.BooleanValue terrorSwitch() {
        return TERROR;
    }

    static boolean isTerrorEnabled() {
        return TERROR.get();
    }

    static long ticksBetweenTerror() {
        return TERROR_HOURS.get() * 60 * TICKS_PER_MINUTE;
    }

    static Timings timings() {
        long min = MIN_MINUTES.get();
        long max = Math.max(min, MAX_MINUTES.get());
        return Timings.DEFAULT.withPrank(new Timing(min * TICKS_PER_MINUTE, max * TICKS_PER_MINUTE));
    }
}
