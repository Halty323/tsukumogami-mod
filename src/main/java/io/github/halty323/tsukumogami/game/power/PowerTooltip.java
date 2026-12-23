package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.BodyType;
import io.github.halty323.tsukumogami.core.Call;
import io.github.halty323.tsukumogami.core.MoodLevel;
import io.github.halty323.tsukumogami.core.PowerLevel;
import io.github.halty323.tsukumogami.core.Quirk;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.core.TalentNumbers;
import io.github.halty323.tsukumogami.core.Temperament;
import io.github.halty323.tsukumogami.game.Codecs;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.ServerConfig.Power;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import io.github.halty323.tsukumogami.game.power.call.Caller;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/** Says plainly and with numbers what a spirit does in the item it lives in, as it feels right now. */
public final class PowerTooltip {
    private PowerTooltip() {}

    /** Nothing for old objects, because a talent needs a tool or armor. */
    public static void addTalent(ItemStack stack, Consumer<Component> lines) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> talentOf(stack, spirit)
                .ifPresent(talent -> lines.accept(talent(talent, body(stack), level(stack, spirit)).withStyle(ChatFormatting.AQUA))));
    }

    /** What the player can call it for, what its temperament does to its talent, and what its quirk is good for. */
    public static void addTheRest(ItemStack stack, Consumer<Component> lines) {
        SpiritItems.spiritOf(stack).ifPresent(spirit -> {
            if (ServerConfig.isEnabled(Power.CALLS)) {
                Call.of(spirit.kind()).ifPresent(call -> lines.accept(call(call, level(stack, spirit)).withStyle(ChatFormatting.AQUA)));
            }
            lines.accept(style(spirit.temperament(), talentOf(stack, spirit)).withStyle(ChatFormatting.GRAY));
            lines.accept(habit(spirit.quirk()).withStyle(ChatFormatting.GRAY));
        });
    }

    private static BodyType body(ItemStack stack) {
        return stack.getItem() instanceof SpiritBody item ? item.body() : BodyType.POTATO;
    }

    private static Optional<Talent> talentOf(ItemStack stack, Spirit spirit) {
        return ServerConfig.isEnabled(Power.of(spirit.kind())) ? Talent.of(spirit.kind(), body(stack)) : Optional.empty();
    }

    /** Worn out gear shows what it will do again after a repair. */
    private static int level(ItemStack stack, Spirit spirit) {
        return SpiritItems.isAsleep(stack) ? PowerLevel.of(MoodLevel.of(spirit.mood())) : SpiritPower.level(stack, spirit.kind());
    }

    private static MutableComponent talent(Talent talent, BodyType body, int level) {
        var key = "tsukumogami.talent." + Codecs.lowerCase(talent);
        return switch (talent) {
            case SMELTING -> TalentNumbers.thirdIngotChance(level) == 0
                    ? Component.translatable(key, chance(TalentNumbers.secondIngotChance(level)))
                    : Component.translatable(key + ".more", chance(TalentNumbers.secondIngotChance(level)), chance(TalentNumbers.thirdIngotChance(level)));
            case SOUL_FIRE -> Component.translatable(key, number(TalentNumbers.soulFireDamage(level)), TalentNumbers.soulFireJumps(level));
            case FIREPROOF -> Component.translatable(key, chance(TalentNumbers.lessFireDamage(level)));
            case VEIN -> Component.translatable(key, number(TalentNumbers.veinBlocks(level)));
            case THIRD_SWEEP -> Component.translatable(key, percent(TalentNumbers.sweepDamage(level)));
            case SWEPT_AWAY -> Component.translatable(body == BodyType.BOOTS ? key + ".boots" : key,
                    percent(TalentNumbers.walkFaster(level)), chance(TalentNumbers.dodgeChance(level)));
            case HOLD_BACK -> Component.translatable(key, TalentNumbers.holdBackBlocks(level));
            case PARRY -> Component.translatable(key, percent(TalentNumbers.parryBonus(level)));
            case SHELTER -> Component.translatable(key, waiting(TalentNumbers.shelterSeconds(level)));
            case COPY -> Component.translatable(key, chance(TalentNumbers.copyChance(level)));
            case ECHO -> Component.translatable(key, percent(TalentNumbers.echoDamage(level)));
            case THROW_BACK -> Component.translatable(key, percent(TalentNumbers.thrownBack(level)));
            case APPLAUSE -> Component.translatable(key, tenths(1 + (TalentNumbers.experienceTimes(level) - 1) * ServerConfig.strength()));
            case CHARM -> Component.translatable(key, chance(TalentNumbers.charmChance(level)), TalentNumbers.CHARMED_SECONDS);
            case LULLABY -> Component.translatable(key, percent(TalentNumbers.lullaby(level)));
            case FLYING_TOOL -> Component.translatable(key, number(TalentNumbers.flyingToolBlocks(level)));
            case FAR_STRIKE -> Component.translatable(key, TalentNumbers.farStrikeBlocks(level),
                    tenths(1 + TalentNumbers.FAR_STRIKE_BONUS * ServerConfig.strength()));
            case RESCUE -> Component.translatable(key, waiting(TalentNumbers.rescueSeconds(level) / 60F));
        };
    }

    private static MutableComponent call(Call call, int level) {
        var key = "tsukumogami.call.does." + Codecs.lowerCase(call);
        int amount = Caller.amount(call, level);
        var text = amount == Integer.MAX_VALUE ? Component.translatable(key + ".anywhere") : Component.translatable(key, amount);
        return Component.translatable("tsukumogami.call.tooltip", Component.keybind("key.tsukumogami.call"), text);
    }

    private static MutableComponent style(Temperament temperament, Optional<Talent> talent) {
        boolean steady = talent.stream().anyMatch(PowerTooltip::worksAllTheTime)
                && (temperament == Temperament.PATIENT || temperament == Temperament.PLAYFUL);
        return Component.translatable("tsukumogami.style." + Codecs.lowerCase(temperament) + (steady ? ".steady" : ""));
    }

    private static boolean worksAllTheTime(Talent talent) {
        return talent == Talent.FIREPROOF || talent == Talent.SWEPT_AWAY || talent == Talent.LULLABY;
    }

    private static MutableComponent habit(Quirk quirk) {
        return Component.translatable("tsukumogami.habit." + Codecs.lowerCase(quirk));
    }

    private static String number(float number) {
        return tenths(number * ServerConfig.strength());
    }

    /** For something that should be short. */
    private static String waiting(float time) {
        return tenths(time / ServerConfig.strength());
    }

    private static String tenths(float number) {
        return number == Math.round(number) ? String.valueOf(Math.round(number)) : String.format(Locale.ROOT, "%.1f", number);
    }

    private static String percent(float share) {
        return Math.round(share * ServerConfig.strength() * 100) + "%";
    }

    /** Nothing is more likely than always. */
    private static String chance(float chance) {
        return Math.min(100, Math.round(chance * ServerConfig.strength() * 100)) + "%";
    }
}
