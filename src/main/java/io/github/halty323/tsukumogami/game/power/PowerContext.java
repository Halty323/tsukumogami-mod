package io.github.halty323.tsukumogami.game.power;

import io.github.halty323.tsukumogami.core.LineUse;
import io.github.halty323.tsukumogami.core.Rivalry;
import io.github.halty323.tsukumogami.core.Spirit;
import io.github.halty323.tsukumogami.core.Style.StyleState;
import io.github.halty323.tsukumogami.core.Style;
import io.github.halty323.tsukumogami.core.Talent;
import io.github.halty323.tsukumogami.game.BondKeeper;
import io.github.halty323.tsukumogami.game.ModAttachments;
import io.github.halty323.tsukumogami.game.ServerConfig.Power;
import io.github.halty323.tsukumogami.game.ServerConfig;
import io.github.halty323.tsukumogami.game.Speech;
import io.github.halty323.tsukumogami.game.SpiritBody;
import io.github.halty323.tsukumogami.game.SpiritItems;
import java.util.List;
import java.util.Optional;
import java.util.function.IntToDoubleFunction;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** One use of a talent: whose it is, how strong it is, and what the spirit's temperament makes of it. */
final class PowerContext {
    private static final RandomGenerator RNG = RandomGenerator.getDefault();
    private static final List<SoundEvent> SILLY_SOUNDS = List.of(SoundEvents.CHICKEN_EGG, SoundEvents.SLIME_SQUISH_SMALL,
            SoundEvents.VILLAGER_CELEBRATE, SoundEvents.PARROT_IMITATE_CREEPER);
    private static final int TICKS_BETWEEN_SILLY_SOUNDS = 60;
    private static final int TICKS_BETWEEN_REMARKS = 2_400;

    private final ServerPlayer player;
    private final Talent talent;
    private final Spirit spirit;
    private final int level;
    private final StyleState state;
    /** 1, or a little more while a rival watches. */
    private final float rivalry;

    private PowerContext(ServerPlayer player, Talent talent, Spirit spirit, int level) {
        this.player = player;
        this.talent = talent;
        this.spirit = spirit;
        this.level = level;
        this.rivalry = BondKeeper.hasRival(player, spirit) ? 1 + Rivalry.BONUS : 1;
        var happened = player.getData(ModAttachments.POWER_STATE);
        this.state = new StyleState(player.getHealth() / player.getMaxHealth(), happened.streak,
                player.level().getGameTime() - happened.lastUse.getOrDefault(spirit.id(), Long.MIN_VALUE / 2), player.getRandom().nextFloat());
    }

    /** @return empty unless the player holds a tool or sword with this talent, and its spirit is awake */
    static Optional<PowerContext> ofTool(ServerPlayer player, Talent talent) {
        return of(player, player.getMainHandItem(), talent);
    }

    /** One for each worn piece with this talent. */
    static List<PowerContext> ofArmor(ServerPlayer player, Talent talent) {
        return SpiritPower.worn(player).flatMap(stack -> of(player, stack, talent).stream()).toList();
    }

    static Optional<PowerContext> of(ServerPlayer player, ItemStack gear, Talent talent) {
        return has(gear, talent) ? Optional.of(new PowerContext(player, talent, SpiritItems.spiritOf(gear).orElseThrow(),
                SpiritPower.level(gear, talent.kind()))) : Optional.empty();
    }

    /** Whether this talent works in this gear right now. The player's own game knows that too. */
    static boolean has(ItemStack gear, Talent talent) {
        return gear.getItem() instanceof SpiritBody item && Talent.of(talent.kind(), item.body()).filter(talent::equals).isPresent()
                && SpiritPower.level(gear, talent.kind()) > 0 && ServerConfig.isEnabled(Power.of(talent.kind()));
    }

    /**
     * What all worn pieces with this talent do together all the time.
     *
     * @param number what a piece does at its level
     */
    static float together(ServerPlayer player, Talent talent, IntToDoubleFunction number) {
        return (float) ofArmor(player, talent).stream()
                .mapToDouble(piece -> piece.steadily((float) number.applyAsDouble(piece.level))).sum();
    }

    Spirit spirit() {
        return spirit;
    }

    int level() {
        return level;
    }

    /** What this spirit makes of one of its numbers in this use. */
    float scaled(float number) {
        return number * Style.factor(spirit.temperament(), state) * rivalry * ServerConfig.strength();
    }

    /** The same for a number that should be small, such as a time to wait. */
    float shortened(float number) {
        return number / scaled(1);
    }

    /** The same for something that works all the time. */
    private float steadily(float number) {
        return number * Style.steadyFactor(spirit.temperament(), state) * rivalry * ServerConfig.strength();
    }

    boolean isLucky(float chance) {
        return player.getRandom().nextFloat() < scaled(chance);
    }

    /** The spirit has tried. A patient one has to rest again now. */
    void tried() {
        player.getData(ModAttachments.POWER_STATE).lastUse.put(spirit.id(), player.level().getGameTime());
    }

    /** The talent did something. A playful spirit may have overdone it. */
    void used() {
        tried();
        if (!Style.isSilly(spirit.temperament(), state)) return;
        var happened = player.getData(ModAttachments.POWER_STATE);
        long now = player.level().getGameTime();
        if (now >= happened.nextSillySound) {
            happened.nextSillySound = now + TICKS_BETWEEN_SILLY_SOUNDS;
            player.level().playSound(null, player.blockPosition(), SILLY_SOUNDS.get(RNG.nextInt(SILLY_SOUNDS.size())), SoundSource.PLAYERS, 0.7F, 1.4F);
        }
        if (now >= happened.nextRemark) {
            happened.nextRemark = now + TICKS_BETWEEN_REMARKS;
            Speech.sayLine(player, spirit, LineUse.SILLY, RNG);
        }
    }

    /** All pieces of a suit share one timer. */
    static boolean isReady(ServerPlayer player, Talent talent) {
        return player.getData(ModAttachments.POWER_TIMES).isReady(talent, player.level().getGameTime());
    }

    void rest(float seconds) {
        long readyAt = player.level().getGameTime() + Math.round(seconds * 20);
        player.setData(ModAttachments.POWER_TIMES, player.getData(ModAttachments.POWER_TIMES).with(talent, readyAt));
    }
}
